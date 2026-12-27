package com.mark33.coconut.app

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mark33.coconut.connection.BatteryOptimizationAuditProvider
import com.mark33.coconut.connection.BatteryOptimizationSnapshot
import com.mark33.coconut.connection.CompanionConnectionState
import com.mark33.coconut.connection.DebuggingAuditProvider
import com.mark33.coconut.connection.DebuggingReadinessSnapshot
import com.mark33.coconut.connection.FallbackEnvelopeKind
import com.mark33.coconut.connection.MediaProjectionController
import com.mark33.coconut.connection.MediaProjectionLifecycleEvent
import com.mark33.coconut.connection.MediaProjectionLiveMetrics
import com.mark33.coconut.connection.NoOpMediaProjectionController
import com.mark33.coconut.connection.PersistentSessionState
import com.mark33.coconut.connection.PreferredScreenTransport
import com.mark33.coconut.connection.ProtocolV1EnvelopeSigner
import com.mark33.coconut.connection.ScreenCommandAction
import com.mark33.coconut.connection.ScreenFallbackProtocolSigner
import com.mark33.coconut.connection.ScreenSessionState
import com.mark33.coconut.connection.ScreenSessionStateMachine
import com.mark33.coconut.connection.SessionServiceController
import com.mark33.coconut.connection.SignedScreenFallbackEnvelope
import com.mark33.coconut.connection.SignedScreenRequest
import com.mark33.coconut.core.CapabilityItem
import com.mark33.coconut.core.CapabilityRegistry
import com.mark33.coconut.core.CoconutPreferences
import com.mark33.coconut.core.CoconutThemeMode
import com.mark33.coconut.core.PreferencesRepository
import com.mark33.coconut.core.TelemetryRefreshInterval
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.dashboard.TelemetryProvider
import com.mark33.coconut.diagnostics.DeviceQaChecklist
import com.mark33.coconut.diagnostics.DiagnosticEvent
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import com.mark33.coconut.diagnostics.ReadinessAuditBuilder
import com.mark33.coconut.diagnostics.ReadinessCheckItem
import com.mark33.coconut.files.BreadcrumbEntry
import com.mark33.coconut.files.FileAndTelemetryProtocolSigner
import com.mark33.coconut.files.FileTransferIntegrity
import com.mark33.coconut.files.GrantedFolderInfo
import com.mark33.coconut.files.ScopedDocumentItem
import com.mark33.coconut.files.ScopedFileRepository
import com.mark33.coconut.files.ScopedFilesUiState
import com.mark33.coconut.files.SignedFileOrTelemetryEnvelope
import com.mark33.coconut.files.StagedTransferOffer
import com.mark33.coconut.media.CaptureMediaRepository
import com.mark33.coconut.media.CaptureMode
import com.mark33.coconut.media.CaptureProtocolSigner
import com.mark33.coconut.media.CaptureSessionPhase
import com.mark33.coconut.media.CaptureSessionState
import com.mark33.coconut.media.CaptureSessionStateMachine
import com.mark33.coconut.media.CapturedMediaAsset
import com.mark33.coconut.media.FinalizedCaptureFile
import com.mark33.coconut.pairing.DeviceIdentityStore
import com.mark33.coconut.pairing.PairingChallenge
import com.mark33.coconut.pairing.PairingChallengeValidator
import com.mark33.coconut.pairing.PairingChallengeValidationResult
import com.mark33.coconut.pairing.PairingConfirm
import com.mark33.coconut.pairing.PairingOfferValidationResult
import com.mark33.coconut.pairing.SignedPairingResponse
import com.mark33.coconut.pairing.TrustedWindowsPeerRecord
import com.mark33.coconut.pairing.TrustedWindowsPeerRecordValidator
import com.mark33.coconut.pairing.WindowsPeerIdentity
import com.mark33.coconut.pairing.WindowsPairingProofValidationResult
import com.mark33.coconut.pairing.WindowsPairingProofValidator
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.security.SecureRandom
import java.util.UUID
import com.mark33.coconut.pairing.QrMatrix
import com.mark33.coconut.pairing.QrMatrixGenerator
import com.mark33.coconut.pairing.SetupStatus
import com.mark33.coconut.permissions.PermissionAuditItem
import com.mark33.coconut.permissions.PermissionAuditRegistry
import com.mark33.coconut.remotecontrol.AllowlistValidationResult
import com.mark33.coconut.remotecontrol.AllowlistValidator
import com.mark33.coconut.remotecontrol.AllowlistedAppCategory
import com.mark33.coconut.remotecontrol.AllowlistedAppEntry
import com.mark33.coconut.remotecontrol.PcControlAction
import com.mark33.coconut.remotecontrol.PcControlProtocolSigner
import com.mark33.coconut.remotecontrol.SignedPcControlRequest
import com.mark33.coconut.remotecontrol.WakeBroadcastResult
import com.mark33.coconut.remotecontrol.WakeOnLanDispatcher
import com.mark33.coconut.remotecontrol.WakeOnLanMagicPacket
import com.mark33.coconut.remotecontrol.WakeTargetProfile
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.release.AndroidDistributionUrlVerifier
import com.mark33.coconut.release.ApkReleaseSnapshot
import com.mark33.coconut.release.ClassHubDistributionSpec
import com.mark33.coconut.release.ClassHubReleaseGateEvaluator
import com.mark33.coconut.release.DistributionUrlCheckState
import com.mark33.coconut.release.DistributionUrlVerifier
import com.mark33.coconut.release.NoOpReleaseArtifactInspector
import com.mark33.coconut.release.ReleaseArtifactInspector
import com.mark33.coconut.multidevice.DeviceRole
import com.mark33.coconut.multidevice.LocalTargetAuditReader
import com.mark33.coconut.multidevice.LocalTargetAuditSnapshot
import com.mark33.coconut.multidevice.MultiDeviceCapabilityCoordinator
import com.mark33.coconut.multidevice.NoOpLocalTargetAuditReader
import com.mark33.coconut.multidevice.NoOpTargetHostServiceController
import com.mark33.coconut.multidevice.TargetCapabilitySnapshot
import com.mark33.coconut.multidevice.TargetEvaluationContext
import com.mark33.coconut.multidevice.TargetHostCoordinator
import com.mark33.coconut.multidevice.TargetHostRuntimeState
import com.mark33.coconut.multidevice.TargetHostServiceController
import com.mark33.coconut.multidevice.TargetHostStartCheck
import com.mark33.coconut.multidevice.TargetPlatform
import com.mark33.coconut.multidevice.TargetScopeRegistry
import com.mark33.coconut.release.ReleaseGateEvaluation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class CoconutUiState(
    val setupStatus: SetupStatus = SetupStatus.NotPaired,
    val connectionState: CompanionConnectionState = CompanionConnectionState.Disconnected(),
    val persistentSession: PersistentSessionState = PersistentSessionState(),
    val batteryOptimization: BatteryOptimizationSnapshot = BatteryOptimizationSnapshot(),
    val telemetry: DeviceTelemetrySnapshot = DeviceTelemetrySnapshot(),
    val debuggingReadiness: DebuggingReadinessSnapshot = DebuggingReadinessSnapshot(),
    val preferredScreenTransport: PreferredScreenTransport = PreferredScreenTransport.USB_ADB,
    val screenSessionState: ScreenSessionState = ScreenSessionState.Idle(),
    val mediaProjectionMetrics: MediaProjectionLiveMetrics = MediaProjectionLiveMetrics(),
    val lastSignedScreenRequest: SignedScreenRequest? = null,
    val lastSignedFallbackEnvelope: SignedScreenFallbackEnvelope? = null,
    val lastSignedPcControlRequest: SignedPcControlRequest? = null,
    val lastSignedTelemetryOrFileEnvelope: SignedFileOrTelemetryEnvelope? = null,
    val telemetrySignError: String? = null,
    val scopedFiles: ScopedFilesUiState = ScopedFilesUiState(),
    val captureSession: CaptureSessionState = CaptureSessionState(),
    val wakeBroadcastResult: WakeBroadcastResult = WakeBroadcastResult.Idle,
    val pcControlError: String? = null,
    val capabilities: List<CapabilityItem> = emptyList(),
    val readinessChecks: List<ReadinessCheckItem> = emptyList(),
    val permissionAudit: List<PermissionAuditItem> = PermissionAuditRegistry.currentAudit(),
    val activeQrMatrix: QrMatrix? = null,
    val signedPairingResponse: SignedPairingResponse? = null,
    val windowsProofChallenge: PairingChallenge? = null,
    val windowsProofChallengeQr: QrMatrix? = null,
    val pendingWindowsProofOffer: PairingOfferValidationResult.Valid? = null,
    val windowsTrustError: String? = null,
    val trustedWindowsPeers: List<TrustedWindowsPeerRecord> = emptyList(),
    val isBusy: Boolean = false,
    val isRefreshingTelemetry: Boolean = false,
    val keystoreAvailable: Boolean = true,
    val lastSelfCheckUtc: String? = null,
    val releaseArtifact: ApkReleaseSnapshot = ApkReleaseSnapshot(),
    val releaseGates: List<ReleaseGateEvaluation> = emptyList(),
    val distributionUrlCheck: DistributionUrlCheckState = DistributionUrlCheckState.Idle,
    val multiDeviceSnapshot: TargetCapabilitySnapshot = MultiDeviceCapabilityCoordinator().evaluate(
        targetPlatform = TargetPlatform.WINDOWS,
        context = TargetEvaluationContext()
    ),
    val targetHostState: TargetHostRuntimeState = TargetHostRuntimeState(),
    val localTargetAudit: LocalTargetAuditSnapshot = LocalTargetAuditSnapshot()
)

private val WINDOWS_DEVICE_ID = Regex("^windows-[a-f0-9]{12}$")
private val REQUEST_ID = Regex("^[A-Za-z0-9_-]{12,64}$")
private const val WINDOWS_PROOF_TTL_SECONDS = 30L
private const val MAX_CLOCK_SKEW_SECONDS = 5L

