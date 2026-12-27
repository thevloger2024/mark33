package com.mark33.coconut.diagnostics

import com.mark33.coconut.connection.BatteryOptimizationSnapshot
import com.mark33.coconut.connection.CompanionConnectionState
import com.mark33.coconut.connection.PersistentSessionState
import com.mark33.coconut.connection.ScreenSessionState
import com.mark33.coconut.core.Mark33Error
import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.files.GrantedFolderInfo
import com.mark33.coconut.media.CaptureSessionState
import com.mark33.coconut.pairing.SetupStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

enum class DiagnosticSeverity(val label: String) {
    INFO("Info"),
    WARNING("Warning"),
    ERROR("Error")
}

data class DiagnosticEvent(
    val correlationId: String,
    val timestampUtc: String,
    val severity: DiagnosticSeverity,
    val component: String,
    val message: String,
    val repairHint: String
)

data class ReadinessCheckItem(
    val id: String,
    val title: String,
    val state: ReadinessState,
    val detail: String,
    val repairGuidance: String
)

class DiagnosticsRecorder(
    private val maxEvents: Int = 100,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) {
    private val counter = AtomicInteger(1000)
    private val _events = MutableStateFlow<List<DiagnosticEvent>>(emptyList())
    val events: StateFlow<List<DiagnosticEvent>> = _events.asStateFlow()

    fun nextCorrelationId(): String = "M33-${counter.incrementAndGet()}"

    fun record(
        severity: DiagnosticSeverity,
        component: String,
        message: String,
        repairHint: String = "No action required."
    ): DiagnosticEvent {
        val event = DiagnosticEvent(
            correlationId = nextCorrelationId(),
            timestampUtc = nowUtcProvider(),
            severity = severity,
            component = component,
            message = redactSensitivePatterns(message),
            repairHint = redactSensitivePatterns(repairHint)
        )
        _events.update { current ->
            (listOf(event) + current).take(maxEvents)
        }
        return event
    }

    fun toMark33Error(
        code: String,
        component: String,
        userMessage: String,
        diagnosticDetail: String,
        retryable: Boolean,
        requiredAction: String
    ): Mark33Error {
        val event = record(
            severity = DiagnosticSeverity.ERROR,
            component = component,
            message = "$code: $diagnosticDetail",
            repairHint = requiredAction
        )
        return Mark33Error(
            code = code,
            userMessage = userMessage,
            diagnosticDetail = redactSensitivePatterns(diagnosticDetail),
            retryable = retryable,
            requiredAction = requiredAction,
            component = component,
            timestampUtc = event.timestampUtc,
            correlationId = event.correlationId
        )
    }

    fun clear() {
        _events.value = emptyList()
    }

    companion object {
        private val SECRET_PATTERNS = listOf(
            Regex("(?i)(private[_\\s-]?key\\s*[:=]\\s*)(?:\\[REDACTED\\]|[^\\s\"',}\\]\\\\]+)"),
            Regex("(?i)(secret\\s*[:=]\\s*)(?:\\[REDACTED\\]|[^\\s\"',}\\]\\\\]+)"),
            Regex("(?i)(token\\s*[:=]\\s*)(?:\\[REDACTED\\]|[^\\s\"',}\\]\\\\]+)"),
            Regex("(?i)(password\\s*[:=]\\s*)(?:\\[REDACTED\\]|[^\\s\"',}\\]\\\\]+)"),
            Regex("(?i)(bearer\\s+)[A-Za-z0-9._\\-+/=]+"),
            Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----[\\s\\S]*?-----END [A-Z ]*PRIVATE KEY-----")
        )

        fun redactSensitivePatterns(input: String): String {
            var output = input
            for (pattern in SECRET_PATTERNS) {
                output = if (pattern.pattern.startsWith("-----BEGIN")) {
                    pattern.replace(output, "[REDACTED_PRIVATE_KEY_BLOCK]")
                } else {
                    pattern.replace(output, "$1[REDACTED]")
                }
            }
            return output
        }
    }
}

