package com.mark33.coconut.dashboard

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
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
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) : TelemetryProvider {

    override suspend fun readSnapshot(): DeviceTelemetrySnapshot = withContext(Dispatchers.IO) {
        val sampledAt = nowUtcProvider()
        DeviceTelemetrySnapshot(
            battery = readBattery(sampledAt),
            storage = readStorage(sampledAt),
            memory = readMemory(sampledAt),
            thermal = readThermal(sampledAt),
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
}
