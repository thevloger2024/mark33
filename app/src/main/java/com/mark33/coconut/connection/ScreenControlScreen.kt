package com.mark33.coconut.connection

import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LaptopWindows
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.mark33.coconut.R
import com.mark33.coconut.app.CoconutUiState
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.SectionHeader
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.CoconutTextStyles
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors
import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.pairing.SetupStatus

@Composable
fun ScreenControlScreen(
    uiState: CoconutUiState,
    onSelectTransport: (PreferredScreenTransport) -> Unit,
    onRefreshDebuggingChecks: () -> Unit,
    onSignScreenCommand: (ScreenCommandAction) -> Unit,
    onNavigateToPairing: () -> Unit,
    onInspectScrcpyFailover: () -> Unit,
    onInspectConsentDenied: () -> Unit,
    onResetFailoverState: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val semantics = LocalCoconutSemanticColors.current

    var showEnvelopeJson by rememberSaveable { mutableStateOf(false) }
    var showHyperOsGuide by rememberSaveable { mutableStateOf(false) }

    val hasIdentity = when (uiState.setupStatus) {
        is SetupStatus.IdentityReadyAwaitingPeer,
        is SetupStatus.PairingOfferActive,
        is SetupStatus.OfferExpired -> true
        else -> false
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "screen_header") {
            SectionHeader(
                title = "Screen Session Control",
                subtitle = "Phase 2 · Windows scrcpy host, ADB readiness & Protocol v${ProtocolContractInfo.PROTOCOL_VERSION} signing",
                trailing = {
                    IconButton(
                        onClick = {
                            onRefreshDebuggingChecks()
                            onShowMessage("Refreshed USB & Wireless Debugging checks.")
                        },
                        modifier = Modifier.testTag("screen_refresh_checks_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_debugging),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }

        // 1. Active Screen Engine & Failover Monitor
        item(key = "engine_monitor") {
            ScreenEngineMonitorCard(
                sessionState = uiState.screenSessionState,
                onInspectScrcpyFailover = onInspectScrcpyFailover,
                onInspectConsentDenied = onInspectConsentDenied,
                onResetFailoverState = onResetFailoverState
            )
        }

        // 2. USB & Wireless Debugging Readiness
        item(key = "adb_readiness") {
            val audit = uiState.debuggingReadiness
            val overallState = audit.overallReadiness(uiState.preferredScreenTransport)

            CoconutCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeveloperMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "ADB & Transport Readiness",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    StatusPill(label = overallState.label, state = overallState)
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = audit.sampledAtUtc?.let {
                        "Checked ${TimeFormatting.formatLocalClock(it)} · Read-only Android system inspection"
                    } ?: "Inspecting local Android debugging flags…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))
                ReadinessFlagRow(
                    label = "Developer Options",
                    reading = audit.developerOptionsEnabled,
                    trueText = "Enabled",
                    falseText = "Disabled"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                ReadinessFlagRow(
                    label = "USB Debugging (ADB)",
                    reading = audit.usbDebuggingEnabled,
                    trueText = "Enabled",
                    falseText = "Disabled"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                ReadinessFlagRow(
                    label = "USB Data / Power Link",
                    reading = audit.usbCableConnected,
                    trueText = "USB Connected",
                    falseText = "Not Plugged (USB)"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                ReadinessFlagRow(
                    label = "Local Wi-Fi (Wireless ADB)",
                    reading = audit.wifiTransportActive,
                    trueText = "Wi-Fi Active",
                    falseText = "No Wi-Fi"
                )

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try {
                            context.startActivity(devIntent)
                        } catch (_: Exception) {
                            try {
                                val fallback = Intent(Settings.ACTION_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(fallback)
                                onShowMessage("Opened Android Settings (enable Developer Options first).")
                            } catch (_: Exception) {
                                onShowMessage("Unable to open system Settings from this environment.")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("screen_open_dev_options_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenInNew,
                        contentDescription = stringResource(R.string.cd_open_dev_options),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Developer Options")
                }

                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { showHyperOsGuide = !showHyperOsGuide },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("POCO / HyperOS Input Injection Advisory")
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (showHyperOsGuide) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(visible = showHyperOsGuide) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, semantics.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "On POCO M6 5G (Android 15 / HyperOS): in addition to USB Debugging and Wireless Debugging, HyperOS often requires enabling 'USB debugging (Security settings)' inside Developer Options so Windows scrcpy can inject mouse clicks and keyboard input. Coconut never bypasses OS security prompts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // 3. Protocol v1 Signed Request Panel
        item(key = "protocol_signer") {
            CoconutCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Protocol v1 Screen Request",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    StatusPill(
                        label = if (hasIdentity) "Key Ready" else "Needs Key",
                        state = if (hasIdentity) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Select preferred transport and sign an authentic ECDSA-SHA256 MARK 33 v1 envelope using AndroidKeyStore. Dispatch remains truthfully paused while Windows MARK 33 Companion is disconnected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PreferredScreenTransport.entries.forEach { transport ->
                        val selected = uiState.preferredScreenTransport == transport
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectTransport(transport) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (transport == PreferredScreenTransport.USB_ADB) {
                                        Icons.Filled.Usb
                                    } else {
                                        Icons.Filled.Wifi
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(transport.displayLabel) },
                            modifier = Modifier.testTag("screen_transport_${transport.wireValue}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!hasIdentity) {
                    Button(
                        onClick = onNavigateToPairing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("screen_go_to_pairing_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text("Create Keystore Identity in Pairing First")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onSignScreenCommand(ScreenCommandAction.OPEN_PHONE_SCREEN)
                            },
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("screen_sign_open_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cast,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign Open")
                        }
                        OutlinedButton(
                            onClick = {
                                onSignScreenCommand(ScreenCommandAction.CLOSE_PHONE_SCREEN)
                            },
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("screen_sign_close_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(
                                imageVector = Icons.Filled.StopCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign Close")
                        }
                    }
                }

                uiState.lastSignedScreenRequest?.let { signed ->
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, semantics.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (signed.verifiedLocally) Icons.Filled.VerifiedUser else Icons.Filled.WarningAmber,
                                        contentDescription = null,
                                        tint = if (signed.verifiedLocally) semantics.ready else semantics.danger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (signed.verifiedLocally) {
                                            "ECDSA-SHA256 Verified Locally"
                                        } else {
                                            "Signature Verification Failed"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (signed.verifiedLocally) semantics.ready else semantics.danger
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(signed.prettyJson))
                                        onShowMessage("Signed Protocol v1 envelope copied.")
                                    },
                                    modifier = Modifier.testTag("screen_copy_envelope_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = stringResource(R.string.cd_copy_envelope),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Text(
                                text = "${signed.action.messageType} · cap=${signed.envelope.capability} · seq=#${signed.envelope.sequence}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Dispatch status: Not sent (Windows MARK 33 Companion disconnected)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            TextButton(
                                onClick = { showEnvelopeJson = !showEnvelopeJson }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Code,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (showEnvelopeJson) "Hide Canonical JSON" else "Inspect Signed JSON Envelope")
                            }

                            AnimatedVisibility(visible = showEnvelopeJson) {
                                Text(
                                    text = signed.prettyJson,
                                    style = CoconutTextStyles.monoFingerprint,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Engine Tier Architecture Reference
        item(key = "engine_tiers") {
            CoconutCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LaptopWindows,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "MARK 33 Screen Engine Failover Order",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                ScreenEngineType.entries.forEachIndexed { index, engine ->
                    if (index > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${index + 1}. ${engine.displayName}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = engine.tierLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = engine.parityNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenEngineMonitorCard(
    sessionState: ScreenSessionState,
    onInspectScrcpyFailover: () -> Unit,
    onInspectConsentDenied: () -> Unit,
    onResetFailoverState: () -> Unit
) {
    val semantics = LocalCoconutSemanticColors.current
    val engine = sessionState.activeEngine

    CoconutCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ACTIVE ENGINE TARGET",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = engine.displayName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                label = sessionState.statusLabel,
                state = sessionState.readinessState
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Capability Parity Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ParityBadge("Video", engine.supportsLiveVideo)
            ParityBadge("Input", engine.supportsRemoteInput)
            ParityBadge("Clipboard", engine.supportsClipboard)
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (sessionState) {
            is ScreenSessionState.Idle -> {
                Text(
                    text = "No active screen session. scrcpy is hosted on Windows; Coconut stays truthfully Disconnected until a paired Windows companion responds.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            is ScreenSessionState.AwaitingCompanionDispatch -> {
                Text(
                    text = "${sessionState.reason} Signed ${sessionState.lastSignedRequest.action.messageType} (#${sessionState.lastSignedRequest.envelope.sequence}) is verified locally and ready for transport.",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantics.warning
                )
            }
            is ScreenSessionState.EngineFailure -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = semantics.dangerContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "${sessionState.error.code} · Retry ${sessionState.retryCount}/${sessionState.maxRetries}",
                            style = MaterialTheme.typography.labelMedium,
                            color = semantics.danger
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = sessionState.error.userMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = sessionState.error.requiredAction,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            is ScreenSessionState.FallbackConsentRequired -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = semantics.warningContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = sessionState.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = semantics.warning
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = sessionState.androidApiNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            is ScreenSessionState.DegradedRecovery -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, semantics.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = sessionState.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = sessionState.parityNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "FAILOVER STATE MACHINE DIAGNOSTIC PREVIEW (NO LIVE STREAM)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onInspectScrcpyFailover,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("screen_preview_failover_button"),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Text(
                    text = "Step Failure",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            OutlinedButton(
                onClick = onInspectConsentDenied,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("screen_preview_degraded_button"),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Text(
                    text = "Degraded",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            IconButton(
                onClick = onResetFailoverState,
                modifier = Modifier.testTag("screen_reset_failover_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.RestartAlt,
                    contentDescription = "Reset failover state to idle",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ParityBadge(label: String, supported: Boolean) {
    val semantics = LocalCoconutSemanticColors.current
    val fg = if (supported) semantics.ready else MaterialTheme.colorScheme.onSurfaceVariant
    val bg = if (supported) semantics.readyContainer else MaterialTheme.colorScheme.surfaceContainerLow

    Surface(
        shape = MaterialTheme.shapes.small,
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (supported) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = if (supported) "$label On" else "$label Off",
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
private fun ReadinessFlagRow(
    label: String,
    reading: MetricReading<Boolean>,
    trueText: String,
    falseText: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        when (reading) {
            is MetricReading.Loading -> StatusPill("Checking", ReadinessState.NOT_CONFIGURED)
            is MetricReading.Available -> StatusPill(
                label = if (reading.value) trueText else falseText,
                state = if (reading.value) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
            )
            is MetricReading.Unavailable -> StatusPill("Unavailable", ReadinessState.UNSUPPORTED)
            is MetricReading.Error -> StatusPill("Error", ReadinessState.FAILED)
        }
    }
}
