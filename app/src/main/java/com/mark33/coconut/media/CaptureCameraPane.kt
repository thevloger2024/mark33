package com.mark33.coconut.media

import android.annotation.SuppressLint
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mark33.coconut.R
import com.mark33.coconut.app.ui.components.CoconutCard
import java.io.File
import java.util.Locale

@SuppressLint("MissingPermission")
@Composable
internal fun CaptureCameraPane(
    captureState: CaptureSessionState,
    onCreateOutputFile: (CaptureMode) -> File,
    onPhotoTriggered: () -> Unit,
    onVideoStarted: () -> Unit,
    onVideoTick: (Int) -> Unit,
    onCaptureFinalized: (File, CaptureMode, Long?) -> Unit,
    onCaptureError: (String) -> Unit,
    onToggleTorch: () -> Unit,
    onToggleLens: () -> Unit,
    onToggleIncludeVideoAudio: (Boolean) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onCloseSession: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var activeVideoFile by remember { mutableStateOf<File?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(lifecycleOwner, captureState.lensFacing) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            try {
                val provider = providerFuture.get()
                cameraProviderRef = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imgCap = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HD))
                    .build()
                val vidCap = VideoCapture.withOutput(recorder)
                val selector = if (captureState.lensFacing == CameraLensFacing.FRONT) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                provider.unbindAll()
                val cam = provider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imgCap,
                    vidCap
                )
                boundCamera = cam
                imageCapture = imgCap
                videoCapture = vidCap
                if (captureState.torchEnabled && captureState.lensFacing == CameraLensFacing.BACK) {
                    cam.cameraControl.enableTorch(true)
                }
            } catch (e: Exception) {
                onCaptureError("CameraX could not bind preview: ${e.message ?: e.javaClass.simpleName}")
            }
        }
        providerFuture.addListener(listener, mainExecutor)

        onDispose {
            try {
                activeRecording?.stop()
                activeRecording = null
                boundCamera?.cameraControl?.enableTorch(false)
                cameraProviderRef?.unbindAll()
            } catch (_: Exception) {
                // Safe teardown on lifecycle dispose
            }
            boundCamera = null
            imageCapture = null
            videoCapture = null
        }
    }

    LaunchedEffect(captureState.torchEnabled, boundCamera) {
        try {
            boundCamera?.cameraControl?.enableTorch(
                captureState.torchEnabled && captureState.lensFacing == CameraLensFacing.BACK
            )
        } catch (_: Exception) {
            // Device may lack flash on selected lens
        }
    }

    CoconutCard(modifier = Modifier.testTag("capture_camera_pane_card")) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            // Visible live overlay indicator (zero covert capture)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (captureState.phase == CaptureSessionPhase.RECORDING_VIDEO) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                    }
                ) {
                    val badgeText = if (captureState.phase == CaptureSessionPhase.RECORDING_VIDEO) {
                        "REC · ${formatCaptureTimer(captureState.recordingElapsedSeconds)}"
                    } else {
                        "LIVE · ${captureState.lensFacing.label.uppercase(Locale.US)}"
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (captureState.phase == CaptureSessionPhase.RECORDING_VIDEO) {
                            MaterialTheme.colorScheme.onError
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            IconButton(
                onClick = {
                    activeRecording?.stop()
                    activeRecording = null
                    onCloseSession()
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .testTag("capture_close_session_button")
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "End foreground camera session",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onToggleTorch,
                enabled = captureState.torchAvailable && captureState.lensFacing == CameraLensFacing.BACK,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("capture_torch_button")
            ) {
                Icon(
                    imageVector = if (captureState.torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                    contentDescription = stringResource(R.string.cd_toggle_torch),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (captureState.torchEnabled) "Torch On" else "Torch Off")
            }

            OutlinedButton(
                onClick = onToggleLens,
                enabled = !captureState.isRecording,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("capture_switch_lens_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Cameraswitch,
                    contentDescription = stringResource(R.string.cd_switch_camera_lens),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (captureState.lensFacing == CameraLensFacing.BACK) "Front" else "Back")
            }
        }

        if (captureState.activeMode == CaptureMode.VIDEO) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = captureState.includeVideoAudio && captureState.audioPermissionGranted,
                    onClick = {
                        if (!captureState.audioPermissionGranted) {
                            onRequestAudioPermission()
                        } else {
                            onToggleIncludeVideoAudio(!captureState.includeVideoAudio)
                        }
                    },
                    enabled = !captureState.isRecording,
                    leadingIcon = {
                        Icon(
                            imageVector = if (captureState.includeVideoAudio && captureState.audioPermissionGranted) {
                                Icons.Filled.Mic
                            } else {
                                Icons.Filled.MicOff
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = {
                        Text(
                            when {
                                !captureState.audioPermissionGranted -> "Grant Mic for Video Audio"
                                captureState.includeVideoAudio -> "Video Mic: Enabled"
                                else -> "Video Mic: Muted"
                            }
                        )
                    },
                    modifier = Modifier.testTag("capture_video_mic_chip")
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (captureState.activeMode == CaptureMode.PHOTO) {
            Button(
                onClick = {
                    val imgCap = imageCapture
                    if (imgCap == null) {
                        onCaptureError("Camera viewfinder is still initializing.")
                        return@Button
                    }
                    val outputFile = onCreateOutputFile(CaptureMode.PHOTO)
                    onPhotoTriggered()
                    val options = ImageCapture.OutputFileOptions.Builder(outputFile).build()
                    imgCap.takePicture(
                        options,
                        mainExecutor,
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                onCaptureFinalized(outputFile, CaptureMode.PHOTO, null)
                            }

                            override fun onError(exception: ImageCaptureException) {
                                outputFile.delete()
                                onCaptureError("Photo capture failed: ${exception.message ?: exception.imageCaptureError}")
                            }
                        }
                    )
                },
                enabled = !captureState.isFinalizing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("capture_take_photo_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Filled.PhotoCamera,
                    contentDescription = stringResource(R.string.cd_capture_photo),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Capture Photo (SHA-256)")
            }
        } else {
            val isRecordingVideo = captureState.phase == CaptureSessionPhase.RECORDING_VIDEO
            Button(
                onClick = {
                    if (isRecordingVideo) {
                        activeRecording?.stop()
                        activeRecording = null
                    } else {
                        val vidCap = videoCapture
                        if (vidCap == null) {
                            onCaptureError("Video recorder is still initializing.")
                            return@Button
                        }
                        val outFile = onCreateOutputFile(CaptureMode.VIDEO)
                        activeVideoFile = outFile
                        val fileOptions = FileOutputOptions.Builder(outFile).build()
                        val pending = vidCap.output.prepareRecording(context, fileOptions).apply {
                            if (captureState.includeVideoAudio && captureState.audioPermissionGranted) {
                                withAudioEnabled()
                            }
                        }
                        onVideoStarted()
                        activeRecording = pending.start(mainExecutor) { event ->
                            when (event) {
                                is VideoRecordEvent.Status -> {
                                    val secs = (event.recordingStats.recordedDurationNanos / 1_000_000_000L).toInt()
                                    onVideoTick(secs)
                                }
                                is VideoRecordEvent.Finalize -> {
                                    activeRecording = null
                                    val durationMs = event.recordingStats.recordedDurationNanos / 1_000_000L
                                    if (event.hasError()) {
                                        outFile.delete()
                                        onCaptureError("Video recording ended with error code ${event.error}.")
                                    } else {
                                        onCaptureFinalized(outFile, CaptureMode.VIDEO, durationMs)
                                    }
                                }
                            }
                        }
                    }
                },
                colors = if (isRecordingVideo) {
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
                    .testTag("capture_toggle_video_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = if (isRecordingVideo) Icons.Filled.Stop else Icons.Filled.Videocam,
                    contentDescription = stringResource(R.string.cd_toggle_video_recording),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isRecordingVideo) "Stop Video (${formatCaptureTimer(captureState.recordingElapsedSeconds)})" else "Start Foreground Video")
            }
        }
    }
}

internal fun formatCaptureTimer(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
