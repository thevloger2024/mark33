package com.mark33.coconut

import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.pairing.PairingOfferEnvelope
import com.mark33.coconut.pairing.PairingOfferValidationResult
import com.mark33.coconut.pairing.PairingOfferValidator
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.spec.ECGenParameterSpec
import java.time.Instant
import java.util.Base64

class PairingOfferValidatorTest {

    private val now = Instant.parse("2026-12-26T12:00:30Z")
    private val json = Json { encodeDefaults = true }

    @Test
    fun acceptsCurrentOfferWithMatchingP256Fingerprint() {
        val payload = validOfferJson()
        val result = PairingOfferValidator(nowProvider = { now }).validate(payload)
        assertTrue(result is PairingOfferValidationResult.Valid)
    }

    @Test
    fun acceptsWindowsPeerOfferWithMatchingP256Fingerprint() {
        val payload = validOfferJson(identityPrefix = "windows")
        val result = PairingOfferValidator(nowProvider = { now }).validate(payload)
        assertTrue(result is PairingOfferValidationResult.Valid)
    }

    @Test
    fun rejectsPaddedNonceEvenWhenItDecodesToSixteenBytes() {
        val payload = mutateOfferJson("nonce", "AAECAwQFBgcICQoLDA0ODw==")
        val result = PairingOfferValidator(nowProvider = { now }).validate(payload)
        assertEquals(
            PairingOfferValidationResult.Code.INVALID_NONCE,
            (result as PairingOfferValidationResult.Invalid).code
        )
    }

    @Test
    fun rejectsNonCanonicalBase64UrlNonceEvenWithValidEncodedLength() {
        val payload = mutateOfferJson("nonce", "AAAAAAAAAAAAAAAAAAAAAB")
        val result = PairingOfferValidator(nowProvider = { now }).validate(payload)
        assertEquals(
            PairingOfferValidationResult.Code.INVALID_NONCE,
            (result as PairingOfferValidationResult.Invalid).code
        )
    }

    @Test
    fun rejectsDeviceIdThatDoesNotMatchItsPublicKeyFingerprint() {
        val payload = mutateOfferJson("deviceId", "coconut-000000000000")
        val result = PairingOfferValidator(nowProvider = { now }).validate(payload)
        assertEquals(
            PairingOfferValidationResult.Code.DEVICE_ID_KEY_MISMATCH,
            (result as PairingOfferValidationResult.Invalid).code
        )
    }

    @Test
    fun rejectsPublicKeyFingerprintMismatch() {
        val payload = mutateOfferJson("fingerprintSha256", "00:00")
        val result = PairingOfferValidator(nowProvider = { now }).validate(payload)
        assertEquals(
            PairingOfferValidationResult.Code.FINGERPRINT_MISMATCH,
            (result as PairingOfferValidationResult.Invalid).code
        )
    }

    @Test
    fun rejectsExpiredOffer() {
        val payload = validOfferJson(expiresAtUtc = "2026-12-26T12:00:29Z")
        val result = PairingOfferValidator(nowProvider = { now }).validate(payload)
        assertEquals(
            PairingOfferValidationResult.Code.OFFER_EXPIRED,
            (result as PairingOfferValidationResult.Invalid).code
        )
    }

    @Test
    fun rejectsOfferWithLifetimeLongerThanBootstrapTtl() {
        val payload = validOfferJson(
            issuedAtUtc = "2026-12-26T11:59:00Z",
            expiresAtUtc = "2026-12-26T12:02:00Z"
        )
        val result = PairingOfferValidator(nowProvider = { now }).validate(payload)
        assertEquals(
            PairingOfferValidationResult.Code.OFFER_TTL_INVALID,
            (result as PairingOfferValidationResult.Invalid).code
        )
    }

    @Test
    fun rejectsLegacyOfferWithoutPublicKeyForTrustedImport() {
        val payload = mutateOfferJson("publicKeySpkiB64", null)
        val result = PairingOfferValidator(nowProvider = { now }).validate(payload)
        assertEquals(
            PairingOfferValidationResult.Code.MISSING_PUBLIC_KEY,
            (result as PairingOfferValidationResult.Invalid).code
        )
    }

    @Test
    fun rejectsPayloadAboveBoundedSize() {
        val result = PairingOfferValidator(nowProvider = { now }).validate("X".repeat(16_385))
        assertEquals(
            PairingOfferValidationResult.Code.PAYLOAD_TOO_LARGE,
            (result as PairingOfferValidationResult.Invalid).code
        )
    }

    @Test
    fun rejectsPayloadWhoseUtf8BytesExceedBoundEvenWhenCharacterCountDoesNot() {
        val result = PairingOfferValidator(nowProvider = { now }).validate("😀".repeat(5_000))
        assertEquals(
            PairingOfferValidationResult.Code.PAYLOAD_TOO_LARGE,
            (result as PairingOfferValidationResult.Invalid).code
        )
    }

    private fun mutateOfferJson(fieldToChange: String, replacement: String?): String {
        val original = Json.parseToJsonElement(validOfferJson()).jsonObject
        val updated = buildJsonObject {
            original.forEach { (field, value) ->
                if (field == fieldToChange) {
                    if (replacement != null) put(field, JsonPrimitive(replacement))
                } else {
                    put(field, value)
                }
            }
        }
        return json.encodeToString(updated)
    }

    private fun validOfferJson(
        issuedAtUtc: String = "2026-12-26T12:00:00Z",
        expiresAtUtc: String = "2026-12-26T12:02:00Z",
        identityPrefix: String = "coconut"
    ): String {
        val keyPairGenerator = KeyPairGenerator.getInstance("EC")
        keyPairGenerator.initialize(ECGenParameterSpec("secp256r1"))
        val publicKeyBytes = keyPairGenerator.generateKeyPair().public.encoded
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBytes)
        val hex = digest.joinToString("") { "%02X".format(it) }
        val fingerprint = hex.chunked(2).joinToString(":")
        val publicKeyB64 = Base64.getEncoder().encodeToString(publicKeyBytes)
        val deviceId = "${identityPrefix}-${hex.take(12).lowercase()}"

        return json.encodeToString(
            PairingOfferEnvelope(
                protocolVersion = ProtocolContractInfo.PROTOCOL_VERSION,
                project = ProtocolContractInfo.PROJECT_IDENTITY,
                app = ProtocolContractInfo.APP_DISPLAY_NAME,
                deviceId = deviceId,
                deviceModel = "Test Android",
                fingerprintSha256 = fingerprint,
                verificationCode = "123456",
                nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(16) { it.toByte() }),
                issuedAtUtc = issuedAtUtc,
                expiresAtUtc = expiresAtUtc,
                publicKeySpkiB64 = publicKeyB64
            )
        )
    }
}
