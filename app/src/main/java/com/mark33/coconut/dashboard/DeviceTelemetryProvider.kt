package com.mark33.coconut.dashboard

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface TelemetryProvider {
    suspend fun readSnapshot(): DeviceTelemetrySnapshot
}

class AndroidDeviceTelemetryProvider(
    private val context: Context,
    private val diagnostics: DiagnosticsRecorder,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() },
    private val elapsedRealtimeProvider: () -> Long = { SystemClock.elapsedRealtime() }
) : TelemetryProvider {

    private val trafficCalculator = TrafficThroughputCalculator()

    override suspend fun readSnapshot(): DeviceTelemetrySnapshot = withContext(Dispatchers.IO) {
        val sampledAt = nowUtcProvider()
        val (networkReading, signalReading) = readNetworkAndSignal(sampledAt)
        DeviceTelemetrySnapshot(
            battery = readBattery(sampledAt),
            storage = readStorage(sampledAt),
            memory = readMemory(sampledAt),
            thermal = readThermal(sampledAt),
            network = networkReading,
            signal = signalReading,
            traffic = readTraffic(sampledAt),
            brightness = readBrightness(sampledAt),
            lastRefreshedUtc = sampledAt,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        )
    }

    private fun readBattery(sampledAt: String): MetricReading<BatterySnapshot> {
        return try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: return MetricReading.Unavailable("Battery sticky broadcast unavailable", sampledAt)

            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level < 0 || scale <= 0) {
                return MetricReading.Unavailable("Battery level sensor reported invalid scale", sampledAt)
            }
            val pct = ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100)

            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            val source = when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
                BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock"
                else -> if (isCharging) "Charging" else "On Battery"
            }

            val rawTemp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            val tempC = if (rawTemp != Int.MIN_VALUE && rawTemp > -500) rawTemp / 10f else null

            val rawVoltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
            val voltageMv = if (rawVoltage > 0) rawVoltage else null

            val healthLabel = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
                BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
                BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
                BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
                else -> "Unknown"
            }

            MetricReading.Available(
                value = BatterySnapshot(
                    levelPercent = pct,
                    isCharging = isCharging,
                    chargingSource = source,
                    temperatureCelsius = tempC,
                    voltageMillivolts = voltageMv,
                    healthLabel = healthLabel
                ),
                sampledAtUtc = sampledAt
            )
        } catch (e: Exception) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "telemetry.battery",
                message = "Failed to query BatteryManager: ${e.javaClass.simpleName}",
                repairHint = "Retry manual refresh; check device power service health."
            )
            MetricReading.Error("Unable to read battery sensor", sampledAt)
        }
    }

    private fun readStorage(sampledAt: String): MetricReading<StorageSnapshot> {
        return try {
            val dataDir = Environment.getDataDirectory()
            val stat = StatFs(dataDir.path)
            val total = stat.totalBytes
            val available = stat.availableBytes
            if (total <= 0L) {
                return MetricReading.Unavailable("Internal storage reported 0 bytes", sampledAt)
            }
            val used = (total - available).coerceAtLeast(0L)
            val fraction = (used.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
            MetricReading.Available(
                value = StorageSnapshot(
                    availableBytes = available,
                    totalBytes = total,
                    usedBytes = used,
                    usedFraction = fraction
                ),
                sampledAtUtc = sampledAt
            )
        } catch (e: Exception) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "telemetry.storage",
                message = "Failed to query StatFs: ${e.javaClass.simpleName}",
                repairHint = "Internal storage metrics are temporarily unavailable."
            )
            MetricReading.Error("Unable to read internal storage", sampledAt)
        }
    }

    private fun readMemory(sampledAt: String): MetricReading<MemorySnapshot> {
        return try {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return MetricReading.Unavailable("ActivityManager service unavailable", sampledAt)
            val memInfo = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memInfo)
            val total = memInfo.totalMem
            val avail = memInfo.availMem
            if (total <= 0L) {
                return MetricReading.Unavailable("Memory totals unavailable", sampledAt)
            }
            val used = (total - avail).coerceAtLeast(0L)
            val fraction = (used.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
            MetricReading.Available(
                value = MemorySnapshot(
                    availableBytes = avail,
                    totalBytes = total,
                    usedBytes = used,
                    lowMemory = memInfo.lowMemory,
                    usedFraction = fraction
                ),
                sampledAtUtc = sampledAt
            )
        } catch (e: Exception) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "telemetry.memory",
                message = "Failed to query ActivityManager memory: ${e.javaClass.simpleName}",
                repairHint = "Retry refresh to query OS memory metrics again."
            )
            MetricReading.Error("Unable to read RAM metrics", sampledAt)
        }
    }

    private fun readThermal(sampledAt: String): MetricReading<ThermalSnapshot> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return MetricReading.Unavailable("Requires Android 10 (API 29) or higher", sampledAt)
        }
        return try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                ?: return MetricReading.Unavailable("PowerManager service unavailable", sampledAt)
            val code = powerManager.currentThermalStatus
            val label = when (code) {
                PowerManager.THERMAL_STATUS_NONE -> "Nominal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Light"
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
                PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
                PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown Risk"
                else -> "Unknown ($code)"
            }
            MetricReading.Available(
                value = ThermalSnapshot(statusCode = code, statusLabel = label),
                sampledAtUtc = sampledAt
            )
        } catch (e: Exception) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "telemetry.thermal",
                message = "Failed to query thermal status: ${e.javaClass.simpleName}",
                repairHint = "Thermal status may not be exposed on this build or emulator."
            )
            MetricReading.Error("Unable to read thermal state", sampledAt)
        }
    }

    private fun readNetworkAndSignal(
        sampledAt: String
    ): Pair<MetricReading<NetworkSnapshot>, MetricReading<SignalSnapshot>> {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return Pair(
                    MetricReading.Unavailable("ConnectivityManager unavailable", sampledAt),
                    MetricReading.Unavailable("Signal unavailable without ConnectivityManager", sampledAt)
                )
            val activeNetwork = cm.activeNetwork
            val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
            if (caps == null) {
                return Pair(
                    MetricReading.Available(
                        value = NetworkSnapshot(
                            transportLabel = "Offline",
                            downstreamKbps = 0,
                            upstreamKbps = 0,
                            isMetered = false,
                            isValidated = false
                        ),
                        sampledAtUtc = sampledAt
                    ),
                    MetricReading.Unavailable("No active network transport", sampledAt)
                )
            }

            val transportLabel = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "Wi-Fi + VPN"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "Cellular + VPN"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "Connected"
            }

            val networkReading = MetricReading.Available(
                value = NetworkSnapshot(
                    transportLabel = transportLabel,
                    downstreamKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0),
                    upstreamKbps = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0),
                    isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
                    isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                ),
                sampledAtUtc = sampledAt
            )

            val signalReading = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rssi = caps.signalStrength
                if (rssi != NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED && rssi in -140..-1) {
                    MetricReading.Available(
                        value = SignalSnapshot(
                            rssiDbm = rssi,
                            qualityLabel = TelemetryMath.classifySignalDbm(rssi),
                            sourceLabel = "$transportLabel RSSI"
                        ),
                        sampledAtUtc = sampledAt
                    )
                } else {
                    MetricReading.Unavailable(
                        reason = "Not exposed by Android without sensitive Location/Phone permissions",
                        sampledAtUtc = sampledAt
                    )
                }
            } else {
                MetricReading.Unavailable(
                    reason = "Zero-permission RSSI requires Android 10 (API 29)+",
                    sampledAtUtc = sampledAt
                )
            }

            Pair(networkReading, signalReading)
        } catch (e: Exception) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "telemetry.network",
                message = "Failed to inspect NetworkCapabilities: ${e.javaClass.simpleName}",
                repairHint = "Retry manual refresh; check network connectivity."
            )
            Pair(
                MetricReading.Error("Unable to read network capabilities", sampledAt),
                MetricReading.Unavailable("Signal check skipped after network error", sampledAt)
            )
        }
    }

    private fun readTraffic(sampledAt: String): MetricReading<TrafficThroughputSnapshot> {
        return try {
            val rx = TrafficStats.getTotalRxBytes()
            val tx = TrafficStats.getTotalTxBytes()
            if (rx == TrafficStats.UNSUPPORTED.toLong() || tx == TrafficStats.UNSUPPORTED.toLong()) {
                return MetricReading.Unavailable(
                    reason = "Kernel TrafficStats counters unsupported on this device",
                    sampledAtUtc = sampledAt
                )
            }
            val snap = trafficCalculator.sample(
                totalRxBytes = rx,
                totalTxBytes = tx,
                nowElapsedMs = elapsedRealtimeProvider()
            ) ?: return MetricReading.Unavailable("TrafficStats reported negative counters", sampledAt)

            MetricReading.Available(value = snap, sampledAtUtc = sampledAt)
        } catch (e: Exception) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "telemetry.traffic",
                message = "Failed to read TrafficStats: ${e.javaClass.simpleName}",
                repairHint = "Retry refresh; TrafficStats requires no runtime permissions."
            )
            MetricReading.Error("Unable to read live throughput counters", sampledAt)
        }
    }

    private fun readBrightness(sampledAt: String): MetricReading<BrightnessSnapshot> {
        return try {
            val rawBrightness = Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS
            )
            val mode = try {
                Settings.System.getInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE
                )
            } catch (_: Settings.SettingNotFoundException) {
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            }
            val isAuto = mode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            val maxScale = if (rawBrightness > 255) 4095 else 255
            val percent = TelemetryMath.normalizeBrightnessPercent(rawBrightness, maxScale)
            MetricReading.Available(
                value = BrightnessSnapshot(
                    rawLevel = rawBrightness,
                    percent = percent,
                    isAutomaticMode = isAuto
                ),
                sampledAtUtc = sampledAt
            )
        } catch (_: Settings.SettingNotFoundException) {
            MetricReading.Unavailable("Screen brightness setting not exposed", sampledAt)
        } catch (e: Exception) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "telemetry.brightness",
                message = "Failed to read screen brightness: ${e.javaClass.simpleName}",
                repairHint = "Verify Android display settings."
            )
            MetricReading.Error("Unable to read screen brightness", sampledAt)
        }
    }
}
