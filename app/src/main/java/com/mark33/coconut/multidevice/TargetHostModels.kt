package com.mark33.coconut.multidevice

import com.mark33.coconut.core.ReadinessState

enum class TargetHostPhase(
    val label: String,
    val statusState: ReadinessState
) {
    STOPPED("Stopped", ReadinessState.NOT_CONFIGURED),
    STARTING("Starting…", ReadinessState.ACTION_REQUIRED),
    STANDBY_ACTIVE("Standby Active", ReadinessState.READY),
    STOPPED_BY_ROLE_CHANGE("Stopped · Controller Role", ReadinessState.ACTION_REQUIRED),
    STOPPED_BY_REVOCATION("Stopped · Revoked", ReadinessState.FAILED),
    STOPPED_BY_PERMISSION_LOSS("Stopped · Permission Lost", ReadinessState.FAILED),
    STOPPED_BY_OS_TIMEOUT("Stopped · OS Timeout", ReadinessState.ACTION_REQUIRED),
    START_BLOCKED("Start Blocked", ReadinessState.FAILED)
}

data class LocalTargetAuditSnapshot(
    val apiLevel: Int = 0,
    val androidRelease: String = "Unknown",
    val manufacturer: String = "Android",
    val model: String = "Device",
    val hasCameraFlash: Boolean = false,
    val supportsWifiDirect: Boolean = false,
    val supportsWifiAware: Boolean = false,
    val supportsBle: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val isDeviceLocked: Boolean = false,
    val cameraPermissionGranted: Boolean = false,
    val audioPermissionGranted: Boolean = false,
    val accessibilityGestureEnabled: Boolean = false,
    val auditedAtUtc: String? = null
) {
    val deviceSummary: String
        get() {
            val cleanModel = model.trim()
            val cleanMfg = manufacturer.trim()
            val label = if (cleanModel.startsWith(cleanMfg, ignoreCase = true)) {
                cleanModel
            } else {
                "$cleanMfg $cleanModel".trim()
            }
            return "$label · Android $androidRelease (API $apiLevel)"
        }

    val hardwareSummary: String
        get() {
            val flags = buildList {
                if (hasCameraFlash) add("Flash")
                if (supportsWifiDirect) add("Wi-Fi Direct")
                if (supportsWifiAware) add("Wi-Fi Aware")
                if (supportsBle) add("BLE")
            }
            return if (flags.isEmpty()) "No optional radio/flash flags reported" else flags.joinToString(" · ")
        }
}

data class TargetScopeDefinition(
    val id: String,
    val title: String,
    val summary: String,
    val sensitive: Boolean
)

object TargetScopeRegistry {
    const val SCOPE_DIAGNOSTICS = "diagnostics"
    const val SCOPE_TELEMETRY = "telemetry"
    const val SCOPE_FLASHLIGHT = "flashlight"
    const val SCOPE_FILES = "files"
    const val SCOPE_CAMERA = "camera"
    const val SCOPE_AUDIO = "audio"
    const val SCOPE_CLIPBOARD = "clipboard"

    val scopes: List<TargetScopeDefinition> = listOf(
        TargetScopeDefinition(
            id = SCOPE_DIAGNOSTICS,
            title = "Redacted Diagnostics",
            summary = "Share local OS/API readiness and redacted logs with paired controllers.",
            sensitive = false
        ),
        TargetScopeDefinition(
            id = SCOPE_TELEMETRY,
            title = "Hardware Telemetry",
            summary = "Expose timestamped battery, storage, RAM, thermal, network, and brightness metrics.",
            sensitive = false
        ),
        TargetScopeDefinition(
            id = SCOPE_FLASHLIGHT,
            title = "Flashlight / Torch",
            summary = "Allow paired controllers to toggle rear camera torch when flash hardware exists.",
            sensitive = false
        ),
        TargetScopeDefinition(
            id = SCOPE_FILES,
            title = "Scoped Folder Files (SAF)",
            summary = "Allow browsing & verified transfer only inside your single SAF-granted folder.",
            sensitive = true
        ),
        TargetScopeDefinition(
            id = SCOPE_CAMERA,
            title = "Visible Camera Capture",
            summary = "Allow foreground photo/video capture with Android privacy indicator (MD5).",
            sensitive = true
        ),
        TargetScopeDefinition(
            id = SCOPE_AUDIO,
            title = "Visible Microphone Capture",
            summary = "Allow foreground microphone recording with independent mic permission (MD5).",
            sensitive = true
        ),
        TargetScopeDefinition(
            id = SCOPE_CLIPBOARD,
            title = "Explicit Session Clipboard",
            summary = "Allow explicit per-session clipboard actions while Coconut is visible (no silent sync).",
            sensitive = true
        )
    )

    val validIds: Set<String> = scopes.map { it.id }.toSet()

    val defaultAllowedScopes: Set<String> = setOf(
        SCOPE_DIAGNOSTICS,
        SCOPE_TELEMETRY
    )
}

data class TargetHostRuntimeState(
    val phase: TargetHostPhase = TargetHostPhase.STOPPED,
    val isServiceRunning: Boolean = false,
    val activeTargetId: String? = null,
    val startedAtUtc: String? = null,
    val lastStoppedAtUtc: String? = null,
    val statusMessage: String = "Target Host standby is stopped. Local-only MD2 foundation (MD3 LAN transport staged next).",
    val recoveredFromProcessDeath: Boolean = false,
    val revocationSignalCount: Int = 0
)
