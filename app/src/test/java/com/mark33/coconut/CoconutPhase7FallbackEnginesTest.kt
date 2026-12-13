package com.mark33.coconut

import com.mark33.coconut.connection.AdbCommandCategory
import com.mark33.coconut.connection.AdbRecoveryDiagnostics
import com.mark33.coconut.connection.CompanionConnectionState
import com.mark33.coconut.connection.DebuggingReadinessSnapshot
import com.mark33.coconut.connection.FallbackEnvelopeKind
import com.mark33.coconut.connection.MediaProjectionRuntimeState
import com.mark33.coconut.connection.PreferredScreenTransport
import com.mark33.coconut.connection.ScreenEngineType
import com.mark33.coconut.connection.ScreenFallbackProtocolSigner
import com.mark33.coconut.connection.ScreenSessionState
import com.mark33.coconut.connection.ScreenSessionStateMachine
import com.mark33.coconut.core.CapabilityDomain
import com.mark33.coconut.core.CapabilityRegistry
import com.mark33.coconut.core.Mark33Error
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import com.mark33.coconut.diagnostics.ReadinessAuditBuilder
import com.mark33.coconut.pairing.DeviceIdentityStore
import com.mark33.coconut.pairing.DeviceIdentitySummary
import com.mark33.coconut.pairing.PairingOffer
import com.mark33.coconut.pairing.SetupStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec

class CoconutPhase7FallbackEnginesTest {

    @Test
    fun `failover state machine enforces fresh consent live view-only parity and revocation cleanup`() {
        val sm = ScreenSessionStateMachine(
            maxScrcpyRetries = 3,
            nowUtcProvider = { "2026-12-13T14:30:00Z" }
        )

        // Direct fallback request enters Android 14+ fresh consent gate
        val gate = sm.requestMediaProjectionFallback() as ScreenSessionState.FallbackConsentRequired
        assertEquals(ScreenEngineType.MEDIA_PROJECTION_FALLBACK, gate.activeEngine)
        assertTrue(gate.requiresFreshConsent)
        assertFalse(gate.isLiveMirrorActive)
        assertTrue(gate.activeEngine.supportsLiveVideo)
        assertFalse(gate.activeEngine.supportsRemoteInput)
        assertFalse(gate.activeEngine.supportsClipboard)

        // Consent granted -> active view-only fallback
        val active = sm.onMediaProjectionConsentGranted(width = 360, height = 800) as ScreenSessionState.MediaProjectionActive
        assertTrue(active.isLiveMirrorActive)
        assertTrue(active.isDegradedMode)
        assertFalse(active.requiresFreshConsent)
        assertEquals(360, active.width)
        assertEquals(800, active.height)

        // Frame telemetry updates while active
        val updated = sm.onMediaProjectionMetricsUpdated(
            width = 360,
            height = 800,
            frameCount = 42L,
            sampledFps = 3.0,
            elapsedSeconds = 14L
        ) as ScreenSessionState.MediaProjectionActive
        assertEquals(42L, updated.frameCount)
        assertEquals(3.0, updated.sampledFps, 0.01)

        // OS revocation forces fresh consent and stops live state immediately
        val revoked = sm.onMediaProjectionStopped(
            reason = "Revoked by Android status bar",
            revokedBySystem = true
        ) as ScreenSessionState.MediaProjectionRevoked
        assertFalse(revoked.isLiveMirrorActive)
        assertTrue(revoked.requiresFreshConsent)
        assertTrue(revoked.revokedBySystem)
        assertEquals(42L, revoked.totalFramesCaptured)

        // Start failure degrades cleanly to ADB recovery
        val err = Mark33Error(
            code = "MEDIA_PROJECTION_FGS_BLOCKED",
            userMessage = "Foreground service start blocked",
            diagnosticDetail = "SecurityException",
            retryable = true,
            requiredAction = "Retry in foreground",
            component = "screen.projection",
            timestampUtc = "2026-12-13T14:31:00Z",
            correlationId = "M33-7001"
        )
        val degraded = sm.onMediaProjectionStartFailed(err) as ScreenSessionState.DegradedRecovery
        assertEquals(ScreenEngineType.ADB_DEGRADED_RECOVERY, degraded.activeEngine)
        assertFalse(degraded.activeEngine.supportsLiveVideo)
        assertFalse(degraded.activeEngine.supportsRemoteInput)
        assertFalse(degraded.isLiveMirrorActive)
    }

