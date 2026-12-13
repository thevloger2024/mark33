package com.mark33.coconut.connection

import android.content.Context
import android.os.PowerManager
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class BatteryOptimizationSnapshot(
    val ignoringBatteryOptimizations: MetricReading<Boolean> = MetricReading.Loading,
    val sampledAtUtc: String? = null
)

interface BatteryOptimizationAuditProvider {
    suspend fun inspectBatteryOptimization(): BatteryOptimizationSnapshot
}

class AndroidBatteryOptimizationAuditProvider(
    private val context: Context,
    private val diagnostics: DiagnosticsRecorder,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) : BatteryOptimizationAuditProvider {

    override suspend fun inspectBatteryOptimization(): BatteryOptimizationSnapshot =
        withContext(Dispatchers.IO) {
            val sampledAt = nowUtcProvider()
            val reading = try {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                if (pm == null) {
                    MetricReading.Unavailable("PowerManager unavailable", sampledAt)
                } else {
                    MetricReading.Available(
                        value = pm.isIgnoringBatteryOptimizations(context.packageName),
                        sampledAtUtc = sampledAt
                    )
                }
            } catch (e: Exception) {
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "session.battery_audit",
                    message = "Could not inspect battery optimization state: ${e.javaClass.simpleName}",
                    repairHint = "Open Android App Info -> Battery to verify Coconut is set to Unrestricted / No restrictions."
                )
                MetricReading.Error("Unable to read battery optimization status", sampledAt)
            }
            BatteryOptimizationSnapshot(
                ignoringBatteryOptimizations = reading,
                sampledAtUtc = sampledAt
            )
        }
}
