package com.mark33.coconut.media

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mark33.coconut.R
import com.mark33.coconut.app.CoconutUiState
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.SectionHeader
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.CoconutTextStyles
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.files.FileTransferIntegrity
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun CaptureStudioScreen(
    uiState: CoconutUiState,
    onSyncPermissions: (cameraGranted: Boolean, audioGranted: Boolean) -> Unit,
    onSelectMode: (CaptureMode) -> Unit,
    onSetIncludeVideoAudio: (Boolean) -> Unit,
    onRequestStartCameraSession: () -> Unit,
    onCloseCameraSession: () -> Unit,
    onToggleLens: () -> Unit,
    onToggleTorch: () -> Unit,
    onCreateOutputFile: (CaptureMode) -> File,
    onPhotoTriggered: () -> Unit,
    onVideoStarted: () -> Unit,
    onVideoTick: (Int) -> Unit,
    onAudioStarted: () -> Boolean,
    onAudioTick: (Int, Int) -> Unit,
    onCaptureFinalized: (File, CaptureMode, Long?) -> Unit,
    onCaptureError: (String) -> Unit,
    onAppBackgrounded: () -> Unit,
    onVerifyAssetIntegrity: (CapturedMediaAsset) -> Unit,
    onDeleteAsset: (CapturedMediaAsset) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val captureState = uiState.captureSession
    val audioController = remember(context) { AudioCaptureController(context.applicationContext) }

    var pendingDeleteAsset by remember { mutableStateOf<CapturedMediaAsset?>(null) }

    fun refreshPermissions() {
        val camGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        onSyncPermissions(camGranted, micGranted)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshPermissions()
        if (granted) {
            onShowMessage("Camera permission granted. Tap Open Camera Session when ready.")
        } else {
            onShowMessage("Camera permission denied. Capture remains off.")
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshPermissions()
        if (granted) {
            onShowMessage("Microphone permission granted.")
        } else {
            onShowMessage("Microphone permission denied.")
        }
    }

    LaunchedEffect(Unit) {
        refreshPermissions()
    }

    // Strict Foreground-Only Privacy Guard: stops audio, video, preview, and torch on ON_STOP
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> refreshPermissions()
                Lifecycle.Event.ON_STOP -> {
                    if (audioController.isRecording) {
                        audioController.stopAndFinalize().fold(
                            onSuccess = { (file, durationMs) ->
                                onCaptureFinalized(file, CaptureMode.AUDIO, durationMs)
                            },
                            onFailure = {
                                audioController.abortAndDelete()
                            }
                        )
                    }
                    onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (audioController.isRecording) {
                audioController.abortAndDelete()
            }
            onAppBackgrounded()
        }
    }

    // Poll live microphone amplitude & timer while audio recording is active
    LaunchedEffect(captureState.phase == CaptureSessionPhase.RECORDING_AUDIO) {
        if (captureState.phase != CaptureSessionPhase.RECORDING_AUDIO) return@LaunchedEffect
        val startMs = System.currentTimeMillis()
        while (audioController.isRecording) {
            val elapsedSec = ((System.currentTimeMillis() - startMs) / 1_000L).toInt()
            val amp = audioController.readAmplitudePercent()
            onAudioTick(elapsedSec, amp)
            delay(150L)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "privacy_indicator_banner") {
            PrivacyIndicatorBannerCard(captureState = captureState)
        }

        item(key = "capture_mode_selector") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CaptureMode.entries.forEach { mode ->
                    FilterChip(
                        selected = captureState.activeMode == mode,
                        onClick = { onSelectMode(mode) },
                        enabled = !captureState.isRecording,
                        leadingIcon = {
                            Icon(
                                imageVector = when (mode) {
                                    CaptureMode.PHOTO -> Icons.Filled.CameraAlt
                                    CaptureMode.VIDEO -> Icons.Filled.Videocam
                                    CaptureMode.AUDIO -> Icons.Filled.Mic
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = { Text(mode.label) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("capture_mode_${mode.wireValue}")
                    )
                }
            }
        }

        if (!captureState.errorMessage.isNullOrBlank()) {
            item(key = "capture_error_card") {
                CoconutCard(modifier = Modifier.testTag("capture_error_card")) {
                    Text(
                        text = captureState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        if (captureState.activeMode == CaptureMode.AUDIO) {
            item(key = "audio_capture_pane") {
                AudioCapturePane(
                    captureState = captureState,
                    onRequestAudioPermission = { audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onToggleAudioRecording = {
                        if (captureState.phase == CaptureSessionPhase.RECORDING_AUDIO) {
                            audioController.stopAndFinalize().fold(
                                onSuccess = { (file, durationMs) ->
                                    onCaptureFinalized(file, CaptureMode.AUDIO, durationMs)
                                },
                                onFailure = { err ->
                                    onCaptureError(err.message ?: "Audio recording failed to finalize.")
                                }
                            )
                        } else {
                            val file = onCreateOutputFile(CaptureMode.AUDIO)
                            audioController.startRecording(file).fold(
                                onSuccess = {
                                    if (!onAudioStarted()) {
                                        audioController.abortAndDelete()
                                    }
                                },
                                onFailure = { err ->
                                    onCaptureError("Could not start microphone recorder: ${err.message ?: err.javaClass.simpleName}")
                                }
                            )
                        }
                    }
                )
            }
        } else {
            item(key = "camera_capture_pane") {
                if (!captureState.cameraPermissionGranted) {
                    CameraPermissionPromptCard(
                        torchAvailable = captureState.torchAvailable,
                        torchEnabled = captureState.torchEnabled,
                        onRequestCameraPermission = { cameraPermLauncher.launch(Manifest.permission.CAMERA) },
                        onToggleQuickTorch = onToggleTorch
                    )
                } else if (!captureState.isCameraSessionOpen) {
                    CameraIdleSessionCard(
                        captureState = captureState,
                        onOpenCameraSession = onRequestStartCameraSession,
                        onToggleQuickTorch = onToggleTorch
                    )
                } else {
                    CaptureCameraPane(
                        captureState = captureState,
                        onCreateOutputFile = onCreateOutputFile,
                        onPhotoTriggered = onPhotoTriggered,
                        onVideoStarted = onVideoStarted,
                        onVideoTick = onVideoTick,
                        onCaptureFinalized = onCaptureFinalized,
                        onCaptureError = onCaptureError,
                        onToggleTorch = onToggleTorch,
                        onToggleLens = onToggleLens,
                        onToggleIncludeVideoAudio = onSetIncludeVideoAudio,
                        onRequestAudioPermission = { audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        onCloseSession = onCloseCameraSession
                    )
                }
            }
        }

        if (captureState.isFinalizing) {
            item(key = "capture_finalizing") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Computing streaming SHA-256 & signing Protocol v1 MediaReady…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "vault_header") {
            SectionHeader(
                title = "Capture Vault & SHA-256 Integrity",
                subtitle = "${captureState.capturedAssets.size} local file(s) in app-private storage · zero broad storage permissions"
            )
        }

        if (captureState.capturedAssets.isEmpty()) {
            item(key = "vault_empty") {
                CoconutCard(modifier = Modifier.testTag("capture_vault_empty_card")) {
                    Text(
                        text = "No captured photos, videos, or audio clips yet. Every capture is hashed with SHA-256 and produces a signed Protocol v1 MediaReady envelope.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(
                items = captureState.capturedAssets,
                key = { it.id }
            ) { asset ->
                CapturedAssetCard(
                    asset = asset,
                    onVerify = { onVerifyAssetIntegrity(asset) },
                    onRequestDelete = { pendingDeleteAsset = asset },
                    onShowMessage = onShowMessage
                )
            }
        }

        item(key = "capture_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    pendingDeleteAsset?.let { asset ->
        AlertDialog(
            onDismissRequest = { pendingDeleteAsset = null },
            title = { Text("Delete Captured Media") },
            text = {
                Text("Permanently remove '${asset.fileName}' (${TimeFormatting.formatBytes(asset.sizeBytes)}) from Coconut's local capture vault?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteAsset = null
                        onDeleteAsset(asset)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("capture_confirm_delete_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteAsset = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PrivacyIndicatorBannerCard(captureState: CaptureSessionState) {
    CoconutCard(modifier = Modifier.testTag("capture_privacy_banner_card")) {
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
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Foreground Privacy Guard",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            StatusPill(
                label = captureState.phase.label,
                state = captureState.phase.readinessState
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusPill(
                label = if (captureState.isCameraHardwareActive) "Camera ON" else "Camera OFF",
                state = if (captureState.isCameraHardwareActive) ReadinessState.READY else ReadinessState.NOT_CONFIGURED
            )
            StatusPill(
                label = if (captureState.isMicrophoneHardwareActive) "Mic ON" else "Mic OFF",
                state = if (captureState.isMicrophoneHardwareActive) ReadinessState.READY else ReadinessState.NOT_CONFIGURED
            )
            StatusPill(
                label = if (captureState.torchEnabled) "Torch ON" else "Torch OFF",
                state = if (captureState.torchEnabled) ReadinessState.READY else ReadinessState.NOT_CONFIGURED
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = captureState.statusMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CameraPermissionPromptCard(
    torchAvailable: Boolean,
    torchEnabled: Boolean,
    onRequestCameraPermission: () -> Unit,
    onToggleQuickTorch: () -> Unit
) {
    CoconutCard(modifier = Modifier.testTag("capture_camera_permission_card")) {
        Text(
            text = "Camera Consent Required",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Coconut requests CAMERA permission only when you choose to open a live preview. Active sessions display Android's system privacy dot and stop automatically if you leave the app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onRequestCameraPermission,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("capture_request_camera_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Grant Camera Permission")
        }
        if (torchAvailable) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onToggleQuickTorch,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("capture_quick_torch_button")
            ) {
                Icon(
                    imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                    contentDescription = stringResource(R.string.cd_toggle_torch),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (torchEnabled) "Turn Flashlight Torch OFF" else "Turn Flashlight Torch ON")
            }
        }
    }
}

@Composable
private fun CameraIdleSessionCard(
    captureState: CaptureSessionState,
    onOpenCameraSession: () -> Unit,
    onToggleQuickTorch: () -> Unit
) {
    CoconutCard(modifier = Modifier.testTag("capture_camera_idle_card")) {
        Text(
            text = "Camera Sensor Idle",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Camera permission is granted, but the sensor stays completely off until you explicitly open a foreground capture session.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onOpenCameraSession,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("capture_open_session_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Open Foreground Camera Session")
        }
        if (captureState.torchAvailable) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onToggleQuickTorch,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("capture_quick_torch_button")
            ) {
                Icon(
                    imageVector = if (captureState.torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                    contentDescription = stringResource(R.string.cd_toggle_torch),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (captureState.torchEnabled) "Turn Flashlight Torch OFF" else "Turn Flashlight Torch ON")
            }
        }
    }
}

@Composable
private fun AudioCapturePane(
    captureState: CaptureSessionState,
    onRequestAudioPermission: () -> Unit,
    onToggleAudioRecording: () -> Unit
) {
    CoconutCard(modifier = Modifier.testTag("capture_audio_pane_card")) {
        if (!captureState.audioPermissionGranted) {
            Text(
                text = "Microphone Consent Required",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "RECORD_AUDIO is requested separately from the camera. Audio capture runs strictly in the foreground and stops automatically if Coconut is backgrounded.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onRequestAudioPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("capture_request_audio_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Grant Microphone Permission")
            }
        } else {
            val isRecording = captureState.phase == CaptureSessionPhase.RECORDING_AUDIO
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
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isRecording) "Recording Audio (.m4a AAC)" else "Microphone Ready",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = formatCaptureTimer(captureState.recordingElapsedSeconds),
                    style = CoconutTextStyles.monoMetric
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { (captureState.audioAmplitudePercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isRecording) {
                    "Live input level: ${captureState.audioAmplitudePercent}% · Foreground only"
                } else {
                    "44.1 kHz AAC · Saved to app-private vault with SHA-256 verification"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onToggleAudioRecording,
                colors = if (isRecording) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("capture_toggle_audio_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = stringResource(R.string.cd_toggle_audio_recording),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isRecording) "Stop & Hash Audio Clip" else "Start Foreground Audio Recording")
            }
        }
    }
}

@Composable
private fun CapturedAssetCard(
    asset: CapturedMediaAsset,
    onVerify: () -> Unit,
    onRequestDelete: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showJson by rememberSaveable(asset.id) { mutableStateOf(false) }

    CoconutCard(modifier = Modifier.testTag("capture_asset_${asset.fileName}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = when (asset.kind) {
                    CaptureMode.PHOTO -> Icons.Filled.Image
                    CaptureMode.VIDEO -> Icons.Filled.VideoFile
                    CaptureMode.AUDIO -> Icons.Filled.AudioFile
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = asset.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val durationSuffix = asset.durationMs?.let { " · ${formatCaptureTimer((it / 1000L).toInt())}" } ?: ""
                Text(
                    text = "${TimeFormatting.formatBytes(asset.sizeBytes)}$durationSuffix · ${asset.totalChunks} chunk(s)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier.testTag("capture_delete_${asset.fileName}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_capture_item),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SHA-256: ${FileTransferIntegrity.formatHexShort(asset.sha256Hex)}",
                style = CoconutTextStyles.monoFingerprint,
                color = MaterialTheme.colorScheme.primary
            )
            when (asset.lastIntegrityCheckPassed) {
                true -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Intact", style = MaterialTheme.typography.labelSmall)
                }
                false -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Mismatch", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                null -> Unit
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onVerify,
                modifier = Modifier
                    .height(42.dp)
                    .testTag("capture_verify_${asset.fileName}")
            ) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = stringResource(R.string.cd_verify_capture_hash),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Verify SHA-256")
            }

            if (asset.signedMediaReadyJson != null) {
                OutlinedButton(
                    onClick = { showJson = !showJson },
                    modifier = Modifier.height(42.dp)
                ) {
                    Text(if (showJson) "Hide MediaReady" else "MediaReady")
                }
                IconButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText("MARK 33 MediaReady", asset.signedMediaReadyJson)
                        )
                        onShowMessage("Copied signed Protocol v1 MediaReady JSON.")
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_envelope)
                    )
                }
            }
        }

        if (showJson && asset.signedMediaReadyJson != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = asset.signedMediaReadyJson,
                    style = CoconutTextStyles.monoFingerprint,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}
