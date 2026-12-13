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
import com.mark33.coconut.dashboard.BatterySnapshot
import com.mark33.coconut.dashboard.BrightnessSnapshot
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.dashboard.NetworkSnapshot
import com.mark33.coconut.dashboard.SignalSnapshot
import com.mark33.coconut.dashboard.TelemetryMath
import com.mark33.coconut.dashboard.TelemetryProvider
import com.mark33.coconut.dashboard.TrafficThroughputCalculator
import com.mark33.coconut.dashboard.TrafficThroughputSnapshot
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import com.mark33.coconut.files.FileAndTelemetryProtocolSigner
import com.mark33.coconut.files.FileChecksumResult
import com.mark33.coconut.files.FileTransferIntegrity
import com.mark33.coconut.files.GrantedFolderInfo
import com.mark33.coconut.files.ScopedDocumentItem
import com.mark33.coconut.files.ScopedFileRepository
import com.mark33.coconut.media.CaptureMediaRepository
import com.mark33.coconut.media.CaptureMode
import com.mark33.coconut.media.FinalizedCaptureFile
import com.mark33.coconut.pairing.DeviceIdentityStore
import java.io.File
import com.mark33.coconut.pairing.DeviceIdentitySummary
import com.mark33.coconut.pairing.PairingOffer
import com.mark33.coconut.remotecontrol.AllowlistedAppEntry
import com.mark33.coconut.remotecontrol.WakeBroadcastResult
import com.mark33.coconut.remotecontrol.WakeOnLanDispatcher
import com.mark33.coconut.remotecontrol.WakeTargetProfile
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec

@OptIn(ExperimentalCoroutinesApi::class)
class CoconutPhase5FilesAndTelemetryTest {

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
    fun `traffic throughput calculator handles initial baseline deltas resets and unsupported counters`() {
        val calc = TrafficThroughputCalculator()

        // UNSUPPORTED (-1) returns null cleanly
        assertNull(calc.sample(totalRxBytes = -1L, totalTxBytes = 100L, nowElapsedMs = 1_000L))
        assertNull(calc.sample(totalRxBytes = 100L, totalTxBytes = -1L, nowElapsedMs = 1_000L))

        // First sample establishes baseline without claiming a live delta rate
        val first = calc.sample(totalRxBytes = 10_000L, totalTxBytes = 2_000L, nowElapsedMs = 1_000L)
        assertNotNull(first)
        assertFalse(first!!.isDeltaSample)
        assertEquals(0L, first.rxBytesPerSec)
        assertEquals(0L, first.txBytesPerSec)

        // Second sample 2 seconds later computes exact bytes/sec
        val second = calc.sample(totalRxBytes = 30_000L, totalTxBytes = 6_000L, nowElapsedMs = 3_000L)
        assertNotNull(second)
        assertTrue(second!!.isDeltaSample)
        assertEquals(10_000L, second.rxBytesPerSec)
        assertEquals(2_000L, second.txBytesPerSec)

        // Zero elapsed time guard
        val sameTs = calc.sample(totalRxBytes = 35_000L, totalTxBytes = 7_000L, nowElapsedMs = 3_000L)
        assertNotNull(sameTs)
        assertFalse(sameTs!!.isDeltaSample)
        assertEquals(0L, sameTs.rxBytesPerSec)

        // Counter reset (lower cumulative bytes) clamps safely to 0 without negative rates
        val resetSample = calc.sample(totalRxBytes = 500L, totalTxBytes = 100L, nowElapsedMs = 4_000L)
        assertNotNull(resetSample)
        assertTrue(resetSample!!.isDeltaSample)
        assertEquals(0L, resetSample.rxBytesPerSec)
        assertEquals(0L, resetSample.txBytesPerSec)
    }

