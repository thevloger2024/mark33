package com.mark33.coconut

import com.mark33.coconut.pairing.PairingOfferEnvelope
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoconutPairingEnvelopeContractTest {

    private val json = Json { encodeDefaults = true }

    @Test
    fun publicKeySpkiIsIncludedInQrOfferAndSurvivesRoundTrip() {
        val expectedPublicKey = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8A"
        val envelope = PairingOfferEnvelope(
            protocolVersion = 1,
            project = "MARK 33",
            app = "Coconut",
            deviceId = "coconut-test12345678",
            deviceModel = "Test Android",
            fingerprintSha256 = "AA:BB:CC:DD",
            verificationCode = "123456",
            nonce = "test-nonce",
            issuedAtUtc = "2026-12-26T12:00:00Z",
            expiresAtUtc = "2026-12-26T12:02:00Z",
            publicKeySpkiB64 = expectedPublicKey
        )

        val encoded = json.encodeToString(envelope)
        val decoded = json.decodeFromString<PairingOfferEnvelope>(encoded)

        assertEquals(expectedPublicKey, decoded.publicKeySpkiB64)
    }

    @Test
    fun legacyQrOfferWithoutPublicKeyStillDecodes() {
        val legacyJson = """
            {
              "protocolVersion": 1,
              "project": "MARK 33",
              "app": "Coconut",
              "deviceId": "coconut-legacy1234",
              "deviceModel": "Legacy Android",
              "fingerprintSha256": "AA:BB:CC:DD",
              "verificationCode": "654321",
              "nonce": "legacy-nonce",
              "issuedAtUtc": "2026-12-26T11:00:00Z",
              "expiresAtUtc": "2026-12-26T11:02:00Z"
            }
        """.trimIndent()

        val decoded = json.decodeFromString<PairingOfferEnvelope>(legacyJson)

        assertNull(decoded.publicKeySpkiB64)
    }
}