    @Test
    fun `media projection runtime state clears preview frame and requires fresh consent on stop`() {
        val recorder = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T14:35:00Z" })
        val runtime = MediaProjectionRuntimeState(
            diagnostics = recorder,
            nowUtcProvider = { "2026-12-13T14:35:00Z" }
        )

        assertFalse(runtime.metrics.value.isActive)
        assertTrue(runtime.metrics.value.requiresFreshConsent)

        runtime.markStarted(width = 360, height = 780, densityDpi = 440)
        assertTrue(runtime.metrics.value.isActive)
        assertFalse(runtime.metrics.value.requiresFreshConsent)

        runtime.recordSampledFrame(bitmap = null, frameCount = 12L, sampledFps = 2.9, elapsedSeconds = 4L)
        assertEquals(12L, runtime.metrics.value.frameCount)
        assertEquals(2.9, runtime.metrics.value.sampledFps, 0.01)

        runtime.markStopped(reason = "Stopped from notification", revokedBySystem = false)
        assertFalse(runtime.metrics.value.isActive)
        assertTrue(runtime.metrics.value.requiresFreshConsent)
        assertNull(runtime.metrics.value.previewFrame)
        assertEquals(0.0, runtime.metrics.value.sampledFps, 0.001)
        assertEquals("Stopped from notification", runtime.metrics.value.lastStopReason)
    }

    @Test
    fun `protocol v1 fallback signer signs and verifies ScreenSessionStatus EngineHealth and EngineFailure`() = runTest {
        val store = Phase7JvmIdentityStore()
        val identity = store.generateOrLoadIdentity()
        val signer = ScreenFallbackProtocolSigner(identityStore = store)
        val ts = "2026-12-13T14:40:00Z"
        val audit = DebuggingReadinessSnapshot(
            developerOptionsEnabled = MetricReading.Available(true, ts),
            usbDebuggingEnabled = MetricReading.Available(true, ts),
            usbCableConnected = MetricReading.Available(false, ts),
            wifiTransportActive = MetricReading.Available(true, ts),
            localWifiIpv4 = MetricReading.Available("192.168.1.42", ts),
            sampledAtUtc = ts
        )

        val activeProjection = ScreenSessionState.MediaProjectionActive(
            width = 360,
            height = 800,
            frameCount = 25L,
            sampledFps = 3.0,
            elapsedSeconds = 8L,
            startedAtUtc = ts
        )
        val statusEnv = signer.signFallbackEnvelope(
            identity = identity,
            kind = FallbackEnvelopeKind.SCREEN_SESSION_STATUS,
            sessionState = activeProjection,
            debuggingReadiness = audit,
            referenceTag = "ASUS-ExpertBook-P1"
        )
        assertTrue(statusEnv.verifiedLocally)
        assertTrue(signer.verifyEnvelope(statusEnv.envelope))
        assertEquals("screen.status", statusEnv.envelope.capability)
        assertEquals("media_projection_fallback", statusEnv.envelope.payload.activeEngine)
        assertTrue(statusEnv.envelope.payload.supportsLiveVideo)
        assertFalse(statusEnv.envelope.payload.supportsRemoteInput)
        assertEquals(25L, statusEnv.envelope.payload.frameCount)

        val degradedState = ScreenSessionState.DegradedRecovery(
            reason = "Consent declined",
            parityNote = ScreenEngineType.ADB_DEGRADED_RECOVERY.parityNote,
            checkedAtUtc = ts,
            isPreviewOnly = false
        )
        val healthEnv = signer.signFallbackEnvelope(
            identity = identity,
            kind = FallbackEnvelopeKind.ENGINE_HEALTH,
            sessionState = degradedState,
            debuggingReadiness = audit
        )
        val failureEnv = signer.signFallbackEnvelope(
            identity = identity,
            kind = FallbackEnvelopeKind.ENGINE_FAILURE,
            sessionState = degradedState,
            debuggingReadiness = audit
        )

        assertTrue(healthEnv.verifiedLocally)
        assertTrue(failureEnv.verifiedLocally)
        assertEquals("screen.engine.health", healthEnv.envelope.capability)
        assertEquals("screen.engine.failure", failureEnv.envelope.capability)
        assertEquals("DEGRADED_ADB_RECOVERY", failureEnv.envelope.payload.failureCode)
        assertFalse(failureEnv.envelope.payload.supportsLiveVideo)
        assertNotEquals(statusEnv.envelope.nonce, failureEnv.envelope.nonce)

        // Tampering with parity flag must break ECDSA-SHA256 verification
        val tampered = statusEnv.envelope.copy(
            payload = statusEnv.envelope.payload.copy(supportsRemoteInput = true)
        )
        assertFalse(signer.verifyEnvelope(tampered))
    }