    @Test
    fun `telemetry math normalizes standard and HyperOS brightness scales and classifies signal dBm`() {
        assertEquals(0, TelemetryMath.normalizeBrightnessPercent(0, 255))
        assertEquals(50, TelemetryMath.normalizeBrightnessPercent(128, 255))
        assertEquals(100, TelemetryMath.normalizeBrightnessPercent(255, 255))
        // Xiaomi/POCO HyperOS 0..4095 scale
        assertEquals(50, TelemetryMath.normalizeBrightnessPercent(2048, 4095))
        assertEquals(100, TelemetryMath.normalizeBrightnessPercent(4095, 4095))

        assertEquals("Excellent", TelemetryMath.classifySignalDbm(-50))
        assertEquals("Good", TelemetryMath.classifySignalDbm(-65))
        assertEquals("Fair", TelemetryMath.classifySignalDbm(-75))
        assertEquals("Weak", TelemetryMath.classifySignalDbm(-85))
        assertEquals("Very Weak", TelemetryMath.classifySignalDbm(-105))

        assertEquals("N/A", TelemetryMath.formatBandwidthKbps(0))
        assertEquals("850 Kbps", TelemetryMath.formatBandwidthKbps(850))
        assertEquals("144.5 Mbps", TelemetryMath.formatBandwidthKbps(144_500))

        assertEquals("512 B/s", TelemetryMath.formatRateBytesPerSec(512L))
        assertEquals("2 KB/s", TelemetryMath.formatRateBytesPerSec(2_048L))
        assertEquals("2.0 MB/s", TelemetryMath.formatRateBytesPerSec(2L * 1024L * 1024L))
    }

    @Test
    fun `file transfer integrity computes exact streaming SHA-256 and chunk boundaries`() {
        val empty = FileTransferIntegrity.computeSha256AndChunks(ByteArrayInputStream(ByteArray(0)))
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", empty.sha256Hex)
        assertEquals(0L, empty.bytesHashed)
        assertEquals(0, empty.totalChunks)

        val hello = FileTransferIntegrity.computeSha256AndChunks(
            ByteArrayInputStream("hello world".toByteArray(Charsets.UTF_8))
        )
        assertEquals("b94d27b9934d3e08a52e52d7da7dabfac484efe37a5380ee9088f7ace2efcde9", hello.sha256Hex)
        assertEquals(11L, hello.bytesHashed)
        assertEquals(1, hello.totalChunks)

        // 256 KiB + 1 byte must require 2 chunks
        val multiChunkBytes = ByteArray(FileTransferIntegrity.DEFAULT_CHUNK_SIZE_BYTES + 1) { 0x42 }
        val multi = FileTransferIntegrity.computeSha256AndChunks(ByteArrayInputStream(multiChunkBytes))
        assertEquals((FileTransferIntegrity.DEFAULT_CHUNK_SIZE_BYTES + 1).toLong(), multi.bytesHashed)
        assertEquals(2, multi.totalChunks)
        assertEquals(64, multi.sha256Hex.length)
    }