object ReadinessAuditBuilder {
    fun buildChecks(
        keystoreAvailable: Boolean,
        setupStatus: SetupStatus,
        connectionState: CompanionConnectionState,
        telemetry: DeviceTelemetrySnapshot,
        androidVersionLabel: String,
        sessionState: PersistentSessionState = PersistentSessionState(),
        batteryOptimization: BatteryOptimizationSnapshot = BatteryOptimizationSnapshot(),
        allowlistedAppCount: Int = 0,
        hasWakeMac: Boolean = false,
        grantedFolder: GrantedFolderInfo? = null,
        captureState: CaptureSessionState = CaptureSessionState(),
        screenSessionState: ScreenSessionState = ScreenSessionState.Idle()
    ): List<ReadinessCheckItem> {
        val keystoreCheck = if (keystoreAvailable) {
            when (setupStatus) {
                is SetupStatus.IdentityReadyAwaitingPeer,
                is SetupStatus.PairingOfferActive,
                is SetupStatus.OfferExpired -> ReadinessCheckItem(
                    id = "keystore_identity",
                    title = "Android Keystore Device Identity",
                    state = ReadinessState.READY,
                    detail = "EC P-256 identity key present inside AndroidKeyStore.",
                    repairGuidance = "Private key remains hardware/OS-protected and unexportable."
                )
                is SetupStatus.Error -> ReadinessCheckItem(
                    id = "keystore_identity",
                    title = "Android Keystore Device Identity",
                    state = ReadinessState.FAILED,
                    detail = setupStatus.error.userMessage,
                    repairGuidance = setupStatus.error.requiredAction
                )
                else -> ReadinessCheckItem(
                    id = "keystore_identity",
                    title = "Android Keystore Device Identity",
                    state = ReadinessState.ACTION_REQUIRED,
                    detail = "Keystore is available, but no Coconut key pair has been generated yet.",
                    repairGuidance = "Open the Pairing tab and tap Generate Keystore Identity."
                )
            }
        } else {
            ReadinessCheckItem(
                id = "keystore_identity",
                title = "Android Keystore Device Identity",
                state = ReadinessState.UNSUPPORTED,
                detail = "AndroidKeyStore provider is unavailable in this runtime.",
                repairGuidance = "Test on an Android device or standard emulator with Keystore enabled."
            )
        }

        val companionCheck = ReadinessCheckItem(
            id = "windows_companion",
            title = "Windows ${ProtocolContractInfo.COMPANION_NAME} Link",
            state = ReadinessState.ACTION_REQUIRED,
            detail = "${connectionState.label} · ${connectionState.transport.label}",
            repairGuidance = "Complete mutual pairing once the Windows MARK 33 Companion LAN/USB host is online (Phase 2–3)."
        )

        val persistentSessionCheck = ReadinessCheckItem(
            id = "persistent_session",
            title = "Persistent Companion Session",
            state = sessionState.phase.readinessState,
            detail = "${sessionState.phase.label} · ${sessionState.networkState.label} · Local probe #${sessionState.probeCount}",
            repairGuidance = sessionState.statusMessage
        )

        val batteryOptimizationCheck = when (val reading = batteryOptimization.ignoringBatteryOptimizations) {
            is MetricReading.Available -> if (reading.value) {
                ReadinessCheckItem(
                    id = "battery_optimization",
                    title = "Battery & Background Restrictions",
                    state = ReadinessState.READY,
                    detail = "Unrestricted · Android battery optimization is disabled for Coconut.",
                    repairGuidance = "Recommended for POCO M6 5G HyperOS foreground service reliability."
                )
            } else {
                ReadinessCheckItem(
                    id = "battery_optimization",
                    title = "Battery & Background Restrictions",
                    state = ReadinessState.ACTION_REQUIRED,
                    detail = "Battery Optimized · HyperOS / Doze may throttle background probes while screen is off.",
                    repairGuidance = "Open Battery Optimization Settings below and set Coconut to Unrestricted / No restrictions."
                )
            }
            is MetricReading.Loading -> ReadinessCheckItem(
                id = "battery_optimization",
                title = "Battery & Background Restrictions",
                state = ReadinessState.NOT_CONFIGURED,
                detail = "Inspecting Android PowerManager battery optimization status…",
                repairGuidance = "Run Self-Check to refresh on-device battery optimization state."
            )
            is MetricReading.Unavailable -> ReadinessCheckItem(
                id = "battery_optimization",
                title = "Battery & Background Restrictions",
                state = ReadinessState.UNSUPPORTED,
                detail = reading.reason,
                repairGuidance = "Verify Coconut battery saver mode manually in Android App Info."
            )
            is MetricReading.Error -> ReadinessCheckItem(
                id = "battery_optimization",
                title = "Battery & Background Restrictions",
                state = ReadinessState.FAILED,
                detail = reading.message,
                repairGuidance = "Open Android App Info -> Battery to set Coconut to Unrestricted."
            )
        }

        val telemetryAvailableCount = telemetry.allReadings().count { it is MetricReading.Available }

        val telemetryState = when {
            telemetryAvailableCount >= 4 -> ReadinessState.READY
            telemetryAvailableCount > 0 -> ReadinessState.ACTION_REQUIRED
            else -> ReadinessState.NOT_CONFIGURED
        }
        val telemetryCheck = ReadinessCheckItem(
            id = "local_telemetry",
            title = "Local Hardware Telemetry",
            state = telemetryState,
            detail = "$telemetryAvailableCount of 8 on-device sensors reporting live data ($androidVersionLabel).",
            repairGuidance = "Zero-permission telemetry: restricted radio sensors show Unavailable cleanly without blocking app stability."
        )

        val scopedFilesCheck = if (grantedFolder != null) {
            ReadinessCheckItem(
                id = "scoped_files",
                title = "Scoped Device Files (SAF)",
                state = ReadinessState.READY,
                detail = "Persistable SAF folder granted: ${grantedFolder.displayName}.",
                repairGuidance = "Open Device Files from Home to browse, compute SHA-256 TransferOffers, or revoke folder access."
            )
        } else {
            ReadinessCheckItem(
                id = "scoped_files",
                title = "Scoped Device Files (SAF)",
                state = ReadinessState.NOT_CONFIGURED,
                detail = "No SAF folder granted yet (zero broad storage permissions used).",
                repairGuidance = "Open Device Files from Home and pick a single folder using Android Storage Access Framework."
            )
        }

        val pcControlState = when {
            allowlistedAppCount > 0 && hasWakeMac -> ReadinessState.READY
            allowlistedAppCount > 0 || hasWakeMac -> ReadinessState.ACTION_REQUIRED
            else -> ReadinessState.NOT_CONFIGURED
        }
        val pcControlCheck = ReadinessCheckItem(
            id = "pc_control_readiness",
            title = "PC Control Allowlist & Wake-on-LAN",
            state = pcControlState,
            detail = "$allowlistedAppCount allowlisted Windows app(s) · Wake MAC ${if (hasWakeMac) "configured" else "not set"}.",
            repairGuidance = "Open PC Control from Home to configure allowlisted app IDs and your ASUS ExpertBook P1 MAC address."
        )

        val captureCheckState = when {
            captureState.cameraPermissionGranted && captureState.audioPermissionGranted -> ReadinessState.READY
            captureState.cameraPermissionGranted || captureState.audioPermissionGranted -> ReadinessState.ACTION_REQUIRED
            else -> ReadinessState.ACTION_REQUIRED
        }
        val captureCheck = ReadinessCheckItem(
            id = "capture_studio",
            title = "Consented Camera, Torch & Audio",
            state = captureCheckState,
            detail = "Camera=${if (captureState.cameraPermissionGranted) "Granted" else "On-Demand"} · Mic=${if (captureState.audioPermissionGranted) "Granted" else "On-Demand"} · Vault=${captureState.capturedAssets.size} item(s).",
            repairGuidance = "Foreground-only capture with automatic stop on app backgrounding. Open Capture Studio from Home to test photo, video, torch, or audio."
        )

        val fallbackEngineCheck = ReadinessCheckItem(
            id = "fallback_engines",
            title = "Screen Fallback & ADB Recovery",
            state = when (screenSessionState) {
                is ScreenSessionState.MediaProjectionActive -> ReadinessState.READY
                is ScreenSessionState.EngineFailure -> ReadinessState.FAILED
                else -> ReadinessState.ACTION_REQUIRED
            },
            detail = "${screenSessionState.activeEngine.displayName} · ${screenSessionState.statusLabel} (${screenSessionState.activeEngine.parityBadgeLabel}).",
            repairGuidance = "Open the Screen tab to launch fresh-consent MediaProjection fallback, test failover transitions, or copy USB/Wireless ADB recovery commands."
        )

        val firebaseCheck = ReadinessCheckItem(
            id = "firebase_policy",
            title = "Local-First Cloud Policy",
            state = ReadinessState.READY,
            detail = ProtocolContractInfo.FIREBASE_STATUS,
            repairGuidance = "Zero cloud SDKs active; private keys and telemetry never leave this device."
        )

        return listOf(
            keystoreCheck,
            persistentSessionCheck,
            batteryOptimizationCheck,
            fallbackEngineCheck,
            pcControlCheck,
            scopedFilesCheck,
            captureCheck,
            companionCheck,
            telemetryCheck,
            firebaseCheck
        )
    }
}
