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
            permissionName = "FOREGROUND_SERVICE_DATA_SYNC (Install-time)",
            featureScope = "Phase 3 (Active · Persistent Session)",
            state = ReadinessState.READY,
            rationale = "Declares explicit dataSync foreground service type with Android 15 onTimeout() cleanup and visible notification."
        ),
        PermissionAuditItem(
            permissionName = "POST_NOTIFICATIONS (Runtime · Android 13+)",
            featureScope = "Phase 3 (Active · Requested on Start Session)",
            state = ReadinessState.ACTION_REQUIRED,
            rationale = "Requested politely when you start a persistent session so Android can display the ongoing status and Disconnect action."
        ),
        PermissionAuditItem(
            permissionName = "INTERNET (Install-time Normal)",
            featureScope = "Phase 4 (Active · Local Wi-Fi WoL)",
            state = ReadinessState.READY,
            rationale = "Used exclusively to send outbound IEEE 802.3 Magic Packets to validated local LAN / private IPv4 targets on Wi-Fi. No inbound UDP listener is opened."
        ),
        PermissionAuditItem(
            permissionName = "CAMERA & RECORD_AUDIO (Runtime · Separate)",
            featureScope = "Phase 6 (Active · Capture Studio)",
            state = ReadinessState.ACTION_REQUIRED,
            rationale = "Requested separately only when you tap Open Camera or Record Audio. Automatically stops on app backgrounding with Android privacy indicators."
        ),
        PermissionAuditItem(
            permissionName = "MediaProjection Consent (Per-Session OS Dialog)",
            featureScope = "Phase 7 (Active · Fallback Stream)",
            state = ReadinessState.ACTION_REQUIRED,
            rationale = "Requested freshly every session only when you tap Start MediaProjection Fallback. Captures in-memory thumbnails & FPS only; tokens are never reused."
        ),
        PermissionAuditItem(
            permissionName = "FOREGROUND_SERVICE_MEDIA_PROJECTION (Install-time)",
            featureScope = "Phase 7 (Active · Fallback Indicator)",
            state = ReadinessState.READY,
            rationale = "Declares explicit mediaProjection foreground service type so Android displays a visible casting notification with one-tap Stop Projection."
        )
    )
}
