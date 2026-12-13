package com.mark33.coconut.remotecontrol

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LaptopWindows
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mark33.coconut.R
import com.mark33.coconut.app.CoconutUiState
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors
import com.mark33.coconut.core.CoconutPreferences
import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.pairing.SetupStatus

enum class PcControlTab(val label: String, val icon: ImageVector) {
    INPUT("Input", Icons.Filled.Keyboard),
    APPS("Apps", Icons.Filled.RocketLaunch),
    WAKE("Wake", Icons.Filled.Bolt)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PcControlScreen(
    uiState: CoconutUiState,
    preferences: CoconutPreferences,
    onSignPcControlAction: (PcControlAction) -> Unit,
    onAddAllowlistedApp: (String, String, AllowlistedAppCategory) -> AllowlistValidationResult,
    onRemoveAllowlistedApp: (String) -> Unit,
    onSaveWakeProfile: (String, String, String, Int) -> String?,
    onToggleWakeChecklist: (String) -> Unit,
    onRefreshNetworkAudit: () -> Unit,
    onSendMagicPacket: () -> Unit,
    onNavigateToPairing: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantics = LocalCoconutSemanticColors.current

    var selectedTab by rememberSaveable { mutableStateOf(PcControlTab.INPUT) }
    var envelopeExpanded by rememberSaveable { mutableStateOf(false) }

    val hasIdentity = uiState.setupStatus is SetupStatus.IdentityReadyAwaitingPeer ||
        uiState.setupStatus is SetupStatus.PairingOfferActive ||
        uiState.setupStatus is SetupStatus.OfferExpired

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "pc_companion_banner") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, semantics.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pc_companion_status_banner")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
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
                                imageVector = Icons.Filled.LaptopWindows,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${ProtocolContractInfo.COMPANION_NAME}: ${uiState.connectionState.label}",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        StatusPill(
                            label = if (hasIdentity) "Signer Ready" else "No Key",
                            state = if (hasIdentity) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (hasIdentity) {
                            "Input & App actions sign and verify real Protocol v1 envelopes locally (not dispatched while Windows is offline). Local Wi-Fi Magic Packet Wake works directly."
                        } else {
                            "Generate an AndroidKeyStore identity in Pairing to sign Input and Allowlisted App commands. Local Wi-Fi Wake-on-LAN can be configured now."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!hasIdentity) {
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(
                            onClick = onNavigateToPairing,
                            modifier = Modifier.testTag("pc_go_to_pairing_button")
                        ) {
                            Text("Open Pairing Setup")
                        }
                    }
                }
            }
        }

        item(key = "pc_mode_selector") {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pc_mode_segmented_row")
            ) {
                PcControlTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = PcControlTab.entries.size
                        ),
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("pc_tab_${tab.name.lowercase()}")
                    ) {
                        Text(tab.label)
                    }
                }
            }
        }

        item(key = "pc_active_pane") {
            AnimatedContent(
                targetState = selectedTab,
                label = "pc_control_tab_content"
            ) { tab ->
                when (tab) {
                    PcControlTab.INPUT -> PcControlInputPane(
                        hasIdentity = hasIdentity,
                        onSignAction = onSignPcControlAction,
                        onShowMessage = onShowMessage
                    )

                    PcControlTab.APPS -> PcControlAppsPane(
                        allowlistedApps = preferences.allowlistedApps,
                        hasIdentity = hasIdentity,
                        onAddAllowedApp = onAddAllowlistedApp,
                        onRemoveAllowedApp = onRemoveAllowlistedApp,
                        onLaunchAllowedApp = { appId ->
                            onSignPcControlAction(PcControlAction.LaunchAllowedApp(appId))
                        },
                        onShowMessage = onShowMessage
                    )

                    PcControlTab.WAKE -> PcControlWakePane(
                        wakeProfile = preferences.wakeProfile,
                        wifiTransportReading = uiState.debuggingReadiness.wifiTransportActive,
                        wakeResult = uiState.wakeBroadcastResult,
                        hasIdentity = hasIdentity,
                        onSaveWakeProfile = onSaveWakeProfile,
                        onToggleChecklistItem = onToggleWakeChecklist,
                        onRefreshNetworkAudit = onRefreshNetworkAudit,
                        onSendMagicPacket = onSendMagicPacket,
                        onSignWakeRequest = onSignPcControlAction,
                        onShowMessage = onShowMessage
                    )
                }
            }
        }

        uiState.lastSignedPcControlRequest?.let { signed ->
            item(key = "pc_signed_inspector") {
                CoconutCard(modifier = Modifier.testTag("pc_signed_envelope_card")) {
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
                                tint = if (signed.verifiedLocally) semantics.ready else semantics.danger,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Last Signed: ${signed.action.messageType}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "seq #${signed.envelope.sequence} · ${signed.signatureAlgorithm} · ${if (signed.verifiedLocally) "Verified" else "Unverified"} · Queued Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row {
                            IconButton(
                                onClick = {
                                    copyToClipboard(context, "MARK 33 Protocol v1 Envelope", signed.prettyJson)
                                    onShowMessage("Copied signed Protocol v1 JSON envelope.")
                                },
                                modifier = Modifier.testTag("pc_copy_envelope_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.cd_copy_envelope),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { envelopeExpanded = !envelopeExpanded },
                                modifier = Modifier.testTag("pc_toggle_envelope_button")
                            ) {
                                Icon(
                                    imageVector = if (envelopeExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = "Toggle JSON envelope preview"
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = envelopeExpanded) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            Text(
                                text = signed.prettyJson,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "pc_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}
