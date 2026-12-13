package com.mark33.coconut.remotecontrol

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mark33.coconut.R
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PcControlAppsPane(
    allowlistedApps: List<AllowlistedAppEntry>,
    hasIdentity: Boolean,
    onAddAllowedApp: (String, String, AllowlistedAppCategory) -> AllowlistValidationResult,
    onRemoveAllowedApp: (String) -> Unit,
    onLaunchAllowedApp: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val semantics = LocalCoconutSemanticColors.current

    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteApp by remember { mutableStateOf<AllowlistedAppEntry?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CoconutCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = semantics.ready,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Strict Allowlist Policy",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "MARK 33 never allows arbitrary remote shell commands or raw executable paths. Only validated app ID slugs explicitly added here—and matched in Windows Companion's allowlist—can launch.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pc_add_app_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Allowlisted Windows App")
            }
        }

        if (allowlistedApps.isEmpty()) {
            CoconutCard(modifier = Modifier.testTag("pc_apps_empty_card")) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.RocketLaunch,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "No Windows Apps Allowlisted Yet",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Add your trusted Windows app IDs (for example: vscode, chrome, wt) so you can sign LaunchAllowedApp commands immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            allowlistedApps.forEach { app ->
                CoconutCard(modifier = Modifier.testTag("pc_allowed_app_card_${app.appId}")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = iconForAppCategory(app.category),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = app.displayName,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${app.appId} · ${app.category.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalButton(
                                onClick = {
                                    if (!hasIdentity) {
                                        onShowMessage("Generate an Android Keystore identity in Pairing first.")
                                    } else {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLaunchAllowedApp(app.appId)
                                        onShowMessage("Signed LaunchAllowedApp (${app.appId}) locally.")
                                    }
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("pc_launch_app_${app.appId}"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Text("Launch")
                            }
                            IconButton(
                                onClick = { pendingDeleteApp = app },
                                modifier = Modifier.testTag("pc_delete_app_${app.appId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete_allowed_app),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var displayName by rememberSaveable { mutableStateOf("") }
        var appId by rememberSaveable { mutableStateOf("") }
        var selectedCategory by rememberSaveable { mutableStateOf(AllowlistedAppCategory.DEV) }
        var validationError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Allowlisted App") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = {
                            displayName = it
                            validationError = null
                        },
                        label = { Text("Display Name (e.g. VS Code)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pc_add_app_name_input")
                    )
                    OutlinedTextField(
                        value = appId,
                        onValueChange = {
                            appId = it
                            validationError = null
                        },
                        label = { Text("App ID Slug (e.g. vscode)") },
                        supportingText = { Text("Lowercase a-z, 0-9, '.', '_', '-' only. Zero paths/shell args.") },
                        singleLine = true,
                        isError = validationError != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pc_add_app_id_input")
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AllowlistedAppCategory.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category.label) }
                            )
                        }
                    }
                    validationError?.let { error ->
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (val result = onAddAllowedApp(appId, displayName, selectedCategory)) {
                            is AllowlistValidationResult.Valid -> {
                                showAddDialog = false
                                onShowMessage("Added '${result.normalizedAppId}' to local allowlist.")
                            }
                            is AllowlistValidationResult.Invalid -> {
                                validationError = result.reason
                            }
                        }
                    },
                    modifier = Modifier.testTag("pc_add_app_confirm_button")
                ) {
                    Text("Save App")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingDeleteApp?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteApp = null },
            title = { Text("Remove ${target.displayName}?") },
            text = { Text("Remove '${target.appId}' from Coconut's allowlisted Windows app launcher?") },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveAllowedApp(target.appId)
                        pendingDeleteApp = null
                        onShowMessage("Removed '${target.appId}' from allowlist.")
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteApp = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun iconForAppCategory(category: AllowlistedAppCategory): ImageVector = when (category) {
    AllowlistedAppCategory.DEV -> Icons.Filled.Code
    AllowlistedAppCategory.BROWSER -> Icons.Filled.Language
    AllowlistedAppCategory.MEDIA -> Icons.Filled.PlayCircleOutline
    AllowlistedAppCategory.UTILITY -> Icons.Filled.Build
}
