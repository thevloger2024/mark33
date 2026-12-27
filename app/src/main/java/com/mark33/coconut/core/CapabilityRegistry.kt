package com.mark33.coconut.core

import com.mark33.coconut.connection.PersistentSessionPhase
import com.mark33.coconut.connection.PersistentSessionState
import com.mark33.coconut.connection.ScreenSessionState
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.files.GrantedFolderInfo
import com.mark33.coconut.media.CaptureSessionState
import com.mark33.coconut.media.MediaCaptureContract
import com.mark33.coconut.pairing.SetupStatus
import com.mark33.coconut.remotecontrol.RemoteControlContract

object CapabilityRegistry {
    fun buildCapabilities(
        setupStatus: SetupStatus,
        telemetry: DeviceTelemetrySnapshot,
        sessionState: PersistentSessionState = PersistentSessionState(),
        allowlistedAppCount: Int = 0,
        hasWakeMac: Boolean = false,
        grantedFolder: GrantedFolderInfo? = null,
        hasStagedTransferOffer: Boolean = false,
        captureState: CaptureSessionState = CaptureSessionState(),
        screenSessionState: ScreenSessionState = ScreenSessionState.Idle()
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

        val sessionItem = CapabilityItem(
            id = "cap_persistent_session",
            domain = CapabilityDomain.PERSISTENT_SESSION,
            title = "Persistent Companion Session",
            summary = if (sessionState.isServiceRunning) {
                "${sessionState.phase.label} · ${sessionState.networkState.label} · local probes only (no peer heartbeat) · ${sessionState.retryAttempt}/${sessionState.maxRetries} retries."
            } else {
                "Foreground service stopped. Start manually on Home to enable background monitoring with notification."
            },
            state = when (sessionState.phase) {
                PersistentSessionPhase.LOCAL_PROBING,
                PersistentSessionPhase.BACKOFF_WAITING,
                PersistentSessionPhase.STARTING -> ReadinessState.READY
                PersistentSessionPhase.BACKOFF_EXHAUSTED,
                PersistentSessionPhase.START_BLOCKED_ERROR -> ReadinessState.FAILED
                else -> ReadinessState.ACTION_REQUIRED
            },
            phaseLabel = "Phase 3 · Foreground Service",
            detailNote = "Runs a visible dataSync foreground service with Android 15 onTimeout() handling, observes local Wi-Fi state and bounded local probes/backoff, and exposes notification Disconnect. No authenticated peer heartbeat or Windows connection is active."
        )

        val liveSensorCount = telemetry.allReadings().count { it is MetricReading.Available }

        val telemetryItem = CapabilityItem(
            id = "cap_telemetry",
            domain = CapabilityDomain.TELEMETRY,
            title = "Local Hardware Telemetry",
            summary = if (liveSensorCount > 0) {
                "$liveSensorCount of 8 live sensors active on-device (battery, storage, RAM, thermal, network, signal, traffic, brightness)."
            } else {
                "Waiting for initial local hardware reading."
            },
            state = if (liveSensorCount > 0) ReadinessState.READY else ReadinessState.NOT_CONFIGURED,
            phaseLabel = "Phase 5 · Active On-Device",
            detailNote = "Reads Android system services directly with zero extra permissions and supports signed Protocol v1 DeviceSnapshot envelopes."
        )

        val screenMirrorItem = when (screenSessionState) {
            is ScreenSessionState.MediaProjectionActive -> CapabilityItem(
                id = "cap_screen_mirror",
                domain = CapabilityDomain.SCREEN_MIRROR,
                title = "Phone Screen & Fallback Engines",
                summary = "MediaProjection fallback active (${screenSessionState.width}×${screenSessionState.height}, View-Only · No Remote Input).",
                state = ReadinessState.READY,
                phaseLabel = "Phase 7 · Fallback Active",
                detailNote = "Local in-memory thumbnail preview and FPS telemetry running inside a visible mediaProjection foreground service. Primary Windows scrcpy remains offline."
            )
            is ScreenSessionState.DegradedRecovery -> CapabilityItem(
                id = "cap_screen_mirror",
                domain = CapabilityDomain.SCREEN_MIRROR,
                title = "Phone Screen & Fallback Engines",
                summary = "Degraded ADB Recovery active (No Live Video · No Remote Input). Copyable ADB diagnostics available in Screen tab.",
                state = ReadinessState.ACTION_REQUIRED,
                phaseLabel = "Phase 7 · Degraded Mode",
                detailNote = screenSessionState.reason
            )
            else -> CapabilityItem(
                id = "cap_screen_mirror",
                domain = CapabilityDomain.SCREEN_MIRROR,
                title = "Phone Screen & Fallback Engines",
                summary = "Primary scrcpy awaiting Windows companion; Phase 7 MediaProjection fallback and ADB recovery ready in Screen tab.",
                state = ReadinessState.ACTION_REQUIRED,
                phaseLabel = "Phase 7 · Fallback Ready",
                detailNote = "Supports primary scrcpy signing, fresh-consent Android MediaProjection local fallback, and copyable USB/Wireless ADB recovery commands."
            )
        }

        val hasIdentity = setupStatus is SetupStatus.IdentityReadyAwaitingPeer ||
            setupStatus is SetupStatus.PairingOfferActive ||
            setupStatus is SetupStatus.OfferExpired

        val remoteControlItem = RemoteControlContract.asCapabilityItem(hasLocalIdentity = hasIdentity)
        val appLauncherItem = RemoteControlContract.appLauncherCapabilityItem(
            allowlistedCount = allowlistedAppCount,
            hasWakeMac = hasWakeMac
        )
        val cameraAudioItem = MediaCaptureContract.cameraAudioCapabilityItem(
            cameraPermissionGranted = captureState.cameraPermissionGranted,
            audioPermissionGranted = captureState.audioPermissionGranted,
            capturedAssetCount = captureState.capturedAssets.size,
            isActiveSession = captureState.isCameraHardwareActive || captureState.isMicrophoneHardwareActive
        )
        val fileTransferItem = MediaCaptureContract.fileTransferCapabilityItem(
            hasGrantedFolder = grantedFolder != null,
            grantedFolderName = grantedFolder?.displayName,
            hasStagedOffer = hasStagedTransferOffer
        )

        return listOf(
            pairingItem,
            sessionItem,
            telemetryItem,
            screenMirrorItem,
            remoteControlItem,
            appLauncherItem,
            cameraAudioItem,
            fileTransferItem
        )
    }
}
