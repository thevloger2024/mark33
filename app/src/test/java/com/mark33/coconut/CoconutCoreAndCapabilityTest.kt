package com.mark33.coconut

import com.mark33.coconut.connection.CompanionConnectionState
import com.mark33.coconut.connection.ReconnectPolicy
import com.mark33.coconut.connection.TransportKind
import com.mark33.coconut.core.CapabilityDomain
import com.mark33.coconut.core.CapabilityRegistry
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.dashboard.BatterySnapshot
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import com.mark33.coconut.pairing.QrMatrixGenerator
import com.mark33.coconut.pairing.SetupStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoconutCoreAndCapabilityTest {

    @Test
    fun `initial setup and companion state are truthfully not paired and disconnected`() {
        val setup = SetupStatus.NotPaired
        val connection = CompanionConnectionState.Disconnected()

        assertFalse(setup.isPaired)
        assertEquals("Not Paired", setup.label)
        assertEquals("Disconnected", connection.label)
        assertEquals(TransportKind.NONE, connection.transport)
    }

    @Test
    fun `capabilities remain truthfully planned or not configured when unpaired`() {
        val emptyTelemetry = DeviceTelemetrySnapshot()
        val capabilities = CapabilityRegistry.buildCapabilities(
            setupStatus = SetupStatus.NotPaired,
            telemetry = emptyTelemetry
        )

        val pairing = capabilities.first { it.domain == CapabilityDomain.PAIRING }
        val screenMirror = capabilities.first { it.domain == CapabilityDomain.SCREEN_MIRROR }
        val remoteInput = capabilities.first { it.domain == CapabilityDomain.REMOTE_INPUT }
        val cameraAudio = capabilities.first { it.domain == CapabilityDomain.CAMERA_AUDIO }
        val telemetry = capabilities.first { it.domain == CapabilityDomain.TELEMETRY }

        assertEquals(ReadinessState.ACTION_REQUIRED, pairing.state)
        assertEquals(ReadinessState.ACTION_REQUIRED, screenMirror.state)
        assertEquals(ReadinessState.NOT_CONFIGURED, remoteInput.state)
        assertEquals(ReadinessState.ACTION_REQUIRED, cameraAudio.state)
        assertEquals(ReadinessState.NOT_CONFIGURED, telemetry.state)
    }

    @Test
    fun `telemetry capability reports ready only when real sensor reading is available`() {
        val telemetry = DeviceTelemetrySnapshot(
            battery = MetricReading.Available(
                value = BatterySnapshot(
                    levelPercent = 82,
                    isCharging = true,
                    chargingSource = "USB",
                    temperatureCelsius = 31.2f,
                    voltageMillivolts = 4200,
                    healthLabel = "Good"
                ),
                sampledAtUtc = "2026-12-13T12:00:00Z"
            )
        )
        val cap = CapabilityRegistry.buildCapabilities(SetupStatus.NotPaired, telemetry)
            .first { it.domain == CapabilityDomain.TELEMETRY }

        assertEquals(ReadinessState.READY, cap.state)
    }

    @Test
    fun `reconnect policy uses bounded exponential backoff and stops after max attempts`() {
        val policy = ReconnectPolicy(
            initialDelayMs = 1_000L,
            maxDelayMs = 10_000L,
            maxAttempts = 4,
            jitterRatio = 0.0
        )

        assertEquals(1_000L, policy.nextDelayMs(0, 0.5))
        assertEquals(2_000L, policy.nextDelayMs(1, 0.5))
        assertEquals(4_000L, policy.nextDelayMs(2, 0.5))
        assertEquals(8_000L, policy.nextDelayMs(3, 0.5))
        assertNull(policy.nextDelayMs(4, 0.5))
        assertNull(policy.nextDelayMs(-1, 0.5))
    }

    @Test
    fun `diagnostics recorder redacts secrets and assigns correlation ids`() {
        val recorder = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T12:00:00Z" })
        val event = recorder.record(
            severity = DiagnosticSeverity.WARNING,
            component = "pairing.test",
            message = "Rejected payload private_key=abc123 token=xyz789 secret=topsecret",
            repairHint = "Never log password=hunter2"
        )

        assertTrue(event.correlationId.startsWith("M33-"))
        assertFalse(event.message.contains("abc123"))
        assertFalse(event.message.contains("xyz789"))
        assertFalse(event.message.contains("topsecret"))
        assertFalse(event.repairHint.contains("hunter2"))
        assertTrue(event.message.contains("[REDACTED]"))
    }

    @Test
    fun `qr matrix generator produces valid square module grid`() {
        val matrix = QrMatrixGenerator.encode("""{"protocolVersion":1,"app":"Coconut"}""")
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size * matrix.size, matrix.bits.size)
        assertTrue(matrix.bits.any { it })
        assertTrue(matrix.bits.any { !it })
    }

    @Test
    fun `byte formatting handles negative and standard binary units`() {
        assertEquals("Unavailable", TimeFormatting.formatBytes(-1L))
        assertEquals("512 B", TimeFormatting.formatBytes(512L))
        assertEquals("2 KB", TimeFormatting.formatBytes(2048L))
        assertEquals("1.0 GB", TimeFormatting.formatBytes(1024L * 1024L * 1024L))
        assertNotNull(TimeFormatting.formatLocalClock("2026-12-13T12:00:00Z"))
    }
}
