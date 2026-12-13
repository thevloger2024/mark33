package com.mark33.coconut.remotecontrol

import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Pure deterministic IEEE 802.3 Wake-on-LAN Magic Packet builder and strict local-LAN validator.
 * Magic Packet format: 6 bytes of 0xFF followed by 16 repetitions of the 6-byte target MAC (102 bytes).
 */
object WakeOnLanMagicPacket {
    const val MAGIC_PACKET_BYTES = 102
    private val HEX_ONLY_REGEX = Regex("^[0-9A-Fa-f]{12}$")
    private val DELIMITED_MAC_REGEX = Regex("^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$")
    private val IPV4_REGEX = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")

    fun normalizeMac(raw: String): String? {
        val trimmed = raw.trim()
        val hex = when {
            DELIMITED_MAC_REGEX.matches(trimmed) -> trimmed.replace(":", "").replace("-", "")
            HEX_ONLY_REGEX.matches(trimmed) -> trimmed
            else -> return null
        }.uppercase()

        if (hex == "000000000000" || hex == "FFFFFFFFFFFF") {
            return null
        }
        return hex.chunked(2).joinToString(":")
    }

    fun parseMacBytes(raw: String): ByteArray? {
        val normalized = normalizeMac(raw) ?: return null
        return normalized.split(":")
            .map { it.toInt(16).toByte() }
            .toByteArray()
    }

    fun buildPacket(macAddress: String): ByteArray {
        val macBytes = parseMacBytes(macAddress)
            ?: throw IllegalArgumentException("Invalid MAC address: expected AA:BB:CC:DD:EE:FF")

        val packet = ByteArray(MAGIC_PACKET_BYTES)
        for (i in 0 until 6) {
            packet[i] = 0xFF.toByte()
        }
        for (repeat in 0 until 16) {
            val offset = 6 + repeat * 6
            macBytes.copyInto(packet, destinationOffset = offset)
        }
        return packet
    }

    fun formatPreviewHex(macAddress: String): String? {
        val normalized = normalizeMac(macAddress) ?: return null
        return "FF:FF:FF:FF:FF:FF + ($normalized × 16) · $MAGIC_PACKET_BYTES bytes"
    }

    /**
     * Strictly allows ONLY limited broadcast (255.255.255.255) or private RFC 1918 IPv4 addresses
     * (10.0.0.0/8, 172.16.0.0/12, 192.168.0.0/16) to prevent public internet UDP leakage.
     */
    fun isAllowedLocalBroadcastTarget(rawIp: String): Boolean {
        val trimmed = rawIp.trim()
        val match = IPV4_REGEX.matchEntire(trimmed) ?: return false
        val octets = match.groupValues.drop(1).map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false

        val (a, b, c, d) = octets
        if (a == 255 && b == 255 && c == 255 && d == 255) return true
        if (a == 10) return true
        if (a == 172 && b in 16..31) return true
        if (a == 192 && b == 168) return true
        return false
    }

    fun isAllowedPort(port: Int): Boolean = port == 9 || port == 7
}

interface WakeOnLanDispatcher {
    suspend fun sendMagicPacket(
        profile: WakeTargetProfile,
        isWifiConnected: Boolean
    ): WakeBroadcastResult
}

/**
 * Outbound-only local LAN UDP Magic Packet dispatcher.
 * Never opens an inbound UDP command listener.
 */
class AndroidWakeOnLanDispatcher(
    private val diagnostics: DiagnosticsRecorder,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) : WakeOnLanDispatcher {

    override suspend fun sendMagicPacket(
        profile: WakeTargetProfile,
        isWifiConnected: Boolean
    ): WakeBroadcastResult = withContext(Dispatchers.IO) {
        if (!isWifiConnected) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "pc.wol",
                message = "Blocked Wake-on-LAN broadcast because local Wi-Fi is not active.",
                repairHint = "Connect POCO M6 5G to the same local Wi-Fi network as your ASUS ExpertBook P1."
            )
            return@withContext WakeBroadcastResult.Blocked(
                "Local Wi-Fi is not active. Connect to your home/studio Wi-Fi LAN before sending a Wake-on-LAN Magic Packet."
            )
        }

        val normalizedMac = WakeOnLanMagicPacket.normalizeMac(profile.macAddress)
        if (normalizedMac == null) {
            return@withContext WakeBroadcastResult.Blocked(
                "Enter a valid laptop MAC address (e.g. AA:BB:CC:DD:EE:FF) before sending."
            )
        }

        val targetIp = profile.broadcastAddress.trim().ifEmpty { "255.255.255.255" }
        if (!WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget(targetIp)) {
            diagnostics.record(
                severity = DiagnosticSeverity.WARNING,
                component = "pc.wol",
                message = "Blocked non-LAN Wake-on-LAN target IP.",
                repairHint = "Use 255.255.255.255 or a private RFC 1918 subnet broadcast (e.g. 192.168.1.255)."
            )
            return@withContext WakeBroadcastResult.Blocked(
                "Target IP must be 255.255.255.255 or a private RFC 1918 LAN IPv4 address."
            )
        }

        if (!WakeOnLanMagicPacket.isAllowedPort(profile.port)) {
            return@withContext WakeBroadcastResult.Blocked(
                "Wake-on-LAN UDP port must be 9 (standard) or 7."
            )
        }

        val packetBytes = WakeOnLanMagicPacket.buildPacket(normalizedMac)
        try {
            val destination = InetAddress.getByName(targetIp)
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = 2_000
                val datagram = DatagramPacket(packetBytes, packetBytes.size, destination, profile.port)
                socket.send(datagram)
            }
            val sentAt = nowUtcProvider()
            diagnostics.record(
                severity = DiagnosticSeverity.INFO,
                component = "pc.wol",
                message = "Broadcast 102-byte Magic Packet to $targetIp:${profile.port} for $normalizedMac."
            )
            WakeBroadcastResult.BroadcastSent(
                packetSizeBytes = packetBytes.size,
                macAddress = normalizedMac,
                targetIp = targetIp,
                port = profile.port,
                sentAtUtc = sentAt
            )
        } catch (e: Exception) {
            val err = diagnostics.toMark33Error(
                code = "WOL_BROADCAST_FAILED",
                component = "pc.wol",
                userMessage = "Could not broadcast Wake-on-LAN Magic Packet on local Wi-Fi.",
                diagnosticDetail = e.message ?: e.javaClass.simpleName,
                retryable = true,
                requiredAction = "Verify Wi-Fi is connected, or try your router's subnet broadcast IP (e.g. 192.168.1.255) instead of 255.255.255.255."
            )
            WakeBroadcastResult.Failed(err)
        }
    }
}
