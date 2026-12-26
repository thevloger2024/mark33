package com.mark33.coconut.pairing

import com.mark33.coconut.core.ProtocolContractInfo
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec
import java.time.Duration
import java.time.Instant
import java.util.Base64

sealed interface PairingOfferValidationResult {
    data class Valid(
        val envelope: PairingOfferEnvelope,
        val publicKey: PublicKey,
        val issuedAt: Instant,
        val expiresAt: Instant
    ) : PairingOfferValidationResult

    data class Invalid(
        val code: Code,
        val message: String
    ) : PairingOfferValidationResult

    enum class Code {
        EMPTY_PAYLOAD,
        PAYLOAD_TOO_LARGE,
        INVALID_JSON,
        UNSUPPORTED_PROTOCOL,
        WRONG_PROJECT,
        WRONG_APP,
        INVALID_DEVICE_ID,
        INVALID_DEVICE_MODEL,
        INVALID_VERIFICATION_CODE,
        INVALID_NONCE,
        MISSING_PUBLIC_KEY,
        INVALID_PUBLIC_KEY,
        UNSUPPORTED_KEY_ALGORITHM,
        FINGERPRINT_MISMATCH,
        INVALID_TIMESTAMP,
        OFFER_EXPIRED,
        OFFER_NOT_YET_VALID,
        OFFER_TTL_INVALID
    }
}

/**
 * Validates an untrusted QR payload before the UI can present it for human identity
 * verification. A valid result is not a trusted/pairing-complete device: transport,
 * peer proof and explicit consent are separate steps.
 */
