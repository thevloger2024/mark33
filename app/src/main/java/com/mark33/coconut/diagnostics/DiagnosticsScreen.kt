package com.mark33.coconut.diagnostics

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mark33.coconut.R
import com.mark33.coconut.app.CoconutUiState
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.SectionHeader
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors
import com.mark33.coconut.connection.BatteryOptimizationSnapshot
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.release.Phase9ReleaseSummaryCard

@Composable
fun DiagnosticsScreen(
    uiState: CoconutUiState,
    events: List<DiagnosticEvent>,
    onRunSelfCheck: () -> Unit,
    onRefreshBatteryAudit: () -> Unit,
    onClearLogs: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    completedDeviceQaIds: Set<String> = emptySet(),
    onToggleDeviceQaItem: (String) -> Unit = {},
    onResetDeviceQaChecklist: () -> Unit = {},
    onOpenSettingsReleaseCenter: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshBatteryAudit()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var selectedFilter by rememberSaveable { mutableStateOf<DiagnosticSeverity?>(null) }
    val filteredEvents = if (selectedFilter == null) {
        events
    } else {
        events.filter { it.severity == selectedFilter }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "diag_header") {
            val subtitle = uiState.lastSelfCheckUtc?.let {
                "Last self-check ${TimeFormatting.formatLocalClock(it)} · Redacted on-device diagnostics"
            } ?: "On-device readiness audit & redacted event log"

            SectionHeader(
                title = "System Diagnostics",
                subtitle = subtitle,
                trailing = {
                    Button(
                        onClick = onRunSelfCheck,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("diagnostics_self_check_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BuildCircle,
                            contentDescription = stringResource(R.string.cd_run_self_check),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Self-Check")
                    }
                }
            )
        }

        item(key = "release_bundle_export") {
            DiagnosticBundleExportCard(
                uiState = uiState,
                events = events,
                completedDeviceQaIds = completedDeviceQaIds,
                onShowMessage = onShowMessage
            )
        }

        item(key = "poco_device_qa_checklist") {
            DeviceQaChecklistCard(
                completedIds = completedDeviceQaIds,
                onToggleItem = onToggleDeviceQaItem,
                onResetChecklist = {
                    onResetDeviceQaChecklist()
                    onShowMessage("POCO M6 5G hardware QA checklist cleared.")
                }
            )
        }

        item(key = "phase9_release_summary") {
            Phase9ReleaseSummaryCard(
                artifact = uiState.releaseArtifact,
                gateEvaluations = uiState.releaseGates,
                urlCheckState = uiState.distributionUrlCheck,
                onOpenSettingsReleaseCenter = onOpenSettingsReleaseCenter
            )
        }

        items(
            items = uiState.readinessChecks,
            key = { "check_${it.id}" }
        ) { check ->
            CoconutCard(modifier = Modifier.testTag("readiness_check_${check.id}")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = check.title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(label = check.state.label, state = check.state)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = check.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = check.repairGuidance,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "battery_hyperos_header") {
            SectionHeader(
                title = "Battery & POCO HyperOS Persistence",
                subtitle = "Read-only PowerManager audit · zero Play-restricted exemptions requested",
                trailing = {
                    IconButton(
                        onClick = {
                            onRefreshBatteryAudit()
                            onShowMessage("Battery optimization status refreshed.")
                        },
                        modifier = Modifier.testTag("diagnostics_refresh_battery_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh battery optimization audit",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }

        item(key = "battery_hyperos_card") {
            BatteryHyperOsPersistenceCard(
                snapshot = uiState.batteryOptimization,
                onOpenBatterySettings = { openBatteryOptimizationSettings(context, onShowMessage) }
            )
        }

        item(key = "perm_audit_header") {
            SectionHeader(
                title = "Permission Posture",
                subtitle = "Least-privilege on-demand runtime permissions (Notifications, Camera/Mic, per-session MediaProjection)"
            )
        }

        item(key = "perm_audit_card") {
            CoconutCard {
                uiState.permissionAudit.forEachIndexed { index, item ->
                    if (index > 0) {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                Text(
                                    text = item.permissionName,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = item.featureScope,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(label = item.state.label, state = item.state)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.rationale,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "log_header") {
            SectionHeader(
                title = "Redacted Event Log",
                subtitle = "Secrets and key material are automatically scrubbed",
                trailing = {
                    IconButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("diagnostics_clear_log_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = stringResource(R.string.cd_clear_logs),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }

        item(key = "log_filters") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("All (${events.size})") }
                )
                DiagnosticSeverity.entries.forEach { severity ->
                    FilterChip(
                        selected = selectedFilter == severity,
                        onClick = {
                            selectedFilter = if (selectedFilter == severity) null else severity
                        },
                        label = { Text(severity.label) }
                    )
                }
            }
        }

        if (filteredEvents.isEmpty()) {
            item(key = "empty_events") {
                CoconutCard {
                    Text(
                        text = "No matching diagnostic events recorded.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(
                items = filteredEvents,
                key = { it.correlationId }
            ) { event ->
                DiagnosticEventCard(event = event)
            }
        }
    }
}

@Composable
private fun BatteryHyperOsPersistenceCard(
    snapshot: BatteryOptimizationSnapshot,
    onOpenBatterySettings: () -> Unit
) {
    var guideExpanded by rememberSaveable { mutableStateOf(false) }

    val (badgeLabel, badgeState, summaryText) = when (val reading = snapshot.ignoringBatteryOptimizations) {
        is MetricReading.Available -> if (reading.value) {
            Triple(
                "Unrestricted",
                ReadinessState.READY,
                "Coconut is exempt from Android battery optimization. Background foreground probes can run reliably while the screen is off."
            )
        } else {
            Triple(
                "Battery Optimized",
                ReadinessState.ACTION_REQUIRED,
                "Android battery optimization is active. POCO HyperOS / Doze may throttle or stop the persistent session while the screen is locked."
            )
        }
        is MetricReading.Loading -> Triple(
            "Checking…",
            ReadinessState.NOT_CONFIGURED,
            "Reading live PowerManager battery optimization state…"
        )
        is MetricReading.Unavailable -> Triple(
            "Unavailable",
            ReadinessState.UNSUPPORTED,
            reading.reason
        )
        is MetricReading.Error -> Triple(
            "Error",
            ReadinessState.FAILED,
            reading.message
        )
    }

    CoconutCard(modifier = Modifier.testTag("diagnostics_battery_hyperos_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.BatterySaver,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Background Power Mode",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            StatusPill(label = badgeLabel, state = badgeState)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = summaryText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        snapshot.sampledAtUtc?.let { sampled ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Audited ${TimeFormatting.formatLocalClock(sampled)} via PowerManager",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onOpenBatterySettings,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("diagnostics_open_battery_settings_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = stringResource(R.string.cd_open_battery_settings),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Open Battery Optimization Settings")
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = { guideExpanded = !guideExpanded },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("diagnostics_hyperos_guide_toggle"),
            shape = MaterialTheme.shapes.medium
        ) {
            Text(
                text = if (guideExpanded) {
                    "Hide POCO M6 5G / HyperOS Guide"
                } else {
                    "POCO M6 5G / Android 15 HyperOS Guide"
                }
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = if (guideExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(visible = guideExpanded) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = LocalCoconutSemanticColors.current.cardBorder)
                Text(
                    text = "1. Battery saver → No restrictions: Open App Info for Coconut → Battery saver → choose No restrictions so HyperOS does not freeze background heartbeats.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "2. Optional HyperOS Background autostart: Enable only if you want faster relaunch stability; Coconut still requires explicit manual Start Session by the owner.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "3. Honest Android 15 OS boundaries: Force-Stop, device reboot, and Android 15's 6-hour per-24h dataSync foreground-service quota stop the service cleanly by design. Coconut never bypasses OS protections and reports OS quota stops clearly so you can tap Restart.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun openBatteryOptimizationSettings(
    context: Context,
    onShowMessage: (String) -> Unit
) {
    val primary = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(primary)
    } catch (_: ActivityNotFoundException) {
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(fallback)
        } catch (_: Exception) {
            onShowMessage("Could not open Android Battery Settings on this device.")
        }
    }
}

@Composable
private fun DiagnosticEventCard(event: DiagnosticEvent) {
    val semantics = LocalCoconutSemanticColors.current
    val accent = when (event.severity) {
        DiagnosticSeverity.INFO -> semantics.ready
        DiagnosticSeverity.WARNING -> semantics.warning
        DiagnosticSeverity.ERROR -> semantics.danger
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, semantics.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${event.correlationId} · ${event.component}",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
                Text(
                    text = TimeFormatting.formatLocalClock(event.timestampUtc),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = event.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (event.repairHint != "No action required.") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Guidance: ${event.repairHint}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
