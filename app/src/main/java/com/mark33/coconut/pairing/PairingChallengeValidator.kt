package com.mark33.coconut.pairing

import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.Instant
import java.util.Base64
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

sealed interface PairingChallengeValidationResult {
    data class Valid(
        val challenge: PairingChallenge,
        val issuedAt: Instant
    ) : PairingChallengeValidationResult

    data class Invalid(
        val code: Code,
        val message: String
    ) : PairingChallengeValidationResult

    enum class Code {
        EMPTY_PAYLOAD,
        PAYLOAD_TOO_LARGE,
        INVALID_JSON,
        INVALID_REQUEST_ID,
        INVALID_DEVICE_ID,
        WRONG_TARGET_DEVICE,
        INVALID_NONCE,
        INVALID_TIMESTAMP,
        CHALLENGE_FROM_FUTURE,
        CHALLENGE_EXPIRED
    }
}

class PairingChallengeValidator(
    private val nowProvider: () -> Instant = { Instant.now() }
) {
    private val json = Json {
        ignoreUnknownKeys = false
        isLenient = false
        coerceInputValues = false
    }

    fun validate(
        payloadJson: String,
        expectedDeviceId: String
    ): PairingChallengeValidationResult {
        if (payloadJson.isBlank()) {
            return invalid(PairingChallengeValidationResult.Code.EMPTY_PAYLOAD, "The challenge QR is empty.")
        }
        if (payloadJson.length > MAX_PAYLOAD_CHARS ||
            payloadJson.toByteArray(StandardCharsets.UTF_8).size > MAX_PAYLOAD_BYTES
        ) {
            return invalid(PairingChallengeValidationResult.Code.PAYLOAD_TOO_LARGE, "The challenge QR exceeds the 4 KiB safety limit.")
        }

        val challenge = try {
            json.decodeFromString<PairingChallenge>(payloadJson)
        } catch (_: SerializationException) {
            return invalid(PairingChallengeValidationResult.Code.INVALID_JSON, "The QR is not a valid MARK 33 pairing challenge.")
        } catch (_: IllegalArgumentException) {
            return invalid(PairingChallengeValidationResult.Code.INVALID_JSON, "The QR contains malformed challenge data.")
        }

        if (!REQUEST_ID.matches(challenge.requestId)) {
            return invalid(PairingChallengeValidationResult.Code.INVALID_REQUEST_ID, "The challenge request ID is invalid.")
        }
        if (!DEVICE_ID.matches(expectedDeviceId) || !DEVICE_ID.matches(challenge.deviceId)) {
            return invalid(PairingChallengeValidationResult.Code.INVALID_DEVICE_ID, "A valid local and target device identity is required.")
        }
        if (challenge.deviceId != expectedDeviceId) {
            return invalid(PairingChallengeValidationResult.Code.WRONG_TARGET_DEVICE, "This challenge was issued for a different Android device.")
        }

        if (!NONCE.matches(challenge.nonce)) {
            return invalid(PairingChallengeValidationResult.Code.INVALID_NONCE, "The challenge nonce is not canonical 16-byte Base64URL.")
        }
        val nonceBytes = try {
            Base64.getUrlDecoder().decode(challenge.nonce)
        } catch (_: IllegalArgumentException) {
            return invalid(PairingChallengeValidationResult.Code.INVALID_NONCE, "The challenge nonce could not be decoded.")
        }
        if (nonceBytes.size != NONCE_BYTES ||
            Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes) != challenge.nonce
        ) {
            return invalid(PairingChallengeValidationResult.Code.INVALID_NONCE, "The challenge nonce is not canonical 16-byte Base64URL.")
        }

        val issuedAt = try {
            Instant.parse(challenge.issuedAtUtc)
        } catch (_: Exception) {
            return invalid(PairingChallengeValidationResult.Code.INVALID_TIMESTAMP, "The challenge timestamp is not valid ISO-8601 UTC.")
        }
        val now = nowProvider()
        if (issuedAt.isAfter(now.plusSeconds(MAX_CLOCK_SKEW_SECONDS))) {
            return invalid(PairingChallengeValidationResult.Code.CHALLENGE_FROM_FUTURE, "The challenge timestamp is too far in the future.")
        }
        if (Duration.between(issuedAt, now) > Duration.ofSeconds(CHALLENGE_TTL_SECONDS)) {
            return invalid(PairingChallengeValidationResult.Code.CHALLENGE_EXPIRED, "The 30-second pairing challenge has expired. Generate a fresh challenge.")
        }

        return PairingChallengeValidationResult.Valid(challenge, issuedAt)
    }

    private fun invalid(
        code: PairingChallengeValidationResult.Code,
        message: String
    ) = PairingChallengeValidationResult.Invalid(code, message)

    companion object {
        const val MAX_PAYLOAD_CHARS = 4_096
        const val MAX_PAYLOAD_BYTES = 4_096
        const val NONCE_BYTES = 16
        const val CHALLENGE_TTL_SECONDS = 30L
        const val MAX_CLOCK_SKEW_SECONDS = 5L
        private val REQUEST_ID = Regex("^[A-Za-z0-9_-]{12,64}$")
        private val DEVICE_ID = Regex("^coconut-[a-f0-9]{12}$")
        private val NONCE = Regex("^[A-Za-z0-9_-]{22}$")
    }
}
