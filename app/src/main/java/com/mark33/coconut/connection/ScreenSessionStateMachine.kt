package com.mark33.coconut.connection

import com.mark33.coconut.core.Mark33Error
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting

enum class ScreenEngineType(
    val wireValue: String,
    val displayName: String,
    val tierLabel: String,
    val supportsLiveVideo: Boolean,
    val supportsRemoteInput: Boolean,
    val supportsClipboard: Boolean,
    val parityBadgeLabel: String,
    val parityNote: String
) {
    SCRCPY_WINDOWS(
        wireValue = "scrcpy_windows",
        displayName = "scrcpy (Windows Host)",
        tierLabel = "Primary Engine",
        supportsLiveVideo = true,
        supportsRemoteInput = true,
        supportsClipboard = true,
        parityBadgeLabel = "Full Interactive Mirror",
        parityNote = "Full low-latency live display, mouse/keyboard input, and clipboard over authorized ADB USB or Wireless Debugging."
    ),
    MEDIA_PROJECTION_FALLBACK(
        wireValue = "media_projection_fallback",
        displayName = "Android MediaProjection",
        tierLabel = "Secondary Fallback",
        supportsLiveVideo = true,
        supportsRemoteInput = false,
        supportsClipboard = false,
        parityBadgeLabel = "View-Only Fallback · No Remote Input",
        parityNote = "View-focused native Android capture fallback. Android 14+ requires fresh per-session user consent; does not inject OS input or sync clipboard."
    ),
    ADB_DEGRADED_RECOVERY(
        wireValue = "adb_degraded_recovery",
        displayName = "ADB Capture & Diagnostics",
        tierLabel = "Degraded Recovery",
        supportsLiveVideo = false,
        supportsRemoteInput = false,
        supportsClipboard = false,
        parityBadgeLabel = "Degraded Diagnostics Only · No Live Stream",
        parityNote = "Degraded diagnostic/screenshot recovery only. Never equivalent to interactive low-latency mirroring."
    )
}

sealed interface ScreenSessionState {
    val activeEngine: ScreenEngineType
    val statusLabel: String
    val readinessState: ReadinessState
    val phaseWireValue: String
    val isLiveMirrorActive: Boolean
        get() = false
    val isDegradedMode: Boolean
        get() = activeEngine != ScreenEngineType.SCRCPY_WINDOWS
    val requiresFreshConsent: Boolean
        get() = false

    data class Idle(
        val checkedAtUtc: String = TimeFormatting.nowUtcIso()
    ) : ScreenSessionState {
        override val activeEngine: ScreenEngineType = ScreenEngineType.SCRCPY_WINDOWS
        override val statusLabel: String = "Idle · Disconnected"
        override val readinessState: ReadinessState = ReadinessState.NOT_CONFIGURED
        override val phaseWireValue: String = "idle"
    }

    data class AwaitingCompanionDispatch(
        val lastSignedRequest: SignedScreenRequest,
        val reason: String,
        val checkedAtUtc: String
    ) : ScreenSessionState {
        override val activeEngine: ScreenEngineType = ScreenEngineType.SCRCPY_WINDOWS
        override val statusLabel: String = "Signed · Companion Offline"
        override val readinessState: ReadinessState = ReadinessState.ACTION_REQUIRED
        override val phaseWireValue: String = "awaiting_companion_dispatch"
    }

    data class EngineFailure(
        override val activeEngine: ScreenEngineType,
        val error: Mark33Error,
        val retryCount: Int,
        val maxRetries: Int,
        val isPreviewOnly: Boolean = false
    ) : ScreenSessionState {
        override val statusLabel: String = if (isPreviewOnly) {
            "Failover Preview · Engine Failure ($retryCount/$maxRetries)"
        } else {
            "Engine Failure ($retryCount/$maxRetries)"
        }
        override val readinessState: ReadinessState = ReadinessState.FAILED
        override val phaseWireValue: String = "engine_failure"
    }

