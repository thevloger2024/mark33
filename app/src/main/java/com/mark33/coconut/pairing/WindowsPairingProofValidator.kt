package com.mark33.coconut.pairing

import java.nio.charset.StandardCharsets
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.time.Duration
import java.time.Instant
import java.util.Base64
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

sealed interface WindowsPairingProofValidationResult {
    data class Valid(
        val peer: WindowsPeerIdentity,
        val confirm: PairingConfirm,
        val verifiedAt: Instant
    ) : WindowsPairingProofValidationResult

    data class Invalid(
        val code: Code,
        val message: String
    ) : WindowsPairingProofValidationResult

    enum class Code {
        EMPTY_PAYLOAD,
        PAYLOAD_TOO_LARGE,
        INVALID_JSON,
        INVALID_CHALLENGE,
        OFFER_EXPIRED,
        WRONG_CHALLENGE_TARGET,
        INVALID_CONFIRM,
        REQUEST_ID_MISMATCH,
        DEVICE_ID_MISMATCH,
        NONCE_MISMATCH,
        INVALID_SIGNATURE,
        INVALID_TIMESTAMP,
        PROOF_EXPIRED,
        SIGNATURE_VERIFICATION_FAILED
    }
}

/**
 * Verifies the Windows Companion's one-time proof against the SPKI carried by
 * an already validated Windows offer. A valid proof proves possession of the
 * Windows identity key only; user approval, persisted trust and transport are
 * separate operations.
 */
