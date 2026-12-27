package com.mark33.coconut

import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.pairing.PairingChallenge
import com.mark33.coconut.pairing.PairingConfirm
import com.mark33.coconut.pairing.PairingOfferEnvelope
import com.mark33.coconut.pairing.PairingOfferValidationResult
import com.mark33.coconut.pairing.TrustedWindowsPeerRecord
import com.mark33.coconut.pairing.TrustedWindowsPeerRecordValidator
import com.mark33.coconut.pairing.WindowsPairingProofValidationResult
import com.mark33.coconut.pairing.WindowsPairingProofValidator
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.time.Instant
import java.util.Base64
import java.util.UUID
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowsPairingProofValidatorTest {
    private val now = Instant.parse("2026-12-27T04:00:00Z")
    private val keyPair: KeyPair = KeyPairGenerator.getInstance("EC").run {
        initialize(ECGenParameterSpec("secp256r1"))
        generateKeyPair()
    }
    private val publicKeyBytes = keyPair.public.encoded
    private val fingerprintHex = MessageDigest.getInstance("SHA-256")
        .digest(publicKeyBytes)
        .joinToString("") { "%02X".format(it) }
    private val fingerprint = fingerprintHex.chunked(2).joinToString(":")
    private val deviceId = "windows-${fingerprintHex.take(12).lowercase()}"
    private val offerEnvelope = PairingOfferEnvelope(
        protocolVersion = ProtocolContractInfo.PROTOCOL_VERSION,
        project = ProtocolContractInfo.PROJECT_IDENTITY,
        app = ProtocolContractInfo.APP_DISPLAY_NAME,
        deviceId = deviceId,
        deviceModel = "Windows Companion",
        fingerprintSha256 = fingerprint,
        verificationCode = "123456",
        nonce = "AAECAwQFBgcICQoLDA0ODw",
        issuedAtUtc = now.toString(),
        expiresAtUtc = now.plusSeconds(120).toString(),
        publicKeySpkiB64 = Base64.getEncoder().encodeToString(publicKeyBytes)
    )
    private val validOffer = PairingOfferValidationResult.Valid(
        envelope = offerEnvelope,
        publicKey = keyPair.public,
        issuedAt = now,
        expiresAt = now.plusSeconds(120)
    )
    private val validator = WindowsPairingProofValidator(nowProvider = { now })

    @Test
    fun verifiesWindowsProofAgainstPublicKeyFromValidatedOffer() {
        val challenge = validChallenge()
        val result = validator.validate(validResponse(challenge), challenge, validOffer)

        assertTrue(result is WindowsPairingProofValidationResult.Valid)
        val peer = (result as WindowsPairingProofValidationResult.Valid).peer
        assertEquals(deviceId, peer.deviceId)
        assertEquals(fingerprint, peer.fingerprintSha256)
        assertEquals(offerEnvelope.publicKeySpkiB64, peer.publicKeySpkiB64)
        assertEquals(challenge.requestId, (result as WindowsPairingProofValidationResult.Valid).peer.proofRequestId)
        assertEquals(challenge.issuedAtUtc, (result as WindowsPairingProofValidationResult.Valid).peer.proofIssuedAtUtc)
    }

    @Test
    fun rejectsProofForAnotherRequestId() {
        val challenge = validChallenge()
        val confirm = confirmFor(challenge).copy(requestId = UUID.randomUUID().toString().replace("-", ""))
        val result = validator.validate(Json.encodeToString(confirm), challenge, validOffer)

        assertCode(WindowsPairingProofValidationResult.Code.REQUEST_ID_MISMATCH, result)
    }

    @Test
    fun rejectsProofForAnotherNonce() {
        val challenge = validChallenge()
        val confirm = confirmFor(challenge).copy(challengeNonce = "AAAAAAAAAAAAAAAAAAAAAA")
        val result = validator.validate(Json.encodeToString(confirm), challenge, validOffer)

        assertCode(WindowsPairingProofValidationResult.Code.NONCE_MISMATCH, result)
    }

    @Test
    fun rejectsSignatureThatWasNotCreatedByAdvertisedWindowsKey() {
        val challenge = validChallenge()
        val wrongKey = KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair()
        }
        val badSignature = sign(challenge, wrongKey)
        val confirm = confirmFor(challenge).copy(signature = Base64.getEncoder().encodeToString(badSignature))
        val result = validator.validate(Json.encodeToString(confirm), challenge, validOffer)

        assertCode(WindowsPairingProofValidationResult.Code.SIGNATURE_VERIFICATION_FAILED, result)
    }

    @Test
    fun rejectsExpiredChallengeBeforeTrustCanBeApproved() {
        val challenge = validChallenge(issuedAtUtc = now.minusSeconds(31).toString())
        val confirm = confirmFor(challenge)
        val result = validator.validate(Json.encodeToString(confirm), challenge, validOffer)

        assertCode(WindowsPairingProofValidationResult.Code.PROOF_EXPIRED, result)
    }

    @Test
    fun rejectsExpiredOfferEvenWhenTheSignatureAndChallengeAreOtherwiseValid() {
        val challenge = validChallenge()
        val expiredOffer = validOffer.copy(expiresAt = now.minusSeconds(1))
        val result = validator.validate(validResponse(challenge), challenge, expiredOffer)

        assertCode(WindowsPairingProofValidationResult.Code.OFFER_EXPIRED, result)
    }

    @Test
    fun rejectsChallengeAddressedToDifferentWindowsIdentity() {
        val challenge = validChallenge().copy(deviceId = "windows-aaaaaaaaaaaa")
        val result = validator.validate(validResponse(challenge), challenge, validOffer)

        assertCode(WindowsPairingProofValidationResult.Code.INVALID_CHALLENGE, result)
    }

    @Test
    fun trustedWindowsRecordRequiresFingerprintAndDeviceIdToMatchPublicKey() {
        val record = TrustedWindowsPeerRecord(
            deviceId = deviceId,
            deviceModel = offerEnvelope.deviceModel,
            fingerprintSha256 = fingerprint,
            publicKeySpkiB64 = Base64.getEncoder().encodeToString(publicKeyBytes),
            trustedAtUtc = now.toString(),
            lastVerifiedAtUtc = now.toString()
        )

        assertTrue(TrustedWindowsPeerRecordValidator.isValid(record))
        assertFalse(TrustedWindowsPeerRecordValidator.isValid(record.copy(deviceId = "windows-aaaaaaaaaaaa")))
        assertFalse(TrustedWindowsPeerRecordValidator.isValid(record.copy(fingerprintSha256 = "00:".repeat(31) + "00")))
        assertFalse(TrustedWindowsPeerRecordValidator.isValid(record.copy(capabilities = listOf("remote.control"))))
    }

    private fun validChallenge(
        issuedAtUtc: String = now.toString()
    ) = PairingChallenge(
        requestId = "0123456789abcdef0123456789abcdef",
        deviceId = deviceId,
        nonce = "AAECAwQFBgcICQoLDA0ODw",
        issuedAtUtc = issuedAtUtc
    )

    private fun validResponse(challenge: PairingChallenge): String =
        Json.encodeToString(confirmFor(challenge))

    private fun confirmFor(challenge: PairingChallenge): PairingConfirm {
        val signature = sign(challenge, keyPair)
        return PairingConfirm(
            requestId = challenge.requestId,
            deviceId = deviceId,
            challengeNonce = challenge.nonce,
            signature = Base64.getEncoder().encodeToString(signature),
            verifiedAtUtc = now.toString()
        )
    }

    private fun sign(challenge: PairingChallenge, signer: KeyPair): ByteArray {
        val canonical = listOf(
            challenge.requestId,
            challenge.deviceId,
            challenge.nonce,
            challenge.issuedAtUtc
        ).joinToString("|").toByteArray(Charsets.UTF_8)
        return Signature.getInstance("SHA256withECDSA").run {
            initSign(signer.private)
            update(canonical)
            sign()
        }
    }

    private fun assertCode(
        expected: WindowsPairingProofValidationResult.Code,
        actual: WindowsPairingProofValidationResult
    ) {
        assertTrue(actual is WindowsPairingProofValidationResult.Invalid)
        assertEquals(expected, (actual as WindowsPairingProofValidationResult.Invalid).code)
    }
}
