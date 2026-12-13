package com.mark33.coconut.media

import com.mark33.coconut.core.CapabilityDomain
import com.mark33.coconut.core.CapabilityItem
import com.mark33.coconut.core.ReadinessState

/**
 * Planned contract descriptors for user-consented capture and scoped file transfer (Phase 5-6).
 * Enforces explicit foreground session visibility and Android privacy indicators.
 */
object MediaCaptureContract {
    val plannedCaptureMessages: List<String> = listOf(
        "RequestCameraSession",
        "CameraSessionState",
        "CapturePhoto",
        "StartVideo",
        "StopVideo",
        "StartAudio",
        "StopAudio",
        "MediaReady"
    )

    fun cameraAudioCapabilityItem(
        cameraPermissionGranted: Boolean = false,
        audioPermissionGranted: Boolean = false,
        capturedAssetCount: Int = 0,
        isActiveSession: Boolean = false
    ): CapabilityItem {
        val state = when {
            cameraPermissionGranted || audioPermissionGranted -> ReadinessState.READY
            else -> ReadinessState.ACTION_REQUIRED
        }
        val summary = when {
            isActiveSession ->
                "Foreground capture session active with visible indicator ($capturedAssetCount vault item(s))."
            cameraPermissionGranted && audioPermissionGranted ->
                "Camera & microphone ready for explicit foreground capture · $capturedAssetCount SHA-256 item(s) in vault."
            cameraPermissionGranted ->
                "Camera granted; microphone requested on demand · $capturedAssetCount vault item(s)."
            audioPermissionGranted ->
                "Microphone granted; camera requested on demand · $capturedAssetCount vault item(s)."
            else ->
                "Foreground-only photo, video, torch & audio capture. Open Capture Studio to grant camera or mic on demand."
        }
        return CapabilityItem(
            id = "cap_camera_audio",
            domain = CapabilityDomain.CAMERA_AUDIO,
            title = "Camera, Torch & Audio Capture",
            summary = summary,
            state = state,
            phaseLabel = if (state == ReadinessState.READY) "Phase 6 · Active On-Device" else "Phase 6 · Consent Required",
            detailNote = "Requests CAMERA and RECORD_AUDIO separately on explicit action, enforces automatic stop on backgrounding, and signs Protocol v1 MediaReady SHA-256 envelopes."
        )
    }

    fun fileTransferCapabilityItem(
        hasGrantedFolder: Boolean = false,
        grantedFolderName: String? = null,
        hasStagedOffer: Boolean = false
    ): CapabilityItem = CapabilityItem(
        id = "cap_file_transfer",
        domain = CapabilityDomain.FILE_TRANSFER,
        title = "Scoped File & Media Transfer",
        summary = when {
            hasGrantedFolder && hasStagedOffer ->
                "SAF folder '${grantedFolderName ?: "Granted"}' active with a signed SHA-256 TransferOffer staged; awaiting Windows companion."
            hasGrantedFolder ->
                "SAF folder '${grantedFolderName ?: "Granted"}' granted on-device; browse, hash, and delete locally while awaiting Windows companion."
            else ->
                "No folder granted yet. Grant an owner-selected folder via Android Storage Access Framework (SAF)."
        },
        state = if (hasGrantedFolder) ReadinessState.ACTION_REQUIRED else ReadinessState.NOT_CONFIGURED,
        phaseLabel = if (hasGrantedFolder) "Phase 5 · Android Ready" else "Phase 5 · Grant Folder",
        detailNote = "Uses Android Storage Access Framework (OpenDocumentTree) with zero broad storage permissions; deletion requires explicit two-step confirmation."
    )
}
