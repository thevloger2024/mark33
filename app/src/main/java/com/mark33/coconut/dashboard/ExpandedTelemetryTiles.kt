package com.mark33.coconut.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mark33.coconut.R
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.CoconutTextStyles
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.files.GrantedFolderInfo
import com.mark33.coconut.files.SignedFileOrTelemetryEnvelope
import com.mark33.coconut.media.CaptureSessionState

@Composable
internal fun DeviceFilesHubEntryCard(
    grantedFolder: GrantedFolderInfo?,
    hasStagedOffer: Boolean,
    onOpenDeviceFiles: () -> Unit
) {
    CoconutCard(modifier = Modifier.testTag("dashboard_device_files_card")) {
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
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Device Files & Transfer",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            StatusPill(
                label = if (grantedFolder != null) "SAF Active" else "Phase 5",
                state = if (grantedFolder != null) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        val summary = when {
            grantedFolder != null && hasStagedOffer ->
                "Granted folder '${grantedFolder.displayName}' active · SHA-256 TransferOffer staged locally."
            grantedFolder != null ->
                "Granted folder '${grantedFolder.displayName}' via Android SAF · browse, hash, or confirm delete locally."
            else ->
                "Zero broad storage permissions. Grant one folder via Storage Access Framework to browse, hash SHA-256 offers, and delete with confirmation."
        }
        Text(
            text = summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onOpenDeviceFiles,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("dashboard_open_files_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Text("Open Device Files Workspace")
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = stringResource(R.string.cd_open_device_files),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun CaptureStudioHubEntryCard(
    captureState: CaptureSessionState,
    onOpenCaptureStudio: () -> Unit
) {
    CoconutCard(modifier = Modifier.testTag("dashboard_capture_studio_card")) {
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
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Camera, Torch & Audio Studio",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            StatusPill(
                label = if (captureState.cameraPermissionGranted || captureState.audioPermissionGranted) {
                    "Ready"
                } else {
                    "Phase 6"
                },
                state = if (captureState.cameraPermissionGranted || captureState.audioPermissionGranted) {
                    ReadinessState.READY
                } else {
                    ReadinessState.ACTION_REQUIRED
                }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Foreground-only photo, HD video, flashlight torch, and AAC audio recording with SHA-256 MediaReady signing (${captureState.capturedAssets.size} item(s) in vault).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onOpenCaptureStudio,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("dashboard_open_capture_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Text("Open Capture Studio")
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = stringResource(R.string.cd_open_capture_studio),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun NetworkTile(
    reading: MetricReading<NetworkSnapshot>,
    modifier: Modifier = Modifier
) {
    CoconutCard(modifier = modifier.testTag("telemetry_network_card")) {
        when (reading) {
            is MetricReading.Loading -> MetricLoadingContent("Network", Icons.Filled.NetworkCheck)
            is MetricReading.Unavailable -> MetricFallbackContent("Network", Icons.Filled.NetworkCheck, "Unavailable", reading.reason)
            is MetricReading.Error -> MetricFallbackContent("Network", Icons.Filled.NetworkCheck, "Error", reading.message)
            is MetricReading.Available -> {
                val n = reading.value
                MetricHeaderRow(title = "Network", icon = Icons.Filled.NetworkCheck)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = n.transportLabel,
                    style = CoconutTextStyles.monoMetric,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                val down = TelemetryMath.formatBandwidthKbps(n.downstreamKbps)
                val up = TelemetryMath.formatBandwidthKbps(n.upstreamKbps)
                val meteredText = if (n.isMetered) "Metered" else "Unmetered"
                Text(
                    text = "↓ $down · ↑ $up · $meteredText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun SignalTile(
    reading: MetricReading<SignalSnapshot>,
    modifier: Modifier = Modifier
) {
    CoconutCard(modifier = modifier.testTag("telemetry_signal_card")) {
        when (reading) {
            is MetricReading.Loading -> MetricLoadingContent("Signal", Icons.Filled.SignalCellularAlt)
            is MetricReading.Unavailable -> MetricFallbackContent("Signal", Icons.Filled.SignalCellularAlt, "Unavailable", reading.reason)
            is MetricReading.Error -> MetricFallbackContent("Signal", Icons.Filled.SignalCellularAlt, "Error", reading.message)
            is MetricReading.Available -> {
                val s = reading.value
                MetricHeaderRow(title = "Signal", icon = Icons.Filled.SignalCellularAlt)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${s.rssiDbm} dBm",
                    style = CoconutTextStyles.monoMetric,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${s.qualityLabel} · ${s.sourceLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun TrafficTile(
    reading: MetricReading<TrafficThroughputSnapshot>,
    modifier: Modifier = Modifier
) {
    CoconutCard(modifier = modifier.testTag("telemetry_traffic_card")) {
        when (reading) {
            is MetricReading.Loading -> MetricLoadingContent("Data Speed", Icons.Filled.Speed)
            is MetricReading.Unavailable -> MetricFallbackContent("Data Speed", Icons.Filled.Speed, "Unavailable", reading.reason)
            is MetricReading.Error -> MetricFallbackContent("Data Speed", Icons.Filled.Speed, "Error", reading.message)
            is MetricReading.Available -> {
                val t = reading.value
                MetricHeaderRow(title = "Data Speed", icon = Icons.Filled.Speed)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (t.isDeltaSample) {
                        "↓ ${TelemetryMath.formatRateBytesPerSec(t.rxBytesPerSec)}"
                    } else {
                        "Sampling…"
                    },
                    style = CoconutTextStyles.monoMetric,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                val subtitle = if (t.isDeltaSample) {
                    "↑ ${TelemetryMath.formatRateBytesPerSec(t.txBytesPerSec)} · Total ${TimeFormatting.formatBytes(t.totalRxBytes + t.totalTxBytes)}"
                } else {
                    "Refresh again for live RX/TX delta · Total ${TimeFormatting.formatBytes(t.totalRxBytes + t.totalTxBytes)}"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun BrightnessTile(
    reading: MetricReading<BrightnessSnapshot>,
    modifier: Modifier = Modifier
) {
    CoconutCard(modifier = modifier.testTag("telemetry_brightness_card")) {
        when (reading) {
            is MetricReading.Loading -> MetricLoadingContent("Brightness", Icons.Filled.Brightness6)
            is MetricReading.Unavailable -> MetricFallbackContent("Brightness", Icons.Filled.Brightness6, "Unavailable", reading.reason)
            is MetricReading.Error -> MetricFallbackContent("Brightness", Icons.Filled.Brightness6, "Error", reading.message)
            is MetricReading.Available -> {
                val b = reading.value
                MetricHeaderRow(title = "Brightness", icon = Icons.Filled.Brightness6)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${b.percent}%",
                    style = CoconutTextStyles.monoMetric,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { b.percent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(MaterialTheme.shapes.small)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (b.isAutomaticMode) "Adaptive brightness" else "Manual brightness",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun DeviceSnapshotSignCard(
    lastSignedEnvelope: SignedFileOrTelemetryEnvelope?,
    signError: String?,
    onSignDeviceSnapshot: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showJson by rememberSaveable { mutableStateOf(false) }
    val snapshotEnvelope = lastSignedEnvelope?.takeIf { it.messageType == "DeviceSnapshot" }

    CoconutCard(modifier = Modifier.testTag("dashboard_snapshot_sign_card")) {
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
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Protocol v1 Telemetry Snapshot",
                    style = MaterialTheme.typography.titleSmall
                )
            }
            if (snapshotEnvelope != null) {
                StatusPill(
                    label = if (snapshotEnvelope.verifiedLocally) "ECDSA Verified" else "Signed",
                    state = if (snapshotEnvelope.verifiedLocally) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = onSignDeviceSnapshot,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("dashboard_sign_snapshot_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = stringResource(R.string.cd_sign_telemetry_snapshot),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sign DeviceSnapshot (Protocol v1)")
        }

        if (!signError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = signError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (snapshotEnvelope != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Seq #${snapshotEnvelope.envelope.sequence} · ${snapshotEnvelope.envelope.payload.availableSensorCount ?: 0}/8 sensors · Companion offline",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { showJson = !showJson },
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("dashboard_toggle_snapshot_json_button")
                ) {
                    Text(if (showJson) "Hide JSON" else "Inspect JSON")
                }
                IconButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText("MARK 33 DeviceSnapshot", snapshotEnvelope.prettyJson)
                        )
                        onShowMessage("Copied signed DeviceSnapshot JSON.")
                    },
                    modifier = Modifier.testTag("dashboard_copy_snapshot_json_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_fingerprint)
                    )
                }
            }

            if (showJson) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = snapshotEnvelope.prettyJson,
                            style = CoconutTextStyles.monoFingerprint,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
