package com.mark33.coconut

import com.mark33.coconut.app.CoconutViewModel
import com.mark33.coconut.connection.BatteryOptimizationAuditProvider
import com.mark33.coconut.connection.BatteryOptimizationSnapshot
import com.mark33.coconut.connection.DebuggingAuditProvider
import com.mark33.coconut.connection.DebuggingReadinessSnapshot
import com.mark33.coconut.connection.PersistentSessionState
import com.mark33.coconut.connection.SessionServiceController
import com.mark33.coconut.core.CoconutPreferences
import com.mark33.coconut.core.CoconutThemeMode
import com.mark33.coconut.core.PreferencesRepository
import com.mark33.coconut.core.TelemetryRefreshInterval
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.dashboard.TelemetryProvider
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import com.mark33.coconut.files.FileChecksumResult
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
import com.mark33.coconut.remotecontrol.AllowlistValidationResult
import com.mark33.coconut.remotecontrol.AllowlistValidator
import com.mark33.coconut.remotecontrol.AllowlistedAppCategory
import com.mark33.coconut.remotecontrol.AllowlistedAppEntry
import com.mark33.coconut.remotecontrol.PcControlAction
import com.mark33.coconut.remotecontrol.PcControlMediaKey
import com.mark33.coconut.remotecontrol.PcControlPointerButton
import com.mark33.coconut.remotecontrol.PcControlPowerAction
import com.mark33.coconut.remotecontrol.PcControlProtocolSigner
import com.mark33.coconut.remotecontrol.WakeBroadcastResult
import com.mark33.coconut.remotecontrol.WakeOnLanDispatcher
import com.mark33.coconut.remotecontrol.WakeOnLanMagicPacket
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
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec

@OptIn(ExperimentalCoroutinesApi::class)
class CoconutPhase4PcControlTest {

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
    fun `wake on lan magic packet builds exact 102 byte payload and enforces private LAN only targets`() {
        assertEquals("AA:BB:CC:DD:EE:FF", WakeOnLanMagicPacket.normalizeMac("aa-bb-cc-dd-ee-ff"))
        assertEquals("01:23:45:67:89:AB", WakeOnLanMagicPacket.normalizeMac("0123456789ab"))
        assertNull(WakeOnLanMagicPacket.normalizeMac("00:00:00:00:00:00"))
        assertNull(WakeOnLanMagicPacket.normalizeMac("FF:FF:FF:FF:FF:FF"))
        assertNull(WakeOnLanMagicPacket.normalizeMac("not-a-mac"))

        val packet = WakeOnLanMagicPacket.buildPacket("10:20:30:40:50:60")
        assertEquals(102, packet.size)
        for (i in 0 until 6) {
            assertEquals(0xFF.toByte(), packet[i])
        }
        val expectedMac = byteArrayOf(0x10, 0x20, 0x30, 0x40, 0x50, 0x60)
        for (repeat in 0 until 16) {
            val offset = 6 + repeat * 6
            for (b in 0 until 6) {
                assertEquals(expectedMac[b], packet[offset + b])
            }
        }

        // Strict LAN-only IPv4 validation
        assertTrue(WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget("255.255.255.255"))
        assertTrue(WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget("192.168.1.255"))
        assertTrue(WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget("10.0.0.255"))
        assertTrue(WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget("172.16.25.255"))
        assertFalse(WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget("8.8.8.8"))
        assertFalse(WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget("1.1.1.1"))
        assertFalse(WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget("127.0.0.1"))
        assertFalse(WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget("172.32.0.1"))
        assertFalse(WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget("999.168.1.1"))
        assertFalse(WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget("example.com"))

        assertTrue(WakeOnLanMagicPacket.isAllowedPort(9))
        assertTrue(WakeOnLanMagicPacket.isAllowedPort(7))
        assertFalse(WakeOnLanMagicPacket.isAllowedPort(22))
    }

    @Test
    fun `allowlist validator enforces strict slug rules and rejects shell or path injection`() {
        val valid = AllowlistValidator.validate("  VSCode.Insiders  ", "VS Code")
        assertTrue(valid is AllowlistValidationResult.Valid)
        assertEquals("vscode.insiders", (valid as AllowlistValidationResult.Valid).normalizedAppId)

        val rejectedPayloads = listOf(
            "../cmd.exe",
            "C:\\Windows\\System32\\cmd.exe",
            "powershell -c calc",
            "chrome;whoami",
            "app|bash",
            "a",
            ""
        )
        rejectedPayloads.forEach { badId ->
            val res = AllowlistValidator.validate(badId, "Bad App")
            assertTrue("Expected '$badId' to be rejected", res is AllowlistValidationResult.Invalid)
        }
    }