class WindowsPairingProofValidator(
    private val nowProvider: () -> Instant = { Instant.now() }
) {
    private val json = Json {
        ignoreUnknownKeys = false
        isLenient = false
        coerceInputValues = false
    }

    fun validate(
        payloadJson: String,
        challenge: PairingChallenge,
        offer: PairingOfferValidationResult.Valid
    ): WindowsPairingProofValidationResult {
        if (payloadJson.isBlank()) {
            return invalid(WindowsPairingProofValidationResult.Code.EMPTY_PAYLOAD, "The Windows proof response is empty.")
        }
        if (payloadJson.length > MAX_PAYLOAD_CHARS ||
            payloadJson.toByteArray(StandardCharsets.UTF_8).size > MAX_PAYLOAD_BYTES
        ) {
            return invalid(WindowsPairingProofValidationResult.Code.PAYLOAD_TOO_LARGE, "The Windows proof response exceeds the 4 KiB safety limit.")
        }

        if (!REQUEST_ID.matches(challenge.requestId) || !WINDOWS_DEVICE_ID.matches(challenge.deviceId) ||
            challenge.deviceId != offer.envelope.deviceId || !isCanonicalNonce(challenge.nonce)
        ) {
            return invalid(WindowsPairingProofValidationResult.Code.INVALID_CHALLENGE, "The local one-time challenge is invalid or is not addressed to this Windows identity.")
        }

        val now = nowProvider()
        if (!offer.expiresAt.isAfter(now)) {
            return invalid(WindowsPairingProofValidationResult.Code.OFFER_EXPIRED, "The Windows pairing offer has expired. Scan a fresh QR before creating another proof.")
        }
        val issuedAt = try {
            Instant.parse(challenge.issuedAtUtc)
        } catch (_: Exception) {
            return invalid(WindowsPairingProofValidationResult.Code.INVALID_TIMESTAMP, "The local challenge issue time is invalid.")
        }
        if (issuedAt.isAfter(now.plusSeconds(MAX_CLOCK_SKEW_SECONDS)) ||
            Duration.between(issuedAt, now) > Duration.ofSeconds(CHALLENGE_TTL_SECONDS)
        ) {
            return invalid(WindowsPairingProofValidationResult.Code.PROOF_EXPIRED, "The 30-second Windows proof challenge has expired. Generate a fresh challenge.")
        }

        val confirm = try {
            json.decodeFromString<PairingConfirm>(payloadJson)
        } catch (_: SerializationException) {
            return invalid(WindowsPairingProofValidationResult.Code.INVALID_JSON, "The response is not a supported MARK 33 pairing proof.")
        } catch (_: IllegalArgumentException) {
            return invalid(WindowsPairingProofValidationResult.Code.INVALID_JSON, "The response contains malformed pairing proof data.")
        }

        if (confirm.requestId != challenge.requestId) {
            return invalid(WindowsPairingProofValidationResult.Code.REQUEST_ID_MISMATCH, "The Windows proof does not match the issued request ID.")
        }
        if (confirm.deviceId != offer.envelope.deviceId || confirm.deviceId != challenge.deviceId) {
            return invalid(WindowsPairingProofValidationResult.Code.DEVICE_ID_MISMATCH, "The signed response does not identify the Windows device shown in the QR offer.")
        }
        if (confirm.challengeNonce != challenge.nonce) {
            return invalid(WindowsPairingProofValidationResult.Code.NONCE_MISMATCH, "The signed response does not match the one-time challenge nonce.")
        }
        if (confirm.signature.isBlank() || confirm.signature.length > MAX_SIGNATURE_CHARS) {
            return invalid(WindowsPairingProofValidationResult.Code.INVALID_SIGNATURE, "The Windows signature is missing or exceeds the supported size.")
        }

        val signatureBytes = try {
            Base64.getDecoder().decode(confirm.signature)
        } catch (_: IllegalArgumentException) {
            return invalid(WindowsPairingProofValidationResult.Code.INVALID_SIGNATURE, "The Windows signature is not valid Base64.")
        }
        if (signatureBytes.isEmpty() || signatureBytes.size > MAX_SIGNATURE_BYTES ||
            Base64.getEncoder().encodeToString(signatureBytes) != confirm.signature
        ) {
            return invalid(WindowsPairingProofValidationResult.Code.INVALID_SIGNATURE, "The Windows signature encoding is not canonical or exceeds the supported size.")
        }

        val verifiedAt = try {
            Instant.parse(confirm.verifiedAtUtc)
        } catch (_: Exception) {
            return invalid(WindowsPairingProofValidationResult.Code.INVALID_TIMESTAMP, "The Windows signature timestamp is invalid.")
        }
        if (verifiedAt.isBefore(issuedAt.minusSeconds(MAX_CLOCK_SKEW_SECONDS)) ||
            verifiedAt.isAfter(now.plusSeconds(MAX_CLOCK_SKEW_SECONDS)) ||
            Duration.between(issuedAt, now) > Duration.ofSeconds(CHALLENGE_TTL_SECONDS) ||
            Duration.between(issuedAt, verifiedAt) > Duration.ofSeconds(CHALLENGE_TTL_SECONDS)
        ) {
            return invalid(WindowsPairingProofValidationResult.Code.PROOF_EXPIRED, "The Windows signature was created outside the one-time challenge window.")
        }

        val publicKey = offer.publicKey as? ECPublicKey
            ?: return invalid(WindowsPairingProofValidationResult.Code.SIGNATURE_VERIFICATION_FAILED, "The advertised Windows key is not an EC public key.")
        val canonicalPayload = listOf(
            challenge.requestId,
            challenge.deviceId,
            challenge.nonce,
            challenge.issuedAtUtc
        ).joinToString("|").toByteArray(StandardCharsets.UTF_8)

        val signatureValid = try {
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(publicKey)
                update(canonicalPayload)
                verify(signatureBytes)
            }
        } catch (_: Exception) {
            false
        }
        if (!signatureValid) {
            return invalid(WindowsPairingProofValidationResult.Code.SIGNATURE_VERIFICATION_FAILED, "The Windows signature does not match the public key in the validated QR offer.")
        }

        return WindowsPairingProofValidationResult.Valid(
            peer = WindowsPeerIdentity(
                deviceId = offer.envelope.deviceId,
                deviceModel = offer.envelope.deviceModel,
                fingerprintSha256 = offer.envelope.fingerprintSha256,
                publicKeySpkiB64 = offer.envelope.publicKeySpkiB64
                    ?: return invalid(WindowsPairingProofValidationResult.Code.INVALID_CHALLENGE, "The Windows public key is missing from the validated offer."),
                proofRequestId = challenge.requestId,
                proofIssuedAtUtc = challenge.issuedAtUtc
            ),
            confirm = confirm,
            verifiedAt = verifiedAt
        )
    }

    private fun isCanonicalNonce(nonce: String): Boolean {
        if (!NONCE.matches(nonce)) return false
        return try {
            val bytes = Base64.getUrlDecoder().decode(nonce)
            bytes.size == NONCE_BYTES &&
                Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) == nonce
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun invalid(
        code: WindowsPairingProofValidationResult.Code,
        message: String
    ) = WindowsPairingProofValidationResult.Invalid(code, message)

    companion object {
        const val MAX_PAYLOAD_CHARS = 4_096
        const val MAX_PAYLOAD_BYTES = 4_096
        const val MAX_SIGNATURE_CHARS = 1_024
        const val MAX_SIGNATURE_BYTES = 512
        const val NONCE_BYTES = 16
        const val CHALLENGE_TTL_SECONDS = 30L
        const val MAX_CLOCK_SKEW_SECONDS = 5L

        private val REQUEST_ID = Regex("^[A-Za-z0-9_-]{12,64}$")
        private val WINDOWS_DEVICE_ID = Regex("^windows-[a-f0-9]{12}$")
        private val NONCE = Regex("^[A-Za-z0-9_-]{22}$")
    }
}
