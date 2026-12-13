package com.mark33.coconut.connection

import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.random.Random

enum class SessionNetworkState(val label: String) {
    WIFI_CONNECTED("Wi-Fi Active"),
    CELLULAR_ONLY("Cellular Only"),
    OFFLINE("Offline"),
    UNKNOWN("Checking Network")
}

enum class PersistentSessionPhase(val label: String, val readinessState: ReadinessState) {
    STOPPED("Stopped", ReadinessState.NOT_CONFIGURED),
    STARTING("Starting Service", ReadinessState.ACTION_REQUIRED),
    PROBING("Probing Companion", ReadinessState.ACTION_REQUIRED),
    BACKOFF_WAITING("Backoff Retry", ReadinessState.ACTION_REQUIRED),
    PAUSED_OFFLINE("Paused · Offline", ReadinessState.ACTION_REQUIRED),
    BACKOFF_EXHAUSTED("Backoff Exhausted", ReadinessState.FAILED),
    STOPPED_OS_TIMEOUT("Stopped · OS Quota", ReadinessState.ACTION_REQUIRED),
    START_BLOCKED_ERROR("Start Blocked", ReadinessState.FAILED)
}

data class PersistentSessionState(
    val phase: PersistentSessionPhase = PersistentSessionPhase.STOPPED,
    val isServiceRunning: Boolean = false,
    val isCompanionConnected: Boolean = false,
    val networkState: SessionNetworkState = SessionNetworkState.UNKNOWN,
    val heartbeatIntervalSeconds: Int = 15,
    val heartbeatCount: Int = 0,
    val retryAttempt: Int = 0,
    val maxRetries: Int = 6,
    val nextRetryDelayMs: Long? = null,
    val secondsUntilNextRetry: Int = 0,
    val lastHeartbeatUtc: String? = null,
    val statusMessage: String = "Persistent session stopped. Tap Start Session to enable foreground monitoring.",
    val lastStopReason: String? = null
)

interface SessionServiceController {
    val sessionState: StateFlow<PersistentSessionState>
    fun startSession()
    fun reconnectNow()
    fun disconnect(reason: String = "Disconnected by owner")
    fun stopOnIdentityRevoked()
}

/**
 * Process-scoped persistent session state machine decoupled from UI lifecycle.
 * Implements a 15-second heartbeat cadence and bounded 6-attempt jittered exponential backoff.
 * Never fabricates a connected Windows peer.
 */
