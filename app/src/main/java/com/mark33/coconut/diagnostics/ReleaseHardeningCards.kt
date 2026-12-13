package com.mark33.coconut.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mark33.coconut.BuildConfig
import com.mark33.coconut.R
import com.mark33.coconut.app.CoconutUiState
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.ThirdPartyLicenseRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

@Composable
internal fun DiagnosticBundleExportCard(
    uiState: CoconutUiState,
    events: List<DiagnosticEvent>,
    completedDeviceQaIds: Set<String>,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantics = LocalCoconutSemanticColors.current
    val qaProgress = remember(completedDeviceQaIds) {
        DeviceQaChecklist.evaluateProgress(completedDeviceQaIds)
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    val jsonReport = DiagnosticBundleExporter.exportRedactedJson(
                        uiState = uiState,
                        events = events,
                        completedDeviceQaIds = completedDeviceQaIds
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonReport.toByteArray(StandardCharsets.UTF_8))
                        out.flush()
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            if (saved) {
                onShowMessage("Saved redacted diagnostic report via Android SAF.")
            } else {
                onShowMessage("Could not write diagnostic report to the selected location.")
            }
        }
    }

    CoconutCard(modifier = modifier.testTag("diagnostics_release_bundle_card")) {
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
                    imageVector = Icons.Filled.Verified,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Release Hardening & Report Export",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) · ${ThirdPartyLicenseRegistry.runtimeNotices.size} audited licenses",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StatusPill(
                label = if (qaProgress.isAllVerified) "QA Complete" else "RC ${qaProgress.completedCount}/${qaProgress.totalCount}",
                state = if (qaProgress.isAllVerified) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, semantics.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Export includes readiness checks, permission posture, POCO M6 5G QA progress, dependency licenses, and recent events. All secrets, tokens, and private keys are automatically scrubbed before export.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val jsonReport = DiagnosticBundleExporter.exportRedactedJson(
                        uiState = uiState,
                        events = events,
                        completedDeviceQaIds = completedDeviceQaIds
                    )
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText("Coconut Redacted Diagnostics", jsonReport)
                        )
                        onShowMessage("Copied redacted diagnostic JSON report.")
                    } else {
                        onShowMessage("Clipboard service unavailable on this device.")
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("diagnostics_copy_bundle_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = stringResource(R.string.cd_copy_diagnostic_bundle),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy JSON")
            }

            Button(
                onClick = {
                    try {
                        createDocLauncher.launch(DiagnosticBundleExporter.suggestedFileName())
                    } catch (_: Exception) {
                        onShowMessage("Android document picker unavailable in this environment.")
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("diagnostics_save_bundle_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Filled.FileDownload,
                    contentDescription = stringResource(R.string.cd_save_diagnostic_bundle),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Report")
            }
        }
    }
}

@Composable
internal fun DeviceQaChecklistCard(
    completedIds: Set<String>,
    onToggleItem: (String) -> Unit,
    onResetChecklist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember(completedIds) { DeviceQaChecklist.evaluateProgress(completedIds) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selectedCategory by rememberSaveable { mutableStateOf<QaGateCategory?>(null) }

    val visibleItems = remember(selectedCategory) {
        if (selectedCategory == null) DeviceQaChecklist.items
        else DeviceQaChecklist.items.filter { it.category == selectedCategory }
    }

    CoconutCard(modifier = modifier.testTag("diagnostics_device_qa_card")) {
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
                    imageVector = Icons.Filled.Checklist,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "POCO M6 5G Real-Device QA",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${progress.completedCount} of ${progress.totalCount} hardware gates verified on phone",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (progress.completedCount > 0) {
                IconButton(
                    onClick = onResetChecklist,
                    modifier = Modifier.testTag("diagnostics_reset_qa_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = stringResource(R.string.cd_reset_device_qa),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = { expanded = !expanded },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("diagnostics_toggle_qa_list_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Text(if (expanded) "Hide Hardware QA Checklist" else "Open 12-Item POCO M6 5G QA Checklist")
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All") }
                    )
                    QaGateCategory.entries.take(2).forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = {
                                selectedCategory = if (selectedCategory == category) null else category
                            },
                            label = { Text(category.label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QaGateCategory.entries.drop(2).forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = {
                                selectedCategory = if (selectedCategory == category) null else category
                            },
                            label = { Text(category.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                visibleItems.forEachIndexed { index, item ->
                    val checked = item.id in progress.completedIds
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleItem(item.id) }
                            .padding(vertical = 8.dp)
                            .testTag("device_qa_item_${item.id}"),
                        verticalAlignment = Alignment.Top
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleItem(item.id) }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.category.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.verificationStep,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
