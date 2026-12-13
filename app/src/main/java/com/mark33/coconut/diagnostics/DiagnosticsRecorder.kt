package com.mark33.coconut.diagnostics

import com.mark33.coconut.connection.CompanionConnectionState
import com.mark33.coconut.core.Mark33Error
import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.dashboard.MetricReading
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
            Regex("(?i)(private[_\\s-]?key\\s*[:=]\\s*)\\S+"),
            Regex("(?i)(secret\\s*[:=]\\s*)\\S+"),
            Regex("(?i)(token\\s*[:=]\\s*)\\S+"),
            Regex("(?i)(password\\s*[:=]\\s*)\\S+")
        )

        fun redactSensitivePatterns(input: String): String {
            var output = input
            for (pattern in SECRET_PATTERNS) {
                output = pattern.replace(output, "$1[REDACTED]")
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
        androidVersionLabel: String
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

        val telemetryAvailableCount = listOf(
            telemetry.battery,
            telemetry.storage,
            telemetry.memory,
            telemetry.thermal
        ).count { it is MetricReading.Available }

        val telemetryState = when {
            telemetryAvailableCount >= 3 -> ReadinessState.READY
            telemetryAvailableCount > 0 -> ReadinessState.ACTION_REQUIRED
            else -> ReadinessState.NOT_CONFIGURED
        }
        val telemetryCheck = ReadinessCheckItem(
            id = "local_telemetry",
            title = "Local Hardware Telemetry",
            state = telemetryState,
            detail = "$telemetryAvailableCount of 4 on-device sensors reporting live data ($androidVersionLabel).",
            repairGuidance = "Unavailable sensors degrade cleanly without affecting pairing or app stability."
        )

        val firebaseCheck = ReadinessCheckItem(
            id = "firebase_policy",
            title = "Local-First Cloud Policy",
            state = ReadinessState.READY,
            detail = ProtocolContractInfo.FIREBASE_STATUS,
            repairGuidance = "Zero cloud SDKs active; private keys and telemetry never leave this device."
        )

        return listOf(keystoreCheck, companionCheck, telemetryCheck, firebaseCheck)
    }
}
