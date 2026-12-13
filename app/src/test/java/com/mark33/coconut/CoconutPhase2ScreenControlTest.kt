package com.mark33.coconut

import com.mark33.coconut.connection.DebuggingReadinessSnapshot
import com.mark33.coconut.connection.PreferredScreenTransport
import com.mark33.coconut.connection.ProtocolV1EnvelopeSigner
import com.mark33.coconut.connection.ScreenCommandAction
import com.mark33.coconut.connection.ScreenEngineType
import com.mark33.coconut.connection.ScreenSessionState
import com.mark33.coconut.connection.ScreenSessionStateMachine
import com.mark33.coconut.core.Mark33Error
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.pairing.DeviceIdentityStore
import com.mark33.coconut.pairing.DeviceIdentitySummary
import com.mark33.coconut.pairing.PairingOffer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec

class CoconutPhase2ScreenControlTest {

    @Test
    fun `protocol v1 ECDSA-SHA256 signing verifies validly and rejects tampered envelopes`() = runTest {
        val store = JvmEcdsaIdentityStore()
        val identity = store.generateOrLoadIdentity()
        val signer = ProtocolV1EnvelopeSigner(identityStore = store)

        val first = signer.signScreenCommand(
            identity = identity,
            action = ScreenCommandAction.OPEN_PHONE_SCREEN,
            preferredTransport = PreferredScreenTransport.USB_ADB,
            referenceTag = "ASUS-ExpertBook-P1"
        )
        val second = signer.signScreenCommand(
            identity = identity,
            action = ScreenCommandAction.CLOSE_PHONE_SCREEN,
            preferredTransport = PreferredScreenTransport.WIRELESS_ADB
        )

        assertTrue(first.verifiedLocally)
        assertTrue(signer.verifyEnvelope(first.envelope))
        assertEquals(1, first.envelope.protocolVersion)
        assertEquals("screen.open", first.envelope.capability)
        assertEquals(1L, first.envelope.sequence)
        assertEquals("ASUS-ExpertBook-P1", first.envelope.payload.referenceTag)
        assertTrue(first.envelope.payload.requestInputControl)

        assertTrue(second.verifiedLocally)
        assertEquals("screen.close", second.envelope.capability)
        assertEquals(2L, second.envelope.sequence)
        assertNotEquals(first.envelope.nonce, second.envelope.nonce)
        assertFalse(second.envelope.payload.requestInputControl)

        // Tampering with capability or sequence must fail cryptographic verification
        val tampered = first.envelope.copy(capability = "shell.exec")
        assertFalse(signer.verifyEnvelope(tampered))
    }

    @Test
    fun `screen failover state machine enforces bounded retries consent gate and degraded parity`() {
        val sm = ScreenSessionStateMachine(
            maxScrcpyRetries = 3,
            nowUtcProvider = { "2026-12-13T13:00:00Z" }
        )
        val err = Mark33Error(
            code = "SCRCPY_EXIT",
            userMessage = "scrcpy terminated unexpectedly",
            diagnosticDetail = "exit code 1",
            retryable = true,
            requiredAction = "Reconnect USB cable",
            component = "screen.scrcpy",
            timestampUtc = "2026-12-13T13:00:00Z",
            correlationId = "M33-1010"
        )

        val attempt1 = sm.onScrcpyEngineFailure(err) as ScreenSessionState.EngineFailure
        assertEquals(1, attempt1.retryCount)
        assertEquals(ScreenEngineType.SCRCPY_WINDOWS, attempt1.activeEngine)
        assertFalse(attempt1.isLiveMirrorActive)

        val attempt2 = sm.onScrcpyEngineFailure(err) as ScreenSessionState.EngineFailure
        assertEquals(2, attempt2.retryCount)

        // 3rd failure hits retry cap -> transitions to Android 14+ MediaProjection consent gate
        val attempt3 = sm.onScrcpyEngineFailure(err) as ScreenSessionState.FallbackConsentRequired
        assertEquals(ScreenEngineType.MEDIA_PROJECTION_FALLBACK, attempt3.activeEngine)
        assertFalse(attempt3.activeEngine.supportsRemoteInput)
        assertFalse(attempt3.isLiveMirrorActive)

        // Declining consent degrades cleanly to ADB diagnostic recovery
        val degraded = sm.onMediaProjectionConsentDenied() as ScreenSessionState.DegradedRecovery
        assertEquals(ScreenEngineType.ADB_DEGRADED_RECOVERY, degraded.activeEngine)
        assertFalse(degraded.activeEngine.supportsLiveVideo)
        assertFalse(degraded.activeEngine.supportsRemoteInput)

        // Reset restores clean Idle state
        val idle = sm.resetToIdle()
        assertTrue(idle is ScreenSessionState.Idle)
    }

    @Test
    fun `debugging readiness evaluates USB and Wireless transport prerequisites accurately`() {
        val ts = "2026-12-13T13:00:00Z"
        val usbReadyOnly = DebuggingReadinessSnapshot(
            developerOptionsEnabled = MetricReading.Available(true, ts),
            usbDebuggingEnabled = MetricReading.Available(true, ts),
            usbCableConnected = MetricReading.Available(true, ts),
            wifiTransportActive = MetricReading.Available(false, ts),
            sampledAtUtc = ts
        )

        assertEquals(
            ReadinessState.READY,
            usbReadyOnly.overallReadiness(PreferredScreenTransport.USB_ADB)
        )
        assertEquals(
            ReadinessState.ACTION_REQUIRED,
            usbReadyOnly.overallReadiness(PreferredScreenTransport.WIRELESS_ADB)
        )
    }

    private class JvmEcdsaIdentityStore : DeviceIdentityStore {
        private val keyPair = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()

        private val summary = DeviceIdentitySummary(
            alias = DeviceIdentityStore.KEY_ALIAS,
            deviceId = "coconut-ecdsa001122",
            algorithm = "EC P-256 (JVM Test)",
            fingerprintSha256 = "11:22:33:44",
            shortFingerprint = "1122-3344",
            createdAtUtc = "2026-12-13T13:00:00Z"
        )

        override suspend fun loadExistingIdentity(): DeviceIdentitySummary = summary
        override suspend fun generateOrLoadIdentity(): DeviceIdentitySummary = summary
        override suspend fun createPairingOffer(identity: DeviceIdentitySummary, ttlSeconds: Int): PairingOffer {
            throw UnsupportedOperationException("Not used in signing test")
        }

        override suspend fun signPayload(canonicalPayload: ByteArray): ByteArray {
            val sig = Signature.getInstance("SHA256withECDSA")
            sig.initSign(keyPair.private)
            sig.update(canonicalPayload)
            return sig.sign()
        }

        override suspend fun verifySignature(canonicalPayload: ByteArray, signatureBytes: ByteArray): Boolean {
            val sig = Signature.getInstance("SHA256withECDSA")
            sig.initVerify(keyPair.public)
            sig.update(canonicalPayload)
            return sig.verify(signatureBytes)
        }

        override suspend fun revokeIdentity(): Boolean = true
        override suspend fun isKeystoreAvailable(): Boolean = true
    }
}
