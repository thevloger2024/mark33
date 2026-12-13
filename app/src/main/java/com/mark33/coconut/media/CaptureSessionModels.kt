package com.mark33.coconut.media

import com.mark33.coconut.core.ReadinessState

enum class CaptureMode(
    val label: String,
    val wireValue: String,
    val extension: String,
    val mimeType: String
) {
    PHOTO("Photo", "photo", "jpg", "image/jpeg"),
    VIDEO("Video", "video", "mp4", "video/mp4"),
    AUDIO("Audio", "audio", "m4a", "audio/mp4")
}

enum class CameraLensFacing(
    val label: String,
    val wireValue: String
) {
    BACK("Back Camera", "back"),
    FRONT("Front Camera", "front")
}

enum class CaptureSessionPhase(
    val label: String,
    val readinessState: ReadinessState
) {
    IDLE("Idle", ReadinessState.READY),
    SESSION_ACTIVE("Camera Active", ReadinessState.READY),
    RECORDING_VIDEO("Recording Video", ReadinessState.READY),
    RECORDING_AUDIO("Recording Audio", ReadinessState.READY),
    BACKGROUND_STOPPED("Stopped (Background)", ReadinessState.ACTION_REQUIRED),
    PERMISSION_DENIED("Permission Required", ReadinessState.ACTION_REQUIRED),
    ERROR("Capture Error", ReadinessState.FAILED)
}

data class CapturedMediaAsset(
    val id: String,
    val kind: CaptureMode,
    val fileName: String,
    val filePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long?,
    val sha256Hex: String,
    val chunkSizeBytes: Int,
    val totalChunks: Int,
    val capturedAtUtc: String,
    val signedMediaReadyJson: String?,
    val verifiedLocally: Boolean,
    val lastIntegrityCheckPassed: Boolean? = null
)

data class CaptureSessionState(
    val phase: CaptureSessionPhase = CaptureSessionPhase.IDLE,
    val activeMode: CaptureMode = CaptureMode.PHOTO,
    val lensFacing: CameraLensFacing = CameraLensFacing.BACK,
    val cameraPermissionGranted: Boolean = false,
    val audioPermissionGranted: Boolean = false,
    val torchAvailable: Boolean = false,
    val torchEnabled: Boolean = false,
    val isCameraSessionOpen: Boolean = false,
    val includeVideoAudio: Boolean = true,
    val recordingElapsedSeconds: Int = 0,
    val audioAmplitudePercent: Int = 0,
    val isFinalizing: Boolean = false,
    val statusMessage: String = "Explicit foreground capture only. No sensor is active.",
    val errorMessage: String? = null,
    val lastLifecycleTransition: String? = null,
    val capturedAssets: List<CapturedMediaAsset> = emptyList(),
    val lastSignedCaptureEnvelope: SignedCaptureEnvelope? = null
) {
    val isRecording: Boolean
        get() = phase == CaptureSessionPhase.RECORDING_VIDEO ||
            phase == CaptureSessionPhase.RECORDING_AUDIO

    val isCameraHardwareActive: Boolean
        get() = isCameraSessionOpen || phase == CaptureSessionPhase.RECORDING_VIDEO

    val isMicrophoneHardwareActive: Boolean
        get() = phase == CaptureSessionPhase.RECORDING_AUDIO ||
            (phase == CaptureSessionPhase.RECORDING_VIDEO && includeVideoAudio && audioPermissionGranted)
}

/**
 * Pure deterministic capture lifecycle state machine enforcing:
 * - Separate runtime permission checks (CAMERA, RECORD_AUDIO)
 * - Explicit foreground session opening (never auto-opens silently)
 * - Mutual exclusion between video and audio recording
 * - Immediate teardown on background/ON_STOP (zero covert background capture)
 */
class CaptureSessionStateMachine {

