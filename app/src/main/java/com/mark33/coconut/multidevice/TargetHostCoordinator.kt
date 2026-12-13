package com.mark33.coconut.multidevice

import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface TargetHostStartCheck {
    data object Allowed : TargetHostStartCheck
    data class Blocked(val reason: String, val repairHint: String) : TargetHostStartCheck
}

/**
 * Pure Kotlin state machine for Batch MD2 Android Target Host lifecycle,
 * enforcing visible-notification, role-downgrade, identity-revocation,
 * permission-loss, OS-timeout, and process-recreation guardrails.
 */
class TargetHostCoordinator(
    private val diagnostics: DiagnosticsRecorder,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) {
    private val _state = MutableStateFlow(TargetHostRuntimeState())
    val state: StateFlow<TargetHostRuntimeState> = _state.asStateFlow()

    fun evaluateStartEligibility(
        role: DeviceRole,
        localTargetId: String?,
        notificationsEnabled: Boolean
    ): TargetHostStartCheck {
        if (role == DeviceRole.CONTROLLER) {
            return TargetHostStartCheck.Blocked(
                reason = "Device role is set to Controller-only. Target Host requires Target / Host or Controller + Target role.",
                repairHint = "Switch device role to Controller + Target or Target / Host to start standby."
            )
        }
        if (localTargetId.isNullOrBlank()) {
            return TargetHostStartCheck.Blocked(
                reason = "No Android Keystore device identity exists yet.",
                repairHint = "Generate your local Keystore identity in the Pairing tab first."
            )
        }
        if (!notificationsEnabled) {
            return TargetHostStartCheck.Blocked(
                reason = "Android notification permission is disabled. Target Host never runs without a visible ongoing notification.",
                repairHint = "Grant Android notification permission for Coconut and retry."
            )
        }
        return TargetHostStartCheck.Allowed
    }

    fun markStarting(targetId: String) {
        _state.update {
            it.copy(
                phase = TargetHostPhase.STARTING,
                activeTargetId = targetId,
                recoveredFromProcessDeath = false,
                statusMessage = "Starting visible Android Target Host standby service…"
            )
        }
    }

    fun onServiceStarted(targetId: String) {
        val now = nowUtcProvider()
        diagnostics.record(
            severity = DiagnosticSeverity.INFO,
            component = "target_host.service",
            message = "Android Target Host standby started ($targetId). Visible ongoing notification active; LAN transport staged for MD3."
        )
        _state.update {
            it.copy(
                phase = TargetHostPhase.STANDBY_ACTIVE,
                isServiceRunning = true,
                activeTargetId = targetId,
                startedAtUtc = now,
                recoveredFromProcessDeath = false,
                statusMessage = "Target Host standby is active with visible notification. Awaiting MD3 trusted LAN transport."
            )
        }
    }

    fun stopHost(reason: String = "Stopped by owner") {
        val now = nowUtcProvider()
        val wasRunning = _state.value.isServiceRunning
        if (wasRunning) {
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "target_host.service",
                message = "Android Target Host standby stopped: $reason."
            )
        }
        _state.update {
            it.copy(
                phase = TargetHostPhase.STOPPED,
                isServiceRunning = false,
                lastStoppedAtUtc = now,
                statusMessage = "Target Host stopped ($reason)."
            )
        }
    }

    /**
     * Enforces owner policy: switching role back to Controller-only stops Target Host immediately.
     * Returns true if the host was active and must be torn down by the Android service controller.
     */
    fun onRoleDowngradedToController(): Boolean {
        val current = _state.value
        if (!current.isServiceRunning && current.phase != TargetHostPhase.STARTING) {
            return false
        }
        val now = nowUtcProvider()
        diagnostics.record(
            severity = DiagnosticSeverity.WARNING,
            component = "target_host.role",
            message = "Auto-stopped Android Target Host and cleared active target grants after switching to Controller-only role."
        )
        _state.update {
            it.copy(
                phase = TargetHostPhase.STOPPED_BY_ROLE_CHANGE,
                isServiceRunning = false,
                lastStoppedAtUtc = now,
                statusMessage = "Target Host auto-stopped and grants cleared because role switched to Controller-only."
            )
        }
        return true
    }

    /**
     * Enforces owner policy: revoking identity or tapping Revoke stops Target Host immediately
     * and signals ViewModel to wipe persisted target scope grants.
     */
    fun onRevoked(reason: String = "Target host trust & grants revoked"): Boolean {
        val now = nowUtcProvider()
        diagnostics.record(
            severity = DiagnosticSeverity.WARNING,
            component = "target_host.revoke",
            message = "Android Target Host stopped on revocation: $reason."
        )
        _state.update {
            it.copy(
                phase = TargetHostPhase.STOPPED_BY_REVOCATION,
                isServiceRunning = false,
                activeTargetId = null,
                lastStoppedAtUtc = now,
                statusMessage = "Target Host stopped and target grants cleared ($reason).",
                revocationSignalCount = it.revocationSignalCount + 1
            )
        }
        return true
    }

    /**
     * Enforces owner policy: losing notification permission immediately stops Target Host
     * so it can never run invisibly.
     */
    fun onNotificationPermissionLost(): Boolean {
        val current = _state.value
        if (!current.isServiceRunning && current.phase != TargetHostPhase.STARTING) {
            return false
        }
        val now = nowUtcProvider()
        diagnostics.record(
            severity = DiagnosticSeverity.WARNING,
            component = "target_host.permission",
            message = "Auto-stopped Android Target Host because Android notification permission was revoked (zero hidden-service policy).",
            repairHint = "Re-enable Coconut notifications in Android Settings before starting Target Host again."
        )
        _state.update {
            it.copy(
                phase = TargetHostPhase.STOPPED_BY_PERMISSION_LOSS,
                isServiceRunning = false,
                lastStoppedAtUtc = now,
                statusMessage = "Auto-stopped: Android notification permission was revoked."
            )
        }
        return true
    }

    fun onStartBlocked(reason: String, repairHint: String = "Resolve the requirement above and retry.") {
        diagnostics.record(
            severity = DiagnosticSeverity.WARNING,
            component = "target_host.service",
            message = "Target Host start blocked: $reason",
            repairHint = repairHint
        )
        _state.update {
            it.copy(
                phase = TargetHostPhase.START_BLOCKED,
                isServiceRunning = false,
                statusMessage = reason
            )
        }
    }

    fun onOsTimeout() {
        val now = nowUtcProvider()
        diagnostics.record(
            severity = DiagnosticSeverity.WARNING,
            component = "target_host.os_timeout",
            message = "Android OS foreground service timeout reached for Target Host. Stopped cleanly.",
            repairHint = "Restart Target Host from Coconut when you are ready to host again."
        )
        _state.update {
            it.copy(
                phase = TargetHostPhase.STOPPED_BY_OS_TIMEOUT,
                isServiceRunning = false,
                lastStoppedAtUtc = now,
                statusMessage = "Stopped cleanly after Android foreground service timeout."
            )
        }
    }

    fun onProcessRecreatedCleanly() {
        val now = nowUtcProvider()
        diagnostics.record(
            severity = DiagnosticSeverity.INFO,
            component = "target_host.recovery",
            message = "Process recreated: Target Host recovered honestly in Stopped state (zero phantom active host)."
        )
        _state.update {
            it.copy(
                phase = TargetHostPhase.STOPPED,
                isServiceRunning = false,
                lastStoppedAtUtc = now,
                recoveredFromProcessDeath = true,
                statusMessage = "Recovered safely after app restart. Start Target Host manually when needed."
            )
        }
    }
}