class PersistentSessionCoordinator(
    private val diagnostics: DiagnosticsRecorder,
    private val hasLocalIdentityProvider: suspend () -> Boolean,
    private val reconnectPolicy: ReconnectPolicy = ReconnectPolicy(
        initialDelayMs = 1_000L,
        maxDelayMs = 30_000L,
        maxAttempts = 6,
        jitterRatio = 0.2
    ),
    val heartbeatIntervalMs: Long = 15_000L,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val tickStepMs: Long = 1_000L,
    private val jitterProvider: () -> Double = { Random.nextDouble() },
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) {
    private val _state = MutableStateFlow(
        PersistentSessionState(
            heartbeatIntervalSeconds = (heartbeatIntervalMs / 1_000L).toInt().coerceAtLeast(1),
            maxRetries = reconnectPolicy.maxAttempts
        )
    )
    val state: StateFlow<PersistentSessionState> = _state.asStateFlow()

    private var loopJob: Job? = null

    fun startSession(initialNetwork: SessionNetworkState = _state.value.networkState) {
        loopJob?.cancel()
        diagnostics.record(
            severity = DiagnosticSeverity.INFO,
            component = "session.service",
            message = "Started persistent foreground session monitor (heartbeat=${heartbeatIntervalMs / 1000}s, maxRetries=${reconnectPolicy.maxAttempts})."
        )
        _state.update {
            it.copy(
                phase = PersistentSessionPhase.STARTING,
                isServiceRunning = true,
                isCompanionConnected = false,
                networkState = initialNetwork,
                retryAttempt = 0,
                nextRetryDelayMs = null,
                secondsUntilNextRetry = 0,
                lastStopReason = null,
                statusMessage = "Foreground session active. Preparing companion probe…"
            )
        }
        launchProbeLoop()
    }

    fun onNetworkStateChanged(newNetwork: SessionNetworkState) {
        val prev = _state.value
        if (prev.networkState == newNetwork) return

        _state.update { it.copy(networkState = newNetwork) }

        if (!prev.isServiceRunning) return

        when (newNetwork) {
            SessionNetworkState.OFFLINE -> {
                loopJob?.cancel()
                loopJob = null
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "session.network",
                    message = "Device went offline; paused companion reconnect loop to save battery.",
                    repairHint = "Reconnect Wi-Fi on the same LAN as your Windows companion to resume."
                )
                _state.update {
                    it.copy(
                        phase = PersistentSessionPhase.PAUSED_OFFLINE,
                        isCompanionConnected = false,
                        nextRetryDelayMs = null,
                        secondsUntilNextRetry = 0,
                        statusMessage = "Network offline. Monitoring paused until local Wi-Fi returns."
                    )
                }
            }
            SessionNetworkState.WIFI_CONNECTED -> {
                if (prev.phase == PersistentSessionPhase.PAUSED_OFFLINE ||
                    prev.phase == PersistentSessionPhase.BACKOFF_EXHAUSTED
                ) {
                    diagnostics.record(
                        severity = DiagnosticSeverity.INFO,
                        component = "session.network",
                        message = "Local Wi-Fi restored; resetting backoff and probing companion."
                    )
                    _state.update { it.copy(retryAttempt = 0) }
                    launchProbeLoop()
                }
            }
            SessionNetworkState.CELLULAR_ONLY -> {
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "session.network",
                    message = "Active network switched to cellular; local LAN Windows companion unreachable over cellular.",
                    repairHint = "Connect to local Wi-Fi for direct LAN pairing and heartbeats."
                )
            }
            SessionNetworkState.UNKNOWN -> Unit
        }
    }

    fun reconnectNow() {
        val current = _state.value
        if (!current.isServiceRunning) {
            startSession(current.networkState)
            return
        }
        if (current.networkState == SessionNetworkState.OFFLINE) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "session.reconnect",
                message = "Manual reconnect requested while device is offline.",
                repairHint = "Enable Wi-Fi first, then retry manual reconnect."
            )
            _state.update {
                it.copy(
                    phase = PersistentSessionPhase.PAUSED_OFFLINE,
                    statusMessage = "Cannot probe while offline. Connect to local Wi-Fi and retry."
                )
            }
            return
        }

        diagnostics.record(
            severity = DiagnosticSeverity.INFO,
            component = "session.reconnect",
            message = "Manual reconnect triggered by owner; resetting backoff counter to 0/${reconnectPolicy.maxAttempts}."
        )
        _state.update {
            it.copy(
                retryAttempt = 0,
                nextRetryDelayMs = null,
                secondsUntilNextRetry = 0,
                statusMessage = "Manual reconnect triggered…"
            )
        }
        launchProbeLoop()
    }

    fun disconnect(reason: String = "Disconnected by owner") {
        loopJob?.cancel()
        loopJob = null
        diagnostics.record(
            severity = DiagnosticSeverity.INFO,
            component = "session.service",
            message = "Persistent session stopped: $reason."
        )
        _state.update {
            it.copy(
                phase = PersistentSessionPhase.STOPPED,
                isServiceRunning = false,
                isCompanionConnected = false,
                retryAttempt = 0,
                nextRetryDelayMs = null,
                secondsUntilNextRetry = 0,
                lastStopReason = reason,
                statusMessage = "Disconnected ($reason)."
            )
        }
    }

    fun onIdentityRevoked() {
        if (!_state.value.isServiceRunning && _state.value.phase == PersistentSessionPhase.STOPPED) {
            return
        }
        loopJob?.cancel()
        loopJob = null
        diagnostics.record(
            severity = DiagnosticSeverity.WARNING,
            component = "session.revoke",
            message = "Stopped persistent session automatically because AndroidKeyStore identity was revoked.",
            repairHint = "Generate a new device identity in Pairing before starting a new session."
        )
        _state.update {
            it.copy(
                phase = PersistentSessionPhase.STOPPED,
                isServiceRunning = false,
                isCompanionConnected = false,
                retryAttempt = 0,
                nextRetryDelayMs = null,
                secondsUntilNextRetry = 0,
                lastStopReason = "AndroidKeyStore identity revoked",
                statusMessage = "Session stopped after device identity revocation."
            )
        }
    }

    fun onOsTimeout() {
        loopJob?.cancel()
        loopJob = null
        diagnostics.record(
            severity = DiagnosticSeverity.WARNING,
            component = "session.timeout",
            message = "Android 15 dataSync foreground service reached OS time limit; service stopped cleanly.",
            repairHint = "Restart the persistent session from Coconut when needed. Android 15 enforces a 6-hour dataSync quota per 24 hours."
        )
        _state.update {
            it.copy(
                phase = PersistentSessionPhase.STOPPED_OS_TIMEOUT,
                isServiceRunning = false,
                isCompanionConnected = false,
                nextRetryDelayMs = null,
                secondsUntilNextRetry = 0,
                lastStopReason = "Android 15 dataSync OS time quota reached",
                statusMessage = "Stopped cleanly on Android 15 foreground service quota. Tap Start Session to resume."
            )
        }
    }

    fun onStartBlocked(detail: String) {
        loopJob?.cancel()
        loopJob = null
        diagnostics.record(
            severity = DiagnosticSeverity.ERROR,
            component = "session.service",
            message = "Foreground service start blocked by Android OS: $detail",
            repairHint = "Bring Coconut to the foreground, check notification/battery settings, and tap Start Session again."
        )
        _state.update {
            it.copy(
                phase = PersistentSessionPhase.START_BLOCKED_ERROR,
                isServiceRunning = false,
                isCompanionConnected = false,
                lastStopReason = detail,
                statusMessage = "Android blocked foreground service start. Open Coconut and check battery/notification settings."
            )
        }
    }

    private fun launchProbeLoop() {
        loopJob?.cancel()
        loopJob = scope.launch {
            while (_state.value.isServiceRunning) {
                val net = _state.value.networkState
                if (net == SessionNetworkState.OFFLINE) {
                    _state.update {
                        it.copy(
                            phase = PersistentSessionPhase.PAUSED_OFFLINE,
                            isCompanionConnected = false,
                            nextRetryDelayMs = null,
                            secondsUntilNextRetry = 0,
                            statusMessage = "Network offline. Monitoring paused until local Wi-Fi returns."
                        )
                    }
                    return@launch
                }

                val sampledAt = nowUtcProvider()
                val attemptIndex = _state.value.retryAttempt
                val hasIdentity = try {
                    hasLocalIdentityProvider()
                } catch (_: Exception) {
                    false
                }

                _state.update {
                    it.copy(
                        phase = PersistentSessionPhase.PROBING,
                        heartbeatCount = it.heartbeatCount + 1,
                        lastHeartbeatUtc = sampledAt,
                        isCompanionConnected = false,
                        statusMessage = when {
                            !hasIdentity -> "Probe #${it.heartbeatCount + 1}: No Keystore identity generated yet."
                            net == SessionNetworkState.CELLULAR_ONLY -> "Probe #${it.heartbeatCount + 1}: Cellular active; local LAN companion requires Wi-Fi."
                            else -> "Probe #${it.heartbeatCount + 1}: Checking for Windows MARK 33 Companion…"
                        }
                    )
                }

                // Truthful Phase 3 boundary: Windows LAN/mTLS host is not yet connected.
                val nextDelay = reconnectPolicy.nextDelayMs(attemptIndex, jitterProvider())
                if (nextDelay == null) {
                    diagnostics.record(
                        severity = DiagnosticSeverity.WARNING,
                        component = "session.backoff",
                        message = "Reached retry cap (${reconnectPolicy.maxAttempts}/${reconnectPolicy.maxAttempts}) with no Windows companion response; paused to prevent retry storm.",
                        repairHint = "Verify Windows MARK 33 Companion is online on the same Wi-Fi, then tap Reconnect Now."
                    )
                    _state.update {
                        it.copy(
                            phase = PersistentSessionPhase.BACKOFF_EXHAUSTED,
                            isCompanionConnected = false,
                            nextRetryDelayMs = null,
                            secondsUntilNextRetry = 0,
                            statusMessage = "Retry cap reached (${reconnectPolicy.maxAttempts}/${reconnectPolicy.maxAttempts}). Waiting for Wi-Fi change or manual Reconnect."
                        )
                    }
                    return@launch
                }

                val nextAttemptNumber = attemptIndex + 1
                var remainingMs = nextDelay
                while (remainingMs > 0L && _state.value.isServiceRunning) {
                    val remainingSec = ceil(remainingMs / 1_000.0).toInt().coerceAtLeast(1)
                    _state.update {
                        it.copy(
                            phase = PersistentSessionPhase.BACKOFF_WAITING,
                            retryAttempt = nextAttemptNumber,
                            nextRetryDelayMs = nextDelay,
                            secondsUntilNextRetry = remainingSec,
                            statusMessage = "Awaiting Windows Companion · Retry $nextAttemptNumber/${reconnectPolicy.maxAttempts} in ${remainingSec}s"
                        )
                    }
                    val step = minOf(tickStepMs, remainingMs)
                    delay(step)
                    remainingMs -= step
                }
            }
        }
    }
}
