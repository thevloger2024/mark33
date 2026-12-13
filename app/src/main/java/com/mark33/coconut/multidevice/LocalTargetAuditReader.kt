package com.mark33.coconut.multidevice

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mark33.coconut.core.TimeFormatting

interface LocalTargetAuditReader {
    fun readAudit(): LocalTargetAuditSnapshot
}

class NoOpLocalTargetAuditReader(
    private val snapshot: LocalTargetAuditSnapshot = LocalTargetAuditSnapshot(
        apiLevel = 35,
        androidRelease = "15",
        manufacturer = "Android",
        model = "Local Device",
        hasCameraFlash = true,
        supportsWifiDirect = true,
        supportsWifiAware = false,
        supportsBle = true,
        notificationsEnabled = true,
        isDeviceLocked = false
    )
) : LocalTargetAuditReader {
    override fun readAudit(): LocalTargetAuditSnapshot = snapshot.copy(
        auditedAtUtc = snapshot.auditedAtUtc ?: TimeFormatting.nowUtcIso()
    )
}

/**
 * Queries real public Android APIs (PackageManager feature flags, KeyguardManager,
 * NotificationManagerCompat, and runtime permission grants) without crashing on OEM quirks.
 */
class AndroidLocalTargetAuditReader(
    private val context: Context,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) : LocalTargetAuditReader {

    override fun readAudit(): LocalTargetAuditSnapshot {
        val pm = context.packageManager
        val hasFlash = safeFeature(pm, PackageManager.FEATURE_CAMERA_FLASH)
        val hasWifiDirect = safeFeature(pm, PackageManager.FEATURE_WIFI_DIRECT)
        val hasWifiAware = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            safeFeature(pm, PackageManager.FEATURE_WIFI_AWARE)
        } else {
            false
        }
        val hasBle = safeFeature(pm, PackageManager.FEATURE_BLUETOOTH_LE)

        val notificationsAllowed = try {
            val channelEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
            val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
            channelEnabled && runtimeGranted
        } catch (_: Exception) {
            false
        }

        val isLocked = try {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.isKeyguardLocked == true
        } catch (_: Exception) {
            false
        }

        val cameraGranted = safePermission(Manifest.permission.CAMERA)
        val audioGranted = safePermission(Manifest.permission.RECORD_AUDIO)

        return LocalTargetAuditSnapshot(
            apiLevel = Build.VERSION.SDK_INT,
            androidRelease = Build.VERSION.RELEASE ?: "Unknown",
            manufacturer = Build.MANUFACTURER ?: "Android",
            model = Build.MODEL ?: "Device",
            hasCameraFlash = hasFlash,
            supportsWifiDirect = hasWifiDirect,
            supportsWifiAware = hasWifiAware,
            supportsBle = hasBle,
            notificationsEnabled = notificationsAllowed,
            isDeviceLocked = isLocked,
            cameraPermissionGranted = cameraGranted,
            audioPermissionGranted = audioGranted,
            accessibilityGestureEnabled = false, // MD4/MD5 AccessibilityService not declared yet
            auditedAtUtc = nowUtcProvider()
        )
    }

    private fun safeFeature(pm: PackageManager, feature: String): Boolean = try {
        pm.hasSystemFeature(feature)
    } catch (_: Exception) {
        false
    }

    private fun safePermission(permission: String): Boolean = try {
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) {
        false
    }
}
