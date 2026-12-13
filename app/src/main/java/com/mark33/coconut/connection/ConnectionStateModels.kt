package com.mark33.coconut.connection

import com.mark33.coconut.core.TimeFormatting
import kotlin.math.min
import kotlin.math.pow

enum class TransportKind(val label: String) {
    NONE("No active transport"),
    USB_ADB("USB / ADB"),
    LAN_MTLS("Local LAN (mTLS)")
}

sealed interface CompanionConnectionState {
    val label: String
    val transport: TransportKind
    val checkedAtUtc: String

    data class Disconnected(
        val reason: String = "Windows MARK 33 Companion is not paired yet.",
        override val checkedAtUtc: String = TimeFormatting.nowUtcIso()
    ) : CompanionConnectionState {
        override val label: String = "Disconnected"
        override val transport: TransportKind = TransportKind.NONE
    }
}

/**
 * Bounded exponential backoff policy with deterministic jitter input for testable
 * reconnection logic (used when LAN transport is introduced in Phase 3).
 */
data class ReconnectPolicy(
    val initialDelayMs: Long = 1_000L,
    val maxDelayMs: Long = 30_000L,
    val maxAttempts: Int = 6,
    val jitterRatio: Double = 0.2
) {
    fun nextDelayMs(attemptIndex: Int, jitterUnit: Double = 0.5): Long? {
        if (attemptIndex < 0 || attemptIndex >= maxAttempts) return null
        val clampedJitter = jitterUnit.coerceIn(0.0, 1.0)
        val rawDelay = initialDelayMs * 2.0.pow(attemptIndex.toDouble())
        val capped = min(rawDelay, maxDelayMs.toDouble())
        val jitterOffset = ((clampedJitter * 2.0) - 1.0) * jitterRatio * capped
        return (capped + jitterOffset).toLong().coerceAtLeast(250L)
    }
}
