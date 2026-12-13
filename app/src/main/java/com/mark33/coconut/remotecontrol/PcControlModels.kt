package com.mark33.coconut.remotecontrol

import com.mark33.coconut.core.Mark33Error
import kotlinx.serialization.Serializable

@Serializable
enum class AllowlistedAppCategory(val label: String) {
    DEV("Dev Tools"),
    BROWSER("Browser"),
    MEDIA("Media"),
    UTILITY("Utility")
}

@Serializable
data class AllowlistedAppEntry(
    val appId: String,
    val displayName: String,
    val category: AllowlistedAppCategory = AllowlistedAppCategory.UTILITY,
    val addedAtUtc: String = ""
)

sealed interface AllowlistValidationResult {
    data class Valid(val normalizedAppId: String, val normalizedDisplayName: String) : AllowlistValidationResult
    data class Invalid(val reason: String) : AllowlistValidationResult
}

/**
 * Enforces strict MARK 33 zero-shell allowlist rules on Android before persisting or signing.
 * Windows Companion independently enforces its own server-side allowlist.
 */
object AllowlistValidator {
    private val APP_ID_REGEX = Regex("^[a-z0-9][a-z0-9._-]{1,47}$")
    private val FORBIDDEN_SUBSTRINGS = listOf("..", "/", "\\", ";", "|", "&", "$", "`", "\"", "'", " ", "\n", "\r", "\t")

    fun validate(rawAppId: String, rawDisplayName: String): AllowlistValidationResult {
        val trimmedId = rawAppId.trim().lowercase()
        val trimmedName = rawDisplayName.trim()

        if (trimmedName.isEmpty()) {
            return AllowlistValidationResult.Invalid("Display name is required (e.g. VS Code).")
        }
        if (trimmedName.length > 40) {
            return AllowlistValidationResult.Invalid("Display name must be 40 characters or fewer.")
        }
        if (trimmedId.isEmpty()) {
            return AllowlistValidationResult.Invalid("App ID slug is required (e.g. vscode).")
        }
        if (FORBIDDEN_SUBSTRINGS.any { trimmedId.contains(it) }) {
            return AllowlistValidationResult.Invalid(
                "App ID cannot contain paths, spaces, or shell characters. Use an allowlisted ID slug only."
            )
        }
        if (!APP_ID_REGEX.matches(trimmedId)) {
            return AllowlistValidationResult.Invalid(
                "App ID must be 2–48 lowercase characters (a-z, 0-9, '.', '_', '-')."
            )
        }
        return AllowlistValidationResult.Valid(
            normalizedAppId = trimmedId,
            normalizedDisplayName = trimmedName
        )
    }
}

@Serializable
data class WakeTargetProfile(
    val hostLabel: String = "ASUS ExpertBook P1",
    val macAddress: String = "",
    val broadcastAddress: String = "255.255.255.255",
    val port: Int = 9,
    val verifiedChecklistIds: Set<String> = emptySet()
)

data class WakeSupportMatrixItem(
    val id: String,
    val title: String,
    val transportScope: String,
    val supportExpectation: String,
    val detail: String
)

object AsusExpertBookWakeMatrix {
    val items: List<WakeSupportMatrixItem> = listOf(
        WakeSupportMatrixItem(
            id = "bios_wol",
            title = "BIOS / UEFI Wake-on-LAN Enabled",
            transportScope = "Firmware Prerequisite",
            supportExpectation = "Required for S4 / S5",
            detail = "Enter ASUS UEFI BIOS -> Advanced -> Power Management and verify Wake on LAN / PCIe Wake is enabled while AC power is connected."
        ),
        WakeSupportMatrixItem(
            id = "ethernet_nic",
            title = "Wired Ethernet NIC Magic Packet",
            transportScope = "RJ-45 / Dock LAN",
            supportExpectation = "Most Reliable (S3 / S4 / S5)",
            detail = "In Windows Device Manager -> Network Adapter -> Power Management, enable 'Allow this device to wake the computer' and 'Only allow a magic packet'."
        ),
        WakeSupportMatrixItem(
            id = "wifi_wowlan",
            title = "Wi-Fi WoWLAN (Modern Standby S0ix)",
            transportScope = "Wireless LAN",
            supportExpectation = "Adapter-Dependent · S0ix Only",
            detail = "Most laptop Wi-Fi adapters support Wake-on-WLAN only during Modern Standby (sleep), not from full shutdown (S5) or hibernate (S4)."
        ),
        WakeSupportMatrixItem(
            id = "fast_startup",
            title = "Disable Windows Fast Startup for S5 WoL",
            transportScope = "Windows Power Policy",
            supportExpectation = "Recommended for Cold Wake",
            detail = "Windows Fast Startup puts the PC in hybrid shutdown (S4), which can ignore Magic Packets on some ASUS NIC drivers unless Fast Startup is disabled."
        )
    )
}

