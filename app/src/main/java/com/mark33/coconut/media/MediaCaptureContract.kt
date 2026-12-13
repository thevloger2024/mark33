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

    fun cameraAudioCapabilityItem(): CapabilityItem = CapabilityItem(
        id = "cap_camera_audio",
        domain = CapabilityDomain.CAMERA_AUDIO,
        title = "Camera, Torch & Audio Capture",
        summary = "Explicit user-consented photo, video, flash, and microphone sessions.",
        state = ReadinessState.PLANNED,
        phaseLabel = "Phase 6 · Planned",
        detailNote = "Requires separate runtime permissions, visible foreground capture state, and Android privacy indicators. No covert capture."
    )

    fun fileTransferCapabilityItem(): CapabilityItem = CapabilityItem(
        id = "cap_file_transfer",
        domain = CapabilityDomain.FILE_TRANSFER,
        title = "Scoped File & Media Transfer",
        summary = "Direct local LAN transfer using Android Photo Picker / SAF.",
        state = ReadinessState.NOT_CONFIGURED,
        phaseLabel = "Phase 5 · Not Configured",
        detailNote = "Uses scoped storage without broad storage permissions; destructive delete actions require explicit confirmation."
    )
}
