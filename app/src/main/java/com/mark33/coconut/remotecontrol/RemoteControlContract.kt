package com.mark33.coconut.remotecontrol

import com.mark33.coconut.core.CapabilityDomain
import com.mark33.coconut.core.CapabilityItem
import com.mark33.coconut.core.ReadinessState

/**
 * Planned contract descriptors for Phone -> Windows control capabilities (Phase 4).
 * No unauthenticated UDP listeners or arbitrary remote shell commands are permitted.
 */
object RemoteControlContract {
    val plannedProtocolMessages: List<String> = listOf(
        "WakeLaptop",
        "LaunchAllowedApp",
        "TextInput",
        "PointerMove",
        "PointerButton",
        "Scroll",
        "MediaKey",
        "LockLaptop",
        "ConfirmedPowerAction"
    )

    fun asCapabilityItem(): CapabilityItem = CapabilityItem(
        id = "cap_remote_input",
        domain = CapabilityDomain.REMOTE_INPUT,
        title = "Remote Keyboard & Touchpad",
        summary = "Control active Windows pointer, text input, and media keys.",
        state = ReadinessState.NOT_CONFIGURED,
        phaseLabel = "Phase 4 · Not Configured",
        detailNote = "Requires paired mTLS LAN session with Windows MARK 33 Companion. Arbitrary shell execution is explicitly disallowed."
    )

    fun appLauncherCapabilityItem(): CapabilityItem = CapabilityItem(
        id = "cap_app_launcher",
        domain = CapabilityDomain.APP_LAUNCHER,
        title = "Allowlisted PC Apps & Wake",
        summary = "Launch owner-allowlisted Windows apps and send verified Wake packets.",
        state = ReadinessState.PLANNED,
        phaseLabel = "Phase 4 · Planned",
        detailNote = "Only owner-approved Windows apps may launch; Wake-on-LAN depends on ASUS ExpertBook BIOS/adapter support."
    )
}