    fun syncPermissions(
        state: CaptureSessionState,
        cameraGranted: Boolean,
        audioGranted: Boolean,
        torchAvailable: Boolean
    ): CaptureSessionState {
        var next = state.copy(
            cameraPermissionGranted = cameraGranted,
            audioPermissionGranted = audioGranted,
            torchAvailable = torchAvailable
        )
        if (!cameraGranted && (next.isCameraSessionOpen || next.phase == CaptureSessionPhase.RECORDING_VIDEO)) {
            next = next.copy(
                phase = CaptureSessionPhase.PERMISSION_DENIED,
                isCameraSessionOpen = false,
                torchEnabled = false,
                recordingElapsedSeconds = 0,
                statusMessage = "Camera permission revoked. Session closed."
            )
        }
        if (!audioGranted && next.phase == CaptureSessionPhase.RECORDING_AUDIO) {
            next = next.copy(
                phase = CaptureSessionPhase.PERMISSION_DENIED,
                recordingElapsedSeconds = 0,
                audioAmplitudePercent = 0,
                statusMessage = "Microphone permission revoked. Audio recording stopped."
            )
        }
        if (!torchAvailable && next.torchEnabled) {
            next = next.copy(torchEnabled = false)
        }
        return next
    }

    fun selectMode(state: CaptureSessionState, mode: CaptureMode): CaptureSessionState {
        if (state.isRecording) {
            return state.copy(
                errorMessage = "Stop the active recording before switching capture mode."
            )
        }
        val shouldCloseCamera = mode == CaptureMode.AUDIO && state.isCameraSessionOpen
        return state.copy(
            activeMode = mode,
            isCameraSessionOpen = if (shouldCloseCamera) false else state.isCameraSessionOpen,
            torchEnabled = if (shouldCloseCamera) false else state.torchEnabled,
            phase = if (shouldCloseCamera) CaptureSessionPhase.IDLE else state.phase,
            errorMessage = null,
            statusMessage = if (shouldCloseCamera) {
                "Camera session closed when switching to Audio mode."
            } else {
                "Mode set to ${mode.label}."
            }
        )
    }

    fun requestStartCameraSession(state: CaptureSessionState): CaptureSessionState {
        if (!state.cameraPermissionGranted) {
            return state.copy(
                phase = CaptureSessionPhase.PERMISSION_DENIED,
                isCameraSessionOpen = false,
                errorMessage = "Camera permission is required before opening a live camera session.",
                statusMessage = "Grant CAMERA permission explicitly to open preview."
            )
        }
        if (state.phase == CaptureSessionPhase.RECORDING_AUDIO) {
            return state.copy(
                errorMessage = "Stop audio recording before starting a camera session."
            )
        }
        return state.copy(
            phase = CaptureSessionPhase.SESSION_ACTIVE,
            isCameraSessionOpen = true,
            errorMessage = null,
            lastLifecycleTransition = "OWNER_START -> SESSION_ACTIVE",
            statusMessage = "Visible foreground camera session active (${state.lensFacing.label})."
        )
    }

    fun closeCameraSession(
        state: CaptureSessionState,
        reason: String = "Camera session ended by owner."
    ): CaptureSessionState {
        return state.copy(
            phase = CaptureSessionPhase.IDLE,
            isCameraSessionOpen = false,
            torchEnabled = false,
            recordingElapsedSeconds = 0,
            errorMessage = null,
            lastLifecycleTransition = "SESSION_CLOSED -> IDLE",
            statusMessage = reason
        )
    }

    fun toggleLens(state: CaptureSessionState): CaptureSessionState {
        if (state.phase == CaptureSessionPhase.RECORDING_VIDEO) {
            return state.copy(
                errorMessage = "Stop video recording before switching camera lens."
            )
        }
        val nextLens = if (state.lensFacing == CameraLensFacing.BACK) {
            CameraLensFacing.FRONT
        } else {
            CameraLensFacing.BACK
        }
        return state.copy(
            lensFacing = nextLens,
            torchEnabled = if (nextLens == CameraLensFacing.FRONT) false else state.torchEnabled,
            errorMessage = null,
            statusMessage = "Selected ${nextLens.label}."
        )
    }

    fun setTorchEnabled(state: CaptureSessionState, enabled: Boolean): CaptureSessionState {
        if (enabled && !state.torchAvailable) {
            return state.copy(
                torchEnabled = false,
                errorMessage = "No hardware flash unit detected on this device."
            )
        }
        if (enabled && state.isCameraSessionOpen && state.lensFacing == CameraLensFacing.FRONT) {
            return state.copy(
                torchEnabled = false,
                errorMessage = "Torch flash is only available on the back camera."
            )
        }
        return state.copy(
            torchEnabled = enabled,
            errorMessage = null,
            statusMessage = if (enabled) "Flashlight torch ON (foreground only)." else "Flashlight torch OFF."
        )
    }