enum class PcControlMediaKey(val wireValue: String, val label: String) {
    PLAY_PAUSE("play_pause", "Play / Pause"),
    PREVIOUS("previous", "Prev"),
    NEXT("next", "Next"),
    MUTE("mute", "Mute"),
    VOLUME_DOWN("volume_down", "Vol -"),
    VOLUME_UP("volume_up", "Vol +")
}

enum class PcControlPointerButton(val wireValue: String, val label: String) {
    LEFT("left", "Left Click"),
    RIGHT("right", "Right Click"),
    MIDDLE("middle", "Middle Click")
}

enum class PcControlPowerAction(val wireValue: String, val label: String, val warningText: String) {
    SLEEP(
        wireValue = "sleep",
        label = "Sleep PC",
        warningText = "This will request your ASUS ExpertBook P1 to enter Sleep once Windows MARK 33 Companion is connected."
    ),
    SHUTDOWN(
        wireValue = "shutdown",
        label = "Shutdown PC",
        warningText = "This will request a full Windows shutdown on your ASUS ExpertBook P1 once connected. Unsaved work on the laptop could be interrupted."
    )
}

sealed class PcControlAction(
    val messageType: String,
    val capability: String,
    val summaryLabel: String
) {
    data class PointerMove(val dx: Int, val dy: Int) : PcControlAction(
        messageType = "PointerMove",
        capability = "pc.input.pointer",
        summaryLabel = "Pointer Move ($dx, $dy)"
    )

    data class PointerButton(
        val button: PcControlPointerButton,
        val buttonAction: String = "click"
    ) : PcControlAction(
        messageType = "PointerButton",
        capability = "pc.input.pointer",
        summaryLabel = "${button.label} ($buttonAction)"
    )

    data class Scroll(val deltaY: Int) : PcControlAction(
        messageType = "Scroll",
        capability = "pc.input.scroll",
        summaryLabel = "Scroll ($deltaY)"
    )

    data class TextInput(val text: String) : PcControlAction(
        messageType = "TextInput",
        capability = "pc.input.text",
        summaryLabel = "Text Input (${text.length} chars)"
    )

    data class MediaKey(val key: PcControlMediaKey) : PcControlAction(
        messageType = "MediaKey",
        capability = "pc.input.media",
        summaryLabel = "Media: ${key.label}"
    )

    data object LockLaptop : PcControlAction(
        messageType = "LockLaptop",
        capability = "pc.power.lock",
        summaryLabel = "Lock Laptop"
    )

    data class ConfirmedPowerAction(
        val powerAction: PcControlPowerAction,
        val confirmedByOwner: Boolean
    ) : PcControlAction(
        messageType = "ConfirmedPowerAction",
        capability = "pc.power.confirmed",
        summaryLabel = "Confirmed ${powerAction.label}"
    )

    data class LaunchAllowedApp(val appId: String) : PcControlAction(
        messageType = "LaunchAllowedApp",
        capability = "pc.app.launch",
        summaryLabel = "Launch App: $appId"
    )

    data class WakeLaptop(
        val macAddress: String,
        val broadcastAddress: String,
        val port: Int
    ) : PcControlAction(
        messageType = "WakeLaptop",
        capability = "pc.wake",
        summaryLabel = "Wake Laptop ($macAddress)"
    )
}

sealed interface WakeBroadcastResult {
    data object Idle : WakeBroadcastResult
    data object Sending : WakeBroadcastResult
    data class BroadcastSent(
        val packetSizeBytes: Int,
        val macAddress: String,
        val targetIp: String,
        val port: Int,
        val sentAtUtc: String
    ) : WakeBroadcastResult

    data class Blocked(val reason: String) : WakeBroadcastResult
    data class Failed(val error: Mark33Error) : WakeBroadcastResult
}
