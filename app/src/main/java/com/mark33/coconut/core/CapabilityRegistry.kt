package com.mark33.coconut.core

import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.media.MediaCaptureContract
import com.mark33.coconut.pairing.SetupStatus
import com.mark33.coconut.remotecontrol.RemoteControlContract

object CapabilityRegistry {
    fun buildCapabilities(
        setupStatus: SetupStatus,
        telemetry: DeviceTelemetrySnapshot
    ): List<CapabilityItem> {
        val pairingItem = when (setupStatus) {
            is SetupStatus.PairingOfferActive -> CapabilityItem(
                id = "cap_pairing",
                domain = CapabilityDomain.PAIRING,
                title = "Device Identity & Pairing",
                summary = "Active pairing offer waiting for Windows MARK 33 Companion.",
                state = ReadinessState.ACTION_REQUIRED,
                phaseLabel = "Phase 1 · Active",
                detailNote = "EC P-256 identity key stored in AndroidKeyStore. Mutual handshake requires the Windows companion."
            )
            is SetupStatus.IdentityReadyAwaitingPeer,
            is SetupStatus.OfferExpired -> CapabilityItem(
                id = "cap_pairing",
                domain = CapabilityDomain.PAIRING,
                title = "Device Identity & Pairing",
                summary = "Keystore identity ready; generate a 120s offer to pair with Windows.",
                state = ReadinessState.ACTION_REQUIRED,
                phaseLabel = "Phase 1 · Identity Ready",
                detailNote = "Device identity fingerprint is minted locally. No Windows companion is paired yet."
            )
            is SetupStatus.Error -> CapabilityItem(
                id = "cap_pairing",
                domain = CapabilityDomain.PAIRING,
                title = "Device Identity & Pairing",
                summary = setupStatus.error.userMessage,
                state = ReadinessState.FAILED,
                phaseLabel = "Phase 1 · Error",
                detailNote = setupStatus.error.requiredAction
            )
            else -> CapabilityItem(
                id = "cap_pairing",
                domain = CapabilityDomain.PAIRING,
                title = "Device Identity & Pairing",
                summary = "Not paired. Generate an Android Keystore identity to begin setup.",
                state = ReadinessState.ACTION_REQUIRED,
                phaseLabel = "Phase 1 · Setup Required",
                detailNote = "Uses AndroidKeyStore EC P-256 keys and short-lived verification codes."
            )
        }

        val liveSensorCount = listOf(
            telemetry.battery,
            telemetry.storage,
            telemetry.memory,
            telemetry.thermal
        ).count { it is MetricReading.Available }

        val telemetryItem = CapabilityItem(
            id = "cap_telemetry",
            domain = CapabilityDomain.TELEMETRY,
            title = "Local Hardware Telemetry",
            summary = if (liveSensorCount > 0) {
                "$liveSensorCount live sensors active on-device (battery, storage, RAM, thermal)."
            } else {
                "Waiting for initial local hardware reading."
            },
            state = if (liveSensorCount > 0) ReadinessState.READY else ReadinessState.NOT_CONFIGURED,
            phaseLabel = "Active On-Device",
            detailNote = "Reads BatteryManager, StatFs, ActivityManager, and PowerManager directly with timestamps."
        )

        val screenMirrorItem = CapabilityItem(
            id = "cap_screen_mirror",
            domain = CapabilityDomain.SCREEN_MIRROR,
            title = "Phone Screen on Windows",
            summary = "Request Windows companion to start/stop scrcpy over authorized ADB.",
            state = ReadinessState.PLANNED,
            phaseLabel = "Phase 2 · Planned",
            detailNote = "scrcpy runs on Windows; Android sends authenticated OpenPhoneScreen / ClosePhoneScreen requests after pairing."
        )

        val remoteControlItem = RemoteControlContract.asCapabilityItem()
        val appLauncherItem = RemoteControlContract.appLauncherCapabilityItem()
        val cameraAudioItem = MediaCaptureContract.cameraAudioCapabilityItem()
        val fileTransferItem = MediaCaptureContract.fileTransferCapabilityItem()

        return listOf(
            pairingItem,
            telemetryItem,
            screenMirrorItem,
            remoteControlItem,
            appLauncherItem,
            cameraAudioItem,
            fileTransferItem
        )
    }
}
