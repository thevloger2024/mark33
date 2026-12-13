package com.mark33.coconut.multidevice

import com.mark33.coconut.connection.ScreenSessionState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.files.GrantedFolderInfo
import com.mark33.coconut.media.CaptureSessionState
import com.mark33.coconut.pairing.SetupStatus

data class TargetEvaluationContext(
    val localRole: DeviceRole = DeviceRole.CONTROLLER,
    val setupStatus: SetupStatus = SetupStatus.NotPaired,
    val screenSessionState: ScreenSessionState = ScreenSessionState.Idle(),
    val captureState: CaptureSessionState = CaptureSessionState(),
    val grantedFolder: GrantedFolderInfo? = null,
    val allowlistedAppCount: Int = 0,
    val hasWakeMac: Boolean = false,
    val telemetryAvailableCount: Int = 0,
    val hasCameraFlashHardware: Boolean = true,
    val targetAccessibilityGestureEnabled: Boolean = false,
    val targetLocked: Boolean = false,
    val snapshotAgeSeconds: Long = 0L,
    val maxFreshnessSeconds: Long = DEFAULT_MAX_FRESHNESS_SECONDS,
    val trustRevoked: Boolean = false,
    val nowUtc: String = TimeFormatting.nowUtcIso()
) {
    val hasLocalKeystoreIdentity: Boolean
        get() = setupStatus is SetupStatus.IdentityReadyAwaitingPeer ||
            setupStatus is SetupStatus.PairingOfferActive ||
            setupStatus is SetupStatus.OfferExpired

    val localPublicKeyFingerprint: String?
        get() = when (setupStatus) {
            is SetupStatus.IdentityReadyAwaitingPeer -> setupStatus.identity.fingerprintSha256
            is SetupStatus.PairingOfferActive -> setupStatus.identity.fingerprintSha256
            is SetupStatus.OfferExpired -> setupStatus.identity.fingerprintSha256
            else -> null
        }

    companion object {
        const val DEFAULT_MAX_FRESHNESS_SECONDS = 120L
    }
}

interface TargetCapabilityAdapter {
    val platform: TargetPlatform
    fun evaluateRaw(context: TargetEvaluationContext): List<SemanticCapabilityStatus>
}

class WindowsTargetCapabilityAdapter : TargetCapabilityAdapter {
    override val platform: TargetPlatform = TargetPlatform.WINDOWS

