package com.mark33.coconut.connection

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.provider.Settings
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DebuggingReadinessSnapshot(
    val developerOptionsEnabled: MetricReading<Boolean> = MetricReading.Loading,
    val usbDebuggingEnabled: MetricReading<Boolean> = MetricReading.Loading,
    val usbCableConnected: MetricReading<Boolean> = MetricReading.Loading,
    val wifiTransportActive: MetricReading<Boolean> = MetricReading.Loading,
    val localWifiIpv4: MetricReading<String> = MetricReading.Loading,
    val sampledAtUtc: String? = null
) {
    fun overallReadiness(preferredTransport: PreferredScreenTransport): ReadinessState {
        val devOk = (developerOptionsEnabled as? MetricReading.Available)?.value == true
        val adbOk = (usbDebuggingEnabled as? MetricReading.Available)?.value == true
        val transportOk = when (preferredTransport) {
            PreferredScreenTransport.USB_ADB -> (usbCableConnected as? MetricReading.Available)?.value == true
            PreferredScreenTransport.WIRELESS_ADB -> (wifiTransportActive as? MetricReading.Available)?.value == true
        }
        return when {
            devOk && adbOk && transportOk -> ReadinessState.READY
            developerOptionsEnabled is MetricReading.Loading -> ReadinessState.NOT_CONFIGURED
            else -> ReadinessState.ACTION_REQUIRED
        }
    }
}

interface DebuggingAuditProvider {
    suspend fun inspectReadiness(): DebuggingReadinessSnapshot
}

class AndroidDebuggingAuditProvider(
    private val context: Context,
    private val diagnostics: DiagnosticsRecorder,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) : DebuggingAuditProvider {

    override suspend fun inspectReadiness(): DebuggingReadinessSnapshot = withContext(Dispatchers.IO) {
        val sampledAt = nowUtcProvider()
        val wifiTransport = readWifiTransport(sampledAt)
        val wifiIp = if ((wifiTransport as? MetricReading.Available)?.value == true) {
            readLocalWifiIpv4(sampledAt)
        } else {
            MetricReading.Unavailable("Connect to local Wi-Fi for Wireless ADB IP", sampledAt)
        }
        DebuggingReadinessSnapshot(
            developerOptionsEnabled = readGlobalFlag(
                key = Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                label = "Developer Options",
                sampledAt = sampledAt
            ),
            usbDebuggingEnabled = readGlobalFlag(
                key = Settings.Global.ADB_ENABLED,
                label = "USB Debugging (ADB)",
                sampledAt = sampledAt
            ),
            usbCableConnected = readUsbPlugged(sampledAt),
            wifiTransportActive = wifiTransport,
            localWifiIpv4 = wifiIp,
            sampledAtUtc = sampledAt
        )
    }

    private fun readGlobalFlag(
        key: String,
        label: String,
        sampledAt: String
    ): MetricReading<Boolean> {
        return try {
            val raw = Settings.Global.getInt(context.contentResolver, key, -1)
            if (raw < 0) {
                MetricReading.Unavailable("$label flag not exposed on this build", sampledAt)
            } else {
                MetricReading.Available(raw == 1, sampledAt)
            }
        } catch (e: Exception) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "screen.audit",
                message = "Unable to inspect $label flag: ${e.javaClass.simpleName}",
                repairHint = "Open Android Settings -> Developer Options to verify manually."
            )
            MetricReading.Error("Unable to inspect $label", sampledAt)
        }
    }

    private fun readUsbPlugged(sampledAt: String): MetricReading<Boolean> {
        return try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: return MetricReading.Unavailable("USB power state broadcast unavailable", sampledAt)
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            MetricReading.Available(plugged == BatteryManager.BATTERY_PLUGGED_USB, sampledAt)
        } catch (e: Exception) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "screen.audit.usb",
                message = "Failed to inspect USB connection state: ${e.javaClass.simpleName}",
                repairHint = "Verify USB data cable connection between phone and laptop."
            )
            MetricReading.Error("Unable to read USB state", sampledAt)
        }
    }

    private fun readWifiTransport(sampledAt: String): MetricReading<Boolean> {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return MetricReading.Unavailable("ConnectivityManager unavailable", sampledAt)
            val activeNetwork = cm.activeNetwork
                ?: return MetricReading.Available(false, sampledAt)
            val caps = cm.getNetworkCapabilities(activeNetwork)
                ?: return MetricReading.Available(false, sampledAt)
            MetricReading.Available(
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                sampledAt
            )
        } catch (e: Exception) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "screen.audit.wifi",
                message = "Failed to inspect Wi-Fi transport: ${e.javaClass.simpleName}",
                repairHint = "Verify local Wi-Fi connectivity for Wireless Debugging."
            )
            MetricReading.Error("Unable to inspect Wi-Fi status", sampledAt)
        }
    }

    private fun readLocalWifiIpv4(sampledAt: String): MetricReading<String> {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return MetricReading.Unavailable("ConnectivityManager unavailable", sampledAt)
            val activeNetwork = cm.activeNetwork
                ?: return MetricReading.Unavailable("No active Wi-Fi network", sampledAt)
            val linkProps = cm.getLinkProperties(activeNetwork)
                ?: return MetricReading.Unavailable("Wi-Fi link properties unavailable", sampledAt)
            val ipv4 = linkProps.linkAddresses
                .mapNotNull { it.address }
                .firstOrNull { addr ->
                    !addr.isLoopbackAddress && addr is java.net.Inet4Address
                }
                ?.hostAddress
            if (!ipv4.isNullOrBlank()) {
                MetricReading.Available(ipv4, sampledAt)
            } else {
                MetricReading.Unavailable("No local IPv4 address assigned", sampledAt)
            }
        } catch (e: Exception) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "screen.audit.ip",
                message = "Unable to inspect Wi-Fi IPv4: ${e.javaClass.simpleName}",
                repairHint = "Inspect IP address inside Android Settings -> Wireless Debugging."
            )
            MetricReading.Unavailable("Wi-Fi IPv4 inspection restricted", sampledAt)
        }
    }
}
