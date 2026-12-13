package com.mark33.coconut.dashboard

import java.util.Locale
import kotlin.math.roundToInt

sealed interface MetricReading<out T> {
    data object Loading : MetricReading<Nothing>
    data class Available<T>(
        val value: T,
        val sampledAtUtc: String
    ) : MetricReading<T>

    data class Unavailable(
        val reason: String,
        val sampledAtUtc: String
    ) : MetricReading<Nothing>

    data class Error(
        val message: String,
        val sampledAtUtc: String
    ) : MetricReading<Nothing>
}

data class BatterySnapshot(
    val levelPercent: Int,
    val isCharging: Boolean,
    val chargingSource: String,
    val temperatureCelsius: Float?,
    val voltageMillivolts: Int?,
    val healthLabel: String
)

data class StorageSnapshot(
    val availableBytes: Long,
    val totalBytes: Long,
    val usedBytes: Long,
    val usedFraction: Float
)

data class MemorySnapshot(
    val availableBytes: Long,
    val totalBytes: Long,
    val usedBytes: Long,
    val lowMemory: Boolean,
    val usedFraction: Float
)

data class ThermalSnapshot(
    val statusCode: Int,
    val statusLabel: String
)

data class NetworkSnapshot(
    val transportLabel: String,
    val downstreamKbps: Int,
    val upstreamKbps: Int,
    val isMetered: Boolean,
    val isValidated: Boolean
)

data class SignalSnapshot(
    val rssiDbm: Int,
    val qualityLabel: String,
    val sourceLabel: String
)

data class TrafficThroughputSnapshot(
    val rxBytesPerSec: Long,
    val txBytesPerSec: Long,
    val totalRxBytes: Long,
    val totalTxBytes: Long,
    val isDeltaSample: Boolean
)

data class BrightnessSnapshot(
    val rawLevel: Int,
    val percent: Int,
    val isAutomaticMode: Boolean
)

data class DeviceTelemetrySnapshot(
    val battery: MetricReading<BatterySnapshot> = MetricReading.Loading,
    val storage: MetricReading<StorageSnapshot> = MetricReading.Loading,
    val memory: MetricReading<MemorySnapshot> = MetricReading.Loading,
    val thermal: MetricReading<ThermalSnapshot> = MetricReading.Loading,
    val network: MetricReading<NetworkSnapshot> = MetricReading.Loading,
    val signal: MetricReading<SignalSnapshot> = MetricReading.Loading,
    val traffic: MetricReading<TrafficThroughputSnapshot> = MetricReading.Loading,
    val brightness: MetricReading<BrightnessSnapshot> = MetricReading.Loading,
    val lastRefreshedUtc: String? = null,
    val deviceModel: String = "",
    val androidVersionLabel: String = ""
) {
    fun allReadings(): List<MetricReading<Any>> = listOf(
        battery,
        storage,
        memory,
        thermal,
        network,
        signal,
        traffic,
        brightness
    )
}

object TelemetryMath {
    fun normalizeBrightnessPercent(rawValue: Int, maxScale: Int = 255): Int {
        val safeMax = maxScale.coerceAtLeast(1)
        val clamped = rawValue.coerceIn(0, safeMax)
        return ((clamped * 100.0) / safeMax.toDouble()).roundToInt().coerceIn(0, 100)
    }

    fun classifySignalDbm(rssiDbm: Int): String = when {
        rssiDbm >= -55 -> "Excellent"
        rssiDbm >= -67 -> "Good"
        rssiDbm >= -78 -> "Fair"
        rssiDbm >= -90 -> "Weak"
        else -> "Very Weak"
    }

    fun formatBandwidthKbps(kbps: Int): String {
        if (kbps <= 0) return "N/A"
        return if (kbps >= 1_000) {
            String.format(Locale.US, "%.1f Mbps", kbps / 1_000.0)
        } else {
            "$kbps Kbps"
        }
    }

    fun formatRateBytesPerSec(bytesPerSec: Long): String {
        if (bytesPerSec < 0L) return "0 B/s"
        val kb = 1_024.0
        val mb = kb * 1_024.0
        return when {
            bytesPerSec >= mb -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / mb)
            bytesPerSec >= kb -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / kb)
            else -> "$bytesPerSec B/s"
        }
    }
}

/**
 * Pure deterministic calculator for instantaneous RX/TX throughput from monotonic cumulative counters.
 * Protects against first-sample zeros, zero elapsed time, negative counter resets, and UNSUPPORTED (-1).
 */
class TrafficThroughputCalculator {
    private var lastRxBytes: Long? = null
    private var lastTxBytes: Long? = null
    private var lastTimestampMs: Long? = null

    @Synchronized
    fun sample(
        totalRxBytes: Long,
        totalTxBytes: Long,
        nowElapsedMs: Long
    ): TrafficThroughputSnapshot? {
        if (totalRxBytes < 0L || totalTxBytes < 0L) {
            return null
        }
        val prevRx = lastRxBytes
        val prevTx = lastTxBytes
        val prevMs = lastTimestampMs

        lastRxBytes = totalRxBytes
        lastTxBytes = totalTxBytes
        lastTimestampMs = nowElapsedMs

        if (prevRx == null || prevTx == null || prevMs == null) {
            return TrafficThroughputSnapshot(
                rxBytesPerSec = 0L,
                txBytesPerSec = 0L,
                totalRxBytes = totalRxBytes,
                totalTxBytes = totalTxBytes,
                isDeltaSample = false
            )
        }

        val elapsedMs = nowElapsedMs - prevMs
        if (elapsedMs <= 0L) {
            return TrafficThroughputSnapshot(
                rxBytesPerSec = 0L,
                txBytesPerSec = 0L,
                totalRxBytes = totalRxBytes,
                totalTxBytes = totalTxBytes,
                isDeltaSample = false
            )
        }

        val deltaRx = (totalRxBytes - prevRx).coerceAtLeast(0L)
        val deltaTx = (totalTxBytes - prevTx).coerceAtLeast(0L)
        val rxRate = (deltaRx * 1_000L) / elapsedMs
        val txRate = (deltaTx * 1_000L) / elapsedMs

        return TrafficThroughputSnapshot(
            rxBytesPerSec = rxRate,
            txBytesPerSec = txRate,
            totalRxBytes = totalRxBytes,
            totalTxBytes = totalTxBytes,
            isDeltaSample = true
        )
    }

    @Synchronized
    fun reset() {
        lastRxBytes = null
        lastTxBytes = null
        lastTimestampMs = null
    }
}
