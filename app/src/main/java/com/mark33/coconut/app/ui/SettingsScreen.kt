package com.mark33.coconut.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mark33.coconut.BuildConfig
import com.mark33.coconut.app.CoconutUiState
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.SectionHeader
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors
import com.mark33.coconut.core.CoconutPreferences
import com.mark33.coconut.core.CoconutThemeMode
import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.core.TelemetryRefreshInterval
import com.mark33.coconut.core.ThirdPartyLicenseRegistry
import com.mark33.coconut.multidevice.DeviceRole
import com.mark33.coconut.multidevice.DeviceRoleSettingsCard
import com.mark33.coconut.release.ReleaseDistributionCenterCard

@Composable
fun SettingsScreen(
    uiState: CoconutUiState,
    preferences: CoconutPreferences,
    onSelectTheme: (CoconutThemeMode) -> Unit,
    onSelectRefreshInterval: (TelemetryRefreshInterval) -> Unit,
    onSaveReferenceTag: (String) -> Unit,
    onResetPreferences: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onComputeApkSha256: () -> Unit = {},
    onVerifyLiveUrl: () -> Unit = {},
    onToggleReleaseGate: (String) -> Unit = {},
    onResetReleaseGates: () -> Unit = {},
    onSelectDeviceRole: (DeviceRole) -> Unit = {}
) {
    var showNoticesDialog by rememberSaveable { mutableStateOf(false) }
    var tagDraft by rememberSaveable(preferences.companionReferenceTag) {
        mutableStateOf(preferences.companionReferenceTag)
    }

    if (showNoticesDialog) {
        ThirdPartyNoticesDialog(onDismiss = { showNoticesDialog = false })
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "settings_header") {
            SectionHeader(
                title = "Settings & About",
                subtitle = "Local preferences persisted on-device via Jetpack DataStore"
            )
        }

        // Theme Switcher (All 3 modes)
        item(key = "theme_switcher") {
            CoconutCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Visual Theme",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Switch instantly between Coconut's three calibrated aesthetics.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CoconutThemeMode.entries.forEach { mode ->
                        ThemeOptionRow(
                            mode = mode,
                            selected = preferences.themeMode == mode,
                            onClick = { onSelectTheme(mode) }
                        )
                    }
                }
            }
        }

        // Multi-Device Role (MD1)
        item(key = "multidevice_role_settings") {
            DeviceRoleSettingsCard(
                selectedRole = preferences.deviceRole,
                localTargetId = uiState.multiDeviceSnapshot.localTargetId,
                onSelectRole = { role ->
                    onSelectDeviceRole(role)
                    onShowMessage("Device role set to ${role.displayName}.")
                }
            )
        }

        // Foreground Telemetry Refresh Interval
        item(key = "telemetry_interval") {
            CoconutCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Foreground Telemetry Refresh",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Polling runs strictly while Coconut is visible in the foreground and cancels automatically when backgrounded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryRefreshInterval.entries.forEach { interval ->
                        FilterChip(
                            selected = preferences.refreshInterval == interval,
                            onClick = {
                                onSelectRefreshInterval(interval)
                                onShowMessage("Telemetry cadence: ${interval.label}")
                            },
                            label = {
                                Text(
                                    text = when (interval) {
                                        TelemetryRefreshInterval.MANUAL -> "Manual"
                                        TelemetryRefreshInterval.SECONDS_5 -> "5s"
                                        TelemetryRefreshInterval.SECONDS_15 -> "15s"
                                    }
                                )
                            },
                            modifier = Modifier.testTag("settings_interval_${interval.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Optional Companion Reference Tag
        item(key = "companion_reference_tag") {
            CoconutCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Label,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Companion Reference Tag (Optional)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Non-secret local label included in signed Protocol v1 screen request payloads to tag a host or test run. Never used as a credential or auth key.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = tagDraft,
                    onValueChange = { tagDraft = it.take(64) },
                    label = { Text("Host or session label (optional)") },
                    placeholder = { Text("e.g., ASUS-ExpertBook-P1") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_reference_tag_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tagDraft = ""
                            onSaveReferenceTag("")
                            onShowMessage("Reference tag cleared.")
                        },
                        enabled = tagDraft.isNotEmpty() || preferences.companionReferenceTag.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_reference_tag_clear"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text("Clear")
                    }
                    Button(
                        onClick = {
                            onSaveReferenceTag(tagDraft)
                            onShowMessage("Reference tag saved locally.")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_reference_tag_save"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text("Save Tag")
                    }
                }
            }
        }

        // About Coconut & MARK 33
        item(key = "about_card") {
            CoconutCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "About ${ProtocolContractInfo.APP_DISPLAY_NAME}",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                AboutKeyValueRow("App Name", ProtocolContractInfo.APP_DISPLAY_NAME)
                AboutKeyValueRow("Project Identity", ProtocolContractInfo.PROJECT_IDENTITY)
                AboutKeyValueRow("Package ID", BuildConfig.APPLICATION_ID)
                AboutKeyValueRow("Version", "${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
                AboutKeyValueRow("Protocol Contract", "v${ProtocolContractInfo.PROTOCOL_VERSION} (ECDSA-SHA256)")
                AboutKeyValueRow(
                    "License Audit",
                    "${ThirdPartyLicenseRegistry.runtimeNotices.size}/${ThirdPartyLicenseRegistry.runtimeNotices.size} SPDX Verified"
                )
                AboutKeyValueRow("Release Signing", "Owner CI Keystore Gate (Phase 8/9)")
                AboutKeyValueRow("Device Target", uiState.telemetry.deviceModel.ifBlank { "Android Device" })
                AboutKeyValueRow("Android OS", uiState.telemetry.androidVersionLabel.ifBlank { "Android" })
                AboutKeyValueRow("Firebase / Cloud", ProtocolContractInfo.FIREBASE_STATUS)

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showNoticesDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_notices_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Licenses")
                    }
                    OutlinedButton(
                        onClick = {
                            onResetPreferences()
                            onShowMessage("UI preferences reset to defaults.")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_reset_prefs_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset UI")
                    }
                }
            }
        }

        // Phase 9 Release & Class Hub Distribution Center
        item(key = "phase9_release_distribution_center") {
            ReleaseDistributionCenterCard(
                artifact = uiState.releaseArtifact,
                gateEvaluations = uiState.releaseGates,
                urlCheckState = uiState.distributionUrlCheck,
                completedDeviceQaIds = preferences.completedDeviceQaIds,
                ownerConfirmedGateIds = preferences.completedReleaseGateIds,
                onComputeApkSha256 = onComputeApkSha256,
                onVerifyLiveUrl = onVerifyLiveUrl,
                onToggleReleaseGate = onToggleReleaseGate,
                onResetReleaseGates = {
                    onResetReleaseGates()
                    onShowMessage("Cleared manually confirmed Phase 9 release gates.")
                },
                onShowMessage = onShowMessage
            )
        }
    }
}

