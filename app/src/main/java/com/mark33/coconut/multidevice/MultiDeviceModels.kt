package com.mark33.coconut.multidevice

import com.mark33.coconut.core.ReadinessState

/**
 * Device roles for MARK 33 Coconut multi-device workflows (Batch MD1).
 * Controller and Target/Host are roles inside the same Coconut APK, not separate products.
 */
enum class DeviceRole(
    val displayName: String,
    val badgeLabel: String,
    val summary: String
) {
    CONTROLLER(
        displayName = "Controller",
        badgeLabel = "Controller",
        summary = "Controls paired Windows or Android targets using signed capability-scoped requests."
    ),
    TARGET_HOST(
        displayName = "Target / Host",
        badgeLabel = "Target Host",
        summary = "Prepares this Android device to expose local permissions & adapters to a trusted controller (MD2 host service & MD3 LAN transport staged next)."
    ),
    BOTH(
        displayName = "Controller + Target",
        badgeLabel = "Dual Role",
        summary = "Allows switching between controlling another device and exposing local host readiness subject to Android foreground limits."
    )
}

enum class TargetPlatform(
    val displayName: String,
    val shortLabel: String,
    val workflowTitle: String,
    val primaryTransportHint: String
) {
    WINDOWS(
        displayName = "Windows Laptop",
        shortLabel = "Windows",
        workflowTitle = "Android → Windows",
        primaryTransportHint = "MARK 33 Companion over trusted LAN + ADB/scrcpy (Windows W1+ host pending)"
    ),
    ANDROID(
        displayName = "Android Device",
        shortLabel = "Android",
        workflowTitle = "Android → Android",
        primaryTransportHint = "Coconut Target/Host over trusted LAN NSD/mTLS (MD2–MD3 staged next)"
    )
}

/**
 * Canonical 12-stage multi-device connection lifecycle from docs/MULTI_DEVICE_ARCHITECTURE_PLAN.md.
 */
enum class MultiDeviceConnectionState(val label: String) {
    DISCOVERED("Discovered (Untrusted)"),
    PAIRING_OFFERED("Pairing Offered"),
    IDENTITY_VERIFICATION_REQUIRED("Identity Verification Required"),
    PAIRED_OFFLINE("Paired · Offline"),
    CONNECTING("Connecting"),
    AUTHENTICATED_SESSION("Authenticated Session"),
    CAPABILITY_NEGOTIATION("Capability Negotiation"),
    CONNECTED_PARTIAL("Connected · Partial Capabilities"),
    CONNECTED_FULL("Connected · Full Required Capabilities"),
    DEGRADED_RECONNECTING("Degraded · Reconnecting"),
    DISCONNECTED("Disconnected"),
    TRUST_REVOKED("Trust Revoked")
}

/**
 * Canonical 12-state capability readiness model from docs/MULTI_DEVICE_ARCHITECTURE_PLAN.md.
 */
enum class MultiDeviceReadinessState(val label: String) {
    NOT_CONFIGURED("Not Configured"),
    CHECKING("Checking"),
    READY("Ready"),
    ACTION_REQUIRED("Action Required"),
    PERMISSION_REQUIRED("Permission Required"),
    FRESH_CONSENT_REQUIRED("Fresh Consent Required"),
    LOCKED("Locked"),
    UNSUPPORTED("Unsupported"),
    DEGRADED("Degraded"),
    FAILED("Failed"),
    STALE("Stale"),
    REVOKED("Revoked");

    fun toStatusPillState(): ReadinessState = when (this) {
        READY -> ReadinessState.READY
        CHECKING, ACTION_REQUIRED, PERMISSION_REQUIRED, FRESH_CONSENT_REQUIRED, DEGRADED, STALE ->
            ReadinessState.ACTION_REQUIRED
        NOT_CONFIGURED -> ReadinessState.NOT_CONFIGURED
        UNSUPPORTED -> ReadinessState.UNSUPPORTED
        LOCKED, FAILED, REVOKED -> ReadinessState.FAILED
    }
}

enum class SemanticCapabilityGroup(val label: String) {
    SCREEN("Screen"),
    INPUT("Input"),
    CLIPBOARD("Clipboard"),
    POWER_LOCK("Wake, Lock & Power"),
    MEDIA_HARDWARE("Torch, Camera & Audio"),
    FILES("Files"),
    TELEMETRY_APPS("Telemetry & Apps"),
    DIAGNOSTICS("Diagnostics")
}

/**
 * Unified 20-ID semantic capability catalogue shared conceptually across Android and Windows adapters.
 * Same catalogue does NOT guarantee identical OS support on every target platform.
 */
