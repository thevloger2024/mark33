package com.mark33.coconut.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ProtocolContractInfo {
    const val PROJECT_IDENTITY = "MARK 33"
    const val APP_DISPLAY_NAME = "Coconut"
    const val COMPANION_NAME = "MARK 33 Companion"
    const val PROTOCOL_VERSION = 1
    const val FIREBASE_STATUS = "Disabled (Local-first policy)"
}

enum class CoconutThemeMode(val displayName: String, val subtitle: String) {
    TACTILE_DARK(
        displayName = "Tactile Dark",
        subtitle = "Obsidian slate surfaces with electric emerald telemetry accents"
    ),
    MATERIAL_YOU(
        displayName = "Material You Dynamic",
        subtitle = "Adapts to Android 12+ system wallpaper colors with modern light/dark fallback"
    ),
    MONOCHROME_CONSOLE(
        displayName = "Monochrome Console",
        subtitle = "High-contrast carbon black, graphite, and crisp white technical mode"
    )
}

enum class TelemetryRefreshInterval(val label: String, val intervalMillis: Long?) {
    MANUAL("Manual only", null),
    SECONDS_5("Every 5s (foreground)", 5_000L),
    SECONDS_15("Every 15s (foreground)", 15_000L)
}

enum class ReadinessState(val label: String) {
    READY("Ready"),
    ACTION_REQUIRED("Action Required"),
    NOT_CONFIGURED("Not Configured"),
    PLANNED("Planned"),
    UNSUPPORTED("Unsupported"),
    FAILED("Failed")
}

enum class CapabilityDomain {
    PAIRING,
    PERSISTENT_SESSION,
    TELEMETRY,
    SCREEN_MIRROR,
    REMOTE_INPUT,
    APP_LAUNCHER,
    CAMERA_AUDIO,
    FILE_TRANSFER
}

data class CapabilityItem(
    val id: String,
    val domain: CapabilityDomain,
    val title: String,
    val summary: String,
    val state: ReadinessState,
    val phaseLabel: String,
    val detailNote: String
)

data class Mark33Error(
    val code: String,
    val userMessage: String,
    val diagnosticDetail: String,
    val retryable: Boolean,
    val requiredAction: String,
    val component: String,
    val timestampUtc: String,
    val correlationId: String
)

object TimeFormatting {
    private val localClockFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm:ss", Locale.US)

    fun nowUtcIso(): String = Instant.now().toString()

    fun formatLocalClock(utcIso: String): String {
        return try {
            val instant = Instant.parse(utcIso)
            localClockFormatter.format(instant.atZone(ZoneId.systemDefault()))
        } catch (_: Exception) {
            utcIso
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unavailable"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.1f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.0f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }
}