    override fun evaluateRaw(context: TargetEvaluationContext): List<SemanticCapabilityStatus> {
        val pairedReady = context.hasLocalKeystoreIdentity
        val peerState = if (pairedReady) {
            MultiDeviceReadinessState.ACTION_REQUIRED
        } else {
            MultiDeviceReadinessState.NOT_CONFIGURED
        }
        val peerOfflineReason = if (pairedReady) {
            "Windows MARK 33 Companion host transport (W1+) is not connected yet."
        } else {
            "Generate an Android Keystore identity and pair with Windows MARK 33 Companion first."
        }

        return SemanticCapabilityId.entries.map { cap ->
            when (cap) {
                SemanticCapabilityId.SCREEN_VIEW -> SemanticCapabilityStatus(
                    capability = cap,
                    state = peerState,
                    adapterSummary = "Official scrcpy over authorized USB or Wireless ADB via Windows host.",
                    unavailableReason = peerOfflineReason
                )

                SemanticCapabilityId.INPUT_POINTER,
                SemanticCapabilityId.INPUT_TEXT,
                SemanticCapabilityId.INPUT_SCROLL -> SemanticCapabilityStatus(
                    capability = cap,
                    state = peerState,
                    adapterSummary = "Windows logged-in desktop session input adapter (UAC & secure desktop stay blocked).",
                    unavailableReason = peerOfflineReason
                )

                SemanticCapabilityId.INPUT_GESTURE -> SemanticCapabilityStatus(
                    capability = cap,
                    state = MultiDeviceReadinessState.UNSUPPORTED,
                    adapterSummary = "Windows targets use pointer/scroll semantics rather than Android touch gestures.",
                    unavailableReason = "Use input.pointer and input.scroll for Windows targets."
                )

                SemanticCapabilityId.CLIPBOARD_READ,
                SemanticCapabilityId.CLIPBOARD_WRITE -> SemanticCapabilityStatus(
                    capability = cap,
                    state = peerState,
                    adapterSummary = "Explicit per-session Windows clipboard bridge with visible state.",
                    unavailableReason = peerOfflineReason
                )

                SemanticCapabilityId.DEVICE_WAKE -> SemanticCapabilityStatus(
                    capability = cap,
                    state = if (context.hasWakeMac) MultiDeviceReadinessState.ACTION_REQUIRED else MultiDeviceReadinessState.NOT_CONFIGURED,
                    adapterSummary = "Best-effort LAN Wake-on-LAN Magic Packet (subject to ASUS BIOS/NIC support).",
                    unavailableReason = if (context.hasWakeMac) {
                        "MAC configured locally; verify ASUS ExpertBook P1 BIOS/LAN wake matrix."
                    } else {
                        "Configure your laptop MAC address in PC Control first."
                    }
                )

                SemanticCapabilityId.DEVICE_LOCK,
                SemanticCapabilityId.POWER_SLEEP,
                SemanticCapabilityId.POWER_SHUTDOWN_CONFIRMED -> SemanticCapabilityStatus(
                    capability = cap,
                    state = peerState,
                    adapterSummary = "Authenticated Windows session power action with confirmation (never bypasses sign-in/UAC).",
                    unavailableReason = peerOfflineReason
                )

                SemanticCapabilityId.FLASHLIGHT_TOGGLE -> SemanticCapabilityStatus(
                    capability = cap,
                    state = MultiDeviceReadinessState.UNSUPPORTED,
                    adapterSummary = "Windows laptop targets do not expose a mobile camera flashlight API.",
                    unavailableReason = "Unsupported on Windows target platform."
                )

                SemanticCapabilityId.CAMERA_PHOTO,
                SemanticCapabilityId.CAMERA_VIDEO,
                SemanticCapabilityId.AUDIO_CAPTURE -> SemanticCapabilityStatus(
                    capability = cap,
                    state = MultiDeviceReadinessState.UNSUPPORTED,
                    adapterSummary = "Optional Windows webcam/mic adapters are excluded from the current scope.",
                    unavailableReason = "Not enabled on Windows targets without a separate privacy review."
                )

                SemanticCapabilityId.FILES_BROWSE,
                SemanticCapabilityId.FILES_TRANSFER -> SemanticCapabilityStatus(
                    capability = cap,
                    state = if (context.grantedFolder != null) peerState else MultiDeviceReadinessState.NOT_CONFIGURED,
                    adapterSummary = "Scoped folder browse & SHA-256 verified transfer with destructive confirmation.",
                    unavailableReason = if (context.grantedFolder != null) {
                        peerOfflineReason
                    } else {
                        "Grant a local SAF folder in Device Files and pair with Windows Companion."
                    }
                )

                SemanticCapabilityId.METRICS_READ -> SemanticCapabilityStatus(
                    capability = cap,
                    state = if (context.telemetryAvailableCount > 0) MultiDeviceReadinessState.ACTION_REQUIRED else MultiDeviceReadinessState.NOT_CONFIGURED,
                    adapterSummary = "Streams timestamped phone telemetry to Windows or reads Windows host metrics.",
                    unavailableReason = "Local sensors active (${context.telemetryAvailableCount}/8); awaiting Windows session transport."
                )

                SemanticCapabilityId.APPS_LAUNCH_ALLOWLISTED -> SemanticCapabilityStatus(
                    capability = cap,
                    state = if (context.allowlistedAppCount > 0) peerState else MultiDeviceReadinessState.NOT_CONFIGURED,
                    adapterSummary = "Launches only owner-allowlisted Windows app IDs (zero arbitrary shell).",
                    unavailableReason = if (context.allowlistedAppCount > 0) {
                        "${context.allowlistedAppCount} allowlisted app(s) staged; $peerOfflineReason"
                    } else {
                        "Add at least one allowlisted Windows app in PC Control."
                    }
                )

                SemanticCapabilityId.DIAGNOSTICS_READ -> SemanticCapabilityStatus(
                    capability = cap,
                    state = MultiDeviceReadinessState.READY,
                    adapterSummary = "Local redacted diagnostics bundle ready; Windows companion telemetry attaches once paired.",
                    unavailableReason = null
                )
            }
        }
    }
}

class AndroidTargetCapabilityAdapter : TargetCapabilityAdapter {
    override val platform: TargetPlatform = TargetPlatform.ANDROID

