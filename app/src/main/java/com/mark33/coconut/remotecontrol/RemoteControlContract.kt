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

    fun asCapabilityItem(hasLocalIdentity: Boolean = false): CapabilityItem = CapabilityItem(
        id = "cap_remote_input",
        domain = CapabilityDomain.REMOTE_INPUT,
        title = "Remote Keyboard & Touchpad",
        summary = if (hasLocalIdentity) {
            "Phase 4 console ready (touchpad, keyboard, media keys, Protocol v1 signer); awaiting Windows companion."
        } else {
            "Phase 4 console available; generate Keystore identity to sign input requests."
        },
        state = if (hasLocalIdentity) ReadinessState.ACTION_REQUIRED else ReadinessState.NOT_CONFIGURED,
        phaseLabel = "Phase 4 · Android Ready",
        detailNote = "Signs PointerMove, PointerButton, Scroll, TextInput, MediaKey, LockLaptop, and ConfirmedPowerAction envelopes locally. Arbitrary shell execution is explicitly disallowed."
    )

    fun appLauncherCapabilityItem(
        allowlistedCount: Int = 0,
        hasWakeMac: Boolean = false
    ): CapabilityItem {
        val state = when {
            allowlistedCount > 0 || hasWakeMac -> ReadinessState.ACTION_REQUIRED
            else -> ReadinessState.NOT_CONFIGURED
        }
        val summary = when {
            allowlistedCount > 0 && hasWakeMac ->
                "$allowlistedCount allowlisted app(s) + WoL target configured; local Wi-Fi Magic Packet ready, Windows companion offline."
            allowlistedCount > 0 ->
                "$allowlistedCount allowlisted app(s) saved; add laptop MAC in PC Control to enable WoL."
            hasWakeMac ->
                "ASUS ExpertBook P1 Wake-on-LAN profile configured; add allowlisted Windows app IDs in PC Control."
            else ->
                "Configure owner-allowlisted Windows app IDs and ASUS ExpertBook P1 Wake-on-LAN MAC in PC Control."
        }
        return CapabilityItem(
            id = "cap_app_launcher",
            domain = CapabilityDomain.APP_LAUNCHER,
            title = "Allowlisted PC Apps & Wake",
            summary = summary,
            state = state,
            phaseLabel = "Phase 4 · Android Ready",
            detailNote = "Only owner-approved Windows app IDs may be requested; local Wi-Fi WoL sends standard 102-byte IEEE 802.3 Magic Packets strictly to private LAN / broadcast targets."
        )
    }
}
