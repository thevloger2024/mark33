package com.mark33.coconut.pairing

import com.mark33.coconut.core.ProtocolContractInfo
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.math.BigInteger
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec
import java.security.spec.ECFieldFp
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
        DEVICE_ID_KEY_MISMATCH,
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
        if (payloadJson.length > maxPayloadChars || payloadJson.toByteArray(Charsets.UTF_8).size > MAX_PAYLOAD_BYTES) {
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

        if (!NONCE_BASE64_URL.matches(envelope.nonce)) {
            return invalid(PairingOfferValidationResult.Code.INVALID_NONCE, "The pairing nonce must be canonical unpadded Base64URL for 16 bytes.")
        }
        val nonce = try {
            Base64.getUrlDecoder().decode(envelope.nonce)
        } catch (_: IllegalArgumentException) {
            return invalid(PairingOfferValidationResult.Code.INVALID_NONCE, "The pairing nonce is malformed.")
        }
        if (nonce.size != NONCE_BYTES ||
            Base64.getUrlEncoder().withoutPadding().encodeToString(nonce) != envelope.nonce) {
            return invalid(PairingOfferValidationResult.Code.INVALID_NONCE, "The pairing nonce is not a canonical 16-byte Base64URL value.")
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
        if (!isNistP256(ecPublicKey)) {
            return invalid(PairingOfferValidationResult.Code.UNSUPPORTED_KEY_ALGORITHM, "The device identity is not an EC P-256 key.")
        }

        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBytes)
        val fingerprintHex = digest.joinToString("") { "%02X".format(it) }
        val fingerprint = fingerprintHex.chunked(2).joinToString(":")
        if (!fingerprint.equals(envelope.fingerprintSha256, ignoreCase = true)) {
            return invalid(PairingOfferValidationResult.Code.FINGERPRINT_MISMATCH, "The public-key fingerprint does not match the QR offer.")
        }
        val expectedDeviceId = "${envelope.deviceId.substringBefore('-')}-${fingerprintHex.take(12).lowercase()}"
        if (envelope.deviceId != expectedDeviceId) {
            return invalid(PairingOfferValidationResult.Code.DEVICE_ID_KEY_MISMATCH, "The device ID does not match its public-key identity.")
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

    private fun isNistP256(key: ECPublicKey): Boolean {
        val params = key.params
        val field = params.curve.field as? ECFieldFp ?: return false
        return field.p == P256_P &&
            params.curve.a == P256_A &&
            params.curve.b == P256_B &&
            params.generator.affineX == P256_GX &&
            params.generator.affineY == P256_GY &&
            params.order == P256_N &&
            params.cofactor == 1
    }

    private fun invalid(
        code: PairingOfferValidationResult.Code,
        message: String
    ) = PairingOfferValidationResult.Invalid(code, message)

    companion object {
        const val MAX_PAYLOAD_CHARS = 16_384
        const val MAX_PAYLOAD_BYTES = 16_384
        const val MAX_DEVICE_MODEL_CHARS = 128
        const val MAX_PUBLIC_KEY_BASE64_CHARS = 4_096
        const val MAX_PUBLIC_KEY_BYTES = 2_048
        const val NONCE_BYTES = 16
        const val P256_FIELD_BITS = 256
        const val DEFAULT_OFFER_TTL_SECONDS = 120
        const val KEY_ALGORITHM = "EC"

        private val DEVICE_ID = Regex("^(coconut|windows)-[a-f0-9]{12}$")
        private val NONCE_BASE64_URL = Regex("^[A-Za-z0-9_-]{22}$")
        private val VERIFICATION_CODE = Regex("^\\d{6}$")

        private val P256_P = BigInteger("FFFFFFFF00000001000000000000000000000000FFFFFFFFFFFFFFFFFFFFFFFF", 16)
        private val P256_A = BigInteger("FFFFFFFF00000001000000000000000000000000FFFFFFFFFFFFFFFFFFFFFFFC", 16)
        private val P256_B = BigInteger("5AC635D8AA3A93E7B3EBBD55769886BC651D06B0CC53B0F63BCE3C3E27D2604B", 16)
        private val P256_GX = BigInteger("6B17D1F2E12C4247F8BCE6E563A440F277037D812DEB33A0F4A13945D898C296", 16)
        private val P256_GY = BigInteger("4FE342E2FE1A7F9B8EE7EB4A7C0F9E162BCE33576B315ECECBB6406837BF51F5", 16)
        private val P256_N = BigInteger("FFFFFFFF00000000FFFFFFFFFFFFFFFFBCE6FAADA7179E84F3B9CAC2FC632551", 16)
    }
}