    @Test
    fun `protocol v1 file and telemetry signer signs verifies detects tampering and enforces delete confirmation`() = runTest {
        val store = JvmEcdsaStore()
        val identity = store.generateOrLoadIdentity()
        val signer = FileAndTelemetryProtocolSigner(identityStore = store)

        val telemetry = sampleTelemetrySnapshot()
        val snap = signer.signDeviceSnapshot(identity, telemetry, referenceTag = "ASUS-ExpertBook-P1")
        assertTrue(snap.verifiedLocally)
        assertTrue(signer.verifyEnvelope(snap.envelope))
        assertEquals("DeviceSnapshot", snap.messageType)
        assertEquals(82, snap.envelope.payload.batteryPercent)
        assertEquals(5, snap.envelope.payload.availableSensorCount)

        val browse = signer.signBrowseRequest(identity, folderLabel = "Downloads", entryCount = 4)
        assertTrue(browse.verifiedLocally)
        assertTrue(signer.verifyEnvelope(browse.envelope))

        val checksum = FileChecksumResult(
            sha256Hex = "b94d27b9934d3e08a52e52d7da7dabfac484efe37a5380ee9088f7ace2efcde9",
            bytesHashed = 11L,
            chunkSizeBytes = 262_144,
            totalChunks = 1
        )
        val offer = signer.signTransferOffer(
            identity = identity,
            fileName = "notes.txt",
            mimeType = "text/plain",
            sizeBytes = 11L,
            checksum = checksum
        )
        assertTrue(offer.verifiedLocally)
        assertTrue(signer.verifyEnvelope(offer.envelope))

        // Tampering with SHA-256 invalidates ECDSA signature
        val tamperedOffer = offer.envelope.copy(
            payload = offer.envelope.payload.copy(sha256Hex = "0".repeat(64))
        )
        assertFalse(signer.verifyEnvelope(tamperedOffer))

        val deleteReq = signer.signDeleteRequest(identity, "notes.txt", 11L)
        assertTrue(deleteReq.verifiedLocally)
        assertTrue(signer.verifyEnvelope(deleteReq.envelope))

        val deleteConfirm = signer.signDeleteConfirmation(
            identity = identity,
            fileName = "notes.txt",
            sizeBytes = 11L,
            confirmedByOwner = true,
            deletedLocally = true
        )
        assertTrue(deleteConfirm.verifiedLocally)
        assertTrue(signer.verifyEnvelope(deleteConfirm.envelope))

        // Unconfirmed DeleteConfirmation MUST throw IllegalArgumentException
        var rejectedUnconfirmed = false
        try {
            signer.signDeleteConfirmation(
                identity = identity,
                fileName = "notes.txt",
                sizeBytes = 11L,
                confirmedByOwner = false,
                deletedLocally = false
            )
        } catch (_: IllegalArgumentException) {
            rejectedUnconfirmed = true
        }
        assertTrue(rejectedUnconfirmed)
    }

    @Test
    fun `viewModel manages SAF folder grant navigation transfer staging two-step delete revoke and DeviceSnapshot`() = runTest(testDispatcher) {
        val store = JvmEcdsaStore()
        val prefs = InMemoryPrefsRepo()
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T16:00:00Z" })
        val fileRepo = InMemoryScopedFileRepository()

        val vm = CoconutViewModel(
            identityStore = store,
            telemetryProvider = StubTelemetryProvider(sampleTelemetrySnapshot()),
            debuggingAuditProvider = StubDebugProvider(),
            preferencesRepository = prefs,
            diagnostics = diagnostics,
            sessionController = StubSessionController(),
            batteryOptimizationProvider = StubBatteryProvider(),
            wakeOnLanDispatcher = StubWakeDispatcher(),
            scopedFileRepository = fileRepo,
            captureMediaRepository = StubCaptureMediaRepository(),
            defaultDispatcher = testDispatcher,
            nowUtcProvider = { "2026-12-13T16:00:00Z" }
        )
        advanceUntilIdle()

        // Sign DeviceSnapshot
        vm.signDeviceTelemetrySnapshot()
        advanceUntilIdle()
        val signedSnap = vm.uiState.value.lastSignedTelemetryOrFileEnvelope
        assertNotNull(signedSnap)
        assertEquals("DeviceSnapshot", signedSnap!!.messageType)
        assertTrue(signedSnap.verifiedLocally)

        // Grant SAF folder -> persists and loads root items
        vm.onFolderTreeGranted("content://com.android.externalstorage.documents/tree/primary%3ADownload")
        advanceUntilIdle()
        assertNotNull(prefs.state.value.grantedFolder)
        assertEquals("Download", prefs.state.value.grantedFolder!!.displayName)
        assertEquals(2, vm.uiState.value.scopedFiles.items.size)
        val fileCap = vm.uiState.value.capabilities.first { it.domain == CapabilityDomain.FILE_TRANSFER }
        assertEquals(ReadinessState.ACTION_REQUIRED, fileCap.state)

        // Open subfolder & navigate back up
        val subFolder = vm.uiState.value.scopedFiles.items.first { it.isDirectory }
        vm.openSubfolder(subFolder)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.scopedFiles.breadcrumbs.size)
        assertEquals(1, vm.uiState.value.scopedFiles.items.size)

