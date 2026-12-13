package com.mark33.coconut.connection

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mark33.coconut.R
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.CoconutTextStyles
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors
import com.mark33.coconut.core.ReadinessState
import java.util.Locale

@Composable
internal fun MediaProjectionFallbackCard(
    sessionState: ScreenSessionState,
    metrics: MediaProjectionLiveMetrics,
    onRequestFreshConsent: () -> Unit,
    onStopProjection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantics = LocalCoconutSemanticColors.current
    val isActive = metrics.isActive || sessionState is ScreenSessionState.MediaProjectionActive

    CoconutCard(modifier = modifier) {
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
                    imageVector = if (isActive) Icons.Filled.CastConnected else Icons.AutoMirrored.Filled.ScreenShare,
                    contentDescription = null,
                    tint = if (isActive) semantics.ready else MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "MediaProjection Fallback Engine",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Android 14+/15 · Fresh per-session consent · View-only",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                label = if (isActive) "Live Preview" else "Consent Gated",
                state = if (isActive) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Explicit capability parity banner for MediaProjection
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (isActive) semantics.readyContainer else MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                if (isActive) semantics.ready.copy(alpha = 0.4f) else semantics.cardBorder
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = ScreenEngineType.MEDIA_PROJECTION_FALLBACK.parityBadgeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isActive) semantics.ready else MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isActive) {
                        "Local in-memory thumbnail preview active (Windows companion offline). Nothing is saved to disk. Stop anytime from here, the notification bar, or Android's casting status chip."
                    } else {
                        "Starts a visible mediaProjection foreground service only after you accept Android's system screen-capture prompt. Tokens are single-use and immediately discarded on stop."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (isActive) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProjectionMetricTile(
                    label = "RESOLUTION",
                    value = if (metrics.width > 0) "${metrics.width}×${metrics.height}" else "Init…",
                    modifier = Modifier.weight(1f)
                )
                ProjectionMetricTile(
                    label = "SAMPLED FPS",
                    value = String.format(Locale.US, "%.1f fps", metrics.sampledFps),
                    modifier = Modifier.weight(1f)
                )
                ProjectionMetricTile(
                    label = "FRAMES",
                    value = "#${metrics.frameCount}",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            val previewBitmap = metrics.previewFrame
            if (previewBitmap != null && !previewBitmap.isRecycled) {
                val imageBitmap = remember(previewBitmap) { previewBitmap.asImageBitmap() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = stringResource(R.string.cd_projection_preview_frame),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f)
                            .testTag("screen_projection_live_preview")
                    )
                }
            } else {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, semantics.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Waiting for first sampled frame from Android VirtualDisplay…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else if (metrics.lastStopReason != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Last session: ${metrics.lastStopReason} (Captured ${metrics.frameCount} in-memory frame(s); fresh OS consent required to restart).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (isActive) {
            Button(
                onClick = onStopProjection,
                colors = ButtonDefaults.buttonColors(
                    containerColor = semantics.danger,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("screen_stop_projection_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Filled.StopCircle,
                    contentDescription = stringResource(R.string.cd_stop_media_projection),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Stop MediaProjection & Revoke Token")
            }
        } else {
            Button(
                onClick = onRequestFreshConsent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("screen_start_projection_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.cd_start_media_projection),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Start MediaProjection Fallback (Fresh Consent)")
            }
        }
    }
}

@Composable
private fun ProjectionMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val semantics = LocalCoconutSemanticColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, semantics.cardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun FallbackProtocolHealthCard(
    hasIdentity: Boolean,
    lastSignedFallback: SignedScreenFallbackEnvelope?,
    isBusy: Boolean,
    onSignFallbackEnvelope: (FallbackEnvelopeKind) -> Unit,
    onNavigateToPairing: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantics = LocalCoconutSemanticColors.current
    var showJson by rememberSaveable { mutableStateOf(false) }

    CoconutCard(modifier = modifier) {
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
                    imageVector = Icons.Filled.HealthAndSafety,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Protocol v1 Fallback Telemetry",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            StatusPill(
                label = if (hasIdentity) "ECDSA Ready" else "Needs Key",
                state = if (hasIdentity) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Sign authentic MARK 33 Protocol v1 ScreenSessionStatus, EngineHealth, or EngineFailure envelopes capturing current engine parity and debugging readiness.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))
        if (!hasIdentity) {
            OutlinedButton(
                onClick = onNavigateToPairing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("screen_fallback_go_pairing_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Generate Keystore Identity in Pairing First")
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FallbackEnvelopeKind.entries.forEach { kind ->
                    OutlinedButton(
                        onClick = { onSignFallbackEnvelope(kind) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("screen_sign_fallback_${kind.messageType.lowercase()}"),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Text(
                            text = when (kind) {
                                FallbackEnvelopeKind.SCREEN_SESSION_STATUS -> "Status"
                                FallbackEnvelopeKind.ENGINE_HEALTH -> "Health"
                                FallbackEnvelopeKind.ENGINE_FAILURE -> "Failure"
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        lastSignedFallback?.let { signed ->
            Spacer(modifier = Modifier.height(12.dp))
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
                                text = "${signed.kind.messageType} · seq=#${signed.envelope.sequence}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (signed.verifiedLocally) semantics.ready else semantics.danger
                            )
                        }
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText(signed.kind.messageType, signed.prettyJson))
                                onShowMessage("Signed ${signed.kind.messageType} JSON copied.")
                            },
                            modifier = Modifier.testTag("screen_copy_fallback_envelope_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_envelope),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Text(
                        text = "Engine=${signed.envelope.payload.activeEngine} · Phase=${signed.envelope.payload.sessionPhase} · Parity=${signed.envelope.payload.parityLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    TextButton(onClick = { showJson = !showJson }) {
                        Icon(
                            imageVector = Icons.Filled.Code,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showJson) "Hide Fallback Envelope JSON" else "Inspect Signed Fallback JSON")
                    }

                    AnimatedVisibility(visible = showJson) {
                        Text(
                            text = signed.prettyJson,
                            style = CoconutTextStyles.monoFingerprint,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdbRecoveryCommandDeckCard(
    audit: DebuggingReadinessSnapshot,
    preferredTransport: PreferredScreenTransport,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantics = LocalCoconutSemanticColors.current
    val report = remember(audit, preferredTransport) {
        AdbRecoveryDiagnostics.buildReport(audit, preferredTransport)
    }
    var selectedCategory by rememberSaveable { mutableStateOf<AdbCommandCategory?>(null) }
    val visibleCommands = remember(report, selectedCategory) {
        if (selectedCategory == null) report.commands
        else report.commands.filter { it.category == selectedCategory }
    }

    CoconutCard(modifier = modifier) {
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
                    imageVector = Icons.Filled.Terminal,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "ADB Capture & Recovery Deck",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Degraded Tier · Windows host commands (no remote shell)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StatusPill(
                label = report.detectedLocalIpv4 ?: "LAN IP N/A",
                state = if (report.detectedLocalIpv4 != null) ReadinessState.READY else ReadinessState.NOT_CONFIGURED
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, semantics.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = report.headline,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = report.recommendedNextStep,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text("All") },
                modifier = Modifier.testTag("adb_filter_all")
            )
            AdbCommandCategory.entries.forEach { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category },
                    label = {
                        Text(
                            when (category) {
                                AdbCommandCategory.USB -> "USB"
                                AdbCommandCategory.WIRELESS -> "Wireless"
                                AdbCommandCategory.CAPTURE -> "Capture"
                            }
                        )
                    },
                    modifier = Modifier.testTag("adb_filter_${category.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        visibleCommands.forEachIndexed { index, cmd ->
            if (index > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(10.dp))
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cmd.title,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = cmd.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText(cmd.title, cmd.command))
                            onShowMessage("Copied: ${cmd.title}")
                        },
                        modifier = Modifier.testTag("adb_copy_${cmd.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_adb_command),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, semantics.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = cmd.command,
                        style = CoconutTextStyles.monoFingerprint,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = cmd.purpose,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Safety: ${cmd.safetyNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun EngineParityRow(
    engine: ScreenEngineType,
    isActive: Boolean
) {
    val semantics = LocalCoconutSemanticColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = engine.displayName,
            style = MaterialTheme.typography.titleSmall,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = if (isActive) "${engine.tierLabel} · Active" else engine.tierLabel,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) semantics.ready else MaterialTheme.colorScheme.primary
        )
    }
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = engine.parityBadgeLabel,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
        text = engine.parityNote,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun FailoverTestLabBar(
    onInspectScrcpyFailover: () -> Unit,
    onRequestConsentPreview: () -> Unit,
    onInspectConsentDenied: () -> Unit,
    onResetFailoverState: () -> Unit
) {
    Text(
        text = "FAILOVER VERIFICATION CONTROLS (SIMULATED FAULT INJECTION)",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedButton(
            onClick = onInspectScrcpyFailover,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("screen_preview_failover_button"),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 6.dp)
        ) {
            Text(
                text = "Step Failure",
                style = MaterialTheme.typography.labelSmall
            )
        }
        OutlinedButton(
            onClick = onRequestConsentPreview,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("screen_preview_consent_button"),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 6.dp)
        ) {
            Text(
                text = "Consent Gate",
                style = MaterialTheme.typography.labelSmall
            )
        }
        OutlinedButton(
            onClick = onInspectConsentDenied,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("screen_preview_degraded_button"),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 6.dp)
        ) {
            Text(
                text = "Degraded",
                style = MaterialTheme.typography.labelSmall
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
