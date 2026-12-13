package com.mark33.coconut.dashboard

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

data class DeviceTelemetrySnapshot(
    val battery: MetricReading<BatterySnapshot> = MetricReading.Loading,
    val storage: MetricReading<StorageSnapshot> = MetricReading.Loading,
    val memory: MetricReading<MemorySnapshot> = MetricReading.Loading,
    val thermal: MetricReading<ThermalSnapshot> = MetricReading.Loading,
    val lastRefreshedUtc: String? = null,
    val deviceModel: String = "",
    val androidVersionLabel: String = ""
)