enum class SemanticCapabilityId(
    val canonicalId: String,
    val title: String,
    val group: SemanticCapabilityGroup,
    val requiresTargetConsent: Boolean
) {
    SCREEN_VIEW("screen.view", "Screen View / Stream", SemanticCapabilityGroup.SCREEN, true),
    INPUT_POINTER("input.pointer", "Pointer / Cursor Control", SemanticCapabilityGroup.INPUT, false),
    INPUT_GESTURE("input.gesture", "Touch Gesture Dispatch", SemanticCapabilityGroup.INPUT, true),
    INPUT_TEXT("input.text", "Typed Text Input", SemanticCapabilityGroup.INPUT, true),
    INPUT_SCROLL("input.scroll", "Scroll Control", SemanticCapabilityGroup.INPUT, false),
    CLIPBOARD_READ("clipboard.read", "Read Target Clipboard", SemanticCapabilityGroup.CLIPBOARD, true),
    CLIPBOARD_WRITE("clipboard.write", "Write Target Clipboard", SemanticCapabilityGroup.CLIPBOARD, true),
    DEVICE_WAKE("device.wake", "Best-Effort Wake", SemanticCapabilityGroup.POWER_LOCK, false),
    DEVICE_LOCK("device.lock", "Lock Target Screen", SemanticCapabilityGroup.POWER_LOCK, true),
    FLASHLIGHT_TOGGLE("flashlight.toggle", "Flashlight / Torch", SemanticCapabilityGroup.MEDIA_HARDWARE, false),
    CAMERA_PHOTO("camera.photo", "Capture Photo", SemanticCapabilityGroup.MEDIA_HARDWARE, true),
    CAMERA_VIDEO("camera.video", "Record Video", SemanticCapabilityGroup.MEDIA_HARDWARE, true),
    AUDIO_CAPTURE("audio.capture", "Record Microphone Audio", SemanticCapabilityGroup.MEDIA_HARDWARE, true),
    FILES_BROWSE("files.browse", "Browse Scoped Folders", SemanticCapabilityGroup.FILES, true),
    FILES_TRANSFER("files.transfer", "Verified File Transfer", SemanticCapabilityGroup.FILES, true),
    METRICS_READ("metrics.read", "Read Hardware Telemetry", SemanticCapabilityGroup.TELEMETRY_APPS, false),
    APPS_LAUNCH_ALLOWLISTED("apps.launchAllowlisted", "Launch Allowlisted App", SemanticCapabilityGroup.TELEMETRY_APPS, true),
    POWER_SLEEP("power.sleep", "Confirmed Sleep", SemanticCapabilityGroup.POWER_LOCK, true),
    POWER_SHUTDOWN_CONFIRMED("power.shutdownConfirmed", "Confirmed Shutdown", SemanticCapabilityGroup.POWER_LOCK, true),
    DIAGNOSTICS_READ("diagnostics.read", "Read Redacted Diagnostics", SemanticCapabilityGroup.DIAGNOSTICS, false);

    companion object {
        fun fromCanonicalId(id: String): SemanticCapabilityId? =
            entries.firstOrNull { it.canonicalId == id }
    }
}

data class SemanticCapabilityStatus(
    val capability: SemanticCapabilityId,
    val state: MultiDeviceReadinessState,
    val adapterSummary: String,
    val unavailableReason: String? = null
) {
    val isUsableNow: Boolean
        get() = state == MultiDeviceReadinessState.READY
}

data class TargetCapabilitySnapshot(
    val targetId: String,
    val targetPlatform: TargetPlatform,
    val targetDisplayName: String,
    val localRole: DeviceRole,
    val localTargetId: String?,
    val connectionState: MultiDeviceConnectionState,
    val transportLabel: String,
    val snapshotTimestampUtc: String,
    val isStale: Boolean = false,
    val isTrustRevoked: Boolean = false,
    val capabilities: List<SemanticCapabilityStatus> = emptyList()
) {
    val readyCount: Int
        get() = capabilities.count { it.state == MultiDeviceReadinessState.READY }

    val unsupportedCount: Int
        get() = capabilities.count { it.state == MultiDeviceReadinessState.UNSUPPORTED }

    val actionableCount: Int
        get() = capabilities.count {
            it.state != MultiDeviceReadinessState.READY &&
                it.state != MultiDeviceReadinessState.UNSUPPORTED
        }

    fun statusFor(id: SemanticCapabilityId): SemanticCapabilityStatus? =
        capabilities.firstOrNull { it.capability == id }

    /**
     * Intersects controller-requested capabilities with this target's actual reported snapshot.
     * Unknown or unsupported capabilities never appear as Ready.
     */
    fun negotiateIntersection(
        requested: Set<SemanticCapabilityId>
    ): List<SemanticCapabilityStatus> = capabilities.filter { it.capability in requested }
}

object StableTargetIdentity {
    fun deriveLocalTargetId(publicKeyFingerprintHex: String?): String? {
        val cleaned = publicKeyFingerprintHex
            ?.replace(":", "")
            ?.replace("-", "")
            ?.trim()
            ?.lowercase()
            ?.filter { it in '0'..'9' || it in 'a'..'f' }
            .orEmpty()
        if (cleaned.length < 12) return null
        return "android-m33-${cleaned.take(12)}"
    }
}
