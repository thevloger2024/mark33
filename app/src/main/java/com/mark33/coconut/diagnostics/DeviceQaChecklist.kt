package com.mark33.coconut.diagnostics

enum class QaGateCategory(val label: String) {
    CONNECTIVITY("ADB & Network"),
    LIFECYCLE("Lifecycle & HyperOS"),
    PRIVACY_MEDIA("Privacy, Media & Files"),
    PACKAGING("Install & Upgrade")
}

data class DeviceQaCheckItem(
    val id: String,
    val title: String,
    val category: QaGateCategory,
    val verificationStep: String
)

data class DeviceQaProgress(
    val completedCount: Int,
    val totalCount: Int,
    val completedIds: Set<String>,
    val remainingIds: List<String>
) {
    val isAllVerified: Boolean
        get() = totalCount > 0 && completedCount >= totalCount
}

/**
 * Mandatory real-device QA checklist for POCO M6 5G (Android 15 / HyperOS)
 * aligned with docs/QUALITY_GATES.md and docs/COCONUT_APK_RELEASE_PLAN.md.
 */
object DeviceQaChecklist {
    val items: List<DeviceQaCheckItem> = listOf(
        DeviceQaCheckItem(
            id = "qa_usb_adb",
            title = "USB Debugging & ADB Readiness",
            category = QaGateCategory.CONNECTIVITY,
            verificationStep = "Attach USB data cable to ASUS ExpertBook P1, confirm Screen tab reports USB Connected and 'adb devices -l' shows device."
        ),
        DeviceQaCheckItem(
            id = "qa_wireless_adb",
            title = "Wireless Debugging Pairing",
            category = QaGateCategory.CONNECTIVITY,
            verificationStep = "Confirm local Wi-Fi IPv4 appears in Screen tab and pair/connect over Wireless Debugging."
        ),
        DeviceQaCheckItem(
            id = "qa_adb_revoke",
            title = "ADB Authorization Revoke Recovery",
            category = QaGateCategory.CONNECTIVITY,
            verificationStep = "Revoke USB debugging authorizations in Developer Options and verify Coconut reports honest failure/recovery guidance without crashing."
        ),
        DeviceQaCheckItem(
            id = "qa_network_loss",
            title = "Wi-Fi Drop & Bounded Reconnect",
            category = QaGateCategory.CONNECTIVITY,
            verificationStep = "Toggle Wi-Fi off/on with Persistent Session running; confirm status flips Offline -> Backoff -> Probing without runaway loops."
        ),
        DeviceQaCheckItem(
            id = "qa_minimize_restore",
            title = "Background / Foreground & Rotation",
            category = QaGateCategory.LIFECYCLE,
            verificationStep = "Minimize Coconut, rotate screen, and resume; confirm state persists cleanly with no crashes or duplicated notifications."
        ),
        DeviceQaCheckItem(
            id = "qa_screen_lock_battery",
            title = "Screen Lock & HyperOS Battery Mode",
            category = QaGateCategory.LIFECYCLE,
            verificationStep = "Lock screen for 5+ minutes with Coconut set to No Restrictions; confirm ongoing notification stays clean and responsive."
        ),
        DeviceQaCheckItem(
            id = "qa_reboot_honesty",
            title = "Device Reboot Clean State",
            category = QaGateCategory.LIFECYCLE,
            verificationStep = "Reboot POCO M6 5G and open Coconut; confirm session truthfully starts Stopped and Keystore identity reloads intact."
        ),
        DeviceQaCheckItem(
            id = "qa_force_stop_recovery",
            title = "Force-Stop & Manual Restart",
            category = QaGateCategory.LIFECYCLE,
            verificationStep = "Force-stop Coconut in App Info, relaunch, and verify manual Start Session and Diagnostics Self-Check recover cleanly."
        ),
        DeviceQaCheckItem(
            id = "qa_camera_mic_indicators",
            title = "Camera, Torch & Audio Privacy Indicators",
            category = QaGateCategory.PRIVACY_MEDIA,
            verificationStep = "Open Capture Studio, test photo/video/torch/audio, verify Android green privacy dot appears and stops immediately on app backgrounding."
        ),
        DeviceQaCheckItem(
            id = "qa_media_projection_consent",
            title = "MediaProjection Per-Session Consent & Stop",
            category = QaGateCategory.PRIVACY_MEDIA,
            verificationStep = "Start MediaProjection fallback, verify fresh OS dialog, live thumbnail/FPS preview, status-bar stop revocation, and fresh consent required on restart."
        ),
        DeviceQaCheckItem(
            id = "qa_saf_file_transfer",
            title = "SAF Folder Browse, SHA-256 & Delete Guard",
            category = QaGateCategory.PRIVACY_MEDIA,
            verificationStep = "Grant one folder via SAF in Device Files, stage a TransferOffer checksum, test two-step delete confirmation, and revoke folder access."
        ),
        DeviceQaCheckItem(
            id = "qa_clean_reinstall",
            title = "Uninstall / Reinstall Clean Launch",
            category = QaGateCategory.PACKAGING,
            verificationStep = "Uninstall and reinstall Coconut APK; confirm clean first launch (Not Paired, Disconnected, zero auto-requested dangerous permissions)."
        )
    )

    val validIds: Set<String> = items.map { it.id }.toSet()

    fun evaluateProgress(completedIds: Set<String>): DeviceQaProgress {
        val normalized = completedIds.intersect(validIds)
        val remaining = items.map { it.id }.filterNot { it in normalized }
        return DeviceQaProgress(
            completedCount = normalized.size,
            totalCount = items.size,
            completedIds = normalized,
            remainingIds = remaining
        )
    }
}
