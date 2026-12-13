package com.mark33.coconut.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mark33.coconut.connection.CompanionConnectionState
import com.mark33.coconut.connection.DebuggingAuditProvider
import com.mark33.coconut.connection.DebuggingReadinessSnapshot
import com.mark33.coconut.connection.PreferredScreenTransport
import com.mark33.coconut.connection.ProtocolV1EnvelopeSigner
import com.mark33.coconut.connection.ScreenCommandAction
import com.mark33.coconut.connection.ScreenSessionState
import com.mark33.coconut.connection.ScreenSessionStateMachine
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
import com.mark33.coconut.diagnostics.DiagnosticEvent
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import com.mark33.coconut.diagnostics.ReadinessAuditBuilder
import com.mark33.coconut.diagnostics.ReadinessCheckItem
import com.mark33.coconut.pairing.DeviceIdentityStore
import com.mark33.coconut.pairing.QrMatrix
import com.mark33.coconut.pairing.QrMatrixGenerator
import com.mark33.coconut.pairing.SetupStatus
import com.mark33.coconut.permissions.PermissionAuditItem
import com.mark33.coconut.permissions.PermissionAuditRegistry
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

data class CoconutUiState(
    val setupStatus: SetupStatus = SetupStatus.NotPaired,
    val connectionState: CompanionConnectionState = CompanionConnectionState.Disconnected(),
    val telemetry: DeviceTelemetrySnapshot = DeviceTelemetrySnapshot(),
    val debuggingReadiness: DebuggingReadinessSnapshot = DebuggingReadinessSnapshot(),
    val preferredScreenTransport: PreferredScreenTransport = PreferredScreenTransport.USB_ADB,
    val screenSessionState: ScreenSessionState = ScreenSessionState.Idle(),
    val lastSignedScreenRequest: SignedScreenRequest? = null,
    val capabilities: List<CapabilityItem> = emptyList(),
    val readinessChecks: List<ReadinessCheckItem> = emptyList(),
    val permissionAudit: List<PermissionAuditItem> = PermissionAuditRegistry.currentAudit(),
    val activeQrMatrix: QrMatrix? = null,
    val isBusy: Boolean = false,
    val isRefreshingTelemetry: Boolean = false,
    val keystoreAvailable: Boolean = true,
    val lastSelfCheckUtc: String? = null
)

class CoconutViewModel(
    private val identityStore: DeviceIdentityStore,
    private val telemetryProvider: TelemetryProvider,
    private val debuggingAuditProvider: DebuggingAuditProvider,
    private val preferencesRepository: PreferencesRepository,
    private val diagnostics: DiagnosticsRecorder,
    private val protocolSigner: ProtocolV1EnvelopeSigner = ProtocolV1EnvelopeSigner(identityStore),
    private val screenStateMachine: ScreenSessionStateMachine = ScreenSessionStateMachine(),
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val tickDelayMs: Long = 1_000L,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(CoconutUiState())
    val uiState: StateFlow<CoconutUiState> = _uiState.asStateFlow()

    val preferences: StateFlow<CoconutPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = CoconutPreferences()
        )

    val diagnosticEvents: StateFlow<List<DiagnosticEvent>> = diagnostics.events

    private var offerCountdownJob: Job? = null

    init {
        initializeState()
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

    fun revokeIdentity() {
        offerCountdownJob?.cancel()
        offerCountdownJob = null
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                identityStore.revokeIdentity()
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
                        lastSignedScreenRequest = null,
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

    fun runDiagnosticsSelfCheck() {
        viewModelScope.launch {
            val ksAvailable = identityStore.isKeystoreAvailable()
            val snapshot = telemetryProvider.readSnapshot()
            val debugAudit = debuggingAuditProvider.inspectReadiness()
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

    fun resetScreenFailoverState() {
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

    private fun updateDerivedState(transform: (CoconutUiState) -> CoconutUiState) {
        _uiState.update { current ->
            val updated = transform(current)
            val capabilities = CapabilityRegistry.buildCapabilities(
                setupStatus = updated.setupStatus,
                telemetry = updated.telemetry
            )
            val checks = ReadinessAuditBuilder.buildChecks(
                keystoreAvailable = updated.keystoreAvailable,
                setupStatus = updated.setupStatus,
                connectionState = updated.connectionState,
                telemetry = updated.telemetry,
                androidVersionLabel = updated.telemetry.androidVersionLabel.ifBlank { "Android" }
            )
            updated.copy(
                capabilities = capabilities,
                readinessChecks = checks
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
        private val diagnostics: DiagnosticsRecorder
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CoconutViewModel(
                identityStore = identityStore,
                telemetryProvider = telemetryProvider,
                debuggingAuditProvider = debuggingAuditProvider,
                preferencesRepository = preferencesRepository,
                diagnostics = diagnostics
            ) as T
        }
    }
}
