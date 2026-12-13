package com.mark33.coconut

import com.mark33.coconut.app.CoconutUiState
import com.mark33.coconut.connection.DebuggingReadinessSnapshot
import com.mark33.coconut.connection.FallbackEnvelopeKind
import com.mark33.coconut.connection.PersistentSessionCoordinator
import com.mark33.coconut.connection.PersistentSessionPhase
import com.mark33.coconut.connection.PreferredScreenTransport
import com.mark33.coconut.connection.ProtocolV1EnvelopeSigner
import com.mark33.coconut.connection.ReconnectPolicy
import com.mark33.coconut.connection.ScreenCommandAction
import com.mark33.coconut.connection.ScreenFallbackProtocolSigner
import com.mark33.coconut.connection.ScreenSessionState
import com.mark33.coconut.connection.SessionNetworkState
import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.core.ThirdPartyLicenseRegistry
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.diagnostics.DeviceQaChecklist
import com.mark33.coconut.diagnostics.DiagnosticBundleExporter
import com.mark33.coconut.diagnostics.DiagnosticBundleReportV1
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import com.mark33.coconut.files.FileAndTelemetryProtocolSigner
import com.mark33.coconut.files.FileChecksumResult
import com.mark33.coconut.media.CaptureMode
import com.mark33.coconut.media.CaptureProtocolSigner
import com.mark33.coconut.pairing.DeviceIdentityStore
import com.mark33.coconut.pairing.DeviceIdentitySummary
import com.mark33.coconut.pairing.PairingOffer
import com.mark33.coconut.remotecontrol.PcControlAction
import com.mark33.coconut.remotecontrol.PcControlProtocolSigner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec

@OptIn(ExperimentalCoroutinesApi::class)
class CoconutPhase8ReleaseHardeningTest {

    @Test
    fun `persistent session soak handles repeated network flaps backoff exhaustion reconnect timeout and revocation`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T15:00:00Z" })
        var hasIdentity = true

        val coordinator = PersistentSessionCoordinator(
            diagnostics = diagnostics,
            hasLocalIdentityProvider = { hasIdentity },
            reconnectPolicy = ReconnectPolicy(
                initialDelayMs = 1_000L,
                maxDelayMs = 4_000L,
                maxAttempts = 3,
                jitterRatio = 0.0
            ),
            heartbeatIntervalMs = 2_000L,
            scope = scope,
            nowUtcProvider = { "2026-12-13T15:00:00Z" }
        )

        // Cycle 1: Start on Wi-Fi, exhaust bounded retries cleanly
        coordinator.startSession(initialNetwork = SessionNetworkState.WIFI_CONNECTED)
        runCurrent()
        assertTrue(coordinator.state.value.isServiceRunning)
        assertEquals(PersistentSessionPhase.BACKOFF_WAITING, coordinator.state.value.phase)

        advanceTimeBy(15_000L)
        runCurrent()
        assertEquals(PersistentSessionPhase.BACKOFF_EXHAUSTED, coordinator.state.value.phase)
        assertEquals(3, coordinator.state.value.retryAttempt)

        // Cycle 2: Network flapping (Offline -> Cellular -> Wi-Fi) recovers cleanly without runaway retries
        coordinator.onNetworkStateChanged(SessionNetworkState.OFFLINE)
        runCurrent()
        assertEquals(PersistentSessionPhase.PAUSED_OFFLINE, coordinator.state.value.phase)

        coordinator.onNetworkStateChanged(SessionNetworkState.CELLULAR_ONLY)
        runCurrent()
        assertEquals(PersistentSessionPhase.PAUSED_OFFLINE, coordinator.state.value.phase)

        coordinator.onNetworkStateChanged(SessionNetworkState.WIFI_CONNECTED)
        runCurrent()
        assertTrue(coordinator.state.value.isServiceRunning)
        assertEquals(1, coordinator.state.value.retryAttempt)

        // Cycle 3: Manual reconnect resets backoff counter
        coordinator.reconnectNow()
        runCurrent()
        assertEquals(1, coordinator.state.value.retryAttempt)

        // Cycle 4: Android 15 OS timeout stops service cleanly
        coordinator.onOsTimeout()
        runCurrent()
        assertFalse(coordinator.state.value.isServiceRunning)
        assertEquals(PersistentSessionPhase.STOPPED_OS_TIMEOUT, coordinator.state.value.phase)

        // Cycle 5: Restart then revoke identity tears down immediately
        coordinator.startSession(initialNetwork = SessionNetworkState.WIFI_CONNECTED)
        runCurrent()
        assertTrue(coordinator.state.value.isServiceRunning)

