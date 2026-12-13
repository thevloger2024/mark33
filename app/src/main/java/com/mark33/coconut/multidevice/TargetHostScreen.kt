package com.mark33.coconut.multidevice

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DevicesOther
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.mark33.coconut.core.CoconutPreferences
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.dashboard.MetricReading

@Composable
fun TargetHostScreen(
    uiState: CoconutUiState,
    preferences: CoconutPreferences,
    onStartHost: () -> Unit,
    onStopHost: () -> Unit,
    onRevokeHostAndGrants: () -> Unit,
    onRefreshAudit: () -> Unit,
    onSwitchToDualRole: () -> Unit,
    onNavigateToPairing: () -> Unit,
    onToggleAllowedScope: (String) -> Unit,
    onClearAllScopes: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshAudit()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshAudit()
        if (granted) {
            onShowMessage("Android notification permission granted. You can start Target Host now.")
        } else {
            onShowMessage("Notification permission denied. Target Host never runs without a visible notification.")
        }
    }

    val hostState = uiState.targetHostState
    val audit = uiState.localTargetAudit
    val localTargetId = uiState.multiDeviceSnapshot.localTargetId

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("target_host_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "target_host_header") {
            SectionHeader(
                title = "Android Target Host (MD2)",
                subtitle = "Visible standby service, real hardware/OS audit, and explicit local scope guardrails"
            )
        }

        item(key = "target_host_lifecycle_card") {
            TargetHostLifecycleCard(
                hostState = hostState,
                audit = audit,
                deviceRole = preferences.deviceRole,
                localTargetId = localTargetId,
                onStartHost = onStartHost,
                onStopHost = onStopHost,
                onRevokeHostAndGrants = {
                    onRevokeHostAndGrants()
                    onShowMessage("Target Host stopped and all local scope grants cleared.")
                },
                onSwitchToDualRole = {
                    onSwitchToDualRole()
                    onShowMessage("Switched device role to Controller + Target.")
                },
                onNavigateToPairing = onNavigateToPairing,
                onRequestNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onShowMessage("Enable Coconut notifications in Android App Info, then tap Refresh.")
                    }
                }
            )
        }

        item(key = "target_host_hardware_audit_card") {
            val batteryIgnored =
                (uiState.batteryOptimization.ignoringBatteryOptimizations as? MetricReading.Available)?.value == true
            TargetHardwareAndPermissionAuditCard(
                audit = audit,
                grantedFolderName = preferences.grantedFolder?.displayName,
                batteryOptimizationIgnored = batteryIgnored,
                onRefreshAudit = {
                    onRefreshAudit()
                    onShowMessage("Local Android target audit refreshed.")
                }
            )
        }

        item(key = "target_host_scopes_card") {
            TargetScopePolicyCard(
                allowedScopes = preferences.targetAllowedScopes,
                deviceRole = preferences.deviceRole,
                onToggleScope = onToggleAllowedScope,
                onClearAllScopes = {
                    onClearAllScopes()
                    onShowMessage("Cleared all local Target Host capability scopes.")
                }
            )
        }

        item(key = "target_host_bottom_spacer") {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun TargetHostLifecycleCard(
    hostState: TargetHostRuntimeState,
    audit: LocalTargetAuditSnapshot,
    deviceRole: DeviceRole,
    localTargetId: String?,
    onStartHost: () -> Unit,
    onStopHost: () -> Unit,
    onRevokeHostAndGrants: () -> Unit,
    onSwitchToDualRole: () -> Unit,
    onNavigateToPairing: () -> Unit,
    onRequestNotifications: () -> Unit
) {
    val semantics = LocalCoconutSemanticColors.current

    CoconutCard(modifier = Modifier.testTag("target_host_lifecycle_card")) {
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
                    imageVector = Icons.Filled.DevicesOther,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Standby Service Lifecycle",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Role: ${deviceRole.displayName} · Local Target ID: ${localTargetId ?: "Unprovisioned"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                label = hostState.phase.label,
                state = hostState.phase.statusState
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = hostState.statusMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        hostState.startedAtUtc?.takeIf { hostState.isServiceRunning }?.let { started ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Standby active since ${TimeFormatting.formatLocalClock(started)} · Ongoing notification visible",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        hostState.lastStoppedAtUtc?.takeIf { !hostState.isServiceRunning }?.let { stopped ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Last stopped at ${TimeFormatting.formatLocalClock(stopped)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(visible = hostState.recoveredFromProcessDeath) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, semantics.warning),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .testTag("target_host_process_recovery_banner")
            ) {
                Text(
                    text = "Recovered safely after app/process recreation. Target Host never resumes silently in the background.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            deviceRole == DeviceRole.CONTROLLER -> {
                OutlinedButton(
                    onClick = onSwitchToDualRole,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("target_host_switch_dual_role_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Switch Role to Controller + Target")
                }
            }
            localTargetId == null -> {
                Button(
                    onClick = onNavigateToPairing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("target_host_create_identity_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text("Generate Keystore Identity in Pairing")
                }
            }
            !audit.notificationsEnabled -> {
                Button(
                    onClick = onRequestNotifications,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("target_host_request_notifications_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Grant Notification Permission")
                }
            }
            hostState.isServiceRunning -> {
                Button(
                    onClick = onStopHost,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("target_host_stop_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Stop Target Host Standby")
                }
            }
            else -> {
                Button(
                    onClick = onStartHost,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("target_host_start_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Start Visible Target Host Standby")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onRevokeHostAndGrants,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("target_host_revoke_button"),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Icon(
                imageVector = Icons.Filled.GppBad,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Stop & Revoke Target Grants")
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Guardrails: switching back to Controller-only, revoking local identity, or disabling notifications auto-stops Target Host immediately. No live LAN sockets open until Batch MD3.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TargetHardwareAndPermissionAuditCard(
    audit: LocalTargetAuditSnapshot,
    grantedFolderName: String?,
    batteryOptimizationIgnored: Boolean,
    onRefreshAudit: () -> Unit
) {
    CoconutCard(modifier = Modifier.testTag("target_host_audit_card")) {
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
                    imageVector = Icons.Filled.Hardware,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Real Hardware & OS Capability Audit",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = audit.auditedAtUtc?.let {
                            "${audit.deviceSummary} · ${TimeFormatting.formatLocalClock(it)}"
                        } ?: "Reading local Android PackageManager & Keyguard posture…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onRefreshAudit,
                modifier = Modifier.testTag("target_host_refresh_audit_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.cd_refresh_target_audit),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        AuditStatusRow(
            title = "Ongoing Notifications",
            detail = if (audit.notificationsEnabled) {
                "Enabled — required for visible Target Host foreground service."
            } else {
                "Disabled — Target Host refuses to run without a visible notification."
            },
            badgeLabel = if (audit.notificationsEnabled) "Ready" else "Required",
            state = if (audit.notificationsEnabled) ReadinessState.READY else ReadinessState.FAILED
        )
        AuditStatusRow(
            title = "Lock Screen / Keyguard",
            detail = if (audit.isDeviceLocked) {
                "Keyguard locked — lock-sensitive capabilities report Locked (remote unlock never bypassed)."
            } else {
                "Unlocked locally — PIN/pattern/biometric unlock always stays strictly on-device."
            },
            badgeLabel = if (audit.isDeviceLocked) "Locked" else "Unlocked",
            state = if (audit.isDeviceLocked) ReadinessState.ACTION_REQUIRED else ReadinessState.READY
        )
        AuditStatusRow(
            title = "Camera Flash / Torch Hardware",
            detail = if (audit.hasCameraFlash) {
                "PackageManager reports camera flash unit available."
            } else {
                "No camera flash unit reported — Android adapter marks flashlight.toggle Unsupported."
            },
            badgeLabel = if (audit.hasCameraFlash) "Present" else "Unsupported",
            state = if (audit.hasCameraFlash) ReadinessState.READY else ReadinessState.UNSUPPORTED
        )
        AuditStatusRow(
            title = "Optional Direct Radios (MD4 Detection)",
            detail = "Wi-Fi Direct: ${boolLabel(audit.supportsWifiDirect)} · Wi-Fi Aware: ${boolLabel(audit.supportsWifiAware)} · BLE: ${boolLabel(audit.supportsBle)}",
            badgeLabel = if (audit.supportsWifiDirect || audit.supportsBle) "Detected" else "LAN Only",
            state = ReadinessState.READY
        )
        AuditStatusRow(
            title = "Camera & Microphone Permissions",
            detail = "Camera: ${grantLabel(audit.cameraPermissionGranted)} · Microphone: ${grantLabel(audit.audioPermissionGranted)} (separate runtime grants).",
            badgeLabel = if (audit.cameraPermissionGranted && audit.audioPermissionGranted) "Granted" else "Separate Grants",
            state = if (audit.cameraPermissionGranted && audit.audioPermissionGranted) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
        )
        AuditStatusRow(
            title = "Scoped SAF Folder Grant",
            detail = grantedFolderName?.let {
                "Single user-chosen folder granted: $it (zero broad storage permissions)."
            } ?: "No SAF folder granted yet. Choose one in Device Files when needed.",
            badgeLabel = if (grantedFolderName != null) "Granted" else "Not Set",
            state = if (grantedFolderName != null) ReadinessState.READY else ReadinessState.NOT_CONFIGURED
        )
        AuditStatusRow(
            title = "Battery Optimization Exemption",
            detail = if (batteryOptimizationIgnored) {
                "Unrestricted background posture reported by Android PowerManager."
            } else {
                "OEM battery saver may throttle background standby; inspect Diagnostics."
            },
            badgeLabel = if (batteryOptimizationIgnored) "Unrestricted" else "Standard",
            state = if (batteryOptimizationIgnored) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
        )
        AuditStatusRow(
            title = "Accessibility Gesture Service",
            detail = "Not declared in MD2. Explicit user-enabled Accessibility gesture adapter is staged for Batch MD4–MD5.",
            badgeLabel = "Staged MD4",
            state = ReadinessState.NOT_CONFIGURED,
            showDivider = false
        )
    }
}

@Composable
private fun TargetScopePolicyCard(
    allowedScopes: Set<String>,
    deviceRole: DeviceRole,
    onToggleScope: (String) -> Unit,
    onClearAllScopes: () -> Unit
) {
    val semantics = LocalCoconutSemanticColors.current

    CoconutCard(modifier = Modifier.testTag("target_host_scopes_card")) {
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
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Explicit Local Scope Policy",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${allowedScopes.size}/${TargetScopeRegistry.scopes.size} scopes pre-approved for future MD3 paired sessions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StatusPill(
                label = "${allowedScopes.size} Active",
                state = if (allowedScopes.isNotEmpty()) ReadinessState.READY else ReadinessState.NOT_CONFIGURED
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (deviceRole == DeviceRole.CONTROLLER) {
                "Controller-only mode clears active grants automatically. Switch to Target / Host or Dual Role to configure target scopes."
            } else {
                "Pairing alone never grants OS permissions. Each scope below still enforces independent Android runtime permissions and per-session consent."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TargetScopeRegistry.scopes.forEach { scope ->
                val enabled = scope.id in allowedScopes
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else semantics.cardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (scope.sensitive) Icons.Filled.Lock else Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (scope.sensitive) semantics.warning else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = scope.title,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = scope.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = enabled,
                            onCheckedChange = { onToggleScope(scope.id) },
                            enabled = deviceRole != DeviceRole.CONTROLLER,
                            modifier = Modifier.testTag("target_scope_switch_${scope.id}")
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onClearAllScopes,
            enabled = allowedScopes.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("target_host_clear_scopes_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteSweep,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Clear All Target Scope Grants")
        }
    }
}

@Composable
private fun AuditStatusRow(
    title: String,
    detail: String,
    badgeLabel: String,
    state: ReadinessState,
    showDivider: Boolean = true
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(label = badgeLabel, state = state)
        }
        if (showDivider) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        }
    }
}

private fun boolLabel(supported: Boolean): String = if (supported) "Yes" else "No"

private fun grantLabel(granted: Boolean): String = if (granted) "Granted" else "Not granted"
