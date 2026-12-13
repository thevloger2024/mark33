package com.mark33.coconut.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Safe foreground-only Android MediaRecorder wrapper for .m4a AAC microphone capture
 * with live normalized amplitude polling and guaranteed resource cleanup.
 */
class AudioCaptureController(
    private val context: Context
) {
    private var recorder: MediaRecorder? = null
    private var activeFile: File? = null
    private var startedAtMs: Long = 0L

    val isRecording: Boolean
        get() = recorder != null

    fun startRecording(outputFile: File): Result<Unit> {
        if (recorder != null) {
            return Result.failure(IllegalStateException("Audio recorder is already active."))
        }
        return try {
            outputFile.parentFile?.mkdirs()
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44_100)
                setAudioEncodingBitRate(128_000)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }

            recorder = mediaRecorder
            activeFile = outputFile
            startedAtMs = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: Exception) {
            abortAndDelete()
            Result.failure(e)
        }
    }

    fun readAmplitudePercent(): Int {
        val current = recorder ?: return 0
        return try {
            val raw = current.maxAmplitude.coerceIn(0, 32_767)
            ((raw * 100.0) / 32_767.0).toInt().coerceIn(0, 100)
        } catch (_: Exception) {
            0
        }
    }

    fun stopAndFinalize(): Result<Pair<File, Long>> {
        val current = recorder
            ?: return Result.failure(IllegalStateException("No active audio recording to stop."))
        val file = activeFile
        val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)

        recorder = null
        activeFile = null
        startedAtMs = 0L

        return try {
            current.stop()
            current.reset()
            current.release()
            if (file != null && file.exists() && file.length() > 0L) {
                Result.success(file to elapsedMs)
            } else {
                file?.delete()
                Result.failure(IllegalStateException("Audio recording was too short and produced an empty file."))
            }
        } catch (e: Exception) {
            try {
                current.reset()
                current.release()
            } catch (_: Exception) {
                // Ignore secondary cleanup error
            }
            file?.delete()
            Result.failure(e)
        }
    }

    fun abortAndDelete() {
        val current = recorder
        val file = activeFile
        recorder = null
        activeFile = null
        startedAtMs = 0L
        if (current != null) {
            try {
                current.stop()
            } catch (_: Exception) {
                // Ignore stop exception during abort
            }
            try {
                current.reset()
                current.release()
            } catch (_: Exception) {
                // Ignore release exception during abort
            }
        }
        try {
            if (file != null && file.exists()) {
                file.delete()
            }
        } catch (_: Exception) {
            // Ignore delete failure
        }
    }
}
