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
    val parityNote: String
) {
    SCRCPY_WINDOWS(
        wireValue = "scrcpy_windows",
        displayName = "scrcpy (Windows Host)",
        tierLabel = "Primary Engine",
        supportsLiveVideo = true,
        supportsRemoteInput = true,
        supportsClipboard = true,
        parityNote = "Full low-latency live display, mouse/keyboard input, and clipboard over authorized ADB USB or Wireless Debugging."
    ),
    MEDIA_PROJECTION_FALLBACK(
        wireValue = "media_projection_fallback",
        displayName = "Android MediaProjection",
        tierLabel = "Secondary Fallback",
        supportsLiveVideo = true,
        supportsRemoteInput = false,
        supportsClipboard = false,
        parityNote = "View-focused native Android capture fallback. Android 14+ requires fresh per-session user consent; does not inject OS input."
    ),
    ADB_DEGRADED_RECOVERY(
        wireValue = "adb_degraded_recovery",
        displayName = "ADB Capture & Diagnostics",
        tierLabel = "Degraded Recovery",
        supportsLiveVideo = false,
        supportsRemoteInput = false,
        supportsClipboard = false,
        parityNote = "Degraded diagnostic/screenshot recovery only. Never equivalent to interactive low-latency mirroring."
    )
}

sealed interface ScreenSessionState {
    val activeEngine: ScreenEngineType
    val statusLabel: String
    val readinessState: ReadinessState
    val isLiveMirrorActive: Boolean
        get() = false

    data class Idle(
        val checkedAtUtc: String = TimeFormatting.nowUtcIso()
    ) : ScreenSessionState {
        override val activeEngine: ScreenEngineType = ScreenEngineType.SCRCPY_WINDOWS
        override val statusLabel: String = "Idle · Disconnected"
        override val readinessState: ReadinessState = ReadinessState.NOT_CONFIGURED
    }

    data class AwaitingCompanionDispatch(
        val lastSignedRequest: SignedScreenRequest,
        val reason: String,
        val checkedAtUtc: String
    ) : ScreenSessionState {
        override val activeEngine: ScreenEngineType = ScreenEngineType.SCRCPY_WINDOWS
        override val statusLabel: String = "Signed · Companion Offline"
        override val readinessState: ReadinessState = ReadinessState.ACTION_REQUIRED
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
    }
}

/**
 * Deterministic MARK 33 Screen Engine Failover state machine.
 * Enforces bounded retries and explicit capability parity across
 * scrcpy -> MediaProjection (consent-gated) -> ADB degraded recovery.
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
