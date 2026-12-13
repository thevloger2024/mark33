package com.mark33.coconut

import com.mark33.coconut.app.CoconutViewModel
import com.mark33.coconut.connection.BatteryOptimizationAuditProvider
import com.mark33.coconut.connection.BatteryOptimizationSnapshot
import com.mark33.coconut.connection.DebuggingAuditProvider
import com.mark33.coconut.connection.DebuggingReadinessSnapshot
import com.mark33.coconut.connection.PersistentSessionState
import com.mark33.coconut.connection.SessionServiceController
import com.mark33.coconut.core.CapabilityDomain
import com.mark33.coconut.core.CoconutPreferences
import com.mark33.coconut.core.CoconutThemeMode
import com.mark33.coconut.core.PreferencesRepository
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TelemetryRefreshInterval
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.dashboard.TelemetryProvider
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import com.mark33.coconut.files.FileChecksumResult
import com.mark33.coconut.files.GrantedFolderInfo
import com.mark33.coconut.files.ScopedDocumentItem
import com.mark33.coconut.files.ScopedFileRepository
import com.mark33.coconut.media.CameraLensFacing
import com.mark33.coconut.media.CaptureMode
import com.mark33.coconut.media.CaptureProtocolSigner
import com.mark33.coconut.media.CaptureSessionPhase
import com.mark33.coconut.media.CaptureSessionState
import com.mark33.coconut.media.CaptureSessionStateMachine
import com.mark33.coconut.media.FileSystemCaptureMediaRepository
import com.mark33.coconut.pairing.DeviceIdentityStore
import com.mark33.coconut.pairing.DeviceIdentitySummary
import com.mark33.coconut.pairing.PairingOffer
import com.mark33.coconut.remotecontrol.AllowlistedAppEntry
import com.mark33.coconut.remotecontrol.WakeBroadcastResult
import com.mark33.coconut.remotecontrol.WakeOnLanDispatcher
import com.mark33.coconut.remotecontrol.WakeTargetProfile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec

@OptIn(ExperimentalCoroutinesApi::class)
class CoconutPhase6CaptureTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `capture state machine enforces separate permissions mutual exclusion and background auto-stop`() {
        val sm = CaptureSessionStateMachine()
        var state = CaptureSessionState()

        // Cannot open camera without CAMERA permission
        state = sm.requestStartCameraSession(state)
        assertEquals(CaptureSessionPhase.PERMISSION_DENIED, state.phase)
        assertFalse(state.isCameraSessionOpen)

        // Cannot start audio without RECORD_AUDIO permission
        state = sm.startAudioRecording(state)
        assertEquals(CaptureSessionPhase.PERMISSION_DENIED, state.phase)

        // Grant camera + torch only; open session and turn on torch
        state = sm.syncPermissions(state, cameraGranted = true, audioGranted = false, torchAvailable = true)
        state = sm.requestStartCameraSession(state)
        assertEquals(CaptureSessionPhase.SESSION_ACTIVE, state.phase)
        assertTrue(state.isCameraSessionOpen)

        state = sm.setTorchEnabled(state, true)
        assertTrue(state.torchEnabled)

        // Switching to front camera disables torch
        state = sm.toggleLens(state)
        assertEquals(CameraLensFacing.FRONT, state.lensFacing)
        assertFalse(state.torchEnabled)

        // Start video recording -> cannot switch lens or mode while recording
        state = sm.startVideoRecording(state)
        assertEquals(CaptureSessionPhase.RECORDING_VIDEO, state.phase)
        assertTrue(state.isRecording)
        assertFalse(state.isMicrophoneHardwareActive) // mic not granted -> muted video

        val blockedSwitch = sm.selectMode(state, CaptureMode.AUDIO)
        assertNotNull(blockedSwitch.errorMessage)
        assertEquals(CaptureMode.VIDEO, blockedSwitch.activeMode)

