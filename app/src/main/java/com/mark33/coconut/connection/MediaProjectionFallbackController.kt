package com.mark33.coconut.connection

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.ContextCompat
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory telemetry and preview thumbnail state for an active MediaProjection fallback session.
 * Never persists frames to disk and clears volatile Bitmap references immediately on stop.
 */
data class MediaProjectionLiveMetrics(
    val isActive: Boolean = false,
    val width: Int = 0,
    val height: Int = 0,
    val densityDpi: Int = 0,
    val frameCount: Long = 0L,
    val sampledFps: Double = 0.0,
    val elapsedSeconds: Long = 0L,
    val startedAtUtc: String? = null,
    val lastFrameAtUtc: String? = null,
    val lastStopReason: String? = null,
    val requiresFreshConsent: Boolean = true,
    val previewFrame: Bitmap? = null
)

sealed interface MediaProjectionLifecycleEvent {
    data class Started(
        val width: Int,
        val height: Int,
        val startedAtUtc: String
    ) : MediaProjectionLifecycleEvent

    data class Stopped(
        val reason: String,
        val revokedBySystem: Boolean,
        val totalFramesCaptured: Long,
        val stoppedAtUtc: String
    ) : MediaProjectionLifecycleEvent

    data class StartFailed(
        val code: String,
        val message: String,
        val detail: String
    ) : MediaProjectionLifecycleEvent
}

interface MediaProjectionController {
    val metrics: StateFlow<MediaProjectionLiveMetrics>
    val events: SharedFlow<MediaProjectionLifecycleEvent>

    fun startProjection(resultCode: Int, resultData: Intent)
    fun stopProjection(reason: String = "Stopped by owner")
}

/**
 * Process-scoped state bridge between CoconutMediaProjectionService and CoconutViewModel.
 */
class MediaProjectionRuntimeState(
    private val diagnostics: DiagnosticsRecorder,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) {
    private val _metrics = MutableStateFlow(MediaProjectionLiveMetrics())
    val metrics: StateFlow<MediaProjectionLiveMetrics> = _metrics.asStateFlow()

    private val _events = MutableSharedFlow<MediaProjectionLifecycleEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<MediaProjectionLifecycleEvent> = _events.asSharedFlow()

    fun markStarted(width: Int, height: Int, densityDpi: Int) {
        val now = nowUtcProvider()
        _metrics.value = MediaProjectionLiveMetrics(
            isActive = true,
            width = width,
            height = height,
            densityDpi = densityDpi,
            frameCount = 0L,
            sampledFps = 0.0,
            elapsedSeconds = 0L,
            startedAtUtc = now,
            lastFrameAtUtc = null,
            lastStopReason = null,
            requiresFreshConsent = false,
            previewFrame = null
        )
        diagnostics.record(
            severity = DiagnosticSeverity.INFO,
            component = "screen.projection",
            message = "MediaProjection fallback started (${width}x$height @ ${densityDpi}dpi, view-only local preview, zero disk recording)."
        )
        _events.tryEmit(
            MediaProjectionLifecycleEvent.Started(
                width = width,
                height = height,
                startedAtUtc = now
            )
        )
    }

    fun recordSampledFrame(
        bitmap: Bitmap?,
        frameCount: Long,
        sampledFps: Double,
        elapsedSeconds: Long
    ) {
        val now = nowUtcProvider()
        _metrics.update { current ->
            if (!current.isActive) return@update current
            current.copy(
                frameCount = frameCount,
                sampledFps = sampledFps,
                elapsedSeconds = elapsedSeconds,
                lastFrameAtUtc = now,
                previewFrame = bitmap ?: current.previewFrame
            )
        }
    }

    fun markStopped(reason: String, revokedBySystem: Boolean) {
        val previous = _metrics.value
        val stoppedAt = nowUtcProvider()
        val wasActive = previous.isActive
        _metrics.value = MediaProjectionLiveMetrics(
            isActive = false,
            width = 0,
            height = 0,
            densityDpi = 0,
            frameCount = previous.frameCount,
            sampledFps = 0.0,
            elapsedSeconds = previous.elapsedSeconds,
            startedAtUtc = previous.startedAtUtc,
            lastFrameAtUtc = previous.lastFrameAtUtc,
            lastStopReason = reason,
            requiresFreshConsent = true,
            previewFrame = null
        )
        if (wasActive) {
            diagnostics.record(
                severity = if (revokedBySystem) DiagnosticSeverity.WARNING else DiagnosticSeverity.INFO,
                component = "screen.projection",
                message = "MediaProjection fallback stopped ($reason). Captured ${previous.frameCount} in-memory thumbnail frame(s); token discarded.",
                repairHint = "Android 14+ requires fresh per-session consent to start another MediaProjection fallback session."
            )
            _events.tryEmit(
                MediaProjectionLifecycleEvent.Stopped(
                    reason = reason,
                    revokedBySystem = revokedBySystem,
                    totalFramesCaptured = previous.frameCount,
                    stoppedAtUtc = stoppedAt
                )
            )
        }
    }

    fun markStartFailed(code: String, userMessage: String, detail: String) {
        _metrics.value = MediaProjectionLiveMetrics(
            isActive = false,
            lastStopReason = userMessage,
            requiresFreshConsent = true,
            previewFrame = null
        )
        diagnostics.toMark33Error(
            code = code,
            component = "screen.projection",
            userMessage = userMessage,
            diagnosticDetail = detail,
            retryable = true,
            requiredAction = "Grant fresh Android screen capture consent or use ADB Degraded Recovery commands."
        )
        _events.tryEmit(
            MediaProjectionLifecycleEvent.StartFailed(
                code = code,
                message = userMessage,
                detail = detail
            )
        )
    }
}