    @Test
    fun `protocol v1 ECDSA-SHA256 signer signs verifies and detects tampering across all 9 PC control messages`() = runTest {
        val store = JvmEcdsaStore()
        val identity = store.generateOrLoadIdentity()
        val signer = PcControlProtocolSigner(identityStore = store)

        val actions: List<PcControlAction> = listOf(
            PcControlAction.PointerMove(18, -12),
            PcControlAction.PointerButton(PcControlPointerButton.LEFT, "click"),
            PcControlAction.Scroll(-24),
            PcControlAction.TextInput("Hello ASUS ExpertBook"),
            PcControlAction.MediaKey(PcControlMediaKey.PLAY_PAUSE),
            PcControlAction.LockLaptop,
            PcControlAction.ConfirmedPowerAction(PcControlPowerAction.SLEEP, confirmedByOwner = true),
            PcControlAction.LaunchAllowedApp("vscode"),
            PcControlAction.WakeLaptop("AA:BB:CC:DD:EE:FF", "192.168.1.255", 9)
        )

        val seenNonces = mutableSetOf<String>()
        actions.forEachIndexed { idx, action ->
            val signed = signer.signAction(identity, action, referenceTag = "ASUS-ExpertBook-P1")
            assertTrue("Expected verifiedLocally for ${action.messageType}", signed.verifiedLocally)
            assertTrue("Expected valid verification for ${action.messageType}", signer.verifyEnvelope(signed.envelope))
            assertEquals((idx + 1).toLong(), signed.envelope.sequence)
            assertTrue("Nonce must be unique", seenNonces.add(signed.envelope.nonce))
        }

        // Tampering with allowlisted appId must fail verification
        val launchSigned = signer.signAction(identity, PcControlAction.LaunchAllowedApp("vscode"))
        val tampered = launchSigned.envelope.copy(
            payload = launchSigned.envelope.payload.copy(appId = "cmd")
        )
        assertFalse(signer.verifyEnvelope(tampered))

        // Unconfirmed power action must throw
        var rejectedUnconfirmed = false
        try {
            signer.signAction(
                identity,
                PcControlAction.ConfirmedPowerAction(PcControlPowerAction.SHUTDOWN, confirmedByOwner = false)
            )
        } catch (_: IllegalArgumentException) {
            rejectedUnconfirmed = true
        }
        assertTrue(rejectedUnconfirmed)
    }

    @Test
    fun `viewModel persists allowlist and wake profile dispatches WoL and redacts text input in diagnostics`() = runTest(testDispatcher) {
        val store = JvmEcdsaStore()
        val prefs = InMemoryPrefsRepo()
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T15:00:00Z" })
        val wolDispatcher = RecordingWakeDispatcher()
        val debugProvider = ConfigurableWifiDebugProvider(wifiActive = true)

        val vm = CoconutViewModel(
            identityStore = store,
            telemetryProvider = StubTelemetryProvider(),
            debuggingAuditProvider = debugProvider,
            preferencesRepository = prefs,
            diagnostics = diagnostics,
            sessionController = StubSessionController(),
            batteryOptimizationProvider = StubBatteryProvider(),
            wakeOnLanDispatcher = wolDispatcher,
            scopedFileRepository = StubScopedFileRepository(),
            captureMediaRepository = StubCaptureMediaRepository(),
            defaultDispatcher = testDispatcher,
            nowUtcProvider = { "2026-12-13T15:00:00Z" }
        )
        advanceUntilIdle()

        // Allowlist add, duplicate block, and remove
        val addRes = vm.addAllowlistedApp("vscode", "VS Code", AllowlistedAppCategory.DEV)
        assertTrue(addRes is AllowlistValidationResult.Valid)
        advanceUntilIdle()
        assertEquals(1, prefs.state.value.allowlistedApps.size)

        val dupRes = vm.addAllowlistedApp("vscode", "VS Code 2", AllowlistedAppCategory.DEV)
        assertTrue(dupRes is AllowlistValidationResult.Invalid)

        // Save wake profile and toggle ASUS BIOS checklist
        assertNull(vm.saveWakeTargetProfile("ASUS ExpertBook P1", "aa:bb:cc:dd:ee:ff", "192.168.1.255", 9))
        advanceUntilIdle()
        assertEquals("AA:BB:CC:DD:EE:FF", prefs.state.value.wakeProfile.macAddress)

        vm.toggleWakeChecklistItem("bios_wol")
        advanceUntilIdle()
        assertTrue(prefs.state.value.wakeProfile.verifiedChecklistIds.contains("bios_wol"))

        // Dispatch Magic Packet while Wi-Fi active
        vm.sendWakeOnLanMagicPacket()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.wakeBroadcastResult is WakeBroadcastResult.BroadcastSent)
        assertEquals(1, wolDispatcher.sentCount)

