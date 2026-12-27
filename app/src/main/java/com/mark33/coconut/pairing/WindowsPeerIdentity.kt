package com.mark33.coconut.pairing

import kotlinx.serialization.Serializable
import java.math.BigInteger
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.interfaces.ECPublicKey
import java.security.spec.ECFieldFp
import java.security.spec.X509EncodedKeySpec
import java.time.Instant
import java.util.Base64

/**
 * Public Windows identity whose proof has been verified against a previously
 * validated Windows pairing offer. This is not a trusted record until the user
 * explicitly approves it in Coconut.
 */
data class WindowsPeerIdentity(
    val deviceId: String,
    val deviceModel: String,
    val fingerprintSha256: String,
    val publicKeySpkiB64: String,
    val proofRequestId: String,
    val proofIssuedAtUtc: String
)

/**
 * Locally trusted Windows public identity. It contains no private key or
 * remote capability grants. Forgetting this record only removes local trust.
 */
@Serializable
data class TrustedWindowsPeerRecord(
    val deviceId: String,
    val deviceModel: String,
    val fingerprintSha256: String,
    val publicKeySpkiB64: String,
    val trustedAtUtc: String,
    val lastVerifiedAtUtc: String,
    val capabilities: List<String> = emptyList()
)

object TrustedWindowsPeerRecordValidator {
    private val deviceIdRegex = Regex("^windows-[a-f0-9]{12}$")
    private val fingerprintRegex = Regex("^([0-9A-Fa-f]{2}:){31}[0-9A-Fa-f]{2}$")
    private const val MAX_MODEL_LENGTH = 128
    private const val MAX_PUBLIC_KEY_BYTES = 2_048
    private val p256P = BigInteger(
        "FFFFFFFF00000001000000000000000000000000FFFFFFFFFFFFFFFFFFFFFFFF", 16
    )
    private val p256A = BigInteger(
        "FFFFFFFF00000001000000000000000000000000FFFFFFFFFFFFFFFFFFFFFFFC", 16
    )
    private val p256B = BigInteger(
        "5AC635D8AA3A93E7B3EBBD55769886BC651D06B0CC53B0F63BCE3C3E27D2604B", 16
    )
    private val p256Gx = BigInteger(
        "6B17D1F2E12C4247F8BCE6E563A440F277037D812DEB33A0F4A13945D898C296", 16
    )
    private val p256Gy = BigInteger(
        "4FE342E2FE1A7F9B8EE7EB4A7C0F9E162BCE33576B315ECECBB6406837BF51F5", 16
    )
    private val p256Order = BigInteger(
        "FFFFFFFF00000000FFFFFFFFFFFFFFFFBCE6FAADA7179E84F3B9CAC2FC632551", 16
    )

    fun isValid(record: TrustedWindowsPeerRecord): Boolean {
        if (!deviceIdRegex.matches(record.deviceId)) return false
        if (record.deviceModel.isBlank() || record.deviceModel.length > MAX_MODEL_LENGTH) return false
        if (!fingerprintRegex.matches(record.fingerprintSha256)) return false
        if (record.capabilities.isNotEmpty()) return false

        return try {
            if (record.publicKeySpkiB64.length > MAX_PUBLIC_KEY_BYTES * 2) return false
            val publicKeyBytes = Base64.getDecoder().decode(record.publicKeySpkiB64)
            if (publicKeyBytes.isEmpty() || publicKeyBytes.size > MAX_PUBLIC_KEY_BYTES ||
                Base64.getEncoder().encodeToString(publicKeyBytes) != record.publicKeySpkiB64
            ) return false

            val key = KeyFactory.getInstance("EC")
                .generatePublic(X509EncodedKeySpec(publicKeyBytes)) as? ECPublicKey
                ?: return false
            val params = key.params
            val field = params.curve.field as? ECFieldFp ?: return false
            if (field.p != p256P || params.curve.a != p256A || params.curve.b != p256B ||
                params.generator.affineX != p256Gx || params.generator.affineY != p256Gy ||
                params.order != p256Order || params.cofactor != 1
            ) {
                return false
            }

            val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBytes)
            val fingerprintHex = digest.joinToString("") { "%02X".format(it) }
            val fingerprint = fingerprintHex.chunked(2).joinToString(":")
            val expectedDeviceId = "windows-${fingerprintHex.take(12).lowercase()}"
            if (!record.fingerprintSha256.equals(fingerprint, ignoreCase = true) ||
                record.deviceId != expectedDeviceId
            ) return false

            Instant.parse(record.trustedAtUtc)
            Instant.parse(record.lastVerifiedAtUtc)
            true
        } catch (_: Exception) {
            false
        }
    }
}