class CoconutViewModel(
    private val identityStore: DeviceIdentityStore,
    private val telemetryProvider: TelemetryProvider,
    private val debuggingAuditProvider: DebuggingAuditProvider,
    private val preferencesRepository: PreferencesRepository,
    private val diagnostics: DiagnosticsRecorder,
    private val sessionController: SessionServiceController,
    private val batteryOptimizationProvider: BatteryOptimizationAuditProvider,
    private val wakeOnLanDispatcher: WakeOnLanDispatcher,
    private val scopedFileRepository: ScopedFileRepository,
    private val captureMediaRepository: CaptureMediaRepository,
    private val mediaProjectionController: MediaProjectionController = NoOpMediaProjectionController(),
    private val releaseArtifactInspector: ReleaseArtifactInspector = NoOpReleaseArtifactInspector(),
    private val distributionUrlVerifier: DistributionUrlVerifier = AndroidDistributionUrlVerifier(),
    private val targetHostCoordinator: TargetHostCoordinator = TargetHostCoordinator(diagnostics),
    private val targetHostController: TargetHostServiceController = NoOpTargetHostServiceController(targetHostCoordinator),
    private val localTargetAuditReader: LocalTargetAuditReader = NoOpLocalTargetAuditReader(),
    private val protocolSigner: ProtocolV1EnvelopeSigner = ProtocolV1EnvelopeSigner(identityStore),
    private val fallbackProtocolSigner: ScreenFallbackProtocolSigner = ScreenFallbackProtocolSigner(identityStore),
    private val pcControlSigner: PcControlProtocolSigner = PcControlProtocolSigner(identityStore),
    private val fileTelemetrySigner: FileAndTelemetryProtocolSigner = FileAndTelemetryProtocolSigner(identityStore),
    private val captureProtocolSigner: CaptureProtocolSigner = CaptureProtocolSigner(identityStore),
    private val screenStateMachine: ScreenSessionStateMachine = ScreenSessionStateMachine(),
    private val captureStateMachine: CaptureSessionStateMachine = CaptureSessionStateMachine(),
    private val multiDeviceCoordinator: MultiDeviceCapabilityCoordinator = MultiDeviceCapabilityCoordinator(),
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val tickDelayMs: Long = 1_000L,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CoconutUiState(
            persistentSession = sessionController.sessionState.value,
            mediaProjectionMetrics = mediaProjectionController.metrics.value,
            targetHostState = targetHostController.hostState.value
        )
    )
    val uiState: StateFlow<CoconutUiState> = _uiState.asStateFlow()

    val preferences: StateFlow<CoconutPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = CoconutPreferences()
        )

    private var latestPreferences: CoconutPreferences = CoconutPreferences()

    val diagnosticEvents: StateFlow<List<DiagnosticEvent>> = diagnostics.events

    private var offerCountdownJob: Job? = null
    private val signedPairingChallengeIds = mutableSetOf<String>()
    private val consumedWindowsProofRequestIds = ConcurrentHashMap.newKeySet<String>()
    private var lastObservedTargetRevocationSignal: Int = targetHostController.hostState.value.revocationSignalCount

    init {
        observePreferences()
        observePersistentSession()
        observeMediaProjection()
        observeTargetHost()
        initializeState()
    }

    private fun observeTargetHost() {
        viewModelScope.launch {
            targetHostController.hostState.collect { hostState ->
                if (hostState.revocationSignalCount > lastObservedTargetRevocationSignal) {
                    lastObservedTargetRevocationSignal = hostState.revocationSignalCount
                    preferencesRepository.saveTargetAllowedScopes(emptySet())
                }
                updateDerivedState { it.copy(targetHostState = hostState) }
            }
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                latestPreferences = prefs
                updateDerivedState { state ->
                    state.copy(trustedWindowsPeers = prefs.trustedWindowsPeers)
                }
            }
        }
    }

    private fun observePersistentSession() {
        viewModelScope.launch {
            sessionController.sessionState.collect { session ->
                updateDerivedState { it.copy(persistentSession = session) }
            }
        }
    }

    private fun observeMediaProjection() {
        viewModelScope.launch {
            mediaProjectionController.metrics.collect { liveMetrics ->
                val nextScreenState = if (liveMetrics.isActive) {
                    if (screenStateMachine.currentState is ScreenSessionState.MediaProjectionActive) {
                        screenStateMachine.onMediaProjectionMetricsUpdated(
                            width = liveMetrics.width,
                            height = liveMetrics.height,
                            frameCount = liveMetrics.frameCount,
                            sampledFps = liveMetrics.sampledFps,
                            elapsedSeconds = liveMetrics.elapsedSeconds
                        )
                    } else {
                        screenStateMachine.onMediaProjectionConsentGranted(
                            width = liveMetrics.width,
                            height = liveMetrics.height,
                            startedAtUtc = liveMetrics.startedAtUtc ?: nowUtcProvider()
                        )
                    }
                } else {
                    screenStateMachine.currentState
                }
                updateDerivedState {
                    it.copy(
                        mediaProjectionMetrics = liveMetrics,
                        screenSessionState = nextScreenState
                    )
                }
            }
        }

        viewModelScope.launch {
            mediaProjectionController.events.collect { event ->
                val nextState = when (event) {
                    is MediaProjectionLifecycleEvent.Started -> screenStateMachine.onMediaProjectionConsentGranted(
                        width = event.width,
                        height = event.height,
                        startedAtUtc = event.startedAtUtc
                    )
                    is MediaProjectionLifecycleEvent.Stopped -> screenStateMachine.onMediaProjectionStopped(
                        reason = event.reason,
                        revokedBySystem = event.revokedBySystem,
                        totalFramesCaptured = event.totalFramesCaptured,
                        stoppedAtUtc = event.stoppedAtUtc
                    )
                    is MediaProjectionLifecycleEvent.StartFailed -> {
                        val err = diagnostics.toMark33Error(
                            code = event.code,
                            component = "screen.projection",
                            userMessage = event.message,
                            diagnosticDetail = event.detail,
                            retryable = true,
                            requiredAction = "Grant fresh Android screen capture consent or use ADB Degraded Recovery commands."
                        )
                        screenStateMachine.onMediaProjectionStartFailed(err)
                    }
                }
                updateDerivedState { it.copy(screenSessionState = nextState) }
            }
        }
    }

    private fun initializeState() {
        viewModelScope.launch {
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "app.bootstrap",
                message = "Coconut initialized in strict local-first mode (Firebase disabled)."
            )
            val ksAvailable = identityStore.isKeystoreAvailable()
            val existingIdentity = try {
                if (ksAvailable) identityStore.loadExistingIdentity() else null
            } catch (e: Exception) {
                val err = diagnostics.toMark33Error(
                    code = "KEYSTORE_LOAD_FAILED",
                    component = "pairing.keystore",
                    userMessage = "Could not inspect Android Keystore identity.",
                    diagnosticDetail = e.message ?: e.javaClass.simpleName,
                    retryable = true,
                    requiredAction = "Run diagnostics self-check or regenerate the local identity."
                )
                updateDerivedState {
                    it.copy(
                        keystoreAvailable = ksAvailable,
                        setupStatus = SetupStatus.Error(err)
                    )
                }
                null
            }

            val initialSetup = when {
                _uiState.value.setupStatus is SetupStatus.Error -> _uiState.value.setupStatus
                existingIdentity != null -> SetupStatus.IdentityReadyAwaitingPeer(existingIdentity)
                else -> SetupStatus.NotPaired
            }

            updateDerivedState {
                it.copy(
                    keystoreAvailable = ksAvailable,
                    setupStatus = initialSetup,
                    lastSelfCheckUtc = nowUtcProvider()
                )
            }
            refreshTelemetry(logEvent = false)
            refreshDebuggingReadiness(logEvent = false)
            refreshBatteryOptimization(logEvent = false)
            refreshCapturedMediaVault()
            refreshReleaseArtifactInspection()
            refreshLocalTargetAudit(logEvent = false)
        }
    }

    fun refreshTelemetry(logEvent: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingTelemetry = true) }
            try {
                val snapshot = telemetryProvider.readSnapshot()
                updateDerivedState {
                    it.copy(
                        telemetry = snapshot,
                        isRefreshingTelemetry = false
                    )
                }
                if (logEvent) {
                    diagnostics.record(
                        severity = DiagnosticSeverity.INFO,
                        component = "dashboard.telemetry",
                        message = "Refreshed on-device hardware telemetry snapshot."
                    )
                }
            } catch (e: Exception) {
                diagnostics.record(
                    severity = DiagnosticSeverity.ERROR,
                    component = "dashboard.telemetry",
                    message = "Telemetry refresh failed: ${e.javaClass.simpleName}",
                    repairHint = "Retry manual refresh; check device system service availability."
                )
                _uiState.update { it.copy(isRefreshingTelemetry = false) }
            }
        }
    }

    fun generateIdentity() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val identity = identityStore.generateOrLoadIdentity()
                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "pairing.keystore",
                    message = "AndroidKeyStore EC P-256 identity ready (${identity.shortFingerprint})."
                )
                updateDerivedState {
                    it.copy(
                        setupStatus = SetupStatus.IdentityReadyAwaitingPeer(identity),
                        keystoreAvailable = true,
                        isBusy = false
                    )
                }
            } catch (e: Exception) {
                val err = diagnostics.toMark33Error(
                    code = "KEYSTORE_GEN_FAILED",
                    component = "pairing.keystore",
                    userMessage = "Unable to generate device identity in Android Keystore.",
                    diagnosticDetail = e.message ?: e.javaClass.simpleName,
                    retryable = true,
                    requiredAction = "Ensure device security provider is healthy and try again."
                )
                updateDerivedState {
                    it.copy(
                        setupStatus = SetupStatus.Error(err),
                        isBusy = false
                    )
                }
            }
        }
    }

    fun startPairingOffer(ttlSeconds: Int = DeviceIdentityStore.DEFAULT_OFFER_TTL_SECONDS) {
        offerCountdownJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val identity = identityStore.generateOrLoadIdentity()
                val offer = identityStore.createPairingOffer(identity, ttlSeconds)
                val qrMatrix = withContext(defaultDispatcher) {
                    QrMatrixGenerator.encode(offer.qrPayloadJson)
                }

                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "pairing.offer",
                    message = "Created ${ttlSeconds}s MARK 33 v1 pairing offer for ${identity.deviceId}. Waiting for Windows companion."
                )

                updateDerivedState {
                    it.copy(
                        setupStatus = SetupStatus.PairingOfferActive(
                            identity = identity,
                            offer = offer,
                            secondsRemaining = ttlSeconds
                        ),
                        activeQrMatrix = qrMatrix,
                        isBusy = false
                    )
                }

                offerCountdownJob = viewModelScope.launch {
                    var remaining = ttlSeconds
                    while (remaining > 0) {
                        delay(tickDelayMs)
                        remaining -= 1
                        if (remaining > 0) {
                            updateDerivedState { state ->
                                val active = state.setupStatus as? SetupStatus.PairingOfferActive
                                if (active != null && active.offer.nonce == offer.nonce) {
                                    state.copy(
                                        setupStatus = active.copy(secondsRemaining = remaining)
                                    )
                                } else {
                                    state
                                }
                            }
                        } else {
                            diagnostics.record(
                                severity = DiagnosticSeverity.WARNING,
                                component = "pairing.offer",
                                message = "Pairing offer expired before Windows MARK 33 Companion connected.",
                                repairHint = "Generate a fresh 120-second pairing code when the Windows companion is ready."
                            )
                            updateDerivedState { state ->
                                state.copy(
                                    setupStatus = SetupStatus.OfferExpired(
                                        identity = identity,
                                        expiredAtUtc = nowUtcProvider()
                                    ),
                                    activeQrMatrix = null
                                )
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                val err = diagnostics.toMark33Error(
                    code = "PAIRING_OFFER_FAILED",
                    component = "pairing.offer",
                    userMessage = "Failed to generate pairing offer.",
                    diagnosticDetail = e.message ?: e.javaClass.simpleName,
                    retryable = true,
                    requiredAction = "Retry generating the pairing code or inspect Diagnostics."
                )
                updateDerivedState {
                    it.copy(
                        setupStatus = SetupStatus.Error(err),
                        activeQrMatrix = null,
                        isBusy = false
                    )
                }
            }
        }
    }

    fun cancelPairingOffer() {
        offerCountdownJob?.cancel()
        offerCountdownJob = null
        val current = _uiState.value.setupStatus
        val identity = when (current) {
            is SetupStatus.PairingOfferActive -> current.identity
            is SetupStatus.OfferExpired -> current.identity
            is SetupStatus.IdentityReadyAwaitingPeer -> current.identity
            else -> null
        }
        diagnostics.record(
            severity = DiagnosticSeverity.INFO,
            component = "pairing.offer",
            message = "Cancelled active local pairing offer."
        )
        updateDerivedState {
            it.copy(
                setupStatus = if (identity != null) {
                    SetupStatus.IdentityReadyAwaitingPeer(identity)
                } else {
                    SetupStatus.NotPaired
                },
                activeQrMatrix = null
            )
        }
    }


    fun signPairingChallenge(challenge: PairingChallenge) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, signedPairingResponse = null) }
            try {
                val identity = identityStore.loadExistingIdentity()
                    ?: identityStore.generateOrLoadIdentity()
                val challengeJson = Json.encodeToString(challenge)
                val validation = PairingChallengeValidator(
                    nowProvider = { Instant.parse(nowUtcProvider()) }
                ).validate(challengeJson, identity.deviceId)
                if (validation !is PairingChallengeValidationResult.Valid) {
                    val reason = (validation as? PairingChallengeValidationResult.Invalid)?.message
                        ?: "Pairing challenge validation failed."
                    throw IllegalArgumentException(reason)
                }
                if (!signedPairingChallengeIds.add(challenge.requestId)) {
                    throw IllegalStateException("This one-time pairing challenge has already been signed in this app session.")
                }

                val canonicalPayload = listOf(
                    challenge.requestId,
                    challenge.deviceId,
                    challenge.nonce,
                    challenge.issuedAtUtc
                ).joinToString("|").toByteArray(StandardCharsets.UTF_8)
                val signatureBytes = identityStore.signPayload(canonicalPayload)
                require(signatureBytes.isNotEmpty() && signatureBytes.size <= 512) {
                    "The Android Keystore returned an invalid ECDSA signature."
                }

                val confirm = PairingConfirm(
                    requestId = challenge.requestId,
                    deviceId = identity.deviceId,
                    challengeNonce = challenge.nonce,
                    signature = Base64.getEncoder().encodeToString(signatureBytes),
                    verifiedAtUtc = nowUtcProvider()
                )
                val responseJson = Json.encodeToString(confirm)
                val qrMatrix = withContext(defaultDispatcher) {
                    QrMatrixGenerator.encode(responseJson)
                }
                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "pairing.challenge",
                    message = "Signed one-time Windows pairing challenge with Android Keystore for ${identity.deviceId}.",
                    repairHint = "Copy or show the signed response only to the Windows Companion that issued this challenge."
                )
                updateDerivedState {
                    it.copy(
                        signedPairingResponse = SignedPairingResponse(
                            confirm = confirm,
                            payloadJson = responseJson,
                            qrMatrix = qrMatrix
                        ),
                        isBusy = false
                    )
                }
            } catch (e: Exception) {
                diagnostics.record(
                    severity = DiagnosticSeverity.ERROR,
                    component = "pairing.challenge",
                    message = "Android challenge signing failed: ${e.javaClass.simpleName}.",
                    repairHint = "Only sign a fresh challenge addressed to this device; regenerate the offer if the challenge expired."
                )
                updateDerivedState { it.copy(signedPairingResponse = null, isBusy = false) }
            }
        }
    }

    fun clearSignedPairingResponse() {
        updateDerivedState { it.copy(signedPairingResponse = null) }
    }

    fun createWindowsProofChallenge(offer: PairingOfferValidationResult.Valid) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    windowsProofChallenge = null,
                    windowsProofChallengeQr = null,
                    pendingWindowsProofOffer = offer,
                    windowsTrustError = null
                )
            }
            try {
                val windowsDeviceId = offer.envelope.deviceId
                require(WINDOWS_DEVICE_ID.matches(windowsDeviceId)) {
                    "A validated Windows identity is required before creating a reciprocal proof challenge."
                }
                require(offer.expiresAt.isAfter(Instant.parse(nowUtcProvider()))) {
                    "The Windows pairing offer has expired. Scan a fresh offer before creating the proof challenge."
                }
                val nonceBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
                val challenge = PairingChallenge(
                    requestId = UUID.randomUUID().toString().replace("-", ""),
                    deviceId = windowsDeviceId,
                    nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes),
                    issuedAtUtc = nowUtcProvider()
                )
                val challengeJson = Json.encodeToString(challenge)
                val qrMatrix = withContext(defaultDispatcher) {
                    QrMatrixGenerator.encode(challengeJson)
                }
                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "pairing.windows_proof",
                    message = "Created a one-time 30-second proof challenge for validated Windows identity $windowsDeviceId.",
                    repairHint = "Transfer the QR/JSON only to the intended Windows Companion. Verify its signed response before approving local trust."
                )
                updateDerivedState {
                    it.copy(
                        windowsProofChallenge = challenge,
                        windowsProofChallengeQr = qrMatrix,
                        pendingWindowsProofOffer = offer,
                        windowsTrustError = null,
                        isBusy = false
                    )
                }
            } catch (e: Exception) {
                diagnostics.record(
                    severity = DiagnosticSeverity.ERROR,
                    component = "pairing.windows_proof",
                    message = "Could not create reciprocal Windows proof challenge: ${e.javaClass.simpleName}.",
                    repairHint = "Scan a valid Windows identity QR first, compare the six-digit code, and create a fresh challenge."
                )
                updateDerivedState {
                    it.copy(
                        windowsProofChallenge = null,
                        windowsProofChallengeQr = null,
                        pendingWindowsProofOffer = null,
                        windowsTrustError = e.message ?: "The reciprocal Windows proof challenge could not be created.",
                        isBusy = false
                    )
                }
            }
        }
    }

    fun clearWindowsProofChallenge() {
        updateDerivedState {
            it.copy(
                windowsProofChallenge = null,
                windowsProofChallengeQr = null,
                pendingWindowsProofOffer = null,
                windowsTrustError = null
            )
        }
    }

    fun trustWindowsPeer(proof: WindowsPairingProofValidationResult.Valid) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, windowsTrustError = null) }
            var consumedRequestId: String? = null
            try {
                val peer = proof.peer
                require(REQUEST_ID.matches(peer.proofRequestId)) {
                    "The reciprocal Windows proof request ID is invalid."
                }
                require(!consumedWindowsProofRequestIds.contains(peer.proofRequestId)) {
                    "This one-time Windows proof has already been consumed. Generate a fresh challenge."
                }
                val now = Instant.parse(nowUtcProvider())
                val pendingChallenge = _uiState.value.windowsProofChallenge
                    ?: throw IllegalStateException("The one-time Windows proof challenge is no longer active.")
                val pendingOffer = _uiState.value.pendingWindowsProofOffer
                    ?: throw IllegalStateException("The validated Windows pairing offer is no longer active.")
                require(pendingChallenge.requestId == peer.proofRequestId &&
                    pendingChallenge.issuedAtUtc == peer.proofIssuedAtUtc &&
                    pendingChallenge.deviceId == peer.deviceId
                ) {
                    "The verified proof does not match the active one-time challenge."
                }
                require(pendingOffer.expiresAt.isAfter(now) &&
                    pendingOffer.envelope.deviceId == peer.deviceId &&
                    pendingOffer.envelope.deviceModel == peer.deviceModel &&
                    pendingOffer.envelope.fingerprintSha256.equals(peer.fingerprintSha256, ignoreCase = true) &&
                    pendingOffer.envelope.publicKeySpkiB64 == peer.publicKeySpkiB64
                ) {
                    "The verified proof does not match the active, unexpired Windows QR identity."
                }
                val proofPayload = Json.encodeToString(proof.confirm)
                val revalidated = WindowsPairingProofValidator(nowProvider = { now }).validate(
                    proofPayload,
                    pendingChallenge,
                    pendingOffer
                )
                require(revalidated is WindowsPairingProofValidationResult.Valid &&
                    revalidated.peer == peer &&
                    revalidated.confirm == proof.confirm &&
                    revalidated.verifiedAt == proof.verifiedAt
                ) {
                    "The Windows signature is not valid for the active challenge and validated offer."
                }
                val proofIssuedAt = Instant.parse(peer.proofIssuedAtUtc)
                val proofAge = Duration.between(proofIssuedAt, now)
                require(!proofIssuedAt.isAfter(now.plusSeconds(MAX_CLOCK_SKEW_SECONDS)) &&
                    proofAge <= Duration.ofSeconds(WINDOWS_PROOF_TTL_SECONDS) &&
                    proofAge >= Duration.ofSeconds(-MAX_CLOCK_SKEW_SECONDS)
                ) {
                    "The Windows identity proof expired before local trust approval. Generate a fresh challenge and proof."
                }
                require(consumedWindowsProofRequestIds.add(peer.proofRequestId)) {
                    "This one-time Windows proof has already been consumed. Generate a fresh challenge."
                }
                consumedRequestId = peer.proofRequestId
                val establishedAt = now.toString()
                val record = TrustedWindowsPeerRecord(
                    deviceId = peer.deviceId,
                    deviceModel = peer.deviceModel,
                    fingerprintSha256 = peer.fingerprintSha256,
                    publicKeySpkiB64 = peer.publicKeySpkiB64,
                    trustedAtUtc = establishedAt,
                    lastVerifiedAtUtc = establishedAt,
                    capabilities = emptyList()
                )
                require(TrustedWindowsPeerRecordValidator.isValid(record)) {
                    "The verified Windows identity record is invalid."
                }
                preferencesRepository.saveTrustedWindowsPeer(record)
                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "pairing.windows_trust",
                    message = "Owner explicitly approved and saved Windows public identity ${peer.deviceId} with zero capabilities.",
                    repairHint = "This local trust record does not create a network connection or grant remote actions. Forget it from Pairing to remove local trust."
                )
                updateDerivedState {
                    it.copy(
                        windowsProofChallenge = null,
                        windowsProofChallengeQr = null,
                        pendingWindowsProofOffer = null,
                        windowsTrustError = null,
                        trustedWindowsPeers = it.trustedWindowsPeers.filterNot { trusted -> trusted.deviceId == peer.deviceId } + record,
                        isBusy = false
                    )
                }
            } catch (e: Exception) {
                consumedRequestId?.let(consumedWindowsProofRequestIds::remove)
                diagnostics.record(
                    severity = DiagnosticSeverity.ERROR,
                    component = "pairing.windows_trust",
                    message = "Could not save Windows public identity: ${e.javaClass.simpleName}.",
                    repairHint = "Review the peer fingerprint and retry while the one-time proof is still fresh."
                )
                updateDerivedState {
                    it.copy(
                        windowsTrustError = e.message ?: "The Windows public identity could not be saved.",
                        isBusy = false
                    )
                }
            }
        }
    }

    fun forgetWindowsPeer(deviceId: String) {
        viewModelScope.launch {
            try {
                preferencesRepository.forgetTrustedWindowsPeer(deviceId)
                updateDerivedState {
                    it.copy(
                        trustedWindowsPeers = it.trustedWindowsPeers.filterNot { peer -> peer.deviceId == deviceId },
                        windowsTrustError = null
                    )
                }
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "pairing.windows_trust",
                    message = "Forgot local Windows peer identity $deviceId. This action does not send a remote revocation notice.",
                    repairHint = "A new reciprocal proof is required before this device can be trusted locally again."
                )
            } catch (e: Exception) {
                diagnostics.record(
                    severity = DiagnosticSeverity.ERROR,
                    component = "pairing.windows_trust",
                    message = "Could not forget local Windows peer identity: ${e.javaClass.simpleName}."
                )
                updateDerivedState {
                    it.copy(windowsTrustError = e.message ?: "Could not forget the local Windows identity.")
                }
            }
        }
    }

    fun revokeIdentity() {
        offerCountdownJob?.cancel()
        offerCountdownJob = null
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                sessionController.stopOnIdentityRevoked()
                mediaProjectionController.stopProjection("Stopped: local device identity revoked")
                targetHostController.stopOnRevocation("Stopped: local Android Keystore identity revoked")
                preferencesRepository.saveTargetAllowedScopes(emptySet())
                preferencesRepository.clearTrustedWindowsPeers()
                identityStore.revokeIdentity()
                signedPairingChallengeIds.clear()
                consumedWindowsProofRequestIds.clear()
                val revokedAt = nowUtcProvider()
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "pairing.revoke",
                    message = "Deleted AndroidKeyStore identity alias and cleared active pairing state.",
                    repairHint = "Generate a new device identity whenever you are ready to pair again."
                )
                updateDerivedState {
                    it.copy(
                        setupStatus = SetupStatus.Revoked(revokedAtUtc = revokedAt),
                        connectionState = CompanionConnectionState.Disconnected(
                            reason = "Local identity revoked. Windows MARK 33 Companion is disconnected.",
                            checkedAtUtc = revokedAt
                        ),
                        activeQrMatrix = null,
                        signedPairingResponse = null,
                        windowsProofChallenge = null,
                        windowsProofChallengeQr = null,
                        pendingWindowsProofOffer = null,
                        windowsTrustError = null,
                        trustedWindowsPeers = emptyList(),
                        lastSignedScreenRequest = null,
                        lastSignedFallbackEnvelope = null,
                        lastSignedPcControlRequest = null,
                        lastSignedTelemetryOrFileEnvelope = null,
                        telemetrySignError = null,
                        scopedFiles = it.scopedFiles.copy(stagedOffer = null),
                        captureSession = it.captureSession.copy(lastSignedCaptureEnvelope = null),
                        screenSessionState = screenStateMachine.resetToIdle(),
                        isBusy = false
                    )
                }
            } catch (e: Exception) {
                val err = diagnostics.toMark33Error(
                    code = "KEYSTORE_REVOKE_FAILED",
                    component = "pairing.revoke",
                    userMessage = "Failed to delete Android Keystore identity.",
                    diagnosticDetail = e.message ?: e.javaClass.simpleName,
                    retryable = true,
                    requiredAction = "Retry revocation or inspect Android Keystore diagnostics."
                )
                updateDerivedState {
                    it.copy(
                        setupStatus = SetupStatus.Error(err),
                        isBusy = false
                    )
                }
            }
        }
    }

    fun startPersistentSession() {
        sessionController.startSession()
    }

    fun reconnectPersistentSession() {
        sessionController.reconnectNow()
    }

    fun disconnectPersistentSession(reason: String = "Disconnected by owner") {
        sessionController.disconnect(reason)
    }

    fun refreshBatteryOptimization(logEvent: Boolean = true) {
        viewModelScope.launch {
            try {
                val audit = batteryOptimizationProvider.inspectBatteryOptimization()
                updateDerivedState { it.copy(batteryOptimization = audit) }
                if (logEvent) {
                    diagnostics.record(
                        severity = DiagnosticSeverity.INFO,
                        component = "session.battery_audit",
                        message = "Refreshed Android battery optimization status."
                    )
                }
            } catch (e: Exception) {
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "session.battery_audit",
                    message = "Battery optimization check failed: ${e.javaClass.simpleName}",
                    repairHint = "Inspect Battery Saver settings manually in Android App Info."
                )
            }
        }
    }

    fun runDiagnosticsSelfCheck() {
        viewModelScope.launch {
            val ksAvailable = identityStore.isKeystoreAvailable()
            val snapshot = telemetryProvider.readSnapshot()
            val debugAudit = debuggingAuditProvider.inspectReadiness()
            val batteryAudit = batteryOptimizationProvider.inspectBatteryOptimization()
            val checkedAt = nowUtcProvider()
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "diagnostics.audit",
                message = "Completed local readiness self-check (Keystore=${if (ksAvailable) "OK" else "Unavailable"})."
            )
            updateDerivedState {
                it.copy(
                    keystoreAvailable = ksAvailable,
                    telemetry = snapshot,
                    debuggingReadiness = debugAudit,
                    batteryOptimization = batteryAudit,
                    connectionState = CompanionConnectionState.Disconnected(
                        checkedAtUtc = checkedAt
                    ),
                    lastSelfCheckUtc = checkedAt
                )
            }
        }
    }

    fun refreshDebuggingReadiness(logEvent: Boolean = true) {
        viewModelScope.launch {
            try {
                val audit = debuggingAuditProvider.inspectReadiness()
                updateDerivedState { it.copy(debuggingReadiness = audit) }
                if (logEvent) {
                    diagnostics.record(
                        severity = DiagnosticSeverity.INFO,
                        component = "screen.audit",
                        message = "Refreshed USB and Wireless Debugging readiness flags."
                    )
                }
            } catch (e: Exception) {
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "screen.audit",
                    message = "Debugging readiness check failed: ${e.javaClass.simpleName}",
                    repairHint = "Inspect Developer Options manually in Android Settings."
                )
            }
        }
    }

    fun selectPreferredScreenTransport(transport: PreferredScreenTransport) {
        updateDerivedState { it.copy(preferredScreenTransport = transport) }
        diagnostics.record(
            severity = DiagnosticSeverity.INFO,
            component = "screen.transport",
            message = "Selected preferred screen transport: ${transport.displayLabel}."
        )
    }

    fun signScreenCommand(action: ScreenCommandAction) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val identity = identityStore.loadExistingIdentity()
                    ?: throw IllegalStateException("No AndroidKeyStore identity found. Complete Pairing Step 1 first.")
                val signed = protocolSigner.signScreenCommand(
                    identity = identity,
                    action = action,
                    preferredTransport = _uiState.value.preferredScreenTransport,
                    referenceTag = preferences.value.companionReferenceTag
                )
                val nextSessionState = screenStateMachine.recordSignedLocalDispatchBlocked(
                    signedRequest = signed
                )
                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "screen.protocol",
                    message = "Signed Protocol v1 ${action.messageType} (seq=#${signed.envelope.sequence}, verified=${signed.verifiedLocally}). Not dispatched: Windows companion disconnected.",
                    repairHint = "Connect Windows MARK 33 Companion in Phase 2–3 to dispatch signed requests."
                )
                updateDerivedState {
                    it.copy(
                        lastSignedScreenRequest = signed,
                        screenSessionState = nextSessionState,
                        isBusy = false
                    )
                }
            } catch (e: Exception) {
                val err = diagnostics.toMark33Error(
                    code = "SCREEN_SIGN_FAILED",
                    component = "screen.protocol",
                    userMessage = "Could not sign ${action.displayLabel} request.",
                    diagnosticDetail = e.message ?: e.javaClass.simpleName,
                    retryable = true,
                    requiredAction = "Generate an AndroidKeyStore identity in Pairing and retry."
                )
                val failureState = screenStateMachine.onScrcpyEngineFailure(err, isPreviewOnly = false)
                updateDerivedState {
                    it.copy(
                        screenSessionState = failureState,
                        isBusy = false
                    )
                }
            }
        }
    }

    fun inspectScrcpyFailoverStep() {
        val previewError = diagnostics.toMark33Error(
            code = "SCRCPY_HOST_UNAVAILABLE",
            component = "screen.failover.preview",
            userMessage = "Preview: Windows scrcpy host process unavailable or ADB disconnected.",
            diagnosticDetail = "Diagnostic failover step requested by owner (no live stream).",
            retryable = true,
            requiredAction = "After ${screenStateMachine.maxScrcpyRetries} retries, Coconut prompts for Android 14+ MediaProjection fallback consent."
        )
        val nextState = screenStateMachine.onScrcpyEngineFailure(previewError, isPreviewOnly = true)
        updateDerivedState { it.copy(screenSessionState = nextState) }
    }

    fun inspectConsentGatePreview() {
        diagnostics.record(
            severity = DiagnosticSeverity.INFO,
            component = "screen.failover.preview",
            message = "Preview: Entered Android 14+ MediaProjection consent-required gate (view-only fallback, no remote input)."
        )
        val nextState = screenStateMachine.requestMediaProjectionFallback(
            reason = "Preview: Primary scrcpy offline — fresh Android 14+ MediaProjection consent required.",
            isPreviewOnly = true
        )
        updateDerivedState { it.copy(screenSessionState = nextState) }
    }

    fun inspectDegradedRecoveryPreview() {
        diagnostics.record(
            severity = DiagnosticSeverity.WARNING,
            component = "screen.failover.preview",
            message = "Preview: MediaProjection consent not granted; degraded ADB recovery mode selected.",
            repairHint = "Degraded ADB recovery provides diagnostics only and is not low-latency mirroring."
        )
        val nextState = screenStateMachine.onMediaProjectionConsentDenied(isPreviewOnly = true)
        updateDerivedState { it.copy(screenSessionState = nextState) }
    }

    fun startMediaProjectionFallback(resultCode: Int, resultData: Intent) {
        diagnostics.record(
            severity = DiagnosticSeverity.INFO,
            component = "screen.projection",
            message = "User granted fresh Android MediaProjection consent. Starting mediaProjection foreground service."
        )
        mediaProjectionController.startProjection(resultCode, resultData)
    }

    fun onMediaProjectionConsentDenied(reason: String) {
        diagnostics.record(
            severity = DiagnosticSeverity.WARNING,
            component = "screen.projection",
            message = "MediaProjection consent denied: $reason",
            repairHint = "Use the ADB Capture & Recovery Deck below or grant fresh MediaProjection consent when ready."
        )
        val nextState = screenStateMachine.onMediaProjectionConsentDenied(
            reason = reason,
            isPreviewOnly = false
        )
        updateDerivedState { it.copy(screenSessionState = nextState) }
    }

    fun stopMediaProjectionFallback(reason: String = "Stopped by owner") {
        val frames = _uiState.value.mediaProjectionMetrics.frameCount
        mediaProjectionController.stopProjection(reason)
        if (_uiState.value.screenSessionState is ScreenSessionState.MediaProjectionActive) {
            val stoppedState = screenStateMachine.onMediaProjectionStopped(
                reason = reason,
                revokedBySystem = false,
                totalFramesCaptured = frames
            )
            updateDerivedState { it.copy(screenSessionState = stoppedState) }
        }
    }

    fun signScreenFallbackEnvelope(kind: FallbackEnvelopeKind) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val identity = identityStore.loadExistingIdentity()
                    ?: throw IllegalStateException("No AndroidKeyStore identity found. Complete Pairing Step 1 first.")
                val signed = fallbackProtocolSigner.signFallbackEnvelope(
                    identity = identity,
                    kind = kind,
                    sessionState = _uiState.value.screenSessionState,
                    debuggingReadiness = _uiState.value.debuggingReadiness,
                    referenceTag = latestPreferences.companionReferenceTag
                )
                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "screen.fallback.protocol",
                    message = "Signed Protocol v1 ${kind.messageType} (engine=${signed.envelope.payload.activeEngine}, phase=${signed.envelope.payload.sessionPhase}, seq=#${signed.envelope.sequence}, verified=${signed.verifiedLocally})."
                )
                updateDerivedState {
                    it.copy(
                        lastSignedFallbackEnvelope = signed,
                        isBusy = false
                    )
                }
            } catch (e: Exception) {
                diagnostics.toMark33Error(
                    code = "FALLBACK_SIGN_FAILED",
                    component = "screen.fallback.protocol",
                    userMessage = "Could not sign ${kind.messageType} envelope.",
                    diagnosticDetail = e.message ?: e.javaClass.simpleName,
                    retryable = true,
                    requiredAction = "Generate an AndroidKeyStore identity in Pairing and retry."
                )
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun resetScreenFailoverState() {
        if (_uiState.value.mediaProjectionMetrics.isActive) {
            mediaProjectionController.stopProjection("Stopped by failover state reset")
        }
        val idle = screenStateMachine.resetToIdle()
        updateDerivedState { it.copy(screenSessionState = idle) }
    }

    fun clearDiagnosticsLog() {
        diagnostics.clear()
        diagnostics.record(
            severity = DiagnosticSeverity.INFO,
            component = "diagnostics.log",
            message = "Local diagnostic log cleared by owner."
        )
    }

    fun toggleDeviceQaItem(itemId: String) {
        if (itemId !in DeviceQaChecklist.validIds) return
        viewModelScope.launch {
            val current = latestPreferences.completedDeviceQaIds
            val updated = if (itemId in current) current - itemId else current + itemId
            preferencesRepository.saveDeviceQaCompletedIds(updated)
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "diagnostics.qa",
                message = "Updated POCO M6 5G hardware QA checklist (${updated.size}/${DeviceQaChecklist.items.size} verified)."
            )
        }
    }

    fun resetDeviceQaChecklist() {
        viewModelScope.launch {
            preferencesRepository.saveDeviceQaCompletedIds(emptySet())
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "diagnostics.qa",
                message = "Reset POCO M6 5G hardware QA checklist."
            )
        }
    }

    fun refreshReleaseArtifactInspection() {
        viewModelScope.launch {
            val inspected = releaseArtifactInspector.inspectInstalledApk()
            updateDerivedState { it.copy(releaseArtifact = inspected) }
        }
    }

    fun computeInstalledApkSha256() {
        if (_uiState.value.releaseArtifact.isComputingApkHash) return
        viewModelScope.launch {
            updateDerivedState {
                it.copy(releaseArtifact = it.releaseArtifact.copy(isComputingApkHash = true))
            }
            val current = _uiState.value.releaseArtifact
            val hashed = releaseArtifactInspector.computeInstalledApkSha256(current)
            updateDerivedState { it.copy(releaseArtifact = hashed) }
            if (hashed.apkSha256Hex != null) {
                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "release.audit",
                    message = "Computed installed Coconut APK SHA-256 (${hashed.apkSha256Hex.take(16)}…, ${hashed.apkSizeBytes ?: 0} bytes)."
                )
            } else {
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "release.audit",
                    message = hashed.inspectionError ?: "Unable to compute installed APK SHA-256.",
                    repairHint = "Inspect APK checksum on an Android device or via external CI release artifacts."
                )
            }
        }
    }

    fun verifyClassHubDownloadUrl(
        targetUrl: String = ClassHubDistributionSpec.TARGET_DOWNLOAD_URL
    ) {
        if (_uiState.value.distributionUrlCheck is DistributionUrlCheckState.Checking) return
        viewModelScope.launch {
            updateDerivedState {
                it.copy(distributionUrlCheck = DistributionUrlCheckState.Checking(targetUrl))
            }
            val result = distributionUrlVerifier.verifyHeaders(targetUrl)
            updateDerivedState { it.copy(distributionUrlCheck = result) }
            when (result) {
                is DistributionUrlCheckState.Verified -> diagnostics.record(
                    severity = if (result.headersValid) DiagnosticSeverity.INFO else DiagnosticSeverity.WARNING,
                    component = "release.classhub",
                    message = "Class Hub HEAD probe: ${result.checksSummary} (${result.latencyMs} ms)."
                )
                is DistributionUrlCheckState.Failed -> diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "release.classhub",
                    message = "Class Hub HEAD probe failed: ${result.errorMessage}",
                    repairHint = result.remediationHint
                )
                else -> Unit
            }
        }
    }

    fun toggleReleaseGateConfirmation(gateId: String) {
        if (!ClassHubReleaseGateEvaluator.isToggleable(gateId)) return
        viewModelScope.launch {
            val current = latestPreferences.completedReleaseGateIds
            val updated = if (gateId in current) current - gateId else current + gateId
            preferencesRepository.saveReleaseGateConfirmedIds(updated)
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "release.gates",
                message = "Updated Phase 9 Class Hub owner-confirmed gate '$gateId' (${if (gateId in updated) "confirmed" else "cleared"})."
            )
        }
    }

    fun resetReleaseGateConfirmations() {
        viewModelScope.launch {
            preferencesRepository.saveReleaseGateConfirmedIds(emptySet())
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "release.gates",
                message = "Reset Phase 9 manually confirmed Class Hub release gates."
            )
        }
    }

    fun setDeviceRole(role: DeviceRole) {
        viewModelScope.launch {
            preferencesRepository.setDeviceRole(role)
            if (role == DeviceRole.CONTROLLER) {
                targetHostController.stopOnRoleDowngrade()
                preferencesRepository.saveTargetAllowedScopes(emptySet())
            }
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "multidevice.role",
                message = "Updated Coconut local device role to ${role.displayName}."
            )
        }
    }

    fun selectTargetPlatform(platform: TargetPlatform) {
        viewModelScope.launch {
            preferencesRepository.setPreferredTargetPlatform(platform)
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "multidevice.target",
                message = "Selected ${platform.workflowTitle} capability adapter (${platform.displayName})."
            )
        }
    }

    fun refreshLocalTargetAudit(logEvent: Boolean = true) {
        viewModelScope.launch {
            try {
                val audit = localTargetAuditReader.readAudit()
                updateDerivedState { it.copy(localTargetAudit = audit) }
                if (!audit.notificationsEnabled && targetHostController.hostState.value.isServiceRunning) {
                    targetHostController.stopOnNotificationPermissionLost()
                }
                if (logEvent) {
                    diagnostics.record(
                        severity = DiagnosticSeverity.INFO,
                        component = "target_host.audit",
                        message = "Refreshed local Android target audit (${audit.deviceSummary}; notifications=${audit.notificationsEnabled}, locked=${audit.isDeviceLocked})."
                    )
                }
            } catch (e: Exception) {
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "target_host.audit",
                    message = "Local target hardware audit failed: ${e.javaClass.simpleName}",
                    repairHint = "Retry manual refresh in Target Host workspace."
                )
            }
        }
    }

    fun startTargetHostStandby() {
        viewModelScope.launch {
            val audit = try {
                localTargetAuditReader.readAudit().also { refreshed ->
                    updateDerivedState { it.copy(localTargetAudit = refreshed) }
                }
            } catch (_: Exception) {
                _uiState.value.localTargetAudit
            }

            val localTargetId = _uiState.value.multiDeviceSnapshot.localTargetId
            when (
                val check = targetHostCoordinator.evaluateStartEligibility(
                    role = latestPreferences.deviceRole,
                    localTargetId = localTargetId,
                    notificationsEnabled = audit.notificationsEnabled
                )
            ) {
                is TargetHostStartCheck.Blocked -> {
                    targetHostCoordinator.onStartBlocked(
                        reason = check.reason,
                        repairHint = check.repairHint
                    )
                }
                TargetHostStartCheck.Allowed -> {
                    targetHostController.startTargetHost(localTargetId!!)
                }
            }
        }
    }

    fun stopTargetHostStandby(reason: String = "Stopped by owner") {
        targetHostController.stopTargetHost(reason)
    }

    fun revokeTargetHostGrants(reason: String = "Revoked by owner in Target Host workspace") {
        viewModelScope.launch {
            targetHostController.stopOnRevocation(reason)
            preferencesRepository.saveTargetAllowedScopes(emptySet())
        }
    }

    fun toggleTargetAllowedScope(scopeId: String) {
        if (scopeId !in TargetScopeRegistry.validIds) return
        viewModelScope.launch {
            val current = latestPreferences.targetAllowedScopes
            val updated = if (scopeId in current) current - scopeId else current + scopeId
            preferencesRepository.saveTargetAllowedScopes(updated)
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "target_host.scopes",
                message = "Updated Target Host local scope '$scopeId' (${if (scopeId in updated) "allowed" else "disabled"}; ${updated.size}/${TargetScopeRegistry.scopes.size} enabled)."
            )
        }
    }

    fun clearAllTargetAllowedScopes() {
        viewModelScope.launch {
            preferencesRepository.saveTargetAllowedScopes(emptySet())
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "target_host.scopes",
                message = "Cleared all local Target Host capability scope grants."
            )
        }
    }

    fun setThemeMode(mode: CoconutThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "settings.theme",
                message = "Switched visual theme to ${mode.displayName}."
            )
        }
    }

    fun setRefreshInterval(interval: TelemetryRefreshInterval) {
        viewModelScope.launch {
            preferencesRepository.setRefreshInterval(interval)
        }
    }

    fun setCompanionReferenceTag(tag: String) {
        viewModelScope.launch {
            preferencesRepository.setCompanionReferenceTag(tag)
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "settings.reference",
                message = if (tag.trim().isEmpty()) {
                    "Cleared optional local companion reference tag."
                } else {
                    "Saved optional local companion reference tag."
                }
            )
        }
    }

    fun resetPreferences() {
        viewModelScope.launch {
            preferencesRepository.resetToDefaults()
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "settings.reset",
                message = "Restored local Coconut UI preferences to defaults."
            )
        }
    }

    fun signPcControlAction(action: PcControlAction) {
        viewModelScope.launch {
            try {
                val identity = identityStore.loadExistingIdentity()
                    ?: throw IllegalStateException("No AndroidKeyStore identity found. Complete Pairing Step 1 first.")
                val signed = pcControlSigner.signAction(
                    identity = identity,
                    action = action,
                    referenceTag = latestPreferences.companionReferenceTag
                )
                val safeDiagnosticSummary = when (action) {
                    is PcControlAction.TextInput ->
                        "Signed Protocol v1 TextInput (${action.text.length} chars, seq=#${signed.envelope.sequence}, verified=${signed.verifiedLocally}). Not dispatched: Windows companion offline."
                    else ->
                        "Signed Protocol v1 ${action.messageType} (${action.summaryLabel}, seq=#${signed.envelope.sequence}, verified=${signed.verifiedLocally}). Not dispatched: Windows companion offline."
                }
                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "pc.control.protocol",
                    message = safeDiagnosticSummary,
                    repairHint = "Connect Windows MARK 33 Companion over mTLS LAN to dispatch signed PC commands."
                )
                updateDerivedState {
                    it.copy(
                        lastSignedPcControlRequest = signed,
                        pcControlError = null
                    )
                }
            } catch (e: Exception) {
                val detail = e.message ?: e.javaClass.simpleName
                diagnostics.toMark33Error(
                    code = "PC_CONTROL_SIGN_FAILED",
                    component = "pc.control.protocol",
                    userMessage = "Could not sign ${action.messageType}.",
                    diagnosticDetail = detail,
                    retryable = true,
                    requiredAction = "Ensure AndroidKeyStore identity is generated in Pairing and inputs are valid."
                )
                updateDerivedState { it.copy(pcControlError = detail) }
            }
        }
    }

    fun addAllowlistedApp(
        rawAppId: String,
        rawDisplayName: String,
        category: AllowlistedAppCategory
    ): AllowlistValidationResult {
        val validation = AllowlistValidator.validate(rawAppId, rawDisplayName)
        if (validation is AllowlistValidationResult.Invalid) {
            return validation
        }
        val valid = validation as AllowlistValidationResult.Valid
        val currentApps = latestPreferences.allowlistedApps
        if (currentApps.any { it.appId == valid.normalizedAppId }) {
            return AllowlistValidationResult.Invalid("App ID '${valid.normalizedAppId}' is already allowlisted.")
        }
        val entry = AllowlistedAppEntry(
            appId = valid.normalizedAppId,
            displayName = valid.normalizedDisplayName,
            category = category,
            addedAtUtc = nowUtcProvider()
        )
        viewModelScope.launch {
            preferencesRepository.saveAllowlistedApps(currentApps + entry)
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "pc.allowlist",
                message = "Added allowlisted Windows app ID '${entry.appId}' (${entry.category.label})."
            )
        }
        return valid
    }

    fun removeAllowlistedApp(appId: String) {
        viewModelScope.launch {
            val updated = latestPreferences.allowlistedApps.filterNot { it.appId == appId }
            preferencesRepository.saveAllowlistedApps(updated)
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "pc.allowlist",
                message = "Removed allowlisted Windows app ID '$appId'."
            )
        }
    }

    fun saveWakeTargetProfile(
        hostLabel: String,
        rawMac: String,
        rawBroadcastIp: String,
        port: Int
    ): String? {
        val cleanHost = hostLabel.trim().take(48).ifEmpty { "ASUS ExpertBook P1" }
        val trimmedMac = rawMac.trim()
        val normalizedMac = if (trimmedMac.isEmpty()) {
            ""
        } else {
            WakeOnLanMagicPacket.normalizeMac(trimmedMac)
                ?: return "Invalid MAC address. Expected AA:BB:CC:DD:EE:FF (cannot be all zeros or broadcast)."
        }

        val cleanIp = rawBroadcastIp.trim().ifEmpty { "255.255.255.255" }
        if (!WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget(cleanIp)) {
            return "Broadcast IP must be 255.255.255.255 or a private LAN IPv4 address (10.x, 172.16-31.x, 192.168.x)."
        }
        if (!WakeOnLanMagicPacket.isAllowedPort(port)) {
            return "Wake-on-LAN UDP port must be 9 or 7."
        }

        val updatedProfile = latestPreferences.wakeProfile.copy(
            hostLabel = cleanHost,
            macAddress = normalizedMac,
            broadcastAddress = cleanIp,
            port = port
        )
        viewModelScope.launch {
            preferencesRepository.saveWakeProfile(updatedProfile)
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "pc.wol",
                message = "Saved Wake-on-LAN profile for $cleanHost (target=$cleanIp:$port, macSet=${normalizedMac.isNotEmpty()})."
            )
        }
        return null
    }

    fun toggleWakeChecklistItem(itemId: String) {
        viewModelScope.launch {
            val current = latestPreferences.wakeProfile
            val updatedSet = if (current.verifiedChecklistIds.contains(itemId)) {
                current.verifiedChecklistIds - itemId
            } else {
                current.verifiedChecklistIds + itemId
            }
            preferencesRepository.saveWakeProfile(current.copy(verifiedChecklistIds = updatedSet))
        }
    }

    fun sendWakeOnLanMagicPacket() {
        viewModelScope.launch {
            _uiState.update { it.copy(wakeBroadcastResult = WakeBroadcastResult.Sending) }
            val audit = try {
                debuggingAuditProvider.inspectReadiness()
            } catch (_: Exception) {
                _uiState.value.debuggingReadiness
            }
            val isWifiActive = (audit.wifiTransportActive as? MetricReading.Available)?.value == true
            val result = wakeOnLanDispatcher.sendMagicPacket(
                profile = latestPreferences.wakeProfile,
                isWifiConnected = isWifiActive
            )
            updateDerivedState {
                it.copy(
                    debuggingReadiness = audit,
                    wakeBroadcastResult = result
                )
            }
        }
    }

    fun clearPcControlError() {
        _uiState.update { it.copy(pcControlError = null) }
    }

    fun signDeviceTelemetrySnapshot() {
        viewModelScope.launch {
            try {
                val identity = identityStore.loadExistingIdentity()
                    ?: throw IllegalStateException("No AndroidKeyStore identity found. Complete Pairing Step 1 first.")
                val signed = fileTelemetrySigner.signDeviceSnapshot(
                    identity = identity,
                    telemetry = _uiState.value.telemetry,
                    referenceTag = latestPreferences.companionReferenceTag
                )
                val sensorCount = signed.envelope.payload.availableSensorCount ?: 0
                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "telemetry.protocol",
                    message = "Signed Protocol v1 DeviceSnapshot ($sensorCount/8 sensors, seq=#${signed.envelope.sequence}, verified=${signed.verifiedLocally}). Not dispatched: Windows companion offline.",
                    repairHint = "Connect Windows MARK 33 Companion over mTLS LAN to stream signed telemetry snapshots."
                )
                updateDerivedState {
                    it.copy(
                        lastSignedTelemetryOrFileEnvelope = signed,
                        telemetrySignError = null
                    )
                }
            } catch (e: Exception) {
                val detail = e.message ?: e.javaClass.simpleName
                diagnostics.toMark33Error(
                    code = "TELEMETRY_SIGN_FAILED",
                    component = "telemetry.protocol",
                    userMessage = "Could not sign DeviceSnapshot envelope.",
                    diagnosticDetail = detail,
                    retryable = true,
                    requiredAction = "Generate an AndroidKeyStore identity in Pairing and retry."
                )
                updateDerivedState { it.copy(telemetrySignError = detail) }
            }
        }
    }

    fun onFolderTreeGranted(treeUriString: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    scopedFiles = it.scopedFiles.copy(
                        isLoading = true,
                        errorMessage = null,
                        statusNotice = null
                    )
                )
            }
            try {
                val previous = latestPreferences.grantedFolder
                if (previous != null && previous.treeUriString != treeUriString) {
                    scopedFileRepository.releaseTreePermission(previous.treeUriString)
                }
                val grantedInfo = scopedFileRepository.persistTreePermission(treeUriString)
                preferencesRepository.saveGrantedFolder(grantedInfo)
                latestPreferences = latestPreferences.copy(grantedFolder = grantedInfo)

                val rootDocId = scopedFileRepository.resolveRootDocumentId(grantedInfo.treeUriString)
                val items = scopedFileRepository.listChildren(grantedInfo.treeUriString, rootDocId)
                val breadcrumbs = listOf(BreadcrumbEntry(documentId = rootDocId, label = grantedInfo.displayName))

                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "files.saf",
                    message = "Granted persistable SAF folder '${grantedInfo.displayName}' (${items.size} entries at root)."
                )
                updateDerivedState {
                    it.copy(
                        scopedFiles = it.scopedFiles.copy(
                            currentFolderId = rootDocId,
                            breadcrumbs = breadcrumbs,
                            items = items,
                            isLoading = false,
                            errorMessage = null,
                            statusNotice = "Folder '${grantedInfo.displayName}' granted via Storage Access Framework."
                        )
                    )
                }
            } catch (e: Exception) {
                val detail = e.message ?: e.javaClass.simpleName
                diagnostics.toMark33Error(
                    code = "SAF_GRANT_FAILED",
                    component = "files.saf",
                    userMessage = "Could not open the selected SAF folder.",
                    diagnosticDetail = detail,
                    retryable = true,
                    requiredAction = "Pick a standard phone folder (such as Downloads or Documents) in the Android folder picker."
                )
                updateDerivedState {
                    it.copy(
                        scopedFiles = it.scopedFiles.copy(
                            isLoading = false,
                            errorMessage = "Could not open selected folder: $detail"
                        )
                    )
                }
            }
        }
    }

    fun loadGrantedFolderRoot() {
        val folder = latestPreferences.grantedFolder ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(scopedFiles = it.scopedFiles.copy(isLoading = true, errorMessage = null))
            }
            try {
                val rootDocId = scopedFileRepository.resolveRootDocumentId(folder.treeUriString)
                val items = scopedFileRepository.listChildren(folder.treeUriString, rootDocId)
                val breadcrumbs = listOf(BreadcrumbEntry(documentId = rootDocId, label = folder.displayName))
                updateDerivedState {
                    it.copy(
                        scopedFiles = it.scopedFiles.copy(
                            currentFolderId = rootDocId,
                            breadcrumbs = breadcrumbs,
                            items = items,
                            isLoading = false,
                            errorMessage = null
                        )
                    )
                }
            } catch (e: Exception) {
                val detail = e.message ?: e.javaClass.simpleName
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "files.saf",
                    message = "Could not read granted folder '${folder.displayName}': $detail",
                    repairHint = "Re-grant the folder via SAF if Android revoked URI access."
                )
                updateDerivedState {
                    it.copy(
                        scopedFiles = it.scopedFiles.copy(
                            isLoading = false,
                            errorMessage = "Folder access could not be read ($detail). Re-grant folder access if needed."
                        )
                    )
                }
            }
        }
    }

    fun openSubfolder(item: ScopedDocumentItem) {
        if (!item.isDirectory) return
        val folder = latestPreferences.grantedFolder ?: return
        val nextCrumbs = _uiState.value.scopedFiles.breadcrumbs +
            BreadcrumbEntry(documentId = item.documentId, label = item.displayName)
        loadFolderChildren(folder, item.documentId, nextCrumbs)
    }

    fun navigateFolderUp() {
        val folder = latestPreferences.grantedFolder ?: return
        val crumbs = _uiState.value.scopedFiles.breadcrumbs
        if (crumbs.size <= 1) return
        val parentCrumbs = crumbs.dropLast(1)
        loadFolderChildren(folder, parentCrumbs.last().documentId, parentCrumbs)
    }

    fun navigateToBreadcrumb(index: Int) {
        val folder = latestPreferences.grantedFolder ?: return
        val crumbs = _uiState.value.scopedFiles.breadcrumbs
        if (index !in crumbs.indices) return
        val targetCrumbs = crumbs.take(index + 1)
        loadFolderChildren(folder, targetCrumbs.last().documentId, targetCrumbs)
    }

    fun refreshCurrentFolder() {
        val folder = latestPreferences.grantedFolder ?: return
        val currentId = _uiState.value.scopedFiles.currentFolderId
        val crumbs = _uiState.value.scopedFiles.breadcrumbs
        if (currentId == null || crumbs.isEmpty()) {
            loadGrantedFolderRoot()
        } else {
            loadFolderChildren(folder, currentId, crumbs)
        }
    }

    private fun loadFolderChildren(
        folder: GrantedFolderInfo,
        targetFolderId: String,
        breadcrumbs: List<BreadcrumbEntry>
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(scopedFiles = it.scopedFiles.copy(isLoading = true, errorMessage = null))
            }
            try {
                val items = scopedFileRepository.listChildren(folder.treeUriString, targetFolderId)
                updateDerivedState {
                    it.copy(
                        scopedFiles = it.scopedFiles.copy(
                            currentFolderId = targetFolderId,
                            breadcrumbs = breadcrumbs,
                            items = items,
                            isLoading = false,
                            errorMessage = null
                        )
                    )
                }
            } catch (e: Exception) {
                val detail = e.message ?: e.javaClass.simpleName
                updateDerivedState {
                    it.copy(
                        scopedFiles = it.scopedFiles.copy(
                            isLoading = false,
                            errorMessage = "Could not list folder entries: $detail"
                        )
                    )
                }
            }
        }
    }

    fun revokeGrantedFolder() {
        val existing = latestPreferences.grantedFolder ?: return
        viewModelScope.launch {
            scopedFileRepository.releaseTreePermission(existing.treeUriString)
            preferencesRepository.saveGrantedFolder(null)
            latestPreferences = latestPreferences.copy(grantedFolder = null)
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "files.saf",
                message = "Revoked SAF persistable folder access for '${existing.displayName}'.",
                repairHint = "Grant a folder again whenever you want Coconut to browse or stage transfers."
            )
            updateDerivedState {
                it.copy(
                    scopedFiles = ScopedFilesUiState(
                        statusNotice = "Folder access for '${existing.displayName}' has been revoked."
                    )
                )
            }
        }
    }

    fun stageTransferOffer(item: ScopedDocumentItem) {
        if (item.isDirectory) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    scopedFiles = it.scopedFiles.copy(
                        isHashing = true,
                        errorMessage = null,
                        statusNotice = null
                    )
                )
            }
            try {
                val checksum = scopedFileRepository.computeFileChecksum(item.documentUriString)
                val identity = identityStore.loadExistingIdentity()
                val signedEnvelope = if (identity != null) {
                    fileTelemetrySigner.signTransferOffer(
                        identity = identity,
                        fileName = item.displayName,
                        mimeType = item.mimeType,
                        sizeBytes = checksum.bytesHashed,
                        checksum = checksum,
                        referenceTag = latestPreferences.companionReferenceTag
                    )
                } else {
                    null
                }

                val staged = StagedTransferOffer(
                    fileName = item.displayName,
                    mimeType = item.mimeType,
                    sizeBytes = checksum.bytesHashed,
                    chunkSizeBytes = checksum.chunkSizeBytes,
                    totalChunks = checksum.totalChunks,
                    sha256Hex = checksum.sha256Hex,
                    stagedAtUtc = nowUtcProvider(),
                    signedEnvelopeJson = signedEnvelope?.prettyJson,
                    verifiedLocally = signedEnvelope?.verifiedLocally ?: false
                )

                val shortSha = FileTransferIntegrity.formatHexShort(checksum.sha256Hex)
                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "files.transfer",
                    message = "Staged TransferOffer for '${item.displayName}' (${TimeFormatting.formatBytes(checksum.bytesHashed)}, ${checksum.totalChunks} chunks, SHA-256 $shortSha, signed=${signedEnvelope != null})."
                )
                updateDerivedState {
                    it.copy(
                        lastSignedTelemetryOrFileEnvelope = signedEnvelope ?: it.lastSignedTelemetryOrFileEnvelope,
                        scopedFiles = it.scopedFiles.copy(
                            isHashing = false,
                            stagedOffer = staged,
                            statusNotice = if (signedEnvelope != null) {
                                "Staged & signed Protocol v1 TransferOffer for '${item.displayName}' (SHA-256 $shortSha)."
                            } else {
                                "Computed SHA-256 ($shortSha) for '${item.displayName}'. Generate Keystore identity in Pairing to sign Protocol v1 envelope."
                            }
                        )
                    )
                }
            } catch (e: Exception) {
                val detail = e.message ?: e.javaClass.simpleName
                diagnostics.toMark33Error(
                    code = "FILE_HASH_FAILED",
                    component = "files.transfer",
                    userMessage = "Could not hash '${item.displayName}' for transfer staging.",
                    diagnosticDetail = detail,
                    retryable = true,
                    requiredAction = "Ensure the file still exists inside your granted SAF folder and retry."
                )
                updateDerivedState {
                    it.copy(
                        scopedFiles = it.scopedFiles.copy(
                            isHashing = false,
                            errorMessage = "Transfer staging failed: $detail"
                        )
                    )
                }
            }
        }
    }

    fun confirmAndDeleteFile(item: ScopedDocumentItem, confirmedByOwner: Boolean) {
        if (item.isDirectory) return
        if (!confirmedByOwner) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "files.delete",
                message = "Refused unconfirmed delete attempt for '${item.displayName}'.",
                repairHint = "Two-step permanence confirmation is mandatory before local file deletion."
            )
            _uiState.update {
                it.copy(
                    scopedFiles = it.scopedFiles.copy(
                        errorMessage = "Permanent deletion requires explicit owner confirmation."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    scopedFiles = it.scopedFiles.copy(
                        isDeleting = true,
                        errorMessage = null,
                        statusNotice = null
                    )
                )
            }
            try {
                val deleted = scopedFileRepository.deleteDocument(item.documentUriString)
                val identity = identityStore.loadExistingIdentity()
                val signedConfirmation = if (identity != null) {
                    fileTelemetrySigner.signDeleteConfirmation(
                        identity = identity,
                        fileName = item.displayName,
                        sizeBytes = item.sizeBytes,
                        confirmedByOwner = true,
                        deletedLocally = deleted,
                        referenceTag = latestPreferences.companionReferenceTag
                    )
                } else {
                    null
                }

                if (deleted) {
                    diagnostics.record(
                        severity = DiagnosticSeverity.WARNING,
                        component = "files.delete",
                        message = "Permanently deleted '${item.displayName}' (${TimeFormatting.formatBytes(item.sizeBytes)}) after explicit two-step owner confirmation."
                    )
                    val folder = latestPreferences.grantedFolder
                    val currentId = _uiState.value.scopedFiles.currentFolderId
                    val refreshedItems = if (folder != null && currentId != null) {
                        try {
                            scopedFileRepository.listChildren(folder.treeUriString, currentId)
                        } catch (_: Exception) {
                            _uiState.value.scopedFiles.items.filterNot { it.documentId == item.documentId }
                        }
                    } else {
                        _uiState.value.scopedFiles.items.filterNot { it.documentId == item.documentId }
                    }
                    updateDerivedState {
                        val clearedOffer = if (it.scopedFiles.stagedOffer?.fileName == item.displayName) {
                            null
                        } else {
                            it.scopedFiles.stagedOffer
                        }
                        it.copy(
                            lastSignedTelemetryOrFileEnvelope = signedConfirmation ?: it.lastSignedTelemetryOrFileEnvelope,
                            scopedFiles = it.scopedFiles.copy(
                                items = refreshedItems,
                                isDeleting = false,
                                stagedOffer = clearedOffer,
                                statusNotice = "Permanently deleted '${item.displayName}'."
                            )
                        )
                    }
                } else {
                    updateDerivedState {
                        it.copy(
                            lastSignedTelemetryOrFileEnvelope = signedConfirmation ?: it.lastSignedTelemetryOrFileEnvelope,
                            scopedFiles = it.scopedFiles.copy(
                                isDeleting = false,
                                errorMessage = "Android document provider did not delete '${item.displayName}'. Folder may be read-only."
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                val detail = e.message ?: e.javaClass.simpleName
                diagnostics.toMark33Error(
                    code = "FILE_DELETE_FAILED",
                    component = "files.delete",
                    userMessage = "Could not delete '${item.displayName}'.",
                    diagnosticDetail = detail,
                    retryable = false,
                    requiredAction = "Verify the file still exists and that the granted SAF folder permits writes."
                )
                updateDerivedState {
                    it.copy(
                        scopedFiles = it.scopedFiles.copy(
                            isDeleting = false,
                            errorMessage = "Delete failed: $detail"
                        )
                    )
                }
            }
        }
    }

    fun clearFilesMessage() {
        _uiState.update {
            it.copy(
                scopedFiles = it.scopedFiles.copy(
                    errorMessage = null,
                    statusNotice = null
                )
            )
        }
    }

    fun refreshCapturedMediaVault() {
        viewModelScope.launch {
            try {
                val files = captureMediaRepository.listCapturedFiles()
                val existingByPath = _uiState.value.captureSession.capturedAssets.associateBy { it.filePath }
                val assets = files.map { finalized ->
                    val existing = existingByPath[finalized.filePath]
                    finalized.toAsset(
                        signedJson = existing?.signedMediaReadyJson,
                        verifiedLocally = existing?.verifiedLocally ?: false,
                        integrityPassed = existing?.lastIntegrityCheckPassed
                    )
                }
                val hasFlash = captureMediaRepository.hasBackFlashUnit()
                updateDerivedState {
                    it.copy(
                        captureSession = it.captureSession.copy(
                            torchAvailable = hasFlash,
                            capturedAssets = assets
                        )
                    )
                }
            } catch (e: Exception) {
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "capture.vault",
                    message = "Could not scan capture vault: ${e.javaClass.simpleName}",
                    repairHint = "Retry refreshing Capture Studio."
                )
            }
        }
    }

    fun syncCapturePermissions(cameraGranted: Boolean, audioGranted: Boolean) {
        val hasFlash = captureMediaRepository.hasBackFlashUnit()
        updateDerivedState { state ->
            state.copy(
                captureSession = captureStateMachine.syncPermissions(
                    state = state.captureSession,
                    cameraGranted = cameraGranted,
                    audioGranted = audioGranted,
                    torchAvailable = hasFlash
                )
            )
        }
    }

    fun selectCaptureMode(mode: CaptureMode) {
        updateDerivedState { state ->
            state.copy(
                captureSession = captureStateMachine.selectMode(state.captureSession, mode)
            )
        }
    }

    fun setIncludeVideoAudio(include: Boolean) {
        updateDerivedState { state ->
            state.copy(
                captureSession = state.captureSession.copy(includeVideoAudio = include)
            )
        }
    }

    fun requestStartCameraSession() {
        val next = captureStateMachine.requestStartCameraSession(_uiState.value.captureSession)
        updateDerivedState { it.copy(captureSession = next) }
        if (next.isCameraSessionOpen) {
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "capture.session",
                message = "Opened explicit foreground camera session (${next.lensFacing.label})."
            )
            viewModelScope.launch {
                val identity = identityStore.loadExistingIdentity() ?: return@launch
                val signed = captureProtocolSigner.signRequestCameraSession(
                    identity = identity,
                    lensFacing = next.lensFacing,
                    referenceTag = latestPreferences.companionReferenceTag
                )
                updateDerivedState {
                    it.copy(captureSession = it.captureSession.copy(lastSignedCaptureEnvelope = signed))
                }
            }
        }
    }

    fun closeCameraSession(reason: String = "Camera session ended by owner.") {
        val wasTorch = _uiState.value.captureSession.torchEnabled
        val next = captureStateMachine.closeCameraSession(_uiState.value.captureSession, reason)
        if (wasTorch && !_uiState.value.captureSession.isCameraSessionOpen) {
            captureMediaRepository.setStandaloneTorch(false)
        }
        updateDerivedState { it.copy(captureSession = next) }
        diagnostics.record(
            severity = DiagnosticSeverity.INFO,
            component = "capture.session",
            message = reason
        )
        viewModelScope.launch {
            val identity = identityStore.loadExistingIdentity() ?: return@launch
            val signed = captureProtocolSigner.signCameraSessionState(
                identity = identity,
                phase = next.phase,
                lensFacing = next.lensFacing,
                torchEnabled = false,
                reason = reason,
                referenceTag = latestPreferences.companionReferenceTag
            )
            updateDerivedState {
                it.copy(captureSession = it.captureSession.copy(lastSignedCaptureEnvelope = signed))
            }
        }
    }

    fun toggleCameraLens() {
        updateDerivedState { state ->
            state.copy(
                captureSession = captureStateMachine.toggleLens(state.captureSession)
            )
        }
    }

    fun toggleStandaloneTorch() {
        val current = _uiState.value.captureSession
        val desired = !current.torchEnabled
        if (current.isCameraSessionOpen) {
            val next = captureStateMachine.setTorchEnabled(current, desired)
            updateDerivedState { it.copy(captureSession = next) }
            return
        }
        val checked = captureStateMachine.setTorchEnabled(current, desired)
        if (checked.errorMessage != null) {
            updateDerivedState { it.copy(captureSession = checked) }
            return
        }
        val result = captureMediaRepository.setStandaloneTorch(desired)
        result.fold(
            onSuccess = { enabled ->
                updateDerivedState {
                    it.copy(captureSession = captureStateMachine.setTorchEnabled(it.captureSession, enabled))
                }
            },
            onFailure = { err ->
                updateDerivedState {
                    it.copy(
                        captureSession = captureStateMachine.onCaptureError(
                            it.captureSession,
                            err.message ?: "Unable to toggle flashlight torch."
                        )
                    )
                }
            }
        )
    }

    fun createCaptureOutputFile(kind: CaptureMode): File =
        captureMediaRepository.createCaptureFile(kind)

    fun onPhotoCaptureTriggered() {
        val current = _uiState.value.captureSession
        updateDerivedState {
            it.copy(
                captureSession = it.captureSession.copy(
                    isFinalizing = true,
                    errorMessage = null,
                    statusMessage = "Capturing photo…"
                )
            )
        }
        viewModelScope.launch {
            val identity = identityStore.loadExistingIdentity() ?: return@launch
            val signed = captureProtocolSigner.signCapturePhoto(
                identity = identity,
                lensFacing = current.lensFacing,
                torchEnabled = current.torchEnabled,
                referenceTag = latestPreferences.companionReferenceTag
            )
            updateDerivedState {
                it.copy(captureSession = it.captureSession.copy(lastSignedCaptureEnvelope = signed))
            }
        }
    }

    fun onVideoRecordingStarted() {
        val next = captureStateMachine.startVideoRecording(_uiState.value.captureSession)
        updateDerivedState { it.copy(captureSession = next) }
        if (next.phase == CaptureSessionPhase.RECORDING_VIDEO) {
            val withAudio = next.includeVideoAudio && next.audioPermissionGranted
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "capture.video",
                message = "Started foreground video recording (lens=${next.lensFacing.wireValue}, withAudio=$withAudio)."
            )
            viewModelScope.launch {
                val identity = identityStore.loadExistingIdentity() ?: return@launch
                val signed = captureProtocolSigner.signStartVideo(
                    identity = identity,
                    lensFacing = next.lensFacing,
                    withAudio = withAudio,
                    referenceTag = latestPreferences.companionReferenceTag
                )
                updateDerivedState {
                    it.copy(captureSession = it.captureSession.copy(lastSignedCaptureEnvelope = signed))
                }
            }
        }
    }

    fun onVideoRecordingTick(elapsedSeconds: Int) {
        _uiState.update { state ->
            if (state.captureSession.phase == CaptureSessionPhase.RECORDING_VIDEO) {
                state.copy(
                    captureSession = state.captureSession.copy(recordingElapsedSeconds = elapsedSeconds)
                )
            } else {
                state
            }
        }
    }

    fun onAudioRecordingStarted(): Boolean {
        val next = captureStateMachine.startAudioRecording(_uiState.value.captureSession)
        updateDerivedState { it.copy(captureSession = next) }
        val started = next.phase == CaptureSessionPhase.RECORDING_AUDIO
        if (started) {
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "capture.audio",
                message = "Started foreground microphone audio recording."
            )
            viewModelScope.launch {
                val identity = identityStore.loadExistingIdentity() ?: return@launch
                val signed = captureProtocolSigner.signStartAudio(
                    identity = identity,
                    referenceTag = latestPreferences.companionReferenceTag
                )
                updateDerivedState {
                    it.copy(captureSession = it.captureSession.copy(lastSignedCaptureEnvelope = signed))
                }
            }
        }
        return started
    }

    fun onAudioRecordingTick(elapsedSeconds: Int, amplitudePercent: Int) {
        _uiState.update { state ->
            if (state.captureSession.phase == CaptureSessionPhase.RECORDING_AUDIO) {
                state.copy(
                    captureSession = state.captureSession.copy(
                        recordingElapsedSeconds = elapsedSeconds,
                        audioAmplitudePercent = amplitudePercent.coerceIn(0, 100)
                    )
                )
            } else {
                state
            }
        }
    }

    fun onCaptureFinalized(file: File, kind: CaptureMode, durationMs: Long? = null) {
        viewModelScope.launch {
            updateDerivedState { state ->
                val stopped = when (kind) {
                    CaptureMode.VIDEO -> captureStateMachine.stopVideoRecording(state.captureSession)
                    CaptureMode.AUDIO -> captureStateMachine.stopAudioRecording(state.captureSession)
                    CaptureMode.PHOTO -> state.captureSession
                }
                state.copy(captureSession = stopped.copy(isFinalizing = true, errorMessage = null))
            }
            try {
                val finalized = captureMediaRepository.finalizeCapturedFile(
                    file = file,
                    kind = kind,
                    durationMs = durationMs
                )
                val identity = identityStore.loadExistingIdentity()
                val signedMediaReady = if (identity != null) {
                    if (kind == CaptureMode.VIDEO) {
                        captureProtocolSigner.signStopVideo(identity, durationMs, latestPreferences.companionReferenceTag)
                    } else if (kind == CaptureMode.AUDIO) {
                        captureProtocolSigner.signStopAudio(identity, durationMs, latestPreferences.companionReferenceTag)
                    }
                    captureProtocolSigner.signMediaReady(
                        identity = identity,
                        mediaKind = kind,
                        fileName = finalized.fileName,
                        mimeType = finalized.mimeType,
                        sizeBytes = finalized.sizeBytes,
                        durationMs = durationMs,
                        checksum = finalized.checksum,
                        referenceTag = latestPreferences.companionReferenceTag
                    )
                } else {
                    null
                }

                val asset = finalized.toAsset(
                    signedJson = signedMediaReady?.prettyJson,
                    verifiedLocally = signedMediaReady?.verifiedLocally ?: false,
                    integrityPassed = true
                )
                val shortSha = FileTransferIntegrity.formatHexShort(finalized.checksum.sha256Hex)
                diagnostics.record(
                    severity = DiagnosticSeverity.INFO,
                    component = "capture.media_ready",
                    message = "Captured ${kind.label} '${finalized.fileName}' (${TimeFormatting.formatBytes(finalized.sizeBytes)}, SHA-256 $shortSha, signed=${signedMediaReady != null})."
                )
                updateDerivedState { state ->
                    val updatedList = listOf(asset) +
                        state.captureSession.capturedAssets.filterNot { it.filePath == asset.filePath }
                    state.copy(
                        captureSession = state.captureSession.copy(
                            isFinalizing = false,
                            capturedAssets = updatedList,
                            lastSignedCaptureEnvelope = signedMediaReady ?: state.captureSession.lastSignedCaptureEnvelope,
                            statusMessage = "Saved ${kind.label} '${finalized.fileName}' (SHA-256 $shortSha)."
                        )
                    )
                }
            } catch (e: Exception) {
                val detail = e.message ?: e.javaClass.simpleName
                diagnostics.toMark33Error(
                    code = "CAPTURE_FINALIZE_FAILED",
                    component = "capture.media_ready",
                    userMessage = "Could not finalize captured ${kind.label}.",
                    diagnosticDetail = detail,
                    retryable = true,
                    requiredAction = "Retry capture and verify device storage space."
                )
                updateDerivedState { state ->
                    state.copy(
                        captureSession = captureStateMachine.onCaptureError(state.captureSession, detail)
                    )
                }
            }
        }
    }

    fun onCaptureError(message: String) {
        diagnostics.record(
            severity = DiagnosticSeverity.ERROR,
            component = "capture.error",
            message = message,
            repairHint = "Close and reopen the capture session or check Android camera/mic permissions."
        )
        updateDerivedState { state ->
            state.copy(
                captureSession = captureStateMachine.onCaptureError(state.captureSession, message)
            )
        }
    }

    fun onCaptureAppBackgrounded() {
        val before = _uiState.value.captureSession
        val after = captureStateMachine.onAppBackgrounded(before)
        if (after == before) return
        if (before.torchEnabled && !before.isCameraSessionOpen) {
            captureMediaRepository.setStandaloneTorch(false)
        }
        diagnostics.record(
            severity = DiagnosticSeverity.WARNING,
            component = "capture.lifecycle",
            message = "Auto-stopped active capture/torch when Coconut left foreground (zero covert capture policy)."
        )
        updateDerivedState { it.copy(captureSession = after) }
        viewModelScope.launch {
            val identity = identityStore.loadExistingIdentity() ?: return@launch
            val signed = captureProtocolSigner.signCameraSessionState(
                identity = identity,
                phase = CaptureSessionPhase.BACKGROUND_STOPPED,
                lensFacing = after.lensFacing,
                torchEnabled = false,
                reason = "Stopped automatically on background lifecycle event.",
                referenceTag = latestPreferences.companionReferenceTag
            )
            updateDerivedState {
                it.copy(captureSession = it.captureSession.copy(lastSignedCaptureEnvelope = signed))
            }
        }
    }

    fun verifyCapturedAssetIntegrity(asset: CapturedMediaAsset) {
        viewModelScope.launch {
            val intact = captureMediaRepository.verifyFileIntegrity(asset.filePath, asset.sha256Hex)
            diagnostics.record(
                severity = if (intact) DiagnosticSeverity.INFO else DiagnosticSeverity.ERROR,
                component = "capture.integrity",
                message = "SHA-256 verification ${if (intact) "PASSED" else "FAILED"} for '${asset.fileName}'.",
                repairHint = if (intact) "No action required." else "File on disk no longer matches original capture checksum."
            )
            updateDerivedState { state ->
                val updatedList = state.captureSession.capturedAssets.map { item ->
                    if (item.id == asset.id) item.copy(lastIntegrityCheckPassed = intact) else item
                }
                state.copy(
                    captureSession = state.captureSession.copy(
                        capturedAssets = updatedList,
                        statusMessage = if (intact) {
                            "Integrity verified: '${asset.fileName}' matches original SHA-256."
                        } else {
                            "Integrity check FAILED for '${asset.fileName}'!"
                        }
                    )
                )
            }
        }
    }

    fun deleteCapturedAsset(asset: CapturedMediaAsset) {
        viewModelScope.launch {
            val deleted = captureMediaRepository.deleteCapturedFile(asset.filePath)
            if (deleted) {
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "capture.vault",
                    message = "Deleted captured ${asset.kind.label} '${asset.fileName}' from Coconut vault."
                )
                updateDerivedState { state ->
                    state.copy(
                        captureSession = state.captureSession.copy(
                            capturedAssets = state.captureSession.capturedAssets.filterNot { it.id == asset.id },
                            statusMessage = "Deleted '${asset.fileName}' from Capture Vault."
                        )
                    )
                }
            } else {
                updateDerivedState { state ->
                    state.copy(
                        captureSession = state.captureSession.copy(
                            errorMessage = "Could not delete '${asset.fileName}'."
                        )
                    )
                }
            }
        }
    }

    private fun FinalizedCaptureFile.toAsset(
        signedJson: String?,
        verifiedLocally: Boolean,
        integrityPassed: Boolean?
    ): CapturedMediaAsset = CapturedMediaAsset(
        id = id,
        kind = kind,
        fileName = fileName,
        filePath = filePath,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        durationMs = durationMs,
        sha256Hex = checksum.sha256Hex,
        chunkSizeBytes = checksum.chunkSizeBytes,
        totalChunks = checksum.totalChunks,
        capturedAtUtc = capturedAtUtc,
        signedMediaReadyJson = signedJson,
        verifiedLocally = verifiedLocally,
        lastIntegrityCheckPassed = integrityPassed
    )

    private fun updateDerivedState(transform: (CoconutUiState) -> CoconutUiState) {
        _uiState.update { current ->
            val updated = transform(current)
            val allowlistCount = latestPreferences.allowlistedApps.size
            val hasWakeMac = WakeOnLanMagicPacket.normalizeMac(latestPreferences.wakeProfile.macAddress) != null
            val grantedFolder = latestPreferences.grantedFolder
            val capabilities = CapabilityRegistry.buildCapabilities(
                setupStatus = updated.setupStatus,
                telemetry = updated.telemetry,
                sessionState = updated.persistentSession,
                allowlistedAppCount = allowlistCount,
                hasWakeMac = hasWakeMac,
                grantedFolder = grantedFolder,
                hasStagedTransferOffer = updated.scopedFiles.stagedOffer != null,
                captureState = updated.captureSession,
                screenSessionState = updated.screenSessionState
            )
            val checks = ReadinessAuditBuilder.buildChecks(
                keystoreAvailable = updated.keystoreAvailable,
                setupStatus = updated.setupStatus,
                connectionState = updated.connectionState,
                telemetry = updated.telemetry,
                androidVersionLabel = updated.telemetry.androidVersionLabel.ifBlank { "Android" },
                sessionState = updated.persistentSession,
                batteryOptimization = updated.batteryOptimization,
                allowlistedAppCount = allowlistCount,
                hasWakeMac = hasWakeMac,
                grantedFolder = grantedFolder,
                captureState = updated.captureSession,
                screenSessionState = updated.screenSessionState
            )
            val releaseGates = ClassHubReleaseGateEvaluator.evaluateAll(
                artifact = updated.releaseArtifact,
                completedDeviceQaIds = latestPreferences.completedDeviceQaIds,
                ownerConfirmedGateIds = latestPreferences.completedReleaseGateIds,
                urlCheckState = updated.distributionUrlCheck
            )
            val telemetryAvailableCount = updated.telemetry.allReadings().count { it is MetricReading.Available }
            val audit = updated.localTargetAudit
            val multiDeviceSnapshot = multiDeviceCoordinator.evaluate(
                targetPlatform = latestPreferences.preferredTargetPlatform,
                context = TargetEvaluationContext(
                    localRole = latestPreferences.deviceRole,
                    setupStatus = updated.setupStatus,
                    screenSessionState = updated.screenSessionState,
                    captureState = updated.captureSession,
                    grantedFolder = grantedFolder,
                    allowlistedAppCount = allowlistCount,
                    hasWakeMac = hasWakeMac,
                    telemetryAvailableCount = telemetryAvailableCount,
                    hasCameraFlashHardware = if (audit.auditedAtUtc != null) audit.hasCameraFlash else true,
                    targetAccessibilityGestureEnabled = audit.accessibilityGestureEnabled,
                    targetLocked = audit.isDeviceLocked,
                    trustRevoked = updated.setupStatus is SetupStatus.Revoked,
                    nowUtc = nowUtcProvider()
                )
            )
            updated.copy(
                capabilities = capabilities,
                readinessChecks = checks,
                releaseGates = releaseGates,
                multiDeviceSnapshot = multiDeviceSnapshot
            )
        }
    }

    override fun onCleared() {
        offerCountdownJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val identityStore: DeviceIdentityStore,
        private val telemetryProvider: TelemetryProvider,
        private val debuggingAuditProvider: DebuggingAuditProvider,
        private val preferencesRepository: PreferencesRepository,
        private val diagnostics: DiagnosticsRecorder,
        private val sessionController: SessionServiceController,
        private val batteryOptimizationProvider: BatteryOptimizationAuditProvider,
        private val wakeOnLanDispatcher: WakeOnLanDispatcher,
        private val scopedFileRepository: ScopedFileRepository,
        private val captureMediaRepository: CaptureMediaRepository,
        private val mediaProjectionController: MediaProjectionController = NoOpMediaProjectionController(),
        private val releaseArtifactInspector: ReleaseArtifactInspector = NoOpReleaseArtifactInspector(),
        private val distributionUrlVerifier: DistributionUrlVerifier = AndroidDistributionUrlVerifier(),
        private val targetHostController: TargetHostServiceController? = null,
        private val targetHostCoordinator: TargetHostCoordinator? = null,
        private val localTargetAuditReader: LocalTargetAuditReader = NoOpLocalTargetAuditReader()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val resolvedCoordinator = targetHostCoordinator ?: TargetHostCoordinator(diagnostics)
            val resolvedController = targetHostController ?: NoOpTargetHostServiceController(resolvedCoordinator)
            return CoconutViewModel(
                identityStore = identityStore,
                telemetryProvider = telemetryProvider,
                debuggingAuditProvider = debuggingAuditProvider,
                preferencesRepository = preferencesRepository,
                diagnostics = diagnostics,
                sessionController = sessionController,
                batteryOptimizationProvider = batteryOptimizationProvider,
                wakeOnLanDispatcher = wakeOnLanDispatcher,
                scopedFileRepository = scopedFileRepository,
                captureMediaRepository = captureMediaRepository,
                mediaProjectionController = mediaProjectionController,
                releaseArtifactInspector = releaseArtifactInspector,
                distributionUrlVerifier = distributionUrlVerifier,
                targetHostCoordinator = resolvedCoordinator,
                targetHostController = resolvedController,
                localTargetAuditReader = localTargetAuditReader
            ) as T
        }
    }
}
