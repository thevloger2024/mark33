package com.mark33.coconut.pairing

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.mark33.coconut.core.ProtocolContractInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.time.Instant
import java.util.Base64
import java.util.Locale

interface DeviceIdentityStore {
    suspend fun loadExistingIdentity(): DeviceIdentitySummary?
    suspend fun generateOrLoadIdentity(): DeviceIdentitySummary
    suspend fun createPairingOffer(
        identity: DeviceIdentitySummary,
        ttlSeconds: Int = DEFAULT_OFFER_TTL_SECONDS
    ): PairingOffer
    suspend fun signPayload(canonicalPayload: ByteArray): ByteArray
    suspend fun verifySignature(canonicalPayload: ByteArray, signatureBytes: ByteArray): Boolean
    suspend fun revokeIdentity(): Boolean
    suspend fun isKeystoreAvailable(): Boolean

    companion object {
        const val KEY_ALIAS = "mark33_coconut_device_identity_v1"
        const val DEFAULT_OFFER_TTL_SECONDS = 120
    }
}

class KeystoreIdentityManager(
    private val secureRandom: SecureRandom = SecureRandom(),
    private val nowProvider: () -> Instant = { Instant.now() },
    private val deviceModelProvider: () -> String = { "${Build.MANUFACTURER} ${Build.MODEL}".trim() }
) : DeviceIdentityStore {

    private val json = Json { encodeDefaults = true }

    override suspend fun isKeystoreAvailable(): Boolean = withContext(Dispatchers.IO) {
        try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
            ks.load(null)
            true
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun loadExistingIdentity(): DeviceIdentitySummary? = withContext(Dispatchers.IO) {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (!ks.containsAlias(DeviceIdentityStore.KEY_ALIAS)) {
            return@withContext null
        }
        val cert = ks.getCertificate(DeviceIdentityStore.KEY_ALIAS) ?: return@withContext null
        val publicKeyBytes = cert.publicKey.encoded
        val createdAt = ks.getCreationDate(DeviceIdentityStore.KEY_ALIAS)?.toInstant()
            ?: nowProvider()
        buildSummary(publicKeyBytes, createdAt)
    }

    override suspend fun generateOrLoadIdentity(): DeviceIdentitySummary = withContext(Dispatchers.IO) {
        loadExistingIdentity()?.let { return@withContext it }

        val keyPairGenerator = KeyPairGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_EC,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            DeviceIdentityStore.KEY_ALIAS,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
        )
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .build()

        keyPairGenerator.initialize(spec)
        val keyPair = keyPairGenerator.generateKeyPair()
        val publicKeyBytes = keyPair.public.encoded
        buildSummary(publicKeyBytes, nowProvider())
    }

    override suspend fun createPairingOffer(
        identity: DeviceIdentitySummary,
        ttlSeconds: Int
    ): PairingOffer = withContext(Dispatchers.IO) {
        val codeInt = secureRandom.nextInt(1_000_000)
        val verificationCode = String.format(Locale.US, "%06d", codeInt)
        val nonceBytes = ByteArray(16).also { secureRandom.nextBytes(it) }
        val nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes)

        val issuedAt = nowProvider()
        val expiresAt = issuedAt.plusSeconds(ttlSeconds.toLong())

        // Load the public key SPKI from AndroidKeyStore for Windows signature verification
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val cert = ks.getCertificate(DeviceIdentityStore.KEY_ALIAS)
            ?: throw IllegalStateException("AndroidKeyStore identity certificate not found")
        val publicKeySpkiB64 = Base64.getEncoder().encodeToString(cert.publicKey.encoded)

        val envelope = PairingOfferEnvelope(
            protocolVersion = ProtocolContractInfo.PROTOCOL_VERSION,
            project = ProtocolContractInfo.PROJECT_IDENTITY,
            app = ProtocolContractInfo.APP_DISPLAY_NAME,
            deviceId = identity.deviceId,
            deviceModel = deviceModelProvider(),
            fingerprintSha256 = identity.fingerprintSha256,
            verificationCode = verificationCode,
            nonce = nonce,
            issuedAtUtc = issuedAt.toString(),
            expiresAtUtc = expiresAt.toString(),
            publicKeySpkiB64 = publicKeySpkiB64
        )
        val payloadJson = json.encodeToString(envelope)

        PairingOffer(
            protocolVersion = ProtocolContractInfo.PROTOCOL_VERSION,
            deviceId = identity.deviceId,
            verificationCode = verificationCode,
            nonce = nonce,
            fingerprintSha256 = identity.fingerprintSha256,
            issuedAtUtc = issuedAt.toString(),
            expiresAtUtc = expiresAt.toString(),
            ttlSeconds = ttlSeconds,
            qrPayloadJson = payloadJson
        )
    }

    override suspend fun signPayload(canonicalPayload: ByteArray): ByteArray = withContext(Dispatchers.IO) {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val privateKey = ks.getKey(DeviceIdentityStore.KEY_ALIAS, null) as? PrivateKey
            ?: throw IllegalStateException("AndroidKeyStore identity key not found. Generate an identity first.")
        val signature = Signature.getInstance(ECDSA_SHA256_ALGORITHM)
        signature.initSign(privateKey)
        signature.update(canonicalPayload)
        signature.sign()
    }

    override suspend fun verifySignature(
        canonicalPayload: ByteArray,
        signatureBytes: ByteArray
    ): Boolean = withContext(Dispatchers.IO) {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val cert = ks.getCertificate(DeviceIdentityStore.KEY_ALIAS) ?: return@withContext false
        val signature = Signature.getInstance(ECDSA_SHA256_ALGORITHM)
        signature.initVerify(cert.publicKey)
        signature.update(canonicalPayload)
        signature.verify(signatureBytes)
    }

    override suspend fun revokeIdentity(): Boolean = withContext(Dispatchers.IO) {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (ks.containsAlias(DeviceIdentityStore.KEY_ALIAS)) {
            ks.deleteEntry(DeviceIdentityStore.KEY_ALIAS)
            true
        } else {
            false
        }
    }

    private fun buildSummary(
        publicKeyBytes: ByteArray,
        createdAt: Instant
    ): DeviceIdentitySummary {
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBytes)
        val hexUpper = digest.joinToString(separator = "") { b -> "%02X".format(b) }
        val colonSeparated = hexUpper.chunked(2).joinToString(separator = ":")
        val shortFp = hexUpper.take(16).chunked(4).joinToString(separator = "-")
        val deviceId = "coconut-${hexUpper.take(12).lowercase()}"
        return DeviceIdentitySummary(
            alias = DeviceIdentityStore.KEY_ALIAS,
            deviceId = deviceId,
            algorithm = "EC P-256 (AndroidKeyStore)",
            fingerprintSha256 = colonSeparated,
            shortFingerprint = shortFp,
            createdAtUtc = createdAt.toString()
        )
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val ECDSA_SHA256_ALGORITHM = "SHA256withECDSA"
    }
}
