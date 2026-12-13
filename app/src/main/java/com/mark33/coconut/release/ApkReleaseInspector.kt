package com.mark33.coconut.release

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.mark33.coconut.BuildConfig
import com.mark33.coconut.core.TimeFormatting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest

data class ApkReleaseSnapshot(
    val packageName: String = BuildConfig.APPLICATION_ID,
    val versionName: String = BuildConfig.VERSION_NAME,
    val versionCode: Long = BuildConfig.VERSION_CODE.toLong(),
    val minSdk: Int = 26,
    val targetSdk: Int = 36,
    val isDebuggable: Boolean = BuildConfig.DEBUG,
    val signingCertSha256: String? = null,
    val signingCertificateCount: Int = 0,
    val apkSizeBytes: Long? = null,
    val apkSha256Hex: String? = null,
    val isComputingApkHash: Boolean = false,
    val inspectedAtUtc: String? = null,
    val inspectionError: String? = null
) {
    val isReleaseSigningReady: Boolean
        get() = !isDebuggable && !signingCertSha256.isNullOrBlank() && inspectionError == null

    val signingPostureLabel: String
        get() = when {
            inspectionError != null -> "Inspection Error"
            isDebuggable -> "Debuggable Build (Blocked)"
            signingCertSha256.isNullOrBlank() -> "Certificate Unavailable"
            else -> "Release Non-Debuggable"
        }
}

interface ReleaseArtifactInspector {
    suspend fun inspectInstalledApk(): ApkReleaseSnapshot
    suspend fun computeInstalledApkSha256(current: ApkReleaseSnapshot): ApkReleaseSnapshot
}

class NoOpReleaseArtifactInspector(
    private val defaultSnapshot: ApkReleaseSnapshot = ApkReleaseSnapshot()
) : ReleaseArtifactInspector {
    override suspend fun inspectInstalledApk(): ApkReleaseSnapshot = defaultSnapshot
    override suspend fun computeInstalledApkSha256(current: ApkReleaseSnapshot): ApkReleaseSnapshot = current
}

object ApkDigestUtils {
    private val HEX_CHARS = "0123456789ABCDEF".toCharArray()
    private val HEX_LOWER = "0123456789abcdef".toCharArray()

    fun sha256ColonFingerprint(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return formatColonHex(digest)
    }

    fun formatColonHex(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val out = StringBuilder(bytes.size * 3 - 1)
        for (i in bytes.indices) {
            if (i > 0) out.append(':')
            val v = bytes[i].toInt() and 0xFF
            out.append(HEX_CHARS[v ushr 4])
            out.append(HEX_CHARS[v and 0x0F])
        }
        return out.toString()
    }

    fun computeStreamSha256Hex(input: InputStream): Pair<String, Long> {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var totalBytes = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
            totalBytes += read.toLong()
        }
        val hashBytes = digest.digest()
        val hex = CharArray(hashBytes.size * 2)
        for (i in hashBytes.indices) {
            val v = hashBytes[i].toInt() and 0xFF
            hex[i * 2] = HEX_LOWER[v ushr 4]
            hex[i * 2 + 1] = HEX_LOWER[v and 0x0F]
        }
        return String(hex) to totalBytes
    }

    fun formatBytes(bytes: Long?): String {
        if (bytes == null || bytes < 0L) return "Unknown"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(java.util.Locale.US, "%.2f MB", mb)
    }
}

/**
 * Inspects the running Coconut APK's own PackageManager metadata, signing certificate SHA-256,
 * and sourceDir file digest. Requires zero extra Android permissions.
 */
class AndroidApkReleaseInspector(
    private val context: Context,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) : ReleaseArtifactInspector {

    override suspend fun inspectInstalledApk(): ApkReleaseSnapshot = withContext(Dispatchers.IO) {
        try {
            val pm = context.packageManager
            val pkg = context.packageName
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    pkg,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
            }

            val appInfo = packageInfo.applicationInfo
            val isDebuggable = if (appInfo != null) {
                (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            } else {
                BuildConfig.DEBUG
            }

            val certBytesList = extractSigningCertificates(packageInfo)
            val primaryFingerprint = certBytesList.firstOrNull()?.let {
                ApkDigestUtils.sha256ColonFingerprint(it)
            }
            val apkFile = appInfo?.sourceDir?.let(::File)?.takeIf { it.exists() && it.isFile }

            ApkReleaseSnapshot(
                packageName = packageInfo.packageName,
                versionName = packageInfo.versionName ?: BuildConfig.VERSION_NAME,
                versionCode = PackageInfoCompat.getLongVersionCode(packageInfo),
                minSdk = appInfo?.minSdkVersion ?: 26,
                targetSdk = appInfo?.targetSdkVersion ?: 36,
                isDebuggable = isDebuggable,
                signingCertSha256 = primaryFingerprint,
                signingCertificateCount = certBytesList.size,
                apkSizeBytes = apkFile?.length(),
                apkSha256Hex = null,
                isComputingApkHash = false,
                inspectedAtUtc = nowUtcProvider(),
                inspectionError = null
            )
        } catch (ex: Exception) {
            ApkReleaseSnapshot(
                inspectedAtUtc = nowUtcProvider(),
                inspectionError = "Unable to inspect installed APK (${ex.javaClass.simpleName})."
            )
        }
    }

    override suspend fun computeInstalledApkSha256(current: ApkReleaseSnapshot): ApkReleaseSnapshot =
        withContext(Dispatchers.IO) {
            try {
                val sourceDir = context.applicationInfo?.sourceDir
                if (sourceDir.isNullOrBlank()) {
                    return@withContext current.copy(
                        isComputingApkHash = false,
                        inspectionError = "Installed APK sourceDir path is unavailable."
                    )
                }
                val apkFile = File(sourceDir)
                if (!apkFile.exists() || !apkFile.canRead()) {
                    return@withContext current.copy(
                        isComputingApkHash = false,
                        inspectionError = "Installed APK file is not readable in this runtime."
                    )
                }
                val (digestHex, totalBytes) = FileInputStream(apkFile).use { stream ->
                    ApkDigestUtils.computeStreamSha256Hex(stream)
                }
                current.copy(
                    apkSizeBytes = totalBytes,
                    apkSha256Hex = digestHex,
                    isComputingApkHash = false,
                    inspectedAtUtc = nowUtcProvider(),
                    inspectionError = null
                )
            } catch (ex: Exception) {
                current.copy(
                    isComputingApkHash = false,
                    inspectionError = "APK SHA-256 calculation failed (${ex.javaClass.simpleName})."
                )
            }
        }

    private fun extractSigningCertificates(packageInfo: android.content.pm.PackageInfo): List<ByteArray> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo ?: return emptyList()
            val signatures = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            return signatures?.map { it.toByteArray() }.orEmpty()
        }
        @Suppress("DEPRECATION")
        return packageInfo.signatures?.map { it.toByteArray() }.orEmpty()
    }
}