class AndroidMediaProjectionController(
    private val context: Context,
    private val runtimeState: MediaProjectionRuntimeState
) : MediaProjectionController {

    override val metrics: StateFlow<MediaProjectionLiveMetrics> = runtimeState.metrics
    override val events: SharedFlow<MediaProjectionLifecycleEvent> = runtimeState.events

    override fun startProjection(resultCode: Int, resultData: Intent) {
        val serviceIntent = Intent(context, CoconutMediaProjectionService::class.java).apply {
            action = CoconutMediaProjectionService.ACTION_START_PROJECTION
            putExtra(CoconutMediaProjectionService.EXTRA_RESULT_CODE, resultCode)
            putExtra(CoconutMediaProjectionService.EXTRA_RESULT_DATA, resultData)
        }
        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (e: Exception) {
            runtimeState.markStartFailed(
                code = "MEDIA_PROJECTION_FGS_BLOCKED",
                userMessage = "Android blocked starting the MediaProjection foreground service.",
                detail = e.message ?: e.javaClass.simpleName
            )
        }
    }

    override fun stopProjection(reason: String) {
        val wasActive = runtimeState.metrics.value.isActive
        runtimeState.markStopped(reason = reason, revokedBySystem = false)
        if (wasActive) {
            val stopIntent = Intent(context, CoconutMediaProjectionService::class.java).apply {
                action = CoconutMediaProjectionService.ACTION_STOP_PROJECTION
                putExtra(CoconutMediaProjectionService.EXTRA_STOP_REASON, reason)
            }
            try {
                context.startService(stopIntent)
            } catch (_: Exception) {
                try {
                    context.stopService(Intent(context, CoconutMediaProjectionService::class.java))
                } catch (_: Exception) {
                    // Service already stopped
                }
            }
        }
    }
}

/**
 * Deterministic in-memory test double / fallback controller for unit tests.
 */
class NoOpMediaProjectionController : MediaProjectionController {
    private val _metrics = MutableStateFlow(MediaProjectionLiveMetrics())
    override val metrics: StateFlow<MediaProjectionLiveMetrics> = _metrics.asStateFlow()

    private val _events = MutableSharedFlow<MediaProjectionLifecycleEvent>(extraBufferCapacity = 4)
    override val events: SharedFlow<MediaProjectionLifecycleEvent> = _events.asSharedFlow()

    override fun startProjection(resultCode: Int, resultData: Intent) {
        // No-op in headless JVM tests
    }

    override fun stopProjection(reason: String) {
        val prev = _metrics.value
        _metrics.value = prev.copy(isActive = false, previewFrame = null, requiresFreshConsent = true, lastStopReason = reason)
    }
}
