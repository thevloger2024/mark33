package com.mark33.coconut.connection

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.graphics.createBitmap
import com.mark33.coconut.R
import com.mark33.coconut.app.CoconutRuntime
import com.mark33.coconut.app.MainActivity
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Android 14+ / 15 compliant MediaProjection Foreground Service.
 *
 * Security & privacy guarantees:
 * 1. Only starts after explicit per-session OS consent (Activity.RESULT_OK + fresh Intent).
 * 2. Calls startForeground(FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION) BEFORE getMediaProjection().
 * 3. Registers MediaProjection.Callback.onStop() BEFORE createVirtualDisplay().
 * 4. Samples scaled in-memory thumbnails & FPS telemetry only (zero disk writes).
 * 5. Never persists or reuses projection tokens; immediately releases VirtualDisplay and
 *    ImageReader on user stop, notification Stop, status-bar stop, or OS timeout.
 */
class CoconutMediaProjectionService : Service() {

    private val runtimeState: MediaProjectionRuntimeState
        get() = CoconutRuntime.get(applicationContext).mediaProjectionRuntimeState

    private var mediaProjection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null

    private var sessionStartElapsedMs: Long = 0L
    private var lastSampledElapsedMs: Long = 0L
    private var totalSampledFrames: Long = 0L
    private var isStopping: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_PROJECTION -> {
                val reason = intent.getStringExtra(EXTRA_STOP_REASON) ?: "Stopped from notification"
                teardownProjection(reason = reason, revokedBySystem = false)
                return START_NOT_STICKY
            }
            ACTION_START_PROJECTION -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                // Consume and remove the single-use consent extra immediately
                intent.removeExtra(EXTRA_RESULT_DATA)

