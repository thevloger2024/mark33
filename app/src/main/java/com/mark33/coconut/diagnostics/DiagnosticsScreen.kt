package com.mark33.coconut.diagnostics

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
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mark33.coconut.R
import com.mark33.coconut.app.CoconutUiState
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.SectionHeader
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors
import com.mark33.coconut.core.TimeFormatting

@Composable
fun DiagnosticsScreen(
    uiState: CoconutUiState,
    events: List<DiagnosticEvent>,
    onRunSelfCheck: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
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

        item(key = "perm_audit_header") {
            SectionHeader(
                title = "Permission Posture",
                subtitle = "Least-privilege design · zero dangerous runtime permissions requested in Phase 0/1"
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
