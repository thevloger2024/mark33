package com.mark33.coconut.permissions

import com.mark33.coconut.core.ReadinessState

data class PermissionAuditItem(
    val permissionName: String,
    val featureScope: String,
    val state: ReadinessState,
    val rationale: String
)

/**
 * Transparent registry of Android permissions.
 * Phase 0/1 intentionally requests ZERO dangerous runtime permissions.
 */
object PermissionAuditRegistry {
    fun currentAudit(): List<PermissionAuditItem> = listOf(
        PermissionAuditItem(
            permissionName = "Device Identity & Local Telemetry",
            featureScope = "Phase 0/1 (Active)",
            state = ReadinessState.READY,
            rationale = "AndroidKeyStore, BatteryManager, StatFs, and MemoryInfo require zero dangerous permissions."
        ),
        PermissionAuditItem(
            permissionName = "ACCESS_NETWORK_STATE (Install-time Normal)",
            featureScope = "Phase 2 (Active · Wireless Debugging Check)",
            state = ReadinessState.READY,
            rationale = "Normal non-dangerous permission used strictly to detect active local Wi-Fi transport for Wireless Debugging readiness."
        ),
        PermissionAuditItem(
            permissionName = "POST_NOTIFICATIONS",
            featureScope = "Phase 3 (Persistent Companion Service)",
            state = ReadinessState.PLANNED,
            rationale = "Not requested yet. Needed only when foreground connection notification is enabled."
        ),
        PermissionAuditItem(
            permissionName = "CAMERA & RECORD_AUDIO",
            featureScope = "Phase 6 (Consented Capture)",
            state = ReadinessState.PLANNED,
            rationale = "Not requested yet. Requested separately on explicit user action with visible privacy indicators."
        ),
        PermissionAuditItem(
            permissionName = "MediaProjection Consent",
            featureScope = "Phase 7 (Fallback Stream)",
            state = ReadinessState.PLANNED,
            rationale = "Not requested yet. Android 14+ requires fresh per-session user consent."
        )
    )
}
