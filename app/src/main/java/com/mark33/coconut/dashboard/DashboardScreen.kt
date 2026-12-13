package com.mark33.coconut.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LaptopWindows
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mark33.coconut.R
import com.mark33.coconut.app.CoconutUiState
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.ExpandableInfoCard
import com.mark33.coconut.app.ui.components.SectionHeader
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.CoconutTextStyles
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors
import com.mark33.coconut.connection.PersistentSessionControlCard
import com.mark33.coconut.core.CapabilityDomain
import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.files.GrantedFolderInfo
import com.mark33.coconut.multidevice.DeviceRole
import com.mark33.coconut.multidevice.MultiDeviceRoleAndTargetCard
import com.mark33.coconut.multidevice.TargetHostRuntimeState
import com.mark33.coconut.multidevice.TargetPlatform
import com.mark33.coconut.pairing.SetupStatus
import java.util.Locale

@Composable
fun DashboardScreen(
    uiState: CoconutUiState,
    allowlistedAppCount: Int,
    hasWakeMac: Boolean,
    grantedFolder: GrantedFolderInfo?,
    onNavigateToPairing: () -> Unit,
    onOpenPcControl: () -> Unit,
    onOpenDeviceFiles: () -> Unit,
    onOpenCaptureStudio: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onSignDeviceSnapshot: () -> Unit,
    onStartSession: () -> Unit,
    onReconnectSession: () -> Unit,
    onDisconnectSession: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedDeviceRole: DeviceRole = DeviceRole.CONTROLLER,
    selectedTargetPlatform: TargetPlatform = TargetPlatform.WINDOWS,
    onSelectDeviceRole: (DeviceRole) -> Unit = {},
    onSelectTargetPlatform: (TargetPlatform) -> Unit = {},
    allowedTargetScopeCount: Int = 0,
    onOpenTargetHost: () -> Unit = {}
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "hero_companion") {
            CompanionStatusHeroCard(
                uiState = uiState,
                onNavigateToPairing = onNavigateToPairing
            )
        }

        item(key = "multidevice_role_target") {
            MultiDeviceRoleAndTargetCard(
                snapshot = uiState.multiDeviceSnapshot,
                selectedRole = selectedDeviceRole,
                selectedPlatform = selectedTargetPlatform,
                onSelectRole = onSelectDeviceRole,
                onSelectPlatform = onSelectTargetPlatform
            )
        }

        item(key = "target_host_entry") {
            TargetHostHubEntryCard(
                hostState = uiState.targetHostState,
                deviceRole = selectedDeviceRole,
                allowedScopeCount = allowedTargetScopeCount,
                hardwareSummary = uiState.localTargetAudit.hardwareSummary,
                onOpenTargetHost = onOpenTargetHost
            )
        }

        item(key = "persistent_session") {
            PersistentSessionControlCard(
                session = uiState.persistentSession,
                onStartSession = onStartSession,
                onReconnectSession = onReconnectSession,
                onDisconnectSession = onDisconnectSession,
                onShowMessage = onShowMessage
            )
        }

        item(key = "pc_control_entry") {
            PcControlHubEntryCard(
                allowlistedAppCount = allowlistedAppCount,
                hasWakeMac = hasWakeMac,
                onOpenPcControl = onOpenPcControl
            )
        }

        item(key = "device_files_entry") {
            DeviceFilesHubEntryCard(
                grantedFolder = grantedFolder,
                hasStagedOffer = uiState.scopedFiles.stagedOffer != null,
                onOpenDeviceFiles = onOpenDeviceFiles
            )
        }

        item(key = "capture_studio_entry") {
            CaptureStudioHubEntryCard(
                captureState = uiState.captureSession,
                onOpenCaptureStudio = onOpenCaptureStudio
            )
        }

        item(key = "telemetry_header") {
            val timestampLabel = uiState.telemetry.lastRefreshedUtc?.let {
                "Sampled ${TimeFormatting.formatLocalClock(it)} · ${uiState.telemetry.deviceModel.ifBlank { "Local Android Device" }}"
            } ?: "Reading on-device sensors…"

            SectionHeader(
                title = "Phone Hardware Telemetry",
                subtitle = timestampLabel,
                trailing = {
                    IconButton(
                        onClick = onRefreshTelemetry,
                        enabled = !uiState.isRefreshingTelemetry,
                        modifier = Modifier.testTag("dashboard_refresh_telemetry_button")
                    ) {
                        if (uiState.isRefreshingTelemetry) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh_telemetry),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        }

        item(key = "telemetry_grid") {
            TelemetryGrid(telemetry = uiState.telemetry)
        }

        item(key = "telemetry_sign_snapshot") {
            DeviceSnapshotSignCard(
                lastSignedEnvelope = uiState.lastSignedTelemetryOrFileEnvelope,
                signError = uiState.telemetrySignError,
                onSignDeviceSnapshot = onSignDeviceSnapshot,
                onShowMessage = onShowMessage
            )
        }

        item(key = "capabilities_header") {
            SectionHeader(
                title = "MARK 33 Capabilities",
                subtitle = "Truthful module states · tap any module for scope & protocol notes"
            )
        }

        items(
            items = uiState.capabilities,
            key = { it.id }
        ) { capability ->
            ExpandableInfoCard(
                icon = iconForDomain(capability.domain),
                title = capability.title,
                summary = capability.summary,
                badgeLabel = capability.state.label,
                state = capability.state,
                phaseLabel = capability.phaseLabel,
                detailNote = capability.detailNote,
                modifier = Modifier.testTag("capability_card_${capability.id}")
            )
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CompanionStatusHeroCard(
    uiState: CoconutUiState,
    onNavigateToPairing: () -> Unit
) {
    val semantics = LocalCoconutSemanticColors.current
    val setupBadgeState = when (uiState.setupStatus) {
        is SetupStatus.Error -> ReadinessState.FAILED
        is SetupStatus.PairingOfferActive,
        is SetupStatus.IdentityReadyAwaitingPeer -> ReadinessState.ACTION_REQUIRED
        else -> ReadinessState.ACTION_REQUIRED
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, semantics.cardBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_companion_hero_1797166179603),
                contentDescription = stringResource(R.string.cd_companion_hero),
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                semantics.heroScrimStart,
                                semantics.heroScrimEnd
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${ProtocolContractInfo.PROJECT_IDENTITY} · ${ProtocolContractInfo.APP_DISPLAY_NAME.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF9BEFD0)
                    )
                    StatusPill(
                        label = uiState.setupStatus.label,
                        state = setupBadgeState
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LaptopWindows,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "${ProtocolContractInfo.COMPANION_NAME}: ${uiState.connectionState.label}",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }
                    Text(
                        text = when (val conn = uiState.connectionState) {
                            is com.mark33.coconut.connection.CompanionConnectionState.Disconnected ->
                                "${conn.reason} Transport: ${conn.transport.label}."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD0DCE6)
                    )
                }

                val buttonLabel = when (uiState.setupStatus) {
                    is SetupStatus.PairingOfferActive -> "View Active Pairing Offer"
                    is SetupStatus.IdentityReadyAwaitingPeer,
                    is SetupStatus.OfferExpired -> "Generate Pairing Code"
                    else -> "Start Pairing Setup"
                }

                Button(
                    onClick = onNavigateToPairing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dashboard_start_pairing_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(text = buttonLabel, style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PcControlHubEntryCard(
    allowlistedAppCount: Int,
    hasWakeMac: Boolean,
    onOpenPcControl: () -> Unit
) {
    CoconutCard(modifier = Modifier.testTag("dashboard_pc_control_card")) {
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
                    imageVector = Icons.Filled.Keyboard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Phone-to-PC Control",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            StatusPill(
                label = "Phase 4",
                state = if (allowlistedAppCount > 0 || hasWakeMac) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Touchpad, keyboard, media keys, $allowlistedAppCount allowlisted app(s), and ASUS ExpertBook P1 Wake-on-LAN (${if (hasWakeMac) "MAC set" else "MAC needed"}).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onOpenPcControl,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("dashboard_open_pc_control_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Text("Open PC Control Workspace")
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = stringResource(R.string.cd_open_pc_control),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun TargetHostHubEntryCard(
    hostState: TargetHostRuntimeState,
    deviceRole: DeviceRole,
    allowedScopeCount: Int,
    hardwareSummary: String,
    onOpenTargetHost: () -> Unit
) {
    CoconutCard(modifier = Modifier.testTag("dashboard_target_host_card")) {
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
                    imageVector = Icons.Filled.Sensors,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Android Target Host",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            StatusPill(
                label = hostState.phase.label,
                state = hostState.phase.statusState
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "MD2 · Role: ${deviceRole.displayName} · $allowedScopeCount scope(s) enabled · $hardwareSummary",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onOpenTargetHost,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("dashboard_open_target_host_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Text("Open Target Host Workspace")
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = stringResource(R.string.cd_open_target_host),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun TelemetryGrid(telemetry: DeviceTelemetrySnapshot) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BatteryTile(
                reading = telemetry.battery,
                modifier = Modifier.weight(1f)
            )
            StorageTile(
                reading = telemetry.storage,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MemoryTile(
                reading = telemetry.memory,
                modifier = Modifier.weight(1f)
            )
            ThermalTile(
                reading = telemetry.thermal,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NetworkTile(
                reading = telemetry.network,
                modifier = Modifier.weight(1f)
            )
            SignalTile(
                reading = telemetry.signal,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TrafficTile(
                reading = telemetry.traffic,
                modifier = Modifier.weight(1f)
            )
            BrightnessTile(
                reading = telemetry.brightness,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BatteryTile(
    reading: MetricReading<BatterySnapshot>,
    modifier: Modifier = Modifier
) {
    CoconutCard(modifier = modifier.testTag("telemetry_battery_card")) {
        when (reading) {
            is MetricReading.Loading -> MetricLoadingContent("Battery", Icons.Filled.BatteryStd)
            is MetricReading.Unavailable -> MetricFallbackContent("Battery", Icons.Filled.BatteryStd, "Unavailable", reading.reason)
            is MetricReading.Error -> MetricFallbackContent("Battery", Icons.Filled.BatteryStd, "Error", reading.message)
            is MetricReading.Available -> {
                val b = reading.value
                MetricHeaderRow(
                    title = "Battery",
                    icon = if (b.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${b.levelPercent}%",
                    style = CoconutTextStyles.monoMetric,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { b.levelPercent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(MaterialTheme.shapes.small)
                )
                Spacer(modifier = Modifier.height(8.dp))
                val tempText = b.temperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "N/A"
                Text(
                    text = "${b.chargingSource} · $tempText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StorageTile(
    reading: MetricReading<StorageSnapshot>,
    modifier: Modifier = Modifier
) {
    CoconutCard(modifier = modifier.testTag("telemetry_storage_card")) {
        when (reading) {
            is MetricReading.Loading -> MetricLoadingContent("Storage", Icons.Filled.Storage)
            is MetricReading.Unavailable -> MetricFallbackContent("Storage", Icons.Filled.Storage, "Unavailable", reading.reason)
            is MetricReading.Error -> MetricFallbackContent("Storage", Icons.Filled.Storage, "Error", reading.message)
            is MetricReading.Available -> {
                val s = reading.value
                MetricHeaderRow(title = "Storage", icon = Icons.Filled.Storage)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${(s.usedFraction * 100).toInt()}%",
                    style = CoconutTextStyles.monoMetric,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { s.usedFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(MaterialTheme.shapes.small)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${TimeFormatting.formatBytes(s.availableBytes)} free of ${TimeFormatting.formatBytes(s.totalBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MemoryTile(
    reading: MetricReading<MemorySnapshot>,
    modifier: Modifier = Modifier
) {
    CoconutCard(modifier = modifier.testTag("telemetry_memory_card")) {
        when (reading) {
            is MetricReading.Loading -> MetricLoadingContent("RAM", Icons.Filled.Memory)
            is MetricReading.Unavailable -> MetricFallbackContent("RAM", Icons.Filled.Memory, "Unavailable", reading.reason)
            is MetricReading.Error -> MetricFallbackContent("RAM", Icons.Filled.Memory, "Error", reading.message)
            is MetricReading.Available -> {
                val m = reading.value
                MetricHeaderRow(title = "RAM", icon = Icons.Filled.Memory)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${(m.usedFraction * 100).toInt()}%",
                    style = CoconutTextStyles.monoMetric,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { m.usedFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(MaterialTheme.shapes.small)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${TimeFormatting.formatBytes(m.availableBytes)} free · ${if (m.lowMemory) "Low" else "Healthy"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ThermalTile(
    reading: MetricReading<ThermalSnapshot>,
    modifier: Modifier = Modifier
) {
    CoconutCard(modifier = modifier.testTag("telemetry_thermal_card")) {
        when (reading) {
            is MetricReading.Loading -> MetricLoadingContent("Thermal", Icons.Filled.Thermostat)
            is MetricReading.Unavailable -> MetricFallbackContent("Thermal", Icons.Filled.Thermostat, "Unavailable", reading.reason)
            is MetricReading.Error -> MetricFallbackContent("Thermal", Icons.Filled.Thermostat, "Error", reading.message)
            is MetricReading.Available -> {
                val t = reading.value
                MetricHeaderRow(title = "Thermal", icon = Icons.Filled.Thermostat)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = t.statusLabel,
                    style = CoconutTextStyles.monoMetric,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "OS PowerManager thermal state (code ${t.statusCode})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun MetricHeaderRow(title: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun MetricLoadingContent(title: String, icon: ImageVector) {
    MetricHeaderRow(title = title, icon = icon)
    Spacer(modifier = Modifier.height(14.dp))
    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = "Sampling sensor…",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun MetricFallbackContent(
    title: String,
    icon: ImageVector,
    status: String,
    reason: String
) {
    MetricHeaderRow(title = title, icon = icon)
    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = status,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = reason,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private fun iconForDomain(domain: CapabilityDomain): ImageVector = when (domain) {
    CapabilityDomain.PAIRING -> Icons.Filled.VpnKey
    CapabilityDomain.PERSISTENT_SESSION -> Icons.Filled.Sync
    CapabilityDomain.TELEMETRY -> Icons.Filled.Sensors
    CapabilityDomain.SCREEN_MIRROR -> Icons.Filled.Cast
    CapabilityDomain.REMOTE_INPUT -> Icons.Filled.Keyboard
    CapabilityDomain.APP_LAUNCHER -> Icons.Filled.RocketLaunch
    CapabilityDomain.CAMERA_AUDIO -> Icons.Filled.CameraAlt
    CapabilityDomain.FILE_TRANSFER -> Icons.Filled.FolderOpen
}