                if (resultCode != Activity.RESULT_OK || resultData == null) {
                    runtimeState.markStartFailed(
                        code = "MEDIA_PROJECTION_CONSENT_MISSING",
                        userMessage = "Fresh Android MediaProjection consent was not provided.",
                        detail = "resultCode=$resultCode, hasData=${resultData != null}"
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }

                startMediaProjectionSession(resultCode, resultData)
                return START_NOT_STICKY
            }
            else -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        teardownProjection(
            reason = "Stopped by Android foreground service timeout",
            revokedBySystem = true
        )
    }

    override fun onDestroy() {
        teardownProjection(
            reason = "MediaProjection service destroyed",
            revokedBySystem = false
        )
        super.onDestroy()
    }

    private fun startMediaProjectionSession(resultCode: Int, resultData: Intent) {
        // Clean up any stale resources before binding a fresh projection token
        releaseCaptureResourcesOnly()
        isStopping = false

        // Step 1: Enter foreground with mediaProjection type BEFORE getMediaProjection (Android 14+ requirement)
        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification("Starting view-only fallback preview…"),
                fgsType
            )
        } catch (e: Exception) {
            runtimeState.markStartFailed(
                code = "MEDIA_PROJECTION_FGS_START_FAILED",
                userMessage = "Could not start MediaProjection foreground service.",
                detail = e.message ?: e.javaClass.simpleName
            )
            stopSelf()
            return
        }

        // Step 2: Acquire single-use MediaProjection handle
        val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (projectionManager == null) {
            runtimeState.markStartFailed(
                code = "MEDIA_PROJECTION_UNAVAILABLE",
                userMessage = "Android MediaProjectionManager is unavailable on this device.",
                detail = "getSystemService(MEDIA_PROJECTION_SERVICE) returned null"
            )
            stopForegroundAndSelf()
            return
        }

        val projection = try {
            projectionManager.getMediaProjection(resultCode, resultData)
        } catch (e: Exception) {
            runtimeState.markStartFailed(
                code = "MEDIA_PROJECTION_TOKEN_REJECTED",
                userMessage = "Android rejected the screen capture consent token.",
                detail = e.message ?: e.javaClass.simpleName
            )
            stopForegroundAndSelf()
            return
        }

        if (projection == null) {
            runtimeState.markStartFailed(
                code = "MEDIA_PROJECTION_NULL",
                userMessage = "Android returned an empty MediaProjection session.",
                detail = "getMediaProjection returned null"
            )
            stopForegroundAndSelf()
            return
        }

        mediaProjection = projection

        // Step 3: Start dedicated capture thread & register Callback BEFORE createVirtualDisplay (Android 14+)
        val thread = HandlerThread("CoconutMediaProjectionCapture").apply { start() }
        val handler = Handler(thread.looper)
        captureThread = thread
        captureHandler = handler

        val callback = object : MediaProjection.Callback() {
            override fun onStop() {
                teardownProjection(
                    reason = "Screen projection stopped or revoked by Android OS",
                    revokedBySystem = true
                )
            }
        }
        projectionCallback = callback
        projection.registerCallback(callback, handler)

        // Step 4: Configure scaled in-memory ImageReader + VirtualDisplay (max width 360px for light RAM/CPU)
        val dm = resources.displayMetrics
        val sourceWidth = max(dm.widthPixels, 360)
        val sourceHeight = max(dm.heightPixels, 640)
        val scale = (TARGET_THUMBNAIL_WIDTH_PX.toFloat() / sourceWidth.toFloat()).coerceAtMost(1f)
        val captureWidth = (sourceWidth * scale).roundToInt().coerceAtLeast(180)
        val captureHeight = (sourceHeight * scale).roundToInt().coerceAtLeast(240)
        val densityDpi = dm.densityDpi.coerceAtLeast(160)

        sessionStartElapsedMs = SystemClock.elapsedRealtime()
        lastSampledElapsedMs = 0L
        totalSampledFrames = 0L

        try {
            val reader = ImageReader.newInstance(
                captureWidth,
                captureHeight,
                PixelFormat.RGBA_8888,
                2
            )
            reader.setOnImageAvailableListener({ r ->
                onImageAvailable(r, captureWidth, captureHeight)
            }, handler)
            imageReader = reader

            virtualDisplay = projection.createVirtualDisplay(
                "CoconutFallbackPreview",
                captureWidth,
                captureHeight,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                handler
            )

            runtimeState.markStarted(
                width = captureWidth,
                height = captureHeight,
                densityDpi = densityDpi
            )
            updateNotification("View-only fallback active (${captureWidth}x$captureHeight) · Tap Stop anytime")
        } catch (e: Exception) {
            runtimeState.markStartFailed(
                code = "VIRTUAL_DISPLAY_FAILED",
                userMessage = "Could not create MediaProjection virtual display.",
                detail = e.message ?: e.javaClass.simpleName
            )
            teardownProjection(
                reason = "Virtual display initialization failed",
                revokedBySystem = false
            )
        }
    }

    private fun onImageAvailable(reader: ImageReader, expectedWidth: Int, expectedHeight: Int) {
        if (isStopping) return
        val image: Image = try {
            reader.acquireLatestImage() ?: return
        } catch (_: Exception) {
            return
        }

        try {
            val nowMs = SystemClock.elapsedRealtime()
            // Throttle thumbnail decode to ~3 fps so UI & memory stay smooth on POCO M6 5G
            if (lastSampledElapsedMs != 0L && (nowMs - lastSampledElapsedMs) < MIN_FRAME_INTERVAL_MS) {
                return
            }
            val bitmap = decodeScaledBitmap(image, expectedWidth, expectedHeight)
            val deltaMs = if (lastSampledElapsedMs == 0L) MIN_FRAME_INTERVAL_MS else max(1L, nowMs - lastSampledElapsedMs)
            lastSampledElapsedMs = nowMs
            totalSampledFrames += 1L
            val elapsedSec = max(1L, (nowMs - sessionStartElapsedMs) / 1000L)
            val instantFps = (1000.0 / deltaMs.toDouble()).coerceIn(0.1, 60.0)

            runtimeState.recordSampledFrame(
                bitmap = bitmap,
                frameCount = totalSampledFrames,
                sampledFps = instantFps,
                elapsedSeconds = elapsedSec
            )

            if (totalSampledFrames == 1L || totalSampledFrames % 10L == 0L) {
                val fpsText = String.format(java.util.Locale.US, "%.1f", instantFps)
                updateNotification(
                    "View-only fallback · ${expectedWidth}x$expectedHeight · $fpsText fps · Frame #$totalSampledFrames"
                )
            }
        } catch (_: Exception) {
            // Never crash foreground service on transient frame buffer quirks
        } finally {
            try {
                image.close()
            } catch (_: Exception) {
                // Already closed
            }
        }
    }

    private fun decodeScaledBitmap(image: Image, width: Int, height: Int): Bitmap? {
        val plane = image.planes.firstOrNull() ?: return null
        val buffer = plane.buffer ?: return null
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        if (pixelStride <= 0 || rowStride <= 0) return null

        val rowPadding = rowStride - pixelStride * width
        val paddedWidth = width + (rowPadding / pixelStride)
        val rawBitmap = createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
        rawBitmap.copyPixelsFromBuffer(buffer)
        return if (paddedWidth == width) {
            rawBitmap
        } else {
            val cropped = Bitmap.createBitmap(rawBitmap, 0, 0, width, height)
            rawBitmap.recycle()
            cropped
        }
    }

    private fun teardownProjection(reason: String, revokedBySystem: Boolean) {
        if (isStopping) return
        isStopping = true
        releaseCaptureResourcesOnly()
        runtimeState.markStopped(reason = reason, revokedBySystem = revokedBySystem)
        stopForegroundAndSelf()
    }

    private fun releaseCaptureResourcesOnly() {
        try {
            imageReader?.setOnImageAvailableListener(null, null)
            imageReader?.close()
        } catch (_: Exception) {
            // Ignore cleanup errors
        } finally {
            imageReader = null
        }

        try {
            virtualDisplay?.release()
        } catch (_: Exception) {
            // Ignore cleanup errors
        } finally {
            virtualDisplay = null
        }

        val proj = mediaProjection
        val cb = projectionCallback
        if (proj != null && cb != null) {
            try {
                proj.unregisterCallback(cb)
            } catch (_: Exception) {
                // Already unregistered
            }
        }
        projectionCallback = null

        try {
            proj?.stop()
        } catch (_: Exception) {
            // Already stopped
        } finally {
            mediaProjection = null
        }

        try {
            captureThread?.quitSafely()
        } catch (_: Exception) {
            // Ignore
        } finally {
            captureThread = null
            captureHandler = null
        }
    }

    private fun stopForegroundAndSelf() {
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
            // Already stopped
        }
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_projection_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_projection_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun updateNotification(content: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        try {
            manager.notify(NOTIFICATION_ID, buildNotification(content))
        } catch (_: Exception) {
            // Ignore notification update errors if permission revoked
        }
    }

    private fun buildNotification(content: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            REQ_OPEN,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, CoconutMediaProjectionService::class.java).apply {
            action = ACTION_STOP_PROJECTION
            putExtra(EXTRA_STOP_REASON, "Stopped from notification")
        }
        val stopPending = PendingIntent.getService(
            this,
            REQ_STOP,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Coconut · MediaProjection Fallback")
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(
                0,
                getString(R.string.notification_action_stop_projection),
                stopPending
            )
            .build()
    }

    companion object {
        const val CHANNEL_ID = "coconut_media_projection_fallback"
        const val NOTIFICATION_ID = 3307
        const val ACTION_START_PROJECTION = "com.mark33.coconut.action.START_MEDIA_PROJECTION"
        const val ACTION_STOP_PROJECTION = "com.mark33.coconut.action.STOP_MEDIA_PROJECTION"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_STOP_REASON = "extra_stop_reason"

        private const val REQ_OPEN = 3308
        private const val REQ_STOP = 3309
        private const val TARGET_THUMBNAIL_WIDTH_PX = 360
        private const val MIN_FRAME_INTERVAL_MS = 330L
    }
}