    fun startVideoRecording(state: CaptureSessionState): CaptureSessionState {
        if (!state.cameraPermissionGranted) {
            return state.copy(
                phase = CaptureSessionPhase.PERMISSION_DENIED,
                errorMessage = "Camera permission is required to record video."
            )
        }
        if (!state.isCameraSessionOpen) {
            return state.copy(
                errorMessage = "Start the foreground camera session before recording video."
            )
        }
        if (state.phase == CaptureSessionPhase.RECORDING_AUDIO) {
            return state.copy(
                errorMessage = "Stop audio recording before starting video capture."
            )
        }
        val withAudio = state.includeVideoAudio && state.audioPermissionGranted
        return state.copy(
            activeMode = CaptureMode.VIDEO,
            phase = CaptureSessionPhase.RECORDING_VIDEO,
            recordingElapsedSeconds = 0,
            errorMessage = null,
            lastLifecycleTransition = "START_VIDEO -> RECORDING_VIDEO",
            statusMessage = if (withAudio) {
                "Recording foreground video with microphone audio."
            } else {
                "Recording foreground video (muted — microphone not enabled)."
            }
        )
    }

    fun stopVideoRecording(state: CaptureSessionState): CaptureSessionState {
        val nextPhase = if (state.isCameraSessionOpen) {
            CaptureSessionPhase.SESSION_ACTIVE
        } else {
            CaptureSessionPhase.IDLE
        }
        return state.copy(
            phase = nextPhase,
            recordingElapsedSeconds = 0,
            lastLifecycleTransition = "STOP_VIDEO -> ${nextPhase.name}",
            statusMessage = "Video recording stopped; hashing file integrity…"
        )
    }

    fun startAudioRecording(state: CaptureSessionState): CaptureSessionState {
        if (!state.audioPermissionGranted) {
            return state.copy(
                phase = CaptureSessionPhase.PERMISSION_DENIED,
                errorMessage = "Microphone (RECORD_AUDIO) permission is required for audio capture."
            )
        }
        if (state.phase == CaptureSessionPhase.RECORDING_VIDEO) {
            return state.copy(
                errorMessage = "Stop video recording before starting standalone audio capture."
            )
        }
        return state.copy(
            activeMode = CaptureMode.AUDIO,
            phase = CaptureSessionPhase.RECORDING_AUDIO,
            isCameraSessionOpen = false,
            torchEnabled = false,
            recordingElapsedSeconds = 0,
            audioAmplitudePercent = 0,
            errorMessage = null,
            lastLifecycleTransition = "START_AUDIO -> RECORDING_AUDIO",
            statusMessage = "Recording foreground microphone audio (Android privacy indicator active)."
        )
    }

    fun stopAudioRecording(state: CaptureSessionState): CaptureSessionState {
        return state.copy(
            phase = CaptureSessionPhase.IDLE,
            recordingElapsedSeconds = 0,
            audioAmplitudePercent = 0,
            lastLifecycleTransition = "STOP_AUDIO -> IDLE",
            statusMessage = "Audio recording stopped; hashing file integrity…"
        )
    }

    /**
     * Non-negotiable background restriction guard:
     * Immediately stops active camera, video, audio, and torch whenever Coconut leaves the foreground.
     */
    fun onAppBackgrounded(state: CaptureSessionState): CaptureSessionState {
        val hadActiveSensor = state.isCameraSessionOpen ||
            state.phase == CaptureSessionPhase.RECORDING_VIDEO ||
            state.phase == CaptureSessionPhase.RECORDING_AUDIO ||
            state.torchEnabled

        if (!hadActiveSensor) {
            return state
        }
        return state.copy(
            phase = CaptureSessionPhase.BACKGROUND_STOPPED,
            isCameraSessionOpen = false,
            torchEnabled = false,
            recordingElapsedSeconds = 0,
            audioAmplitudePercent = 0,
            lastLifecycleTransition = "ON_STOP -> BACKGROUND_STOPPED",
            statusMessage = "Capture stopped automatically when Coconut left foreground (zero covert background capture)."
        )
    }

    fun onCaptureError(state: CaptureSessionState, message: String): CaptureSessionState {
        return state.copy(
            phase = if (state.isCameraSessionOpen) CaptureSessionPhase.SESSION_ACTIVE else CaptureSessionPhase.ERROR,
            recordingElapsedSeconds = 0,
            audioAmplitudePercent = 0,
            isFinalizing = false,
            errorMessage = message,
            statusMessage = "Capture interrupted safely."
        )
    }
}