    @Test
    fun `adb recovery diagnostics pre-fills local wifi ipv4 and produces safe host commands`() {
        val ts = "2026-12-13T14:45:00Z"
        val audit = DebuggingReadinessSnapshot(
            developerOptionsEnabled = MetricReading.Available(true, ts),
            usbDebuggingEnabled = MetricReading.Available(true, ts),
            usbCableConnected = MetricReading.Available(false, ts),
            wifiTransportActive = MetricReading.Available(true, ts),
            localWifiIpv4 = MetricReading.Available("192.168.1.77", ts),
            sampledAtUtc = ts
        )

        val report = AdbRecoveryDiagnostics.buildReport(
            audit = audit,
            preferredTransport = PreferredScreenTransport.WIRELESS_ADB
        )

        assertEquals("192.168.1.77", report.detectedLocalIpv4)
        assertTrue(report.commands.any { it.category == AdbCommandCategory.USB && it.command == "adb devices -l" })
        assertTrue(report.commands.any { it.category == AdbCommandCategory.WIRELESS && it.command.contains("192.168.1.77") })
        assertTrue(report.commands.any { it.category == AdbCommandCategory.CAPTURE && it.command.contains("screencap") })
        // Never emit arbitrary download or remote shell scripts
        assertFalse(report.commands.any { it.command.contains("curl", ignoreCase = true) || it.command.contains("wget", ignoreCase = true) })
    }

    @Test
    fun `capability registry and readiness audit accurately report live fallback and degraded modes`() {
        val activeState = ScreenSessionState.MediaProjectionActive(
            width = 360,
            height = 800,
            frameCount = 10L,
            sampledFps = 2.8,
            elapsedSeconds = 3L,
            startedAtUtc = "2026-12-13T14:50:00Z"
        )
        val capsActive = CapabilityRegistry.buildCapabilities(
            setupStatus = SetupStatus.NotPaired,
            telemetry = DeviceTelemetrySnapshot(),
            screenSessionState = activeState
        )
        val screenCapActive = capsActive.first { it.domain == CapabilityDomain.SCREEN_MIRROR }
        assertEquals(ReadinessState.READY, screenCapActive.state)
        assertTrue(screenCapActive.summary.contains("View-Only"))

        val checksActive = ReadinessAuditBuilder.buildChecks(
            keystoreAvailable = true,
            setupStatus = SetupStatus.NotPaired,
            connectionState = CompanionConnectionState.Disconnected(),
            telemetry = DeviceTelemetrySnapshot(),
            androidVersionLabel = "Android 15 (API 35)",
            screenSessionState = activeState
        )
        val fallbackCheck = checksActive.first { it.id == "fallback_engines" }
        assertEquals(ReadinessState.READY, fallbackCheck.state)

        val degradedState = ScreenSessionState.DegradedRecovery(
            reason = "User declined capture dialog",
            parityNote = ScreenEngineType.ADB_DEGRADED_RECOVERY.parityNote,
            checkedAtUtc = "2026-12-13T14:51:00Z"
        )
        val capsDegraded = CapabilityRegistry.buildCapabilities(
            setupStatus = SetupStatus.NotPaired,
            telemetry = DeviceTelemetrySnapshot(),
            screenSessionState = degradedState
        )
        val screenCapDegraded = capsDegraded.first { it.domain == CapabilityDomain.SCREEN_MIRROR }
        assertEquals(ReadinessState.ACTION_REQUIRED, screenCapDegraded.state)
        assertTrue(screenCapDegraded.summary.contains("Degraded ADB Recovery"))
    }

    private class Phase7JvmIdentityStore : DeviceIdentityStore {
        private val keyPair = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()

        private val summary = DeviceIdentitySummary(
            alias = DeviceIdentityStore.KEY_ALIAS,
            deviceId = "coconut-phase7test01",
            algorithm = "EC P-256 (JVM Test)",
            fingerprintSha256 = "AA:BB:CC:DD",
            shortFingerprint = "AABB-CCDD",
            createdAtUtc = "2026-12-13T14:40:00Z"
        )

        override suspend fun loadExistingIdentity(): DeviceIdentitySummary = summary
        override suspend fun generateOrLoadIdentity(): DeviceIdentitySummary = summary
        override suspend fun createPairingOffer(identity: DeviceIdentitySummary, ttlSeconds: Int): PairingOffer {
            throw UnsupportedOperationException("Not used in fallback signer test")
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
