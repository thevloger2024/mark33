package com.mark33.coconut.connection

import com.mark33.coconut.dashboard.MetricReading

enum class AdbCommandCategory(val label: String) {
    USB("USB Recovery"),
    WIRELESS("Wireless ADB"),
    CAPTURE("Diagnostic Capture")
}

data class AdbRecoveryCommand(
    val id: String,
    val title: String,
    val category: AdbCommandCategory,
    val command: String,
    val purpose: String,
    val safetyNote: String
)

data class AdbRecoveryDiagnosticReport(
    val headline: String,
    val recommendedNextStep: String,
    val detectedLocalIpv4: String?,
    val commands: List<AdbRecoveryCommand>
)

/**
 * Generates truthful Windows-host ADB recovery diagnostics and copyable commands
 * for degraded recovery mode. Never downloads external binaries or runs remote shells.
 */
object AdbRecoveryDiagnostics {

    fun buildReport(
        audit: DebuggingReadinessSnapshot,
        preferredTransport: PreferredScreenTransport
    ): AdbRecoveryDiagnosticReport {
        val devEnabled = (audit.developerOptionsEnabled as? MetricReading.Available)?.value == true
        val usbDebugEnabled = (audit.usbDebuggingEnabled as? MetricReading.Available)?.value == true
        val usbPlugged = (audit.usbCableConnected as? MetricReading.Available)?.value == true
        val wifiActive = (audit.wifiTransportActive as? MetricReading.Available)?.value == true
        val detectedIp = (audit.localWifiIpv4 as? MetricReading.Available)?.value
        val ipHost = detectedIp ?: "<phone-ip>"

        val headline = when {
            !devEnabled -> "Developer Options appear disabled on this device."
            !usbDebugEnabled -> "USB Debugging (ADB) is disabled."
            preferredTransport == PreferredScreenTransport.USB_ADB && !usbPlugged ->
                "USB data cable not detected; connect phone to ASUS ExpertBook P1 or switch to Wireless ADB."
            preferredTransport == PreferredScreenTransport.WIRELESS_ADB && !wifiActive ->
                "Local Wi-Fi is inactive; reconnect phone and laptop to the same LAN."
            else ->
                "Local Android debugging prerequisites look ready. Run the Windows ADB check below to verify RSA host authorization."
        }

        val recommendedNextStep = when {
            !devEnabled -> "Open Android Settings -> About phone -> tap OS version to enable Developer Options."
            !usbDebugEnabled -> "Open Developer Options and enable USB Debugging (and 'USB debugging (Security settings)' on HyperOS)."
            preferredTransport == PreferredScreenTransport.USB_ADB && !usbPlugged ->
                "Attach a USB data cable and confirm the RSA authorization prompt on POCO M6 5G."
            preferredTransport == PreferredScreenTransport.WIRELESS_ADB && !wifiActive ->
                "Join your local Wi-Fi network, then enable Wireless Debugging in Developer Options."
            else ->
                "On Windows, run 'adb devices -l' to verify state=device (not unauthorized/offline)."
        }

        val commands = listOf(
            AdbRecoveryCommand(
                id = "adb_verify_devices",
                title = "Verify Authorized Device",
                category = AdbCommandCategory.USB,
                command = "adb devices -l",
                purpose = "Confirm your POCO M6 5G is visible to Windows and shows 'device' rather than 'unauthorized' or 'offline'.",
                safetyNote = "Read-only host check. Accept the RSA fingerprint dialog on the phone if prompted."
            ),
            AdbRecoveryCommand(
                id = "adb_restart_server",
                title = "Restart Local ADB Daemon",
                category = AdbCommandCategory.USB,
                command = "adb kill-server && adb start-server && adb devices",
                purpose = "Recovers stuck USB or wireless sockets on the Windows host after sleep/hibernate.",
                safetyNote = "Restarts only the local ADB bridge on Windows."
            ),
            AdbRecoveryCommand(
                id = "adb_tcpip_bridge",
                title = "Bridge USB Session to TCP/IP",
                category = AdbCommandCategory.WIRELESS,
                command = "adb tcpip 5555 && adb connect $ipHost:5555",
                purpose = "Transitions a working USB ADB connection to local LAN port 5555 on the same Wi-Fi.",
                safetyNote = "Use only on your trusted private LAN; resets automatically on phone reboot."
            ),
            AdbRecoveryCommand(
                id = "adb_wireless_pair",
                title = "Pair Wireless Debugging (Android 11+)",
                category = AdbCommandCategory.WIRELESS,
                command = "adb pair $ipHost:<pairing-port>",
                purpose = "Pairs Windows with Android 15 Wireless Debugging using the 6-digit code shown on the phone.",
                safetyNote = "Read the pairing port and 6-digit code directly from Developer Options -> Wireless Debugging."
            ),
            AdbRecoveryCommand(
                id = "adb_wireless_connect",
                title = "Connect Wireless Debugging Port",
                category = AdbCommandCategory.WIRELESS,
                command = "adb connect $ipHost:<debug-port>",
                purpose = "Reconnects Windows to the active Wireless Debugging port after pairing succeeds.",
                safetyNote = "Use the main IP & port shown on the Wireless Debugging screen (different from the pairing port)."
            ),
            AdbRecoveryCommand(
                id = "adb_degraded_screencap",
                title = "Degraded Single-Frame PNG Capture",
                category = AdbCommandCategory.CAPTURE,
                command = "adb exec-out screencap -p > coconut_recovery_frame.png",
                purpose = "Captures one diagnostic PNG frame on Windows when live scrcpy and MediaProjection cannot stream.",
                safetyNote = "Static screenshot only: no live video, no remote touch input, and no clipboard sync."
            )
        )

        return AdbRecoveryDiagnosticReport(
            headline = headline,
            recommendedNextStep = recommendedNextStep,
            detectedLocalIpv4 = detectedIp,
            commands = commands
        )
    }
}
