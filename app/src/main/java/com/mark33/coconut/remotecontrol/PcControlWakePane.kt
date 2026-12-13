package com.mark33.coconut.remotecontrol

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mark33.coconut.R
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.dashboard.MetricReading

@Composable
fun PcControlWakePane(
    wakeProfile: WakeTargetProfile,
    wifiTransportReading: MetricReading<Boolean>,
    wakeResult: WakeBroadcastResult,
    hasIdentity: Boolean,
    onSaveWakeProfile: (String, String, String, Int) -> String?,
    onToggleChecklistItem: (String) -> Unit,
    onRefreshNetworkAudit: () -> Unit,
    onSendMagicPacket: () -> Unit,
    onSignWakeRequest: (PcControlAction.WakeLaptop) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val semantics = LocalCoconutSemanticColors.current

    var hostLabel by rememberSaveable { mutableStateOf(wakeProfile.hostLabel) }
    var macInput by rememberSaveable { mutableStateOf(wakeProfile.macAddress) }
    var ipInput by rememberSaveable { mutableStateOf(wakeProfile.broadcastAddress) }
    var selectedPort by rememberSaveable { mutableIntStateOf(wakeProfile.port) }
    var formError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(wakeProfile.hostLabel, wakeProfile.macAddress, wakeProfile.broadcastAddress, wakeProfile.port) {
        hostLabel = wakeProfile.hostLabel
        macInput = wakeProfile.macAddress
        ipInput = wakeProfile.broadcastAddress
        selectedPort = wakeProfile.port
    }

    val isWifiActive = (wifiTransportReading as? MetricReading.Available)?.value == true
    val normalizedMac = WakeOnLanMagicPacket.normalizeMac(macInput)
    val packetPreview = normalizedMac?.let { WakeOnLanMagicPacket.formatPreviewHex(it) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Local Wi-Fi Transport Status Card
        CoconutCard {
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
                        imageVector = if (isWifiActive) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                        contentDescription = null,
                        tint = if (isWifiActive) semantics.ready else semantics.warning,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Local Wi-Fi LAN Readiness",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (isWifiActive) {
                                "Wi-Fi active · Ready for outbound LAN Magic Packet"
                            } else {
                                "Wi-Fi inactive · Connect to home/studio Wi-Fi to wake laptop"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = {
                        onRefreshNetworkAudit()
                        onShowMessage("Refreshed local Wi-Fi status.")
                    },
                    modifier = Modifier.testTag("pc_wol_refresh_wifi_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh local Wi-Fi check",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // ASUS Target Profile & Magic Packet Sender Card
        CoconutCard(modifier = Modifier.testTag("pc_wol_profile_card")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Wake-on-LAN Target",
                    style = MaterialTheme.typography.titleMedium
                )
                StatusPill(
                    label = if (normalizedMac != null) "MAC Valid" else "MAC Needed",
                    state = if (normalizedMac != null) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = hostLabel,
                onValueChange = { hostLabel = it; formError = null },
                label = { Text("Laptop Label") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pc_wol_host_input")
            )
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = macInput,
                onValueChange = { macInput = it; formError = null },
                label = { Text("ASUS Network Adapter MAC (AA:BB:CC:DD:EE:FF)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pc_wol_mac_input")
            )
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = ipInput,
                onValueChange = { ipInput = it; formError = null },
                label = { Text("Local Broadcast / Private LAN IP") },
                supportingText = { Text("255.255.255.255 or private RFC 1918 IPv4 (e.g. 192.168.1.255)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pc_wol_ip_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "UDP Port:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(9, 7).forEach { portOption ->
                    FilterChip(
                        selected = selectedPort == portOption,
                        onClick = { selectedPort = portOption; formError = null },
                        label = { Text(if (portOption == 9) "Port 9 (Std)" else "Port 7") }
                    )
                }
            }

            packetPreview?.let { preview ->
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            formError?.let { err ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = {
                    val err = onSaveWakeProfile(hostLabel, macInput, ipInput, selectedPort)
                    formError = err
                    if (err == null) {
                        onShowMessage("Saved Wake-on-LAN profile locally.")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pc_wol_save_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Target Profile")
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    val err = onSaveWakeProfile(hostLabel, macInput, ipInput, selectedPort)
                    if (err != null) {
                        formError = err
                        return@Button
                    }
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSendMagicPacket()
                },
                enabled = wakeResult !is WakeBroadcastResult.Sending && normalizedMac != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pc_send_wol_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (wakeResult is WakeBroadcastResult.Sending) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = stringResource(R.string.cd_send_magic_packet),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("Send Magic Packet (Local Wi-Fi UDP)")
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = {
                    val cleanMac = normalizedMac
                    if (cleanMac == null) {
                        formError = "Enter a valid MAC address before signing WakeLaptop."
                        return@OutlinedButton
                    }
                    if (!hasIdentity) {
                        onShowMessage("Generate an Android Keystore identity in Pairing first.")
                        return@OutlinedButton
                    }
                    onSignWakeRequest(
                        PcControlAction.WakeLaptop(
                            macAddress = cleanMac,
                            broadcastAddress = ipInput.trim().ifEmpty { "255.255.255.255" },
                            port = selectedPort
                        )
                    )
                    onShowMessage("Signed Protocol v1 WakeLaptop envelope locally.")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pc_sign_wake_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign WakeLaptop Envelope (Protocol v1)")
            }

            WakeResultBanner(result = wakeResult)
        }

        // ASUS ExpertBook P1 Hardware Support Matrix
        CoconutCard(modifier = Modifier.testTag("pc_asus_wake_matrix_card")) {
            val checkedCount = wakeProfile.verifiedChecklistIds.size
            val totalCount = AsusExpertBookWakeMatrix.items.size

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ASUS ExpertBook P1 Wake Matrix",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    label = "$checkedCount/$totalCount Audited",
                    state = if (checkedCount == totalCount) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Wake-on-LAN depends on laptop UEFI BIOS, Ethernet/Wi-Fi NIC firmware, and Windows Fast Startup policy. Check off each item once verified on your ASUS laptop.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            AsusExpertBookWakeMatrix.items.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(
                        color = semantics.cardBorder,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                val checked = wakeProfile.verifiedChecklistIds.contains(item.id)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggleChecklistItem(item.id) },
                        modifier = Modifier.testTag("pc_wake_matrix_check_${item.id}")
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${item.transportScope} · ${item.supportExpectation}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WakeResultBanner(result: WakeBroadcastResult) {
    val semantics = LocalCoconutSemanticColors.current
    when (result) {
        WakeBroadcastResult.Idle, WakeBroadcastResult.Sending -> Unit
        is WakeBroadcastResult.BroadcastSent -> {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = semantics.readyContainer,
                border = BorderStroke(1.dp, semantics.ready.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pc_wol_sent_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = semantics.ready,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Magic Packet Broadcast (${result.packetSizeBytes} bytes)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Sent to ${result.targetIp}:${result.port} for ${result.macAddress} at ${TimeFormatting.formatLocalClock(result.sentAtUtc)}. WoL is fire-and-forget; verify laptop power LED.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        is WakeBroadcastResult.Blocked -> {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = semantics.warningContainer,
                border = BorderStroke(1.dp, semantics.warning.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = result.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        is WakeBroadcastResult.Failed -> {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = semantics.dangerContainer,
                border = BorderStroke(1.dp, semantics.danger.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "${result.error.code}: ${result.error.userMessage}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = result.error.requiredAction,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