        hasIdentity = false
        coordinator.onIdentityRevoked()
        runCurrent()
        assertFalse(coordinator.state.value.isServiceRunning)
        assertEquals(PersistentSessionPhase.STOPPED, coordinator.state.value.phase)
    }

    @Test
    fun `all five Protocol v1 signers produce valid ECDSA-SHA256 envelopes and reject tampering`() = runTest {
        val store = Phase8EcdsaIdentityStore()
        val identity = store.generateOrLoadIdentity()

        val screenSigner = ProtocolV1EnvelopeSigner(store)
        val fallbackSigner = ScreenFallbackProtocolSigner(store)
        val pcSigner = PcControlProtocolSigner(store)
        val fileTelemetrySigner = FileAndTelemetryProtocolSigner(store)
        val captureSigner = CaptureProtocolSigner(store)

        val screenEnv = screenSigner.signScreenCommand(
            identity = identity,
            action = ScreenCommandAction.OPEN_PHONE_SCREEN,
            preferredTransport = PreferredScreenTransport.USB_ADB
        )
        assertEquals(ProtocolContractInfo.PROTOCOL_VERSION, screenEnv.envelope.protocolVersion)
        assertTrue(screenEnv.verifiedLocally)
        assertTrue(screenSigner.verifyEnvelope(screenEnv.envelope))
        assertFalse(screenSigner.verifyEnvelope(screenEnv.envelope.copy(sequence = 999L)))

        val fallbackEnv = fallbackSigner.signFallbackEnvelope(
            identity = identity,
            kind = FallbackEnvelopeKind.ENGINE_HEALTH,
            sessionState = ScreenSessionState.Idle("2026-12-13T15:05:00Z"),
            debuggingReadiness = DebuggingReadinessSnapshot()
        )
        assertEquals(ProtocolContractInfo.PROTOCOL_VERSION, fallbackEnv.envelope.protocolVersion)
        assertTrue(fallbackEnv.verifiedLocally)
        assertTrue(fallbackSigner.verifyEnvelope(fallbackEnv.envelope))
        assertFalse(fallbackSigner.verifyEnvelope(fallbackEnv.envelope.copy(capability = "shell.exec")))

        val pcEnv = pcSigner.signAction(
            identity = identity,
            action = PcControlAction.LaunchAllowedApp(appId = "vscode")
        )
        assertEquals(ProtocolContractInfo.PROTOCOL_VERSION, pcEnv.envelope.protocolVersion)
        assertTrue(pcEnv.verifiedLocally)
        assertTrue(pcSigner.verifyEnvelope(pcEnv.envelope))
        assertFalse(pcSigner.verifyEnvelope(pcEnv.envelope.copy(nonce = "tampered-nonce")))

        val telemetryEnv = fileTelemetrySigner.signDeviceSnapshot(
            identity = identity,
            telemetry = DeviceTelemetrySnapshot(
                lastRefreshedUtc = "2026-12-13T15:05:00Z",
                deviceModel = "POCO M6 5G",
                androidVersionLabel = "Android 15 (API 35)"
            )
        )
        assertEquals(ProtocolContractInfo.PROTOCOL_VERSION, telemetryEnv.envelope.protocolVersion)
        assertTrue(telemetryEnv.verifiedLocally)
        assertTrue(fileTelemetrySigner.verifyEnvelope(telemetryEnv.envelope))
        assertFalse(fileTelemetrySigner.verifyEnvelope(telemetryEnv.envelope.copy(deviceId = "forged-device")))

        val transferEnv = fileTelemetrySigner.signTransferOffer(
            identity = identity,
            fileName = "notes.txt",
            mimeType = "text/plain",
            sizeBytes = 1024L,
            checksum = FileChecksumResult(
                sha256Hex = "a".repeat(64),
                bytesHashed = 1024L,
                chunkSizeBytes = 262_144,
                totalChunks = 1
            )
        )
        assertTrue(transferEnv.verifiedLocally)
        assertNotEquals(telemetryEnv.envelope.nonce, transferEnv.envelope.nonce)

        val captureEnv = captureSigner.signMediaReady(
            identity = identity,
            mediaKind = CaptureMode.PHOTO,
            fileName = "IMG_TEST.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 2048L,
            durationMs = null,
            checksum = FileChecksumResult(
                sha256Hex = "b".repeat(64),
                bytesHashed = 2048L,
                chunkSizeBytes = 262_144,
                totalChunks = 1
            )
        )
        assertEquals(ProtocolContractInfo.PROTOCOL_VERSION, captureEnv.envelope.protocolVersion)
        assertTrue(captureEnv.verifiedLocally)
        assertTrue(captureSigner.verifyEnvelope(captureEnv.envelope))
        assertFalse(captureSigner.verifyEnvelope(captureEnv.envelope.copy(capability = "media.steal")))
    }

    @Test
    fun `diagnostic bundle exporter scrubs all secrets and embeds accurate version licenses and QA summary`() {
        val recorder = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T15:10:00Z" })
        recorder.record(
            severity = DiagnosticSeverity.WARNING,
            component = "security.audit",
            message = "Rejected header Authorization: Bearer eyJhbGciOiJFUzI1NiJ9.secretpayload and private_key=SUPERSECRETKEY123",
            repairHint = "Drop PEM -----BEGIN PRIVATE KEY-----\nMIIEvQIBADANBg==\n-----END PRIVATE KEY-----"
        )

        val completed = setOf("qa_usb_adb", "qa_wireless_adb", "unknown_garbage_id")
        val jsonText = DiagnosticBundleExporter.exportRedactedJson(
            uiState = CoconutUiState(),
            events = recorder.events.value,
            completedDeviceQaIds = completed,
            generatedAtUtc = "2026-12-13T15:10:00Z",
            applicationId = "com.aistudio.coconut.m33kvt",
            versionName = "0.8.0-rc1",
            versionCode = 2
        )

        assertFalse(jsonText.contains("eyJhbGciOiJFUzI1NiJ9"))
        assertFalse(jsonText.contains("SUPERSECRETKEY123"))
        assertFalse(jsonText.contains("MIIEvQIBADANBg=="))
        assertTrue(jsonText.contains("[REDACTED]"))
        assertTrue(jsonText.contains("[REDACTED_PRIVATE_KEY_BLOCK]"))

        val decoded = Json.decodeFromString<DiagnosticBundleReportV1>(jsonText)
        assertEquals("mark33-coconut-diagnostic-bundle-v1", decoded.reportFormat)
        assertEquals("0.8.0-rc1", decoded.versionName)
        assertEquals(2, decoded.versionCode)
        assertTrue(decoded.allLicensesAudited)
        assertEquals(2, decoded.qaSummary.completedCount)
        assertEquals(DeviceQaChecklist.items.size, decoded.qaSummary.totalCount)
        assertFalse(decoded.qaSummary.allHardwareChecksVerified)
        assertEquals("coconut_diagnostics_0.8.0-rc1.json", DiagnosticBundleExporter.suggestedFileName("0.8.0-rc1"))
    }

    @Test
    fun `third party license registry and device QA checklist cover all required release gates`() {
        assertTrue(ThirdPartyLicenseRegistry.allLicensesAudited())
        assertTrue(ThirdPartyLicenseRegistry.runtimeNotices.any { it.id == "androidx_camerax" && it.version == "1.4.2" })
        assertTrue(ThirdPartyLicenseRegistry.runtimeNotices.any { it.id == "zxing_core" && it.version == "3.5.3" })
        assertFalse(ThirdPartyLicenseRegistry.runtimeNotices.any { it.name.contains("Firebase", ignoreCase = true) })

        assertEquals(12, DeviceQaChecklist.items.size)
        val noneDone = DeviceQaChecklist.evaluateProgress(emptySet())
        assertEquals(0, noneDone.completedCount)
        assertFalse(noneDone.isAllVerified)

        val allDone = DeviceQaChecklist.evaluateProgress(DeviceQaChecklist.validIds)
        assertEquals(12, allDone.completedCount)
        assertTrue(allDone.isAllVerified)
        assertTrue(allDone.remainingIds.isEmpty())
    }

    private class Phase8EcdsaIdentityStore : DeviceIdentityStore {
        private val keyPair = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()

        private val summary = DeviceIdentitySummary(
            alias = DeviceIdentityStore.KEY_ALIAS,
            deviceId = "coconut-phase8hard01",
            algorithm = "EC P-256 (JVM Hardening Test)",
            fingerprintSha256 = "10:20:30:40",
            shortFingerprint = "1020-3040",
            createdAtUtc = "2026-12-13T15:00:00Z"
        )

        override suspend fun loadExistingIdentity(): DeviceIdentitySummary = summary
        override suspend fun generateOrLoadIdentity(): DeviceIdentitySummary = summary
        override suspend fun createPairingOffer(identity: DeviceIdentitySummary, ttlSeconds: Int): PairingOffer {
            throw UnsupportedOperationException()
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
