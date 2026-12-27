package com.mark33.coconut

import com.mark33.coconut.app.CoconutViewModel
import com.mark33.coconut.connection.BatteryOptimizationAuditProvider
import com.mark33.coconut.connection.BatteryOptimizationSnapshot
import com.mark33.coconut.connection.DebuggingAuditProvider
import com.mark33.coconut.connection.DebuggingReadinessSnapshot
import com.mark33.coconut.connection.PersistentSessionState
import com.mark33.coconut.connection.SessionServiceController
import com.mark33.coconut.connection.TransportKind
import com.mark33.coconut.core.CoconutPreferences
import com.mark33.coconut.core.ProtocolContractInfo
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
import com.mark33.coconut.pairing.PairingChallenge
import java.io.File
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import com.mark33.coconut.pairing.DeviceIdentitySummary
import com.mark33.coconut.pairing.PairingOffer
import com.mark33.coconut.pairing.PairingOfferEnvelope
import com.mark33.coconut.pairing.PairingOfferValidationResult
import com.mark33.coconut.pairing.SetupStatus
import com.mark33.coconut.pairing.WindowsPeerIdentity
import com.mark33.coconut.pairing.WindowsPairingProofValidationResult
import com.mark33.coconut.pairing.PairingConfirm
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
import kotlinx.coroutines.test.advanceTimeBy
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

@OptIn(ExperimentalCoroutinesApi::class)
class CoconutViewModelPairingTest {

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
    fun `pairing identity generation offer expiry and revoke transitions work deterministically`() = runTest(testDispatcher) {
        val fakeStore = FakeDeviceIdentityStore()
        val fakePrefs = FakePreferencesRepository()
        val fakeSession = FakeSessionServiceController()
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T12:00:00Z" })
        val vm = CoconutViewModel(
            identityStore = fakeStore,
            telemetryProvider = FakeTelemetryProvider(),
            debuggingAuditProvider = FakeDebuggingAuditProvider(),
            preferencesRepository = fakePrefs,
            diagnostics = diagnostics,
            sessionController = fakeSession,
            batteryOptimizationProvider = FakeBatteryOptimizationAuditProvider(),
            wakeOnLanDispatcher = FakeWakeOnLanDispatcher(),
            scopedFileRepository = FakeScopedFileRepository(),
            captureMediaRepository = FakeCaptureMediaRepository(),
            defaultDispatcher = testDispatcher,
            tickDelayMs = 1_000L,
            nowUtcProvider = { "2026-12-13T12:00:00Z" }
        )
        advanceUntilIdle()

        assertEquals(SetupStatus.NotPaired, vm.uiState.value.setupStatus)

        vm.generateIdentity()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.setupStatus is SetupStatus.IdentityReadyAwaitingPeer)

        vm.startPairingOffer(ttlSeconds = 2)
        advanceTimeBy(100L)
        val active = vm.uiState.value.setupStatus as? SetupStatus.PairingOfferActive
        assertNotNull(active)
        assertEquals(2, active!!.secondsRemaining)
        assertNotNull(vm.uiState.value.activeQrMatrix)

        advanceTimeBy(2_500L)
        assertTrue(vm.uiState.value.setupStatus is SetupStatus.OfferExpired)
        assertNull(vm.uiState.value.activeQrMatrix)

