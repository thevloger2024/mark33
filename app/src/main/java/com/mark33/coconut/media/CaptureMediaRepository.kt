package com.mark33.coconut.media

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import com.mark33.coconut.files.FileChecksumResult
import com.mark33.coconut.files.FileTransferIntegrity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

data class FinalizedCaptureFile(
    val id: String,
    val kind: CaptureMode,
    val fileName: String,
    val filePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long?,
    val checksum: FileChecksumResult,
    val capturedAtUtc: String
)

interface CaptureMediaRepository {
    fun createCaptureFile(kind: CaptureMode): File
    suspend fun finalizeCapturedFile(
        file: File,
        kind: CaptureMode,
        durationMs: Long? = null
    ): FinalizedCaptureFile

    suspend fun listCapturedFiles(): List<FinalizedCaptureFile>
    suspend fun verifyFileIntegrity(filePath: String, expectedSha256Hex: String): Boolean
    suspend fun deleteCapturedFile(filePath: String): Boolean
    fun hasBackFlashUnit(): Boolean
    fun setStandaloneTorch(enabled: Boolean): Result<Boolean>
}

/**
 * Pure JVM-testable app-private capture vault backed by standard Java File I/O and streaming SHA-256.
 * Enforces canonical-path containment so deletion can never escape the dedicated capture vault.
 */
open class FileSystemCaptureMediaRepository(
    private val vaultDir: File,
    private val nowProvider: () -> Instant = { Instant.now() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : CaptureMediaRepository {

    private val stampFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS", Locale.US)
        .withZone(ZoneOffset.UTC)

    override fun createCaptureFile(kind: CaptureMode): File {
        if (!vaultDir.exists()) {
            vaultDir.mkdirs()
        }
        val stamp = stampFormatter.format(nowProvider())
        val prefix = when (kind) {
            CaptureMode.PHOTO -> "coconut_photo"
            CaptureMode.VIDEO -> "coconut_video"
            CaptureMode.AUDIO -> "coconut_audio"
        }
        return File(vaultDir, "${prefix}_${stamp}.${kind.extension}")
    }

    override suspend fun finalizeCapturedFile(
        file: File,
        kind: CaptureMode,
        durationMs: Long?
    ): FinalizedCaptureFile = withContext(ioDispatcher) {
        if (!file.exists() || !file.isFile) {
            throw IOException("Captured media file does not exist.")
        }
        val size = file.length()
        if (size <= 0L) {
            file.delete()
            throw IOException("Captured media file was empty and has been discarded.")
        }
        val checksum = FileInputStream(file).use { stream ->
            FileTransferIntegrity.computeSha256AndChunks(stream)
        }
        FinalizedCaptureFile(
            id = "${file.name}_${file.lastModified()}",
            kind = kind,
            fileName = file.name,
            filePath = file.canonicalPath,
            mimeType = kind.mimeType,
            sizeBytes = checksum.bytesHashed,
            durationMs = durationMs,
            checksum = checksum,
            capturedAtUtc = Instant.ofEpochMilli(
                file.lastModified().takeIf { it > 0L } ?: nowProvider().toEpochMilli()
            ).toString()
        )
    }

    override suspend fun listCapturedFiles(): List<FinalizedCaptureFile> = withContext(ioDispatcher) {
        if (!vaultDir.exists() || !vaultDir.isDirectory) return@withContext emptyList()
        val files = vaultDir.listFiles()
            ?.filter { it.isFile && it.length() > 0L }
            ?.sortedByDescending { it.lastModified() }
            ?: return@withContext emptyList()

        files.mapNotNull { file ->
            val kind = inferKindFromFileName(file.name) ?: return@mapNotNull null
            try {
                finalizeCapturedFile(file = file, kind = kind, durationMs = null)
            } catch (_: Exception) {
                null
            }
        }
    }

    override suspend fun verifyFileIntegrity(
        filePath: String,
        expectedSha256Hex: String
    ): Boolean = withContext(ioDispatcher) {
        val target = resolveSafeVaultFile(filePath) ?: return@withContext false
        if (!target.exists() || !target.isFile) return@withContext false
        try {
            val actual = FileInputStream(target).use { stream ->
                FileTransferIntegrity.computeSha256AndChunks(stream).sha256Hex
            }
            actual.equals(expectedSha256Hex.trim(), ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun deleteCapturedFile(filePath: String): Boolean = withContext(ioDispatcher) {
        val target = resolveSafeVaultFile(filePath) ?: return@withContext false
        if (!target.exists() || !target.isFile) return@withContext false
        target.delete()
    }

    override fun hasBackFlashUnit(): Boolean = false

    override fun setStandaloneTorch(enabled: Boolean): Result<Boolean> =
        Result.failure(UnsupportedOperationException("Standalone hardware torch requires Android CameraManager."))

    private fun resolveSafeVaultFile(filePath: String): File? {
        return try {
            val vaultCanonical = vaultDir.canonicalPath
            val candidate = File(filePath).canonicalFile
            val prefix = if (vaultCanonical.endsWith(File.separator)) {
                vaultCanonical
            } else {
                vaultCanonical + File.separator
            }
            if (candidate.canonicalPath.startsWith(prefix)) candidate else null
        } catch (_: Exception) {
            null
        }
    }

    private fun inferKindFromFileName(name: String): CaptureMode? = when {
        name.endsWith(".jpg", ignoreCase = true) || name.endsWith(".jpeg", ignoreCase = true) -> CaptureMode.PHOTO
        name.endsWith(".mp4", ignoreCase = true) -> CaptureMode.VIDEO
        name.endsWith(".m4a", ignoreCase = true) -> CaptureMode.AUDIO
        else -> null
    }
}

/**
 * Android-backed capture vault + CameraManager back-flash torch controller.
 * Stores all captures inside app-private filesDir/coconut_captures (zero broad storage permissions).
 */
class AndroidCaptureMediaRepository(
    private val context: Context,
    private val diagnostics: DiagnosticsRecorder,
    nowProvider: () -> Instant = { Instant.now() }
) : FileSystemCaptureMediaRepository(
    vaultDir = File(context.filesDir, "coconut_captures"),
    nowProvider = nowProvider
) {
    private val cameraManager: CameraManager? =
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private fun findBackFlashCameraId(): String? {
        val manager = cameraManager ?: return null
        return try {
            manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                facing == CameraCharacteristics.LENS_FACING_BACK && hasFlash
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun hasBackFlashUnit(): Boolean = findBackFlashCameraId() != null

    override fun setStandaloneTorch(enabled: Boolean): Result<Boolean> {
        val manager = cameraManager
            ?: return Result.failure(IllegalStateException("CameraManager service is unavailable."))
        val backCameraId = findBackFlashCameraId()
            ?: return Result.failure(IllegalStateException("No back camera flash unit found."))
        return try {
            manager.setTorchMode(backCameraId, enabled)
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "capture.torch",
                message = "Standalone back flash torch turned ${if (enabled) "ON" else "OFF"} (${TimeFormatting.nowUtcIso()})."
            )
            Result.success(enabled)
        } catch (e: Exception) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "capture.torch",
                message = "Could not toggle standalone torch: ${e.javaClass.simpleName}",
                repairHint = "If the camera session is open, toggle torch directly inside the active preview."
            )
            Result.failure(e)
        }
    }
}