    data class FallbackConsentRequired(
        val reason: String,
        val androidApiNote: String,
        val checkedAtUtc: String,
        val isPreviewOnly: Boolean = false
    ) : ScreenSessionState {
        override val activeEngine: ScreenEngineType = ScreenEngineType.MEDIA_PROJECTION_FALLBACK
        override val statusLabel: String = if (isPreviewOnly) {
            "Failover Preview · Consent Required"
        } else {
            "Consent Required (Android 14+)"
        }
        override val readinessState: ReadinessState = ReadinessState.ACTION_REQUIRED
        override val phaseWireValue: String = "fallback_consent_required"
        override val requiresFreshConsent: Boolean = true
    }

    data class MediaProjectionActive(
        val width: Int,
        val height: Int,
        val frameCount: Long,
        val sampledFps: Double,
        val elapsedSeconds: Long,
        val startedAtUtc: String,
        val windowsCompanionOffline: Boolean = true
    ) : ScreenSessionState {
        override val activeEngine: ScreenEngineType = ScreenEngineType.MEDIA_PROJECTION_FALLBACK
        override val statusLabel: String = "Fallback Active · View-Only"
        override val readinessState: ReadinessState = ReadinessState.READY
        override val phaseWireValue: String = "media_projection_active"
        override val isLiveMirrorActive: Boolean = true
        override val requiresFreshConsent: Boolean = false
    }

    data class MediaProjectionRevoked(
        val reason: String,
        val revokedBySystem: Boolean,
        val totalFramesCaptured: Long,
        val stoppedAtUtc: String
    ) : ScreenSessionState {
        override val activeEngine: ScreenEngineType = ScreenEngineType.MEDIA_PROJECTION_FALLBACK
        override val statusLabel: String = if (revokedBySystem) {
            "Consent Revoked · Stopped"
        } else {
            "Fallback Stopped · Fresh Consent Needed"
        }
        override val readinessState: ReadinessState = ReadinessState.ACTION_REQUIRED
        override val phaseWireValue: String = "media_projection_revoked"
        override val requiresFreshConsent: Boolean = true
    }

    data class DegradedRecovery(
        val reason: String,
        val parityNote: String,
        val checkedAtUtc: String,
        val isPreviewOnly: Boolean = false
    ) : ScreenSessionState {
        override val activeEngine: ScreenEngineType = ScreenEngineType.ADB_DEGRADED_RECOVERY
        override val statusLabel: String = if (isPreviewOnly) {
            "Failover Preview · Degraded Mode"
        } else {
            "Degraded Recovery"
        }
        override val readinessState: ReadinessState = ReadinessState.ACTION_REQUIRED
        override val phaseWireValue: String = "degraded_recovery"
    }
}

/**
 * Deterministic MARK 33 Screen Engine Failover state machine.
 * Enforces bounded retries, Android 14+ per-session MediaProjection consent gating,
 * immediate token invalidation on stop/revocation, and explicit capability parity across
 * scrcpy -> MediaProjection (view-only fallback) -> ADB degraded recovery.
 */