class PairingOfferValidator(
    private val nowProvider: () -> Instant = { Instant.now() },
    private val allowedClockSkew: Duration = Duration.ofSeconds(30),
    private val maxPayloadChars: Int = MAX_PAYLOAD_CHARS
) {
    private val json = Json {
        ignoreUnknownKeys = false
        isLenient = false
        explicitNulls = true
    }

    fun validate(payloadJson: String): PairingOfferValidationResult {
        if (payloadJson.isBlank()) {
            return invalid(PairingOfferValidationResult.Code.EMPTY_PAYLOAD, "The pairing offer is empty.")
        }
        if (payloadJson.length > maxPayloadChars) {
            return invalid(PairingOfferValidationResult.Code.PAYLOAD_TOO_LARGE, "The pairing offer exceeds the supported size.")
        }

        val envelope = try {
            json.decodeFromString<PairingOfferEnvelope>(payloadJson)
        } catch (_: SerializationException) {
            return invalid(PairingOfferValidationResult.Code.INVALID_JSON, "The QR data is not a supported Coconut pairing offer.")
        } catch (_: IllegalArgumentException) {
            return invalid(PairingOfferValidationResult.Code.INVALID_JSON, "The QR data is malformed.")
        }

        if (envelope.protocolVersion != ProtocolContractInfo.PROTOCOL_VERSION) {
            return invalid(PairingOfferValidationResult.Code.UNSUPPORTED_PROTOCOL, "This device uses an unsupported pairing protocol version.")
        }
        if (envelope.project != ProtocolContractInfo.PROJECT_IDENTITY) {
            return invalid(PairingOfferValidationResult.Code.WRONG_PROJECT, "This QR code does not belong to MARK 33.")
        }
        if (envelope.app != ProtocolContractInfo.APP_DISPLAY_NAME) {
            return invalid(PairingOfferValidationResult.Code.WRONG_APP, "This QR code is not a Coconut pairing offer.")
        }
        if (!DEVICE_ID.matches(envelope.deviceId)) {
            return invalid(PairingOfferValidationResult.Code.INVALID_DEVICE_ID, "The advertised device identity is malformed.")
        }
        if (envelope.deviceModel.isBlank() || envelope.deviceModel.length > MAX_DEVICE_MODEL_CHARS) {
            return invalid(PairingOfferValidationResult.Code.INVALID_DEVICE_MODEL, "The advertised device model is missing or too long.")
        }
        if (!VERIFICATION_CODE.matches(envelope.verificationCode)) {
            return invalid(PairingOfferValidationResult.Code.INVALID_VERIFICATION_CODE, "The pairing verification code is malformed.")
        }

        val nonce = try {
            Base64.getUrlDecoder().decode(envelope.nonce)
        } catch (_: IllegalArgumentException) {
            return invalid(PairingOfferValidationResult.Code.INVALID_NONCE, "The pairing nonce is malformed.")
        }
        if (nonce.size != NONCE_BYTES) {
            return invalid(PairingOfferValidationResult.Code.INVALID_NONCE, "The pairing nonce has an invalid length.")
        }

        val publicKeySpki = envelope.publicKeySpkiB64
            ?: return invalid(PairingOfferValidationResult.Code.MISSING_PUBLIC_KEY, "This legacy offer has no public-key identity. Update Coconut on the target device and create a new QR offer.")
        if (publicKeySpki.length > MAX_PUBLIC_KEY_BASE64_CHARS) {
            return invalid(PairingOfferValidationResult.Code.INVALID_PUBLIC_KEY, "The public-key identity exceeds the supported size.")
        }
        val publicKeyBytes = try {
            Base64.getDecoder().decode(publicKeySpki)
        } catch (_: IllegalArgumentException) {
            return invalid(PairingOfferValidationResult.Code.INVALID_PUBLIC_KEY, "The public-key identity is not valid Base64.")
        }
        if (publicKeyBytes.isEmpty() || publicKeyBytes.size > MAX_PUBLIC_KEY_BYTES) {
            return invalid(PairingOfferValidationResult.Code.INVALID_PUBLIC_KEY, "The public-key identity has an invalid size.")
        }

        val publicKey = try {
            KeyFactory.getInstance(KEY_ALGORITHM)
                .generatePublic(X509EncodedKeySpec(publicKeyBytes))
        } catch (_: Exception) {
            return invalid(PairingOfferValidationResult.Code.INVALID_PUBLIC_KEY, "The public-key identity could not be decoded.")
        }
        val ecPublicKey = publicKey as? ECPublicKey
            ?: return invalid(PairingOfferValidationResult.Code.UNSUPPORTED_KEY_ALGORITHM, "Only EC P-256 device identities are supported.")
        if (ecPublicKey.params.curve.field.fieldSize != P256_FIELD_BITS ||
            ecPublicKey.params.order.bitLength() != P256_FIELD_BITS) {
            return invalid(PairingOfferValidationResult.Code.UNSUPPORTED_KEY_ALGORITHM, "The device identity is not an EC P-256 key.")
        }

        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBytes)
        val fingerprintHex = digest.joinToString("") { "%02X".format(it) }
        val fingerprint = fingerprintHex.chunked(2).joinToString(":")
        if (!fingerprint.equals(envelope.fingerprintSha256, ignoreCase = true)) {
            return invalid(PairingOfferValidationResult.Code.FINGERPRINT_MISMATCH, "The public-key fingerprint does not match the QR offer.")
        }
        val expectedDeviceId = "coconut-${fingerprintHex.take(12).lowercase()}"
        if (envelope.deviceId != expectedDeviceId) {
            return invalid(PairingOfferValidationResult.Code.INVALID_DEVICE_ID, "The device ID does not match its public-key identity.")
        }

        val issuedAt = try {
            Instant.parse(envelope.issuedAtUtc)
        } catch (_: Exception) {
            return invalid(PairingOfferValidationResult.Code.INVALID_TIMESTAMP, "The pairing offer issue time is invalid.")
        }
        val expiresAt = try {
            Instant.parse(envelope.expiresAtUtc)
        } catch (_: Exception) {
            return invalid(PairingOfferValidationResult.Code.INVALID_TIMESTAMP, "The pairing offer expiry time is invalid.")
        }
        val lifetime = try {
            Duration.between(issuedAt, expiresAt)
        } catch (_: Exception) {
            return invalid(PairingOfferValidationResult.Code.INVALID_TIMESTAMP, "The pairing offer time window is invalid.")
        }
        if (lifetime.isNegative || lifetime.isZero || lifetime > Duration.ofSeconds(DEFAULT_OFFER_TTL_SECONDS.toLong())) {
            return invalid(PairingOfferValidationResult.Code.OFFER_TTL_INVALID, "The pairing offer lifetime is outside the allowed 120-second window.")
        }

        val now = nowProvider()
        if (issuedAt.isAfter(now.plus(allowedClockSkew))) {
            return invalid(PairingOfferValidationResult.Code.OFFER_NOT_YET_VALID, "The pairing offer issue time is in the future.")
        }
        if (!expiresAt.isAfter(now)) {
            return invalid(PairingOfferValidationResult.Code.OFFER_EXPIRED, "This pairing QR has expired. Ask the target to generate a new offer.")
        }

        return PairingOfferValidationResult.Valid(
            envelope = envelope,
            publicKey = publicKey,
            issuedAt = issuedAt,
            expiresAt = expiresAt
        )
    }

    private fun invalid(
        code: PairingOfferValidationResult.Code,
        message: String
    ) = PairingOfferValidationResult.Invalid(code, message)

    companion object {
        const val MAX_PAYLOAD_CHARS = 16_384
        const val MAX_DEVICE_MODEL_CHARS = 128
        const val MAX_PUBLIC_KEY_BASE64_CHARS = 4_096
        const val MAX_PUBLIC_KEY_BYTES = 2_048
        const val NONCE_BYTES = 16
        const val P256_FIELD_BITS = 256
        const val DEFAULT_OFFER_TTL_SECONDS = 120
        const val KEY_ALGORITHM = "EC"

        private val DEVICE_ID = Regex("^coconut-[a-f0-9]{12}$")
        private val VERIFICATION_CODE = Regex("^\\d{6}$")
    }
}