        // Backgrounding immediately terminates active camera, video, and torch
        state = sm.onAppBackgrounded(state)
        assertEquals(CaptureSessionPhase.BACKGROUND_STOPPED, state.phase)
        assertFalse(state.isCameraSessionOpen)
        assertFalse(state.isRecording)
        assertFalse(state.torchEnabled)
        assertEquals("ON_STOP -> BACKGROUND_STOPPED", state.lastLifecycleTransition)
    }

    @Test
    fun `capture protocol v1 signer signs verifies and detects tampering across all 8 capture messages`() = runTest {
        val store = JvmEcdsaStore()
        val identity = store.generateOrLoadIdentity()
        val signer = CaptureProtocolSigner(identityStore = store)

        val checksum = FileChecksumResult(
            sha256Hex = "b94d27b9934d3e08a52e52d7da7dabfac484efe37a5380ee9088f7ace2efcde9",
            bytesHashed = 11L,
            chunkSizeBytes = 262_144,
            totalChunks = 1
        )

        val signedAll = listOf(
            signer.signRequestCameraSession(identity, CameraLensFacing.BACK),
            signer.signCameraSessionState(identity, CaptureSessionPhase.SESSION_ACTIVE, CameraLensFacing.BACK, torchEnabled = true),
            signer.signCapturePhoto(identity, CameraLensFacing.BACK, torchEnabled = false),
            signer.signStartVideo(identity, CameraLensFacing.BACK, withAudio = true),
            signer.signStopVideo(identity, durationMs = 4_200L),
            signer.signStartAudio(identity),
            signer.signStopAudio(identity, durationMs = 3_100L),
            signer.signMediaReady(
                identity = identity,
                mediaKind = CaptureMode.PHOTO,
                fileName = "coconut_photo_20261213.jpg",
                mimeType = "image/jpeg",
                sizeBytes = 11L,
                durationMs = null,
                checksum = checksum
            )
        )

        val seenNonces = mutableSetOf<String>()
        signedAll.forEachIndexed { idx, item ->
            assertTrue("Expected verifiedLocally for ${item.messageType}", item.verifiedLocally)
            assertTrue("Expected valid verification for ${item.messageType}", signer.verifyEnvelope(item.envelope))
            assertEquals((idx + 1).toLong(), item.envelope.sequence)
            assertTrue(seenNonces.add(item.envelope.nonce))
            assertEquals(true, item.envelope.payload.foregroundOnly)
        }

        // Tampering with MediaReady SHA-256 invalidates ECDSA signature
        val mediaReady = signedAll.last()
        val tampered = mediaReady.envelope.copy(
            payload = mediaReady.envelope.payload.copy(sha256Hex = "f".repeat(64))
        )
        assertFalse(signer.verifyEnvelope(tampered))

        // Invalid SHA-256 format rejected before signing
        var rejectedBadSha = false
        try {
            signer.signMediaReady(
                identity = identity,
                mediaKind = CaptureMode.AUDIO,
                fileName = "clip.m4a",
                mimeType = "audio/mp4",
                sizeBytes = 100L,
                durationMs = 1_000L,
                checksum = checksum.copy(sha256Hex = "not-a-sha")
            )
        } catch (_: IllegalArgumentException) {
            rejectedBadSha = true
        }
        assertTrue(rejectedBadSha)
    }

    @Test
    fun `capture vault repository verifies SHA-256 detects tampering rejects empty files and blocks path traversal`() = runTest {
        val tempRoot = Files.createTempDirectory("coconut_vault_test").toFile()
        val vaultDir = File(tempRoot, "coconut_captures")
        val outsideFile = File(tempRoot, "outside_secret.txt").apply {
            writeText("do not delete")
        }

        try {
            val repo = FileSystemCaptureMediaRepository(vaultDir)

            // Valid photo file hashes and passes integrity check
            val photoFile = repo.createCaptureFile(CaptureMode.PHOTO)
            photoFile.writeBytes("hello world".toByteArray(Charsets.UTF_8))

            val finalized = repo.finalizeCapturedFile(photoFile, CaptureMode.PHOTO)
            assertEquals("b94d27b9934d3e08a52e52d7da7dabfac484efe37a5380ee9088f7ace2efcde9", finalized.checksum.sha256Hex)
            assertTrue(repo.verifyFileIntegrity(finalized.filePath, finalized.checksum.sha256Hex))

            // Modifying file on disk fails SHA-256 verification
            photoFile.writeBytes("tampered!".toByteArray(Charsets.UTF_8))
            assertFalse(repo.verifyFileIntegrity(finalized.filePath, finalized.checksum.sha256Hex))

            // Path traversal outside capture vault MUST be rejected for both verify and delete
            assertFalse(repo.verifyFileIntegrity(outsideFile.canonicalPath, finalized.checksum.sha256Hex))
            assertFalse(repo.deleteCapturedFile(outsideFile.canonicalPath))
            assertTrue(outsideFile.exists())

            // Deleting inside capture vault succeeds
            assertTrue(repo.deleteCapturedFile(finalized.filePath))
            assertFalse(photoFile.exists())

            // Empty file is rejected and cleaned up
            val emptyFile = repo.createCaptureFile(CaptureMode.AUDIO)
            emptyFile.createNewFile()
            var emptyRejected = false
            try {
                repo.finalizeCapturedFile(emptyFile, CaptureMode.AUDIO)
            } catch (_: Exception) {
                emptyRejected = true
            }
            assertTrue(emptyRejected)
            assertFalse(emptyFile.exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `viewModel Phase 6 lifecycle signs MediaReady verifies integrity handles background stop and deletes vault asset`() = runTest(testDispatcher) {
        val tempRoot = Files.createTempDirectory("coconut_vm_capture_test").toFile()
        val vaultRepo = TestableCaptureRepo(File(tempRoot, "coconut_captures"), testDispatcher)
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T17:00:00Z" })

        try {
            val vm = CoconutViewModel(
                identityStore = JvmEcdsaStore(),
                telemetryProvider = StubTelemetryProvider(),
                debuggingAuditProvider = StubDebugProvider(),
                preferencesRepository = InMemoryPrefsRepo(),
                diagnostics = diagnostics,
                sessionController = StubSessionController(),
                batteryOptimizationProvider = StubBatteryProvider(),
                wakeOnLanDispatcher = StubWakeDispatcher(),
                scopedFileRepository = StubScopedFileRepository(),
                captureMediaRepository = vaultRepo,
                defaultDispatcher = testDispatcher,
                nowUtcProvider = { "2026-12-13T17:00:00Z" }
            )
            advanceUntilIdle()

            // Grant permissions & open camera session
            vm.syncCapturePermissions(cameraGranted = true, audioGranted = true)
            val capReady = vm.uiState.value.capabilities.first { it.domain == CapabilityDomain.CAMERA_AUDIO }
            assertEquals(ReadinessState.READY, capReady.state)

            vm.requestStartCameraSession()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.captureSession.isCameraSessionOpen)
            assertEquals("RequestCameraSession", vm.uiState.value.captureSession.lastSignedCaptureEnvelope?.messageType)

            // Finalize a captured photo -> computes SHA-256 & signs MediaReady
            val photoFile = vm.createCaptureOutputFile(CaptureMode.PHOTO)
            photoFile.writeBytes("hello world".toByteArray(Charsets.UTF_8))
            vm.onCaptureFinalized(photoFile, CaptureMode.PHOTO, null)
            advanceUntilIdle()

            val assets = vm.uiState.value.captureSession.capturedAssets
            assertEquals(1, assets.size)
            val asset = assets.first()
            assertEquals("b94d27b9934d3e08a52e52d7da7dabfac484efe37a5380ee9088f7ace2efcde9", asset.sha256Hex)
            assertTrue(asset.verifiedLocally)
            assertNotNull(asset.signedMediaReadyJson)
            assertEquals("MediaReady", vm.uiState.value.captureSession.lastSignedCaptureEnvelope?.messageType)

            // Verify integrity passes
            vm.verifyCapturedAssetIntegrity(asset)
            advanceUntilIdle()
            assertEquals(true, vm.uiState.value.captureSession.capturedAssets.first().lastIntegrityCheckPassed)

            // Backgrounding closes camera & signs CameraSessionState(BACKGROUND_STOPPED)
            vm.onCaptureAppBackgrounded()
            advanceUntilIdle()
            assertEquals(CaptureSessionPhase.BACKGROUND_STOPPED, vm.uiState.value.captureSession.phase)
            assertFalse(vm.uiState.value.captureSession.isCameraSessionOpen)
            assertEquals("CameraSessionState", vm.uiState.value.captureSession.lastSignedCaptureEnvelope?.messageType)

            // Delete vault asset
            vm.deleteCapturedAsset(asset)
            advanceUntilIdle()
            assertTrue(vm.uiState.value.captureSession.capturedAssets.isEmpty())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    private class TestableCaptureRepo(
        vaultDir: File,
        ioDispatcher: CoroutineDispatcher
    ) : FileSystemCaptureMediaRepository(vaultDir = vaultDir, ioDispatcher = ioDispatcher) {
        override fun hasBackFlashUnit(): Boolean = true
        override fun setStandaloneTorch(enabled: Boolean): Result<Boolean> = Result.success(enabled)
    }

    private class JvmEcdsaStore : DeviceIdentityStore {
        private val keyPair = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()

        private val summary = DeviceIdentitySummary(
            alias = DeviceIdentityStore.KEY_ALIAS,
            deviceId = "coconut-phase6-test",
            algorithm = "EC P-256 (JVM Test)",
            fingerprintSha256 = "AA:BB:CC:DD",
            shortFingerprint = "AABB-CCDD",
            createdAtUtc = "2026-12-13T17:00:00Z"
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

    private class InMemoryPrefsRepo : PreferencesRepository {
        val state = MutableStateFlow(CoconutPreferences())
        override val preferencesFlow: Flow<CoconutPreferences> = state
        override suspend fun setThemeMode(mode: CoconutThemeMode) { state.value = state.value.copy(themeMode = mode) }
        override suspend fun setRefreshInterval(interval: TelemetryRefreshInterval) { state.value = state.value.copy(refreshInterval = interval) }
        override suspend fun setCompanionReferenceTag(tag: String) { state.value = state.value.copy(companionReferenceTag = tag) }
        override suspend fun saveAllowlistedApps(apps: List<AllowlistedAppEntry>) { state.value = state.value.copy(allowlistedApps = apps) }
        override suspend fun saveWakeProfile(profile: WakeTargetProfile) { state.value = state.value.copy(wakeProfile = profile) }
        override suspend fun saveGrantedFolder(folder: GrantedFolderInfo?) { state.value = state.value.copy(grantedFolder = folder) }
        override suspend fun resetToDefaults() { state.value = CoconutPreferences() }
    }

    private class StubTelemetryProvider : TelemetryProvider {
        override suspend fun readSnapshot(): DeviceTelemetrySnapshot = DeviceTelemetrySnapshot(
            lastRefreshedUtc = "2026-12-13T17:00:00Z",
            deviceModel = "Test POCO M6 5G",
            androidVersionLabel = "Android 15 (API 35)"
        )
    }

    private class StubDebugProvider : DebuggingAuditProvider {
        override suspend fun inspectReadiness(): DebuggingReadinessSnapshot =
            DebuggingReadinessSnapshot(sampledAtUtc = "2026-12-13T17:00:00Z")
    }

    private class StubSessionController : SessionServiceController {
        private val _state = MutableStateFlow(PersistentSessionState())
        override val sessionState: StateFlow<PersistentSessionState> = _state.asStateFlow()
        override fun startSession() = Unit
        override fun reconnectNow() = Unit
        override fun disconnect(reason: String) = Unit
        override fun stopOnIdentityRevoked() = Unit
    }

    private class StubBatteryProvider : BatteryOptimizationAuditProvider {
        override suspend fun inspectBatteryOptimization(): BatteryOptimizationSnapshot =
            BatteryOptimizationSnapshot(
                ignoringBatteryOptimizations = MetricReading.Available(true, "2026-12-13T17:00:00Z"),
                sampledAtUtc = "2026-12-13T17:00:00Z"
            )
    }

    private class StubWakeDispatcher : WakeOnLanDispatcher {
        override suspend fun sendMagicPacket(profile: WakeTargetProfile, isWifiConnected: Boolean): WakeBroadcastResult =
            WakeBroadcastResult.Blocked("Not exercised in phase 6 test")
    }

    private class StubScopedFileRepository : ScopedFileRepository {
        override suspend fun persistTreePermission(treeUriString: String): GrantedFolderInfo =
            GrantedFolderInfo(treeUriString, "Stub", "2026-12-13T17:00:00Z")
        override suspend fun releaseTreePermission(treeUriString: String) = Unit
        override suspend fun resolveRootDocumentId(treeUriString: String): String = "root"
        override suspend fun listChildren(treeUriString: String, parentDocumentId: String): List<ScopedDocumentItem> = emptyList()
        override suspend fun computeFileChecksum(documentUriString: String): FileChecksumResult =
            FileChecksumResult("0".repeat(64), 0L, 262_144, 0)
        override suspend fun deleteDocument(documentUriString: String): Boolean = false
    }
}