    override fun evaluateRaw(context: TargetEvaluationContext): List<SemanticCapabilityStatus> {
        val lanPendingNote = "Awaiting MD2 target host service & MD3 Android-to-Android LAN pairing."

        return SemanticCapabilityId.entries.map { cap ->
            when (cap) {
                SemanticCapabilityId.SCREEN_VIEW -> {
                    val activeFallback = context.screenSessionState is ScreenSessionState.MediaProjectionActive
                    SemanticCapabilityStatus(
                        capability = cap,
                        state = if (activeFallback) {
                            MultiDeviceReadinessState.DEGRADED
                        } else {
                            MultiDeviceReadinessState.FRESH_CONSENT_REQUIRED
                        },
                        adapterSummary = "Target MediaProjection foreground service (Android 14+ requires fresh per-session consent; view-only until MD4/MD5).",
                        unavailableReason = if (activeFallback) {
                            "Local MediaProjection preview active on this device; remote Android-to-Android stream staged in MD5."
                        } else {
                            "Target device owner must approve fresh Android screen-capture consent each session."
                        }
                    )
                }

                SemanticCapabilityId.INPUT_POINTER -> SemanticCapabilityStatus(
                    capability = cap,
                    state = MultiDeviceReadinessState.UNSUPPORTED,
                    adapterSummary = "Android targets do not expose a universal hardware mouse cursor without an optional Bluetooth HID adapter.",
                    unavailableReason = "Use input.gesture (AccessibilityService) on Android targets; gesture dispatch is not a physical mouse."
                )

                SemanticCapabilityId.INPUT_GESTURE,
                SemanticCapabilityId.INPUT_SCROLL -> SemanticCapabilityStatus(
                    capability = cap,
                    state = if (context.targetAccessibilityGestureEnabled) {
                        MultiDeviceReadinessState.ACTION_REQUIRED
                    } else {
                        MultiDeviceReadinessState.PERMISSION_REQUIRED
                    },
                    adapterSummary = "Target-side AccessibilityService gesture dispatch (explicitly enabled in Android Settings; never covert).",
                    unavailableReason = if (context.targetAccessibilityGestureEnabled) {
                        lanPendingNote
                    } else {
                        "Target device must explicitly enable Coconut Accessibility gesture service (staged in MD5)."
                    }
                )

                SemanticCapabilityId.INPUT_TEXT -> SemanticCapabilityStatus(
                    capability = cap,
                    state = MultiDeviceReadinessState.PERMISSION_REQUIRED,
                    adapterSummary = "Optional target-side accessibility text or IME input; secure password/PIN fields are always excluded.",
                    unavailableReason = "Requires explicit target input capability enablement and active MD3/MD5 session."
                )

                SemanticCapabilityId.CLIPBOARD_READ,
                SemanticCapabilityId.CLIPBOARD_WRITE -> SemanticCapabilityStatus(
                    capability = cap,
                    state = MultiDeviceReadinessState.ACTION_REQUIRED,
                    adapterSummary = "Explicit per-session Android clipboard action (foreground-scoped; no silent background clipboard sync).",
                    unavailableReason = lanPendingNote
                )

                SemanticCapabilityId.DEVICE_WAKE -> SemanticCapabilityStatus(
                    capability = cap,
                    state = MultiDeviceReadinessState.DEGRADED,
                    adapterSummary = "Best-effort display wake on target; cannot defeat force-stop, powered-off state, Doze, or keyguard.",
                    unavailableReason = "Screen-on never bypasses Android lock screen or PIN/biometric authentication."
                )

                SemanticCapabilityId.DEVICE_LOCK -> SemanticCapabilityStatus(
                    capability = cap,
                    state = MultiDeviceReadinessState.PERMISSION_REQUIRED,
                    adapterSummary = "Supported Android device-lock action only where OS/policy permits; remote unlock is strictly prohibited.",
                    unavailableReason = "Target owner must always unlock PIN/pattern/biometrics locally on Android's secure UI."
                )

                SemanticCapabilityId.FLASHLIGHT_TOGGLE -> SemanticCapabilityStatus(
                    capability = cap,
                    state = if (!context.hasCameraFlashHardware) {
                        MultiDeviceReadinessState.UNSUPPORTED
                    } else {
                        MultiDeviceReadinessState.ACTION_REQUIRED
                    },
                    adapterSummary = "Target CameraManager torch toggle when camera flash hardware is available.",
                    unavailableReason = if (!context.hasCameraFlashHardware) {
                        "Target device reports no camera flash unit."
                    } else {
                        lanPendingNote
                    }
                )

                SemanticCapabilityId.CAMERA_PHOTO,
                SemanticCapabilityId.CAMERA_VIDEO -> SemanticCapabilityStatus(
                    capability = cap,
                    state = if (context.captureState.cameraPermissionGranted) {
                        MultiDeviceReadinessState.ACTION_REQUIRED
                    } else {
                        MultiDeviceReadinessState.PERMISSION_REQUIRED
                    },
                    adapterSummary = "Target-side CameraX capture with visible session & Android camera privacy indicator.",
                    unavailableReason = if (context.captureState.cameraPermissionGranted) {
                        "Local camera permission granted; remote target session requires MD2/MD5."
                    } else {
                        "Requires separate target CAMERA permission and explicit foreground capture session."
                    }
                )

                SemanticCapabilityId.AUDIO_CAPTURE -> SemanticCapabilityStatus(
                    capability = cap,
                    state = if (context.captureState.audioPermissionGranted) {
                        MultiDeviceReadinessState.ACTION_REQUIRED
                    } else {
                        MultiDeviceReadinessState.PERMISSION_REQUIRED
                    },
                    adapterSummary = "Target-side MediaRecorder capture with independent mic permission & visible indicator.",
                    unavailableReason = if (context.captureState.audioPermissionGranted) {
                        "Local mic permission granted; remote target session requires MD2/MD5."
                    } else {
                        "Requires independent target RECORD_AUDIO permission and visible foreground session."
                    }
                )

                SemanticCapabilityId.FILES_BROWSE,
                SemanticCapabilityId.FILES_TRANSFER -> SemanticCapabilityStatus(
                    capability = cap,
                    state = if (context.grantedFolder != null) {
                        MultiDeviceReadinessState.ACTION_REQUIRED
                    } else {
                        MultiDeviceReadinessState.PERMISSION_REQUIRED
                    },
                    adapterSummary = "Target Android Storage Access Framework (SAF) user-selected folder with SHA-256 verification.",
                    unavailableReason = if (context.grantedFolder != null) {
                        "Local SAF folder granted (${context.grantedFolder.displayName}); $lanPendingNote"
                    } else {
                        "Target user must grant a single SAF folder locally (zero broad storage permissions)."
                    }
                )

                SemanticCapabilityId.METRICS_READ -> SemanticCapabilityStatus(
                    capability = cap,
                    state = if (context.telemetryAvailableCount > 0) {
                        MultiDeviceReadinessState.READY
                    } else {
                        MultiDeviceReadinessState.NOT_CONFIGURED
                    },
                    adapterSummary = "Timestamped Android hardware telemetry (Battery, RAM, Storage, Thermal, Network, Brightness).",
                    unavailableReason = if (context.telemetryAvailableCount > 0) null else "Waiting for initial local sensor sample."
                )

                SemanticCapabilityId.APPS_LAUNCH_ALLOWLISTED -> SemanticCapabilityStatus(
                    capability = cap,
                    state = MultiDeviceReadinessState.ACTION_REQUIRED,
                    adapterSummary = "Opens only owner-allowlisted launchable Android apps via public intents (subject to Android 15 background-start rules).",
                    unavailableReason = lanPendingNote
                )

                SemanticCapabilityId.POWER_SLEEP,
                SemanticCapabilityId.POWER_SHUTDOWN_CONFIRMED -> SemanticCapabilityStatus(
                    capability = cap,
                    state = MultiDeviceReadinessState.UNSUPPORTED,
                    adapterSummary = "Public non-root Android APIs do not permit remote system shutdown or forced sleep.",
                    unavailableReason = "Unsupported on standard non-root Android targets."
                )

                SemanticCapabilityId.DIAGNOSTICS_READ -> SemanticCapabilityStatus(
                    capability = cap,
                    state = MultiDeviceReadinessState.READY,
                    adapterSummary = "Local OS/API readiness, permission posture, and redacted diagnostics bundle ready.",
                    unavailableReason = null
                )
            }
        }
    }
}