        vm.navigateFolderUp()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.scopedFiles.breadcrumbs.size)
        assertEquals(2, vm.uiState.value.scopedFiles.items.size)

        // Stage TransferOffer computes SHA-256 and signs Protocol v1 envelope
        val targetFile = vm.uiState.value.scopedFiles.items.first { !it.isDirectory }
        vm.stageTransferOffer(targetFile)
        advanceUntilIdle()
        val staged = vm.uiState.value.scopedFiles.stagedOffer
        assertNotNull(staged)
        assertEquals("report.txt", staged!!.fileName)
        assertEquals("b94d27b9934d3e08a52e52d7da7dabfac484efe37a5380ee9088f7ace2efcde9", staged.sha256Hex)
        assertTrue(staged.verifiedLocally)
        assertNotNull(staged.signedEnvelopeJson)

        // Unconfirmed delete MUST refuse and leave file intact
        vm.confirmAndDeleteFile(targetFile, confirmedByOwner = false)
        advanceUntilIdle()
        assertEquals(0, fileRepo.deletedUris.size)
        assertNotNull(vm.uiState.value.scopedFiles.errorMessage)

        // Confirmed delete removes file locally, signs DeleteConfirmation, clears matching staged offer
        vm.confirmAndDeleteFile(targetFile, confirmedByOwner = true)
        advanceUntilIdle()
        assertEquals(1, fileRepo.deletedUris.size)
        assertEquals(1, vm.uiState.value.scopedFiles.items.size)
        assertNull(vm.uiState.value.scopedFiles.stagedOffer)
        assertEquals("DeleteConfirmation", vm.uiState.value.lastSignedTelemetryOrFileEnvelope?.messageType)

        // Revoke folder access releases URI grant and resets capability
        vm.revokeGrantedFolder()
        advanceUntilIdle()
        assertNull(prefs.state.value.grantedFolder)
        assertEquals(1, fileRepo.releasedUris.size)
        val capAfterRevoke = vm.uiState.value.capabilities.first { it.domain == CapabilityDomain.FILE_TRANSFER }
        assertEquals(ReadinessState.NOT_CONFIGURED, capAfterRevoke.state)
    }

    private fun sampleTelemetrySnapshot(): DeviceTelemetrySnapshot {
        val ts = "2026-12-13T16:00:00Z"
        return DeviceTelemetrySnapshot(
            battery = MetricReading.Available(
                BatterySnapshot(82, true, "USB", 30.5f, 4180, "Good"),
                ts
            ),
            network = MetricReading.Available(
                NetworkSnapshot("Wi-Fi", 150_000, 60_000, isMetered = false, isValidated = true),
                ts
            ),
            signal = MetricReading.Available(
                SignalSnapshot(-62, "Good", "Wi-Fi"),
                ts
            ),
            traffic = MetricReading.Available(
                TrafficThroughputSnapshot(24_000L, 4_000L, 500_000L, 120_000L, isDeltaSample = true),
                ts
            ),
            brightness = MetricReading.Available(
                BrightnessSnapshot(180, 71, isAutomaticMode = true),
                ts
            ),
            lastRefreshedUtc = ts,
            deviceModel = "Test POCO M6 5G",
            androidVersionLabel = "Android 15 (API 35)"
        )
    }

    private class InMemoryScopedFileRepository : ScopedFileRepository {
        val deletedUris = mutableListOf<String>()
        val releasedUris = mutableListOf<String>()

        private val rootItems = mutableListOf(
            ScopedDocumentItem(
                documentId = "sub_docs",
                documentUriString = "content://tree/sub_docs",
                displayName = "Invoices",
                mimeType = "vnd.android.document/directory",
                sizeBytes = 0L,
                lastModifiedEpochMs = 1_700_000_000_000L,
                isDirectory = true,
                canDelete = false
            ),
            ScopedDocumentItem(
                documentId = "doc_report",
                documentUriString = "content://tree/doc_report",
                displayName = "report.txt",
                mimeType = "text/plain",
                sizeBytes = 11L,
                lastModifiedEpochMs = 1_700_000_000_000L,
                isDirectory = false,
                canDelete = true
            )
        )

        private val subItems = mutableListOf(
            ScopedDocumentItem(
                documentId = "doc_invoice_1",
                documentUriString = "content://tree/doc_invoice_1",
                displayName = "invoice.pdf",
                mimeType = "application/pdf",
                sizeBytes = 4096L,
                lastModifiedEpochMs = 1_700_000_000_000L,
                isDirectory = false,
                canDelete = true
            )
        )

        override suspend fun persistTreePermission(treeUriString: String): GrantedFolderInfo =
            GrantedFolderInfo(treeUriString, "Download", "2026-12-13T16:00:00Z")

        override suspend fun releaseTreePermission(treeUriString: String) {
            releasedUris += treeUriString
        }

        override suspend fun resolveRootDocumentId(treeUriString: String): String = "root_download"

        override suspend fun listChildren(treeUriString: String, parentDocumentId: String): List<ScopedDocumentItem> =
            when (parentDocumentId) {
                "root_download" -> rootItems.toList()
                "sub_docs" -> subItems.toList()
                else -> emptyList()
            }

        override suspend fun computeFileChecksum(documentUriString: String): FileChecksumResult =
            FileTransferIntegrity.computeSha256AndChunks(
                ByteArrayInputStream("hello world".toByteArray(Charsets.UTF_8))
            )

        override suspend fun deleteDocument(documentUriString: String): Boolean {
            deletedUris += documentUriString
            return rootItems.removeAll { it.documentUriString == documentUriString } ||
                subItems.removeAll { it.documentUriString == documentUriString }
        }
    }

    private class JvmEcdsaStore : DeviceIdentityStore {
        private val keyPair = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()

        private val summary = DeviceIdentitySummary(
            alias = DeviceIdentityStore.KEY_ALIAS,
            deviceId = "coconut-phase5-test",
            algorithm = "EC P-256 (JVM Test)",
            fingerprintSha256 = "AA:BB:CC:DD",
            shortFingerprint = "AABB-CCDD",
            createdAtUtc = "2026-12-13T16:00:00Z"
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

    private class StubTelemetryProvider(private val snapshot: DeviceTelemetrySnapshot) : TelemetryProvider {
        override suspend fun readSnapshot(): DeviceTelemetrySnapshot = snapshot
    }

    private class StubDebugProvider : DebuggingAuditProvider {
        override suspend fun inspectReadiness(): DebuggingReadinessSnapshot =
            DebuggingReadinessSnapshot(sampledAtUtc = "2026-12-13T16:00:00Z")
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
                ignoringBatteryOptimizations = MetricReading.Available(true, "2026-12-13T16:00:00Z"),
                sampledAtUtc = "2026-12-13T16:00:00Z"
            )
    }

    private class StubWakeDispatcher : WakeOnLanDispatcher {
        override suspend fun sendMagicPacket(profile: WakeTargetProfile, isWifiConnected: Boolean): WakeBroadcastResult =
            WakeBroadcastResult.Blocked("Not exercised in phase 5 test")
    }

    private class StubCaptureMediaRepository : CaptureMediaRepository {
        override fun createCaptureFile(kind: CaptureMode): File = File("stub.${kind.extension}")
        override suspend fun finalizeCapturedFile(file: File, kind: CaptureMode, durationMs: Long?): FinalizedCaptureFile =
            throw UnsupportedOperationException()
        override suspend fun listCapturedFiles(): List<FinalizedCaptureFile> = emptyList()
        override suspend fun verifyFileIntegrity(filePath: String, expectedSha256Hex: String): Boolean = false
        override suspend fun deleteCapturedFile(filePath: String): Boolean = false
        override fun hasBackFlashUnit(): Boolean = false
        override fun setStandaloneTorch(enabled: Boolean): Result<Boolean> = Result.success(enabled)
    }
}