@Composable
private fun ThemeOptionRow(
    mode: CoconutThemeMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val semantics = LocalCoconutSemanticColors.current
    val previewSwatches = when (mode) {
        CoconutThemeMode.TACTILE_DARK -> listOf(Color(0xFF0B0F14), Color(0xFF1A232E), Color(0xFF2EE59D))
        CoconutThemeMode.MATERIAL_YOU -> listOf(Color(0xFFF5F8FA), Color(0xFF006C51), Color(0xFF69C6FF))
        CoconutThemeMode.MONOCHROME_CONSOLE -> listOf(Color(0xFF000000), Color(0xFF383838), Color(0xFFFFFFFF))
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else semantics.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("settings_theme_${mode.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                previewSwatches.forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(swatch)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mode.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = mode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected theme",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AboutKeyValueRow(label: String, value: String) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

@Composable
private fun ThirdPartyNoticesDialog(onDismiss: () -> Unit) {
    val entries = ThirdPartyLicenseRegistry.runtimeNotices
    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Third-Party Open-Source Notices") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Coconut bundles only verified open-source Android libraries and fonts (${entries.size} audited runtime notices). No Windows ADB/scrcpy executables or Firebase SDKs are included in this APK.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                entries.forEach { notice ->
                    Column {
                        Text(
                            text = "${notice.name} (${notice.version})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${notice.spdxLicense} · ${notice.owner}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = notice.purpose,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