/**
 * Coordinates Windows and Android target adapters with universal trust-revocation,
 * snapshot-staleness, and target-lock guardrails.
 */
class MultiDeviceCapabilityCoordinator(
    private val windowsAdapter: TargetCapabilityAdapter = WindowsTargetCapabilityAdapter(),
    private val androidAdapter: TargetCapabilityAdapter = AndroidTargetCapabilityAdapter()
) {
    fun evaluate(
        targetPlatform: TargetPlatform,
        context: TargetEvaluationContext
    ): TargetCapabilitySnapshot {
        val adapter = when (targetPlatform) {
            TargetPlatform.WINDOWS -> windowsAdapter
            TargetPlatform.ANDROID -> androidAdapter
        }
        val localTargetId = StableTargetIdentity.deriveLocalTargetId(context.localPublicKeyFingerprint)
        val isStale = !context.trustRevoked && context.snapshotAgeSeconds > context.maxFreshnessSeconds

        val connectionState = when {
            context.trustRevoked -> MultiDeviceConnectionState.TRUST_REVOKED
            context.setupStatus is SetupStatus.PairingOfferActive -> MultiDeviceConnectionState.PAIRING_OFFERED
            context.hasLocalKeystoreIdentity -> MultiDeviceConnectionState.DISCONNECTED
            else -> MultiDeviceConnectionState.DISCONNECTED
        }

        val rawCapabilities = adapter.evaluateRaw(context)
        val guardedCapabilities = rawCapabilities.map { status ->
            applySafetyGuardrails(
                status = status,
                trustRevoked = context.trustRevoked,
                isStale = isStale,
                targetLocked = context.targetLocked,
                snapshotAgeSeconds = context.snapshotAgeSeconds
            )
        }

        val targetId = when (targetPlatform) {
            TargetPlatform.WINDOWS -> "windows-asus-expertbook-p1-unpaired"
            TargetPlatform.ANDROID -> localTargetId ?: "android-target-unprovisioned"
        }
        val targetDisplayName = when (targetPlatform) {
            TargetPlatform.WINDOWS -> "ASUS ExpertBook P1 (Windows Target)"
            TargetPlatform.ANDROID -> "Paired Android Target (Coconut Host)"
        }

        return TargetCapabilitySnapshot(
            targetId = targetId,
            targetPlatform = targetPlatform,
            targetDisplayName = targetDisplayName,
            localRole = context.localRole,
            localTargetId = localTargetId,
            connectionState = connectionState,
            transportLabel = targetPlatform.primaryTransportHint,
            snapshotTimestampUtc = context.nowUtc,
            isStale = isStale,
            isTrustRevoked = context.trustRevoked,
            capabilities = guardedCapabilities
        )
    }

    private fun applySafetyGuardrails(
        status: SemanticCapabilityStatus,
        trustRevoked: Boolean,
        isStale: Boolean,
        targetLocked: Boolean,
        snapshotAgeSeconds: Long
    ): SemanticCapabilityStatus {
        if (status.state == MultiDeviceReadinessState.UNSUPPORTED) {
            return status
        }
        if (trustRevoked) {
            return status.copy(
                state = MultiDeviceReadinessState.REVOKED,
                unavailableReason = "Trust has been revoked. Re-pair with explicit fingerprint verification to restore access."
            )
        }
        if (isStale) {
            return status.copy(
                state = MultiDeviceReadinessState.STALE,
                unavailableReason = "Capability snapshot is stale (${snapshotAgeSeconds}s old). Refresh target capability probe."
            )
        }
        if (targetLocked && status.capability in LOCK_SENSITIVE_CAPABILITIES) {
            return status.copy(
                state = MultiDeviceReadinessState.LOCKED,
                unavailableReason = "Target device is locked. Owner must authenticate locally via OS lock screen."
            )
        }
        return status
    }

    companion object {
        private val LOCK_SENSITIVE_CAPABILITIES = setOf(
            SemanticCapabilityId.SCREEN_VIEW,
            SemanticCapabilityId.INPUT_POINTER,
            SemanticCapabilityId.INPUT_GESTURE,
            SemanticCapabilityId.INPUT_TEXT,
            SemanticCapabilityId.INPUT_SCROLL,
            SemanticCapabilityId.CAMERA_PHOTO,
            SemanticCapabilityId.CAMERA_VIDEO,
            SemanticCapabilityId.AUDIO_CAPTURE,
            SemanticCapabilityId.APPS_LAUNCH_ALLOWLISTED
        )
    }
}
