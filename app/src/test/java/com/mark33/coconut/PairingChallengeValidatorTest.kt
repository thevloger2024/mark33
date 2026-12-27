package com.mark33.coconut

import com.mark33.coconut.pairing.PairingChallengeValidationResult
import com.mark33.coconut.pairing.PairingChallengeValidator
import java.time.Instant
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingChallengeValidatorTest {
    private val now = Instant.parse("2026-12-26T13:00:00Z")
    private val validator = PairingChallengeValidator(nowProvider = { now })

    @Test
    fun acceptsChallengeForCurrentAndroidIdentity() {
        val result = validator.validate(validJson(), "coconut-0123456789ab")
        assertTrue(result is PairingChallengeValidationResult.Valid)
    }

    @Test
    fun rejectsChallengeForAnotherDevice() {
        val result = validator.validate(validJson(), "coconut-aaaaaaaaaaaa")
        assertCode(PairingChallengeValidationResult.Code.WRONG_TARGET_DEVICE, result)
    }

    @Test
    fun rejectsExpiredChallenge() {
        val result = validator.validate(
            validJson(issuedAtUtc = "2026-12-26T12:59:29Z"),
            "coconut-0123456789ab"
        )
        assertCode(PairingChallengeValidationResult.Code.CHALLENGE_EXPIRED, result)
    }

    @Test
    fun rejectsChallengeTooFarInFuture() {
        val result = validator.validate(
            validJson(issuedAtUtc = "2026-12-26T13:00:06Z"),
            "coconut-0123456789ab"
        )
        assertCode(PairingChallengeValidationResult.Code.CHALLENGE_FROM_FUTURE, result)
    }

    @Test
    fun rejectsNonCanonicalNonce() {
        val result = validator.validate(
            validJson(nonce = "AAAAAAAAAAAAAAAAAAAAAB"),
            "coconut-0123456789ab"
        )
        assertCode(PairingChallengeValidationResult.Code.INVALID_NONCE, result)
    }

    @Test
    fun rejectsInvalidRequestId() {
        val result = validator.validate(
            validJson(requestId = "short"),
            "coconut-0123456789ab"
        )
        assertCode(PairingChallengeValidationResult.Code.INVALID_REQUEST_ID, result)
    }

    @Test
    fun rejectsChallengePayloadAboveFourKib() {
        val result = validator.validate("X".repeat(4_097), "coconut-0123456789ab")
        assertCode(PairingChallengeValidationResult.Code.PAYLOAD_TOO_LARGE, result)
    }

    private fun assertCode(
        expected: PairingChallengeValidationResult.Code,
        actual: PairingChallengeValidationResult
    ) {
        assertTrue(actual is PairingChallengeValidationResult.Invalid)
        assertEquals(expected, (actual as PairingChallengeValidationResult.Invalid).code)
    }

    private fun validJson(
        requestId: String = "0123456789abcdef0123456789abcdef",
        deviceId: String = "coconut-0123456789ab",
        nonce: String = "AAECAwQFBgcICQoLDA0ODw",
        issuedAtUtc: String = "2026-12-26T13:00:00Z"
    ): String = Json.encodeToString(
        TestChallenge(requestId, deviceId, nonce, issuedAtUtc)
    )

    @kotlinx.serialization.Serializable
    private data class TestChallenge(
        val requestId: String,
        val deviceId: String,
        val nonce: String,
        val issuedAtUtc: String
    )
}
