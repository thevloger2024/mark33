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
import com.mark33.coconut.multidevice.DeviceRole
import com.mark33.coconut.multidevice.LocalTargetAuditReader
import com.mark33.coconut.multidevice.LocalTargetAuditSnapshot
import com.mark33.coconut.multidevice.MultiDeviceReadinessState
import com.mark33.coconut.multidevice.NoOpTargetHostServiceController
import com.mark33.coconut.multidevice.SemanticCapabilityId
import com.mark33.coconut.multidevice.TargetHostCoordinator
import com.mark33.coconut.multidevice.TargetHostPhase
import com.mark33.coconut.multidevice.TargetHostStartCheck
import com.mark33.coconut.multidevice.TargetPlatform
import com.mark33.coconut.multidevice.TargetScopeRegistry
import com.mark33.coconut.pairing.DeviceIdentityStore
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class CoconutMultiDeviceMd2Test {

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
    fun startEligibilityBlocksControllerOnlyMissingIdentityAndMissingNotifications() {
        val coordinator = TargetHostCoordinator(
            diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T18:30:00Z" }),
            nowUtcProvider = { "2026-12-13T18:30:00Z" }
        )

        assertTrue(
            coordinator.evaluateStartEligibility(
                role = DeviceRole.CONTROLLER,
                localTargetId = "android-m33-aabbccddeeff",
                notificationsEnabled = true
            ) is TargetHostStartCheck.Blocked
        )
        assertTrue(
            coordinator.evaluateStartEligibility(
                role = DeviceRole.BOTH,
                localTargetId = null,
                notificationsEnabled = true
            ) is TargetHostStartCheck.Blocked
        )
        assertTrue(
            coordinator.evaluateStartEligibility(
                role = DeviceRole.TARGET_HOST,
                localTargetId = "android-m33-aabbccddeeff",
                notificationsEnabled = false
            ) is TargetHostStartCheck.Blocked
        )
        assertEquals(
            TargetHostStartCheck.Allowed,
            coordinator.evaluateStartEligibility(
                role = DeviceRole.BOTH,
                localTargetId = "android-m33-aabbccddeeff",
                notificationsEnabled = true
            )
        )
    }

    @Test
    fun coordinatorHandlesStartStopOsTimeoutAndCleanProcessRecreationWithoutPhantomActive() {
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T18:30:00Z" })
        val coordinator = TargetHostCoordinator(
            diagnostics = diagnostics,
            nowUtcProvider = { "2026-12-13T18:30:00Z" }
        )

        coordinator.markStarting("android-m33-aabbccddeeff")
        assertEquals(TargetHostPhase.STARTING, coordinator.state.value.phase)

        coordinator.onServiceStarted("android-m33-aabbccddeeff")
        assertEquals(TargetHostPhase.STANDBY_ACTIVE, coordinator.state.value.phase)
        assertTrue(coordinator.state.value.isServiceRunning)
        assertFalse(coordinator.state.value.recoveredFromProcessDeath)

        coordinator.onOsTimeout()
        assertEquals(TargetHostPhase.STOPPED_BY_OS_TIMEOUT, coordinator.state.value.phase)
        assertFalse(coordinator.state.value.isServiceRunning)

        coordinator.onServiceStarted("android-m33-aabbccddeeff")
        coordinator.onProcessRecreatedCleanly()
        assertEquals(TargetHostPhase.STOPPED, coordinator.state.value.phase)
        assertFalse(coordinator.state.value.isServiceRunning)
        assertTrue(coordinator.state.value.recoveredFromProcessDeath)
    }

    @Test
    fun defaultTargetScopesStayLeastPrivilegeAndAuditSummariesFormatCleanly() {
        assertEquals(
            setOf(TargetScopeRegistry.SCOPE_DIAGNOSTICS, TargetScopeRegistry.SCOPE_TELEMETRY),
            TargetScopeRegistry.defaultAllowedScopes
        )
        assertFalse(TargetScopeRegistry.SCOPE_CAMERA in TargetScopeRegistry.defaultAllowedScopes)
        assertFalse(TargetScopeRegistry.SCOPE_AUDIO in TargetScopeRegistry.defaultAllowedScopes)
        assertFalse(TargetScopeRegistry.SCOPE_FILES in TargetScopeRegistry.defaultAllowedScopes)

        val audit = LocalTargetAuditSnapshot(
            apiLevel = 35,
            androidRelease = "15",
            manufacturer = "Xiaomi",
            model = "POCO M6 5G",
            hasCameraFlash = true,
            supportsWifiDirect = true,
            supportsWifiAware = false,
            supportsBle = true
        )
        assertEquals("Xiaomi POCO M6 5G · Android 15 (API 35)", audit.deviceSummary)
        assertEquals("Flash · Wi-Fi Direct · BLE", audit.hardwareSummary)
    }

    @Test
    fun switchingRoleBackToControllerAutoStopsTargetHostAndClearsScopeGrants() = runTest(testDispatcher) {
        val fakePrefs = FakePreferencesRepository()
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T18:35:00Z" })
        val coordinator = TargetHostCoordinator(diagnostics, nowUtcProvider = { "2026-12-13T18:35:00Z" })
        val auditReader = MutableFakeAuditReader(
            LocalTargetAuditSnapshot(
                apiLevel = 35,
                androidRelease = "15",
                manufacturer = "Xiaomi",
                model = "POCO M6 5G",
                hasCameraFlash = true,
                notificationsEnabled = true,
                isDeviceLocked = false,
                auditedAtUtc = "2026-12-13T18:35:00Z"
            )
        )
        val vm = buildViewModel(
            prefs = fakePrefs,
            diagnostics = diagnostics,
            coordinator = coordinator,
            auditReader = auditReader
        )
        advanceUntilIdle()

        vm.generateIdentity()
        vm.setDeviceRole(DeviceRole.BOTH)
        vm.toggleTargetAllowedScope(TargetScopeRegistry.SCOPE_FLASHLIGHT)
        advanceUntilIdle()

        assertTrue(TargetScopeRegistry.SCOPE_FLASHLIGHT in fakePrefs.state.value.targetAllowedScopes)

        vm.startTargetHostStandby()
        advanceUntilIdle()
        assertEquals(TargetHostPhase.STANDBY_ACTIVE, vm.uiState.value.targetHostState.phase)
        assertTrue(vm.uiState.value.targetHostState.isServiceRunning)

        // Switching role back to Controller-only MUST stop Target Host and wipe active target grants
        vm.setDeviceRole(DeviceRole.CONTROLLER)
        advanceUntilIdle()

        assertEquals(DeviceRole.CONTROLLER, fakePrefs.state.value.deviceRole)
        assertEquals(TargetHostPhase.STOPPED_BY_ROLE_CHANGE, vm.uiState.value.targetHostState.phase)
        assertFalse(vm.uiState.value.targetHostState.isServiceRunning)
        assertTrue(fakePrefs.state.value.targetAllowedScopes.isEmpty())
    }

    @Test
    fun losingNotificationPermissionAutoStopsActiveTargetHostImmediately() = runTest(testDispatcher) {
        val fakePrefs = FakePreferencesRepository()
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T18:36:00Z" })
        val coordinator = TargetHostCoordinator(diagnostics, nowUtcProvider = { "2026-12-13T18:36:00Z" })
        val auditReader = MutableFakeAuditReader(
            LocalTargetAuditSnapshot(
                apiLevel = 35,
                androidRelease = "15",
                notificationsEnabled = true,
                auditedAtUtc = "2026-12-13T18:36:00Z"
            )
        )
        val vm = buildViewModel(
            prefs = fakePrefs,
            diagnostics = diagnostics,
            coordinator = coordinator,
            auditReader = auditReader
        )
        advanceUntilIdle()

        vm.generateIdentity()
        vm.setDeviceRole(DeviceRole.TARGET_HOST)
        advanceUntilIdle()

        vm.startTargetHostStandby()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.targetHostState.isServiceRunning)

        // Owner disables notification permission in Android Settings -> next audit auto-stops host
        auditReader.current = auditReader.current.copy(notificationsEnabled = false)
        vm.refreshLocalTargetAudit(logEvent = true)
        advanceUntilIdle()

        assertEquals(TargetHostPhase.STOPPED_BY_PERMISSION_LOSS, vm.uiState.value.targetHostState.phase)
        assertFalse(vm.uiState.value.targetHostState.isServiceRunning)
        assertTrue(
            diagnostics.events.value.any {
                it.component == "target_host.permission" && it.message.contains("notification permission", ignoreCase = true)
            }
        )
    }

    @Test
    fun revokingIdentityOrNotificationActionStopsTargetHostAndClearsGrants() = runTest(testDispatcher) {
        val fakePrefs = FakePreferencesRepository()
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T18:37:00Z" })
        val coordinator = TargetHostCoordinator(diagnostics, nowUtcProvider = { "2026-12-13T18:37:00Z" })
        val vm = buildViewModel(
            prefs = fakePrefs,
            diagnostics = diagnostics,
            coordinator = coordinator,
            auditReader = MutableFakeAuditReader(
                LocalTargetAuditSnapshot(notificationsEnabled = true, auditedAtUtc = "2026-12-13T18:37:00Z")
            )
        )
        advanceUntilIdle()

        vm.generateIdentity()
        vm.setDeviceRole(DeviceRole.BOTH)
        vm.toggleTargetAllowedScope(TargetScopeRegistry.SCOPE_FILES)
        advanceUntilIdle()
        vm.startTargetHostStandby()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.targetHostState.isServiceRunning)
        assertTrue(fakePrefs.state.value.targetAllowedScopes.isNotEmpty())

        // Simulate tapping Revoke directly from the Android ongoing notification
        coordinator.onRevoked("Revoked from ongoing Target Host notification")
        advanceUntilIdle()

        assertEquals(TargetHostPhase.STOPPED_BY_REVOCATION, vm.uiState.value.targetHostState.phase)
        assertFalse(vm.uiState.value.targetHostState.isServiceRunning)
        assertNull(vm.uiState.value.targetHostState.activeTargetId)
        assertTrue(fakePrefs.state.value.targetAllowedScopes.isEmpty())

        // Re-grant and start, then verify full identity revocation also tears down Target Host & grants
        vm.toggleTargetAllowedScope(TargetScopeRegistry.SCOPE_TELEMETRY)
        advanceUntilIdle()
        vm.startTargetHostStandby()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.targetHostState.isServiceRunning)

        vm.revokeIdentity()
        advanceUntilIdle()
        assertEquals(TargetHostPhase.STOPPED_BY_REVOCATION, vm.uiState.value.targetHostState.phase)
        assertFalse(vm.uiState.value.targetHostState.isServiceRunning)
        assertTrue(fakePrefs.state.value.targetAllowedScopes.isEmpty())
    }

    @Test
    fun liveLocalHardwareAndLockAuditPropagatesIntoMd1AndroidTargetAdapter() = runTest(testDispatcher) {
        val fakePrefs = FakePreferencesRepository()
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T18:38:00Z" })
        val coordinator = TargetHostCoordinator(diagnostics, nowUtcProvider = { "2026-12-13T18:38:00Z" })
        val auditReader = MutableFakeAuditReader(
            LocalTargetAuditSnapshot(
                apiLevel = 35,
                androidRelease = "15",
                hasCameraFlash = false,
                isDeviceLocked = true,
                notificationsEnabled = true,
                auditedAtUtc = "2026-12-13T18:38:00Z"
            )
        )
        val vm = buildViewModel(
            prefs = fakePrefs,
            diagnostics = diagnostics,
            coordinator = coordinator,
            auditReader = auditReader
        )
        advanceUntilIdle()

        vm.selectTargetPlatform(TargetPlatform.ANDROID)
        advanceUntilIdle()

        val snapshot = vm.uiState.value.multiDeviceSnapshot
        assertEquals(TargetPlatform.ANDROID, snapshot.targetPlatform)
        assertEquals(
            MultiDeviceReadinessState.UNSUPPORTED,
            snapshot.statusFor(SemanticCapabilityId.FLASHLIGHT_TOGGLE)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.LOCKED,
            snapshot.statusFor(SemanticCapabilityId.SCREEN_VIEW)?.state
        )
    }

    private fun buildViewModel(
        prefs: FakePreferencesRepository,
        diagnostics: DiagnosticsRecorder,
        coordinator: TargetHostCoordinator,
        auditReader: LocalTargetAuditReader
    ): CoconutViewModel = CoconutViewModel(
        identityStore = FakeDeviceIdentityStore(),
        telemetryProvider = FakeTelemetryProvider(),
        debuggingAuditProvider = FakeDebuggingAuditProvider(),
        preferencesRepository = prefs,
        diagnostics = diagnostics,
        sessionController = FakeSessionServiceController(),
        batteryOptimizationProvider = FakeBatteryOptimizationAuditProvider(),
        wakeOnLanDispatcher = FakeWakeOnLanDispatcher(),
        scopedFileRepository = FakeScopedFileRepository(),
        captureMediaRepository = FakeCaptureMediaRepository(),
        targetHostCoordinator = coordinator,
        targetHostController = NoOpTargetHostServiceController(coordinator),
        localTargetAuditReader = auditReader,
        defaultDispatcher = testDispatcher,
        nowUtcProvider = { "2026-12-13T18:35:00Z" }
    )

    private class MutableFakeAuditReader(
        var current: LocalTargetAuditSnapshot
    ) : LocalTargetAuditReader {
        override fun readAudit(): LocalTargetAuditSnapshot = current
    }

    private class FakeDeviceIdentityStore : DeviceIdentityStore {
        var storedIdentity: DeviceIdentitySummary? = null

        override suspend fun loadExistingIdentity(): DeviceIdentitySummary? = storedIdentity

        override suspend fun generateOrLoadIdentity(): DeviceIdentitySummary {
            return storedIdentity ?: DeviceIdentitySummary(
                alias = DeviceIdentityStore.KEY_ALIAS,
                deviceId = "coconut-md2test1234",
                algorithm = "EC P-256 (Fake)",
                fingerprintSha256 = "AA:BB:CC:DD:EE:FF:11:22:33:44:55:66",
                shortFingerprint = "AABB-CCDD-EEFF-1122",
                createdAtUtc = "2026-12-13T18:30:00Z"
            ).also { storedIdentity = it }
        }

        override suspend fun createPairingOffer(identity: DeviceIdentitySummary, ttlSeconds: Int): PairingOffer =
            PairingOffer(1, identity.deviceId, "123456", "nonce", identity.fingerprintSha256, "", "", ttlSeconds, "{}")

        override suspend fun signPayload(canonicalPayload: ByteArray): ByteArray = byteArrayOf(1, 2, 3, 4)

        override suspend fun verifySignature(canonicalPayload: ByteArray, signatureBytes: ByteArray): Boolean = true

        override suspend fun revokeIdentity(): Boolean {
            val existed = storedIdentity != null
            storedIdentity = null
            return existed
        }

        override suspend fun isKeystoreAvailable(): Boolean = true
    }

    private class FakeTelemetryProvider : TelemetryProvider {
        override suspend fun readSnapshot(): DeviceTelemetrySnapshot = DeviceTelemetrySnapshot(
            lastRefreshedUtc = "2026-12-13T18:30:00Z",
            deviceModel = "POCO M6 5G",
            androidVersionLabel = "Android 15 (API 35)"
        )
    }

    private class FakeDebuggingAuditProvider : DebuggingAuditProvider {
        override suspend fun inspectReadiness(): DebuggingReadinessSnapshot =
            DebuggingReadinessSnapshot(sampledAtUtc = "2026-12-13T18:30:00Z")
    }

    private class FakePreferencesRepository : PreferencesRepository {
        val state = MutableStateFlow(CoconutPreferences())
        override val preferencesFlow: Flow<CoconutPreferences> = state

        override suspend fun setThemeMode(mode: CoconutThemeMode) {
            state.value = state.value.copy(themeMode = mode)
        }

        override suspend fun setRefreshInterval(interval: TelemetryRefreshInterval) {
            state.value = state.value.copy(refreshInterval = interval)
        }

        override suspend fun setCompanionReferenceTag(tag: String) {
            state.value = state.value.copy(companionReferenceTag = tag)
        }

        override suspend fun saveAllowlistedApps(apps: List<AllowlistedAppEntry>) {
            state.value = state.value.copy(allowlistedApps = apps)
        }

        override suspend fun saveWakeProfile(profile: WakeTargetProfile) {
            state.value = state.value.copy(wakeProfile = profile)
        }

        override suspend fun saveGrantedFolder(folder: GrantedFolderInfo?) {
            state.value = state.value.copy(grantedFolder = folder)
        }

        override suspend fun setDeviceRole(role: DeviceRole) {
            state.value = state.value.copy(deviceRole = role)
        }

        override suspend fun setPreferredTargetPlatform(platform: TargetPlatform) {
            state.value = state.value.copy(preferredTargetPlatform = platform)
        }

        override suspend fun saveTargetAllowedScopes(scopes: Set<String>) {
            state.value = state.value.copy(targetAllowedScopes = scopes)
        }

        override suspend fun resetToDefaults() {
            state.value = CoconutPreferences()
        }
    }

    private class FakeSessionServiceController : SessionServiceController {
        private val _state = MutableStateFlow(PersistentSessionState())
        override val sessionState: StateFlow<PersistentSessionState> = _state.asStateFlow()
        override fun startSession() = Unit
        override fun reconnectNow() = Unit
        override fun disconnect(reason: String) = Unit
        override fun stopOnIdentityRevoked() = Unit
    }

    private class FakeBatteryOptimizationAuditProvider : BatteryOptimizationAuditProvider {
        override suspend fun inspectBatteryOptimization(): BatteryOptimizationSnapshot =
            BatteryOptimizationSnapshot(
                ignoringBatteryOptimizations = MetricReading.Available(true, "2026-12-13T18:30:00Z"),
                sampledAtUtc = "2026-12-13T18:30:00Z"
            )
    }

    private class FakeWakeOnLanDispatcher : WakeOnLanDispatcher {
        override suspend fun sendMagicPacket(profile: WakeTargetProfile, isWifiConnected: Boolean): WakeBroadcastResult =
            WakeBroadcastResult.Blocked("Stub")
    }

    private class FakeScopedFileRepository : ScopedFileRepository {
        override suspend fun persistTreePermission(treeUriString: String): GrantedFolderInfo =
            GrantedFolderInfo(treeUriString, "Stub", "2026-12-13T18:30:00Z")
        override suspend fun releaseTreePermission(treeUriString: String) = Unit
        override suspend fun resolveRootDocumentId(treeUriString: String): String = "root"
        override suspend fun listChildren(treeUriString: String, parentDocumentId: String): List<ScopedDocumentItem> = emptyList()
        override suspend fun computeFileChecksum(documentUriString: String): FileChecksumResult =
            FileChecksumResult("0".repeat(64), 0L, 262_144, 0)
        override suspend fun deleteDocument(documentUriString: String): Boolean = false
    }

    private class FakeCaptureMediaRepository : CaptureMediaRepository {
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