class ScreenSessionStateMachine(
    val maxScrcpyRetries: Int = 3,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) {
    var currentState: ScreenSessionState = ScreenSessionState.Idle(nowUtcProvider())
        private set

    private var scrcpyRetryCount: Int = 0

    fun recordSignedLocalDispatchBlocked(
        signedRequest: SignedScreenRequest,
        reason: String = "Windows MARK 33 Companion is not connected over LAN/USB yet."
    ): ScreenSessionState {
        scrcpyRetryCount = 0
        currentState = ScreenSessionState.AwaitingCompanionDispatch(
            lastSignedRequest = signedRequest,
            reason = reason,
            checkedAtUtc = nowUtcProvider()
        )
        return currentState
    }

    fun onScrcpyEngineFailure(
        error: Mark33Error,
        isPreviewOnly: Boolean = false
    ): ScreenSessionState {
        scrcpyRetryCount += 1
        currentState = if (scrcpyRetryCount < maxScrcpyRetries) {
            ScreenSessionState.EngineFailure(
                activeEngine = ScreenEngineType.SCRCPY_WINDOWS,
                error = error,
                retryCount = scrcpyRetryCount,
                maxRetries = maxScrcpyRetries,
                isPreviewOnly = isPreviewOnly
            )
        } else {
            ScreenSessionState.FallbackConsentRequired(
                reason = "Primary scrcpy engine reached retry cap ($scrcpyRetryCount/$maxScrcpyRetries): ${error.userMessage}",
                androidApiNote = "Android 14+ requires fresh explicit user MediaProjection consent for each fallback session. Remote input is unavailable in fallback mode.",
                checkedAtUtc = nowUtcProvider(),
                isPreviewOnly = isPreviewOnly
            )
        }
        return currentState
    }

    fun requestMediaProjectionFallback(
        reason: String = "Owner requested Android MediaProjection fallback stream.",
        isPreviewOnly: Boolean = false
    ): ScreenSessionState {
        currentState = ScreenSessionState.FallbackConsentRequired(
            reason = reason,
            androidApiNote = "Android 14+ requires fresh per-session consent via the system capture dialog. Coconut captures in-memory thumbnails and FPS telemetry only; remote touch input is unavailable.",
            checkedAtUtc = nowUtcProvider(),
            isPreviewOnly = isPreviewOnly
        )
        return currentState
    }

    fun onMediaProjectionConsentGranted(
        width: Int,
        height: Int,
        startedAtUtc: String = nowUtcProvider(),
        windowsCompanionOffline: Boolean = true
    ): ScreenSessionState {
        scrcpyRetryCount = 0
        currentState = ScreenSessionState.MediaProjectionActive(
            width = width,
            height = height,
            frameCount = 0L,
            sampledFps = 0.0,
            elapsedSeconds = 0L,
            startedAtUtc = startedAtUtc,
            windowsCompanionOffline = windowsCompanionOffline
        )
        return currentState
    }

    fun onMediaProjectionMetricsUpdated(
        width: Int,
        height: Int,
        frameCount: Long,
        sampledFps: Double,
        elapsedSeconds: Long
    ): ScreenSessionState {
        val active = currentState as? ScreenSessionState.MediaProjectionActive ?: return currentState
        currentState = active.copy(
            width = if (width > 0) width else active.width,
            height = if (height > 0) height else active.height,
            frameCount = frameCount,
            sampledFps = sampledFps,
            elapsedSeconds = elapsedSeconds
        )
        return currentState
    }

    fun onMediaProjectionStopped(
        reason: String,
        revokedBySystem: Boolean = false,
        totalFramesCaptured: Long = (currentState as? ScreenSessionState.MediaProjectionActive)?.frameCount ?: 0L,
        stoppedAtUtc: String = nowUtcProvider()
    ): ScreenSessionState {
        currentState = ScreenSessionState.MediaProjectionRevoked(
            reason = reason,
            revokedBySystem = revokedBySystem,
            totalFramesCaptured = totalFramesCaptured,
            stoppedAtUtc = stoppedAtUtc
        )
        return currentState
    }

    fun onMediaProjectionStartFailed(
        error: Mark33Error
    ): ScreenSessionState {
        currentState = ScreenSessionState.DegradedRecovery(
            reason = "${error.code}: ${error.userMessage}",
            parityNote = ScreenEngineType.ADB_DEGRADED_RECOVERY.parityNote,
            checkedAtUtc = nowUtcProvider(),
            isPreviewOnly = false
        )
        return currentState
    }

    fun onMediaProjectionConsentDenied(
        reason: String = "Fresh MediaProjection capture consent was not granted.",
        isPreviewOnly: Boolean = false
    ): ScreenSessionState {
        currentState = ScreenSessionState.DegradedRecovery(
            reason = reason,
            parityNote = ScreenEngineType.ADB_DEGRADED_RECOVERY.parityNote,
            checkedAtUtc = nowUtcProvider(),
            isPreviewOnly = isPreviewOnly
        )
        return currentState
    }

    fun resetToIdle(): ScreenSessionState {
        scrcpyRetryCount = 0
        currentState = ScreenSessionState.Idle(nowUtcProvider())
        return currentState
    }
}