        // Sign TextInput and verify raw secret text is NEVER echoed in Diagnostics log
        val secretPhrase = "my-private-typed-phrase-991"
        vm.signPcControlAction(PcControlAction.TextInput(secretPhrase))
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.lastSignedPcControlRequest)
        assertTrue(diagnostics.events.value.none { it.message.contains(secretPhrase) })

        // Remove allowlisted app
        vm.removeAllowlistedApp("vscode")
        advanceUntilIdle()
        assertTrue(prefs.state.value.allowlistedApps.isEmpty())
    }

    private class JvmEcdsaStore : DeviceIdentityStore {
        private val keyPair = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()

        private val summary = DeviceIdentitySummary(
            alias = DeviceIdentityStore.KEY_ALIAS,
            deviceId = "coconut-phase4-test",
            algorithm = "EC P-256 (JVM Test)",
            fingerprintSha256 = "AA:BB:CC:DD",
            shortFingerprint = "AABB-CCDD",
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

    private class RecordingWakeDispatcher : WakeOnLanDispatcher {
        var sentCount = 0
        override suspend fun sendMagicPacket(profile: WakeTargetProfile, isWifiConnected: Boolean): WakeBroadcastResult {
            if (!isWifiConnected) return WakeBroadcastResult.Blocked("No Wi-Fi")
            sentCount += 1
            return WakeBroadcastResult.BroadcastSent(
                packetSizeBytes = 102,
                macAddress = profile.macAddress,
                targetIp = profile.broadcastAddress,
                port = profile.port,
                sentAtUtc = "2026-12-13T15:00:00Z"
            )
        }
    }

    private class ConfigurableWifiDebugProvider(private val wifiActive: Boolean) : DebuggingAuditProvider {
        override suspend fun inspectReadiness(): DebuggingReadinessSnapshot = DebuggingReadinessSnapshot(
            wifiTransportActive = MetricReading.Available(wifiActive, "2026-12-13T15:00:00Z"),
            sampledAtUtc = "2026-12-13T15:00:00Z"
        )
    }

    private class StubTelemetryProvider : TelemetryProvider {
        override suspend fun readSnapshot(): DeviceTelemetrySnapshot = DeviceTelemetrySnapshot(
            lastRefreshedUtc = "2026-12-13T15:00:00Z",
            deviceModel = "Test POCO M6 5G",
            androidVersionLabel = "Android 15 (API 35)"
        )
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
                ignoringBatteryOptimizations = MetricReading.Available(true, "2026-12-13T15:00:00Z"),
                sampledAtUtc = "2026-12-13T15:00:00Z"
            )
    }

    private class StubScopedFileRepository : ScopedFileRepository {
        override suspend fun persistTreePermission(treeUriString: String): GrantedFolderInfo =
            GrantedFolderInfo(treeUriString, "Stub", "2026-12-13T15:00:00Z")
        override suspend fun releaseTreePermission(treeUriString: String) = Unit
        override suspend fun resolveRootDocumentId(treeUriString: String): String = "root"
        override suspend fun listChildren(treeUriString: String, parentDocumentId: String): List<ScopedDocumentItem> = emptyList()
        override suspend fun computeFileChecksum(documentUriString: String): FileChecksumResult =
            FileChecksumResult("0".repeat(64), 0L, 262_144, 0)
        override suspend fun deleteDocument(documentUriString: String): Boolean = false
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