        vm.revokeIdentity()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.setupStatus is SetupStatus.Revoked)
        assertNull(fakeStore.storedIdentity)
        assertEquals(1, fakeSession.revokedStopCount)
    }


    @Test
    fun `one time challenge signing creates an Android Keystore response QR and refuses replay`() = runTest(testDispatcher) {
        val fakeStore = FakeDeviceIdentityStore()
        val vm = CoconutViewModel(
            identityStore = fakeStore,
            telemetryProvider = FakeTelemetryProvider(),
            debuggingAuditProvider = FakeDebuggingAuditProvider(),
            preferencesRepository = FakePreferencesRepository(),
            diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T12:00:00Z" }),
            sessionController = FakeSessionServiceController(),
            batteryOptimizationProvider = FakeBatteryOptimizationAuditProvider(),
            wakeOnLanDispatcher = FakeWakeOnLanDispatcher(),
            scopedFileRepository = FakeScopedFileRepository(),
            captureMediaRepository = FakeCaptureMediaRepository(),
            defaultDispatcher = testDispatcher,
            nowUtcProvider = { "2026-12-13T12:00:00Z" }
        )
        advanceUntilIdle()
        vm.generateIdentity()
        advanceUntilIdle()

        val challenge = PairingChallenge(
            requestId = "0123456789abcdef0123456789abcdef",
            deviceId = "coconut-0123456789ab",
            nonce = "AAECAwQFBgcICQoLDA0ODw",
            issuedAtUtc = "2026-12-13T12:00:00Z"
        )
        assertNull(vm.uiState.value.signedPairingResponse)

        vm.signPairingChallenge(challenge)
        advanceUntilIdle()

        val response = vm.uiState.value.signedPairingResponse
        assertNotNull(response)
        assertEquals(challenge.requestId, response!!.confirm.requestId)
        assertEquals(challenge.deviceId, response.confirm.deviceId)
        assertEquals(challenge.nonce, response.confirm.challengeNonce)
        assertEquals("AQIDBA==", response.confirm.signature)
        assertTrue(response.payloadJson.contains("AQIDBA=="))
        assertTrue(response.qrMatrix.size > 0)

        vm.signPairingChallenge(challenge)
        advanceUntilIdle()
        assertNull(vm.uiState.value.signedPairingResponse)
    }

    @Test
    fun `Windows trust save requires a cryptographically valid result for active challenge and offer`() = runTest(testDispatcher) {
        val fakePrefs = FakePreferencesRepository()
        val fixedNow = "2026-12-27T04:00:00Z"
        val nowInstant = java.time.Instant.parse(fixedNow)
        var currentNow = fixedNow
        val keyPair = KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair()
        }
        val spki = keyPair.public.encoded
        val fingerprintHex = MessageDigest.getInstance("SHA-256")
            .digest(spki)
            .joinToString("") { "%02X".format(it) }
        val fingerprint = fingerprintHex.chunked(2).joinToString(":")
        val windowsDeviceId = "windows-${fingerprintHex.take(12).lowercase()}"
        val offerEnvelope = PairingOfferEnvelope(
            protocolVersion = ProtocolContractInfo.PROTOCOL_VERSION,
            project = ProtocolContractInfo.PROJECT_IDENTITY,
            app = ProtocolContractInfo.APP_DISPLAY_NAME,
            deviceId = windowsDeviceId,
            deviceModel = "Windows Companion",
            fingerprintSha256 = fingerprint,
            verificationCode = "123456",
            nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(16) { it.toByte() }),
            issuedAtUtc = fixedNow,
            expiresAtUtc = nowInstant.plusSeconds(120).toString(),
            publicKeySpkiB64 = Base64.getEncoder().encodeToString(spki)
        )
        val validatedOffer = PairingOfferValidationResult.Valid(
            envelope = offerEnvelope,
            publicKey = keyPair.public,
            issuedAt = nowInstant,
            expiresAt = nowInstant.plusSeconds(120)
        )
        val vm = CoconutViewModel(
            identityStore = FakeDeviceIdentityStore(),
            telemetryProvider = FakeTelemetryProvider(),
            debuggingAuditProvider = FakeDebuggingAuditProvider(),
            preferencesRepository = fakePrefs,
            diagnostics = DiagnosticsRecorder(),
            sessionController = FakeSessionServiceController(),
            batteryOptimizationProvider = FakeBatteryOptimizationAuditProvider(),
            wakeOnLanDispatcher = FakeWakeOnLanDispatcher(),
            scopedFileRepository = FakeScopedFileRepository(),
            captureMediaRepository = FakeCaptureMediaRepository(),
            defaultDispatcher = testDispatcher,
            nowUtcProvider = { currentNow }
        )
        advanceUntilIdle()

        vm.createWindowsProofChallenge(validatedOffer)
        advanceUntilIdle()
        val challenge = vm.uiState.value.windowsProofChallenge
        assertNotNull(challenge)
        assertEquals(windowsDeviceId, challenge!!.deviceId)
        assertTrue(challenge.requestId.matches(Regex("^[A-Za-z0-9_-]{12,64}$")))
        assertTrue(challenge.nonce.matches(Regex("^[A-Za-z0-9_-]{22}$")))
        assertNotNull(vm.uiState.value.windowsProofChallengeQr)

        fun validProof(activeChallenge: PairingChallenge): WindowsPairingProofValidationResult.Valid {
            val canonical = listOf(
                activeChallenge.requestId,
                activeChallenge.deviceId,
                activeChallenge.nonce,
                activeChallenge.issuedAtUtc
            ).joinToString("|").toByteArray(Charsets.UTF_8)
            val signature = Signature.getInstance("SHA256withECDSA").run {
                initSign(keyPair.private)
                update(canonical)
                sign()
            }
            val confirm = PairingConfirm(
                requestId = activeChallenge.requestId,
                deviceId = windowsDeviceId,
                challengeNonce = activeChallenge.nonce,
                signature = Base64.getEncoder().encodeToString(signature),
                verifiedAtUtc = currentNow
            )
            val peer = WindowsPeerIdentity(
                deviceId = windowsDeviceId,
                deviceModel = "Windows Companion",
                fingerprintSha256 = fingerprint,
                publicKeySpkiB64 = Base64.getEncoder().encodeToString(spki),
                proofRequestId = activeChallenge.requestId,
                proofIssuedAtUtc = activeChallenge.issuedAtUtc
            )
            return WindowsPairingProofValidationResult.Valid(
                peer = peer,
                confirm = confirm,
                verifiedAt = java.time.Instant.parse(currentNow)
            )
        }

        val validCandidate = validProof(challenge)
        val forgedCandidate = validCandidate.copy(
            confirm = validCandidate.confirm.copy(
                signature = Base64.getEncoder().encodeToString(ByteArray(64) { 0 })
            )
        )
        vm.trustWindowsPeer(forgedCandidate)
        advanceUntilIdle()
        assertTrue(fakePrefs.state.value.trustedWindowsPeers.isEmpty())
        assertNotNull(vm.uiState.value.windowsTrustError)

        currentNow = nowInstant.plusSeconds(31).toString()
        vm.trustWindowsPeer(validProof(challenge))
        advanceUntilIdle()
        assertTrue(fakePrefs.state.value.trustedWindowsPeers.isEmpty())
        assertTrue(vm.uiState.value.windowsTrustError?.contains("expired") == true)

        currentNow = nowInstant.toString()
        vm.createWindowsProofChallenge(validatedOffer)
        advanceUntilIdle()
        val freshChallenge = vm.uiState.value.windowsProofChallenge
        assertNotNull(freshChallenge)
        val freshProof = validProof(freshChallenge!!)
        vm.trustWindowsPeer(freshProof)
        advanceUntilIdle()
        assertEquals(windowsDeviceId, fakePrefs.state.value.trustedWindowsPeers.single().deviceId)
        assertTrue(fakePrefs.state.value.trustedWindowsPeers.single().capabilities.isEmpty())
        assertEquals(TransportKind.NONE, vm.uiState.value.connectionState.transport)
        assertFalse(vm.uiState.value.persistentSession.isCompanionConnected)

        vm.trustWindowsPeer(freshProof)
        advanceUntilIdle()
        assertEquals(1, fakePrefs.state.value.trustedWindowsPeers.size)
        assertTrue(vm.uiState.value.windowsTrustError?.contains("already been consumed") == true)

        vm.forgetWindowsPeer(windowsDeviceId)
        advanceUntilIdle()
        assertTrue(fakePrefs.state.value.trustedWindowsPeers.isEmpty())
    }

    @Test
    fun `keystore failure maps cleanly to SetupStatus Error without crashing`() = runTest(testDispatcher) {
        val failingStore = FakeDeviceIdentityStore(shouldFailGenerate = true)
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T12:00:00Z" })
        val vm = CoconutViewModel(
            identityStore = failingStore,
            telemetryProvider = FakeTelemetryProvider(),
            debuggingAuditProvider = FakeDebuggingAuditProvider(),
            preferencesRepository = FakePreferencesRepository(),
            diagnostics = diagnostics,
            sessionController = FakeSessionServiceController(),
            batteryOptimizationProvider = FakeBatteryOptimizationAuditProvider(),
            wakeOnLanDispatcher = FakeWakeOnLanDispatcher(),
            scopedFileRepository = FakeScopedFileRepository(),
            captureMediaRepository = FakeCaptureMediaRepository(),
            defaultDispatcher = testDispatcher
        )
        advanceUntilIdle()

        vm.generateIdentity()
        advanceUntilIdle()

        val status = vm.uiState.value.setupStatus as? SetupStatus.Error
        assertNotNull(status)
        assertEquals("KEYSTORE_GEN_FAILED", status!!.error.code)
    }

    @Test
    fun `theme switching reference tag and preference reset update DataStore state`() = runTest(testDispatcher) {
        val fakePrefs = FakePreferencesRepository()
        val vm = CoconutViewModel(
            identityStore = FakeDeviceIdentityStore(),
            telemetryProvider = FakeTelemetryProvider(),
            debuggingAuditProvider = FakeDebuggingAuditProvider(),
            preferencesRepository = fakePrefs,
            diagnostics = DiagnosticsRecorder(),
            sessionController = FakeSessionServiceController(),
            batteryOptimizationProvider = FakeBatteryOptimizationAuditProvider(),
            wakeOnLanDispatcher = FakeWakeOnLanDispatcher(),
            scopedFileRepository = FakeScopedFileRepository(),
            captureMediaRepository = FakeCaptureMediaRepository(),
            defaultDispatcher = testDispatcher
        )
        advanceUntilIdle()

        vm.setThemeMode(CoconutThemeMode.MONOCHROME_CONSOLE)
        vm.setRefreshInterval(TelemetryRefreshInterval.SECONDS_5)
        vm.setCompanionReferenceTag("ASUS-ExpertBook-P1")
        advanceUntilIdle()

        assertEquals(CoconutThemeMode.MONOCHROME_CONSOLE, fakePrefs.state.value.themeMode)
        assertEquals(TelemetryRefreshInterval.SECONDS_5, fakePrefs.state.value.refreshInterval)
        assertEquals("ASUS-ExpertBook-P1", fakePrefs.state.value.companionReferenceTag)

        vm.resetPreferences()
        advanceUntilIdle()

        assertEquals(CoconutThemeMode.TACTILE_DARK, fakePrefs.state.value.themeMode)
        assertEquals(TelemetryRefreshInterval.SECONDS_15, fakePrefs.state.value.refreshInterval)
        assertEquals("", fakePrefs.state.value.companionReferenceTag)
    }

    private class FakeDeviceIdentityStore(
        private val shouldFailGenerate: Boolean = false
    ) : DeviceIdentityStore {
        var storedIdentity: DeviceIdentitySummary? = null
        private var offerCounter = 0

        override suspend fun loadExistingIdentity(): DeviceIdentitySummary? = storedIdentity

        override suspend fun generateOrLoadIdentity(): DeviceIdentitySummary {
            if (shouldFailGenerate) {
                throw IllegalStateException("Simulated Keystore unavailable")
            }
            return storedIdentity ?: DeviceIdentitySummary(
                alias = DeviceIdentityStore.KEY_ALIAS,
                deviceId = "coconut-0123456789ab",
                algorithm = "EC P-256 (Fake)",
                fingerprintSha256 = "AA:BB:CC:DD:EE:FF:00:11",
                shortFingerprint = "AABB-CCDD-EEFF-0011",
                createdAtUtc = "2026-12-13T12:00:00Z"
            ).also { storedIdentity = it }
        }

        override suspend fun createPairingOffer(
            identity: DeviceIdentitySummary,
            ttlSeconds: Int
        ): PairingOffer {
            offerCounter += 1
            return PairingOffer(
                protocolVersion = 1,
                deviceId = identity.deviceId,
                verificationCode = String.format("%06d", 123450 + offerCounter),
                nonce = "nonce-$offerCounter",
                fingerprintSha256 = identity.fingerprintSha256,
                issuedAtUtc = "2026-12-13T12:00:00Z",
                expiresAtUtc = "2026-12-13T12:02:00Z",
                ttlSeconds = ttlSeconds,
                qrPayloadJson = """{"protocolVersion":1,"code":"123451","nonce":"nonce-$offerCounter"}"""
            )
        }

        override suspend fun signPayload(canonicalPayload: ByteArray): ByteArray = byteArrayOf(1, 2, 3, 4)

        override suspend fun verifySignature(canonicalPayload: ByteArray, signatureBytes: ByteArray): Boolean =
            signatureBytes.contentEquals(byteArrayOf(1, 2, 3, 4))

        override suspend fun revokeIdentity(): Boolean {
            val existed = storedIdentity != null
            storedIdentity = null
            return existed
        }

        override suspend fun isKeystoreAvailable(): Boolean = !shouldFailGenerate
    }

    private class FakeTelemetryProvider : TelemetryProvider {
        override suspend fun readSnapshot(): DeviceTelemetrySnapshot = DeviceTelemetrySnapshot(
            lastRefreshedUtc = "2026-12-13T12:00:00Z",
            deviceModel = "Test POCO M6 5G",
            androidVersionLabel = "Android 15 (API 35)"
        )
    }

    private class FakeDebuggingAuditProvider : DebuggingAuditProvider {
        override suspend fun inspectReadiness(): DebuggingReadinessSnapshot =
            DebuggingReadinessSnapshot(sampledAtUtc = "2026-12-13T12:00:00Z")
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
            state.value = state.value.copy(companionReferenceTag = tag.trim().take(64))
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

        override suspend fun saveTrustedWindowsPeer(peer: com.mark33.coconut.pairing.TrustedWindowsPeerRecord) {
            state.value = state.value.copy(
                trustedWindowsPeers = (state.value.trustedWindowsPeers.filterNot { it.deviceId == peer.deviceId } + peer)
            )
        }

        override suspend fun forgetTrustedWindowsPeer(deviceId: String) {
            state.value = state.value.copy(
                trustedWindowsPeers = state.value.trustedWindowsPeers.filterNot { it.deviceId == deviceId }
            )
        }

        override suspend fun clearTrustedWindowsPeers() {
            state.value = state.value.copy(trustedWindowsPeers = emptyList())
        }

        override suspend fun resetToDefaults() {
            state.value = CoconutPreferences()
        }
    }

    private class FakeSessionServiceController : SessionServiceController {
        private val _state = MutableStateFlow(PersistentSessionState())
        override val sessionState: StateFlow<PersistentSessionState> = _state.asStateFlow()
        var revokedStopCount: Int = 0

        override fun startSession() {
            _state.value = _state.value.copy(isServiceRunning = true)
        }

        override fun reconnectNow() {
            _state.value = _state.value.copy(isServiceRunning = true, retryAttempt = 0)
        }

        override fun disconnect(reason: String) {
            _state.value = _state.value.copy(isServiceRunning = false, lastStopReason = reason)
        }

        override fun stopOnIdentityRevoked() {
            revokedStopCount += 1
            _state.value = _state.value.copy(isServiceRunning = false)
        }
    }

    private class FakeBatteryOptimizationAuditProvider : BatteryOptimizationAuditProvider {
        override suspend fun inspectBatteryOptimization(): BatteryOptimizationSnapshot =
            BatteryOptimizationSnapshot(
                ignoringBatteryOptimizations = MetricReading.Available(true, "2026-12-13T12:00:00Z"),
                sampledAtUtc = "2026-12-13T12:00:00Z"
            )
    }

    private class FakeWakeOnLanDispatcher : WakeOnLanDispatcher {
        override suspend fun sendMagicPacket(
            profile: WakeTargetProfile,
            isWifiConnected: Boolean
        ): WakeBroadcastResult = WakeBroadcastResult.Blocked("Not exercised in pairing test")
    }

    private class FakeScopedFileRepository : ScopedFileRepository {
        override suspend fun persistTreePermission(treeUriString: String): GrantedFolderInfo =
            GrantedFolderInfo(treeUriString, "Stub", "2026-12-13T12:00:00Z")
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
