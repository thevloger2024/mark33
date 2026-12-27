package com.mark33.coconut

import com.mark33.coconut.connection.BatteryOptimizationSnapshot
import com.mark33.coconut.connection.CompanionConnectionState
import com.mark33.coconut.connection.PersistentSessionCoordinator
import com.mark33.coconut.connection.PersistentSessionPhase
import com.mark33.coconut.connection.PersistentSessionState
import com.mark33.coconut.connection.ReconnectPolicy
import com.mark33.coconut.connection.SessionNetworkState
import com.mark33.coconut.core.CapabilityDomain
import com.mark33.coconut.core.CapabilityRegistry
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import com.mark33.coconut.diagnostics.ReadinessAuditBuilder
import com.mark33.coconut.pairing.SetupStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CoconutPhase3PersistentSessionTest {

    @Test
    fun `session coordinator probes runs bounded 6 retries and halts truthfully without faking peer`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T14:00:00Z" })
        val coordinator = PersistentSessionCoordinator(
            diagnostics = diagnostics,
            hasLocalIdentityProvider = { true },
            reconnectPolicy = ReconnectPolicy(
                initialDelayMs = 1_000L,
                maxDelayMs = 30_000L,
                maxAttempts = 6,
                jitterRatio = 0.0
            ),
            scope = backgroundScope,
            tickStepMs = 1_000L,
            jitterProvider = { 0.5 },
            nowUtcProvider = { "2026-12-13T14:00:00Z" }
        )

        coordinator.startSession(SessionNetworkState.WIFI_CONNECTED)
        // Total zero-jitter 6-retry sum: 1 + 2 + 4 + 8 + 16 + 30 = 61s
        advanceTimeBy(70_000L)

        val finalState = coordinator.state.value
        assertEquals(PersistentSessionPhase.BACKOFF_EXHAUSTED, finalState.phase)
        assertTrue(finalState.isServiceRunning)
        assertFalse(finalState.isCompanionConnected)
        assertEquals(6, finalState.retryAttempt)
        assertEquals(7, finalState.probeCount) // initial probe + 6 retries
        assertNull(finalState.nextRetryDelayMs)
        assertTrue(diagnostics.events.value.any { it.component == "session.backoff" })
        assertEquals(dispatcher.scheduler, testScheduler)
    }

    @Test
    fun `offline transition pauses backoff loop and wifi restoration resumes with reset retry count`() = runTest {
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T14:05:00Z" })
        val coordinator = PersistentSessionCoordinator(
            diagnostics = diagnostics,
            hasLocalIdentityProvider = { true },
            reconnectPolicy = ReconnectPolicy(
                initialDelayMs = 1_000L,
                maxDelayMs = 30_000L,
                maxAttempts = 6,
                jitterRatio = 0.0
            ),
            scope = backgroundScope,
            tickStepMs = 500L,
            jitterProvider = { 0.5 },
            nowUtcProvider = { "2026-12-13T14:05:00Z" }
        )

        coordinator.startSession(SessionNetworkState.WIFI_CONNECTED)
        advanceTimeBy(1_500L)
        assertEquals(PersistentSessionPhase.BACKOFF_WAITING, coordinator.state.value.phase)
        assertTrue(coordinator.state.value.retryAttempt >= 1)

        // Go offline -> loop pauses cleanly
        coordinator.onNetworkStateChanged(SessionNetworkState.OFFLINE)
        advanceTimeBy(5_000L)
        assertEquals(PersistentSessionPhase.PAUSED_OFFLINE, coordinator.state.value.phase)
        val probeCountWhileOffline = coordinator.state.value.probeCount

        // Stay offline -> no retry storm
        advanceTimeBy(10_000L)
        assertEquals(probeCountWhileOffline, coordinator.state.value.probeCount)

        // Restore Wi-Fi -> resets retry counter and resumes probing
        coordinator.onNetworkStateChanged(SessionNetworkState.WIFI_CONNECTED)
        advanceTimeBy(500L)
        assertEquals(PersistentSessionPhase.BACKOFF_WAITING, coordinator.state.value.phase)
        assertEquals(1, coordinator.state.value.retryAttempt)
        assertTrue(coordinator.state.value.probeCount > probeCountWhileOffline)
    }

    @Test
    fun `manual reconnect disconnect identity revoke os timeout and start blocked states are handled cleanly`() = runTest {
        val diagnostics = DiagnosticsRecorder(nowUtcProvider = { "2026-12-13T14:10:00Z" })
        val coordinator = PersistentSessionCoordinator(
            diagnostics = diagnostics,
            hasLocalIdentityProvider = { true },
            reconnectPolicy = ReconnectPolicy(
                initialDelayMs = 1_000L,
                maxDelayMs = 4_000L,
                maxAttempts = 2,
                jitterRatio = 0.0
            ),
            scope = backgroundScope,
            tickStepMs = 500L,
            jitterProvider = { 0.5 },
            nowUtcProvider = { "2026-12-13T14:10:00Z" }
        )

        coordinator.startSession(SessionNetworkState.WIFI_CONNECTED)
        // 2 retries: 1s + 2s = 3s
        advanceTimeBy(5_000L)
        assertEquals(PersistentSessionPhase.BACKOFF_EXHAUSTED, coordinator.state.value.phase)

        // Manual reconnect resets backoff and runs again
        coordinator.reconnectNow()
        advanceTimeBy(500L)
        assertEquals(PersistentSessionPhase.BACKOFF_WAITING, coordinator.state.value.phase)
        assertEquals(1, coordinator.state.value.retryAttempt)

        // Android 15 OS quota timeout stops cleanly
        coordinator.onOsTimeout()
        assertEquals(PersistentSessionPhase.STOPPED_OS_TIMEOUT, coordinator.state.value.phase)
        assertFalse(coordinator.state.value.isServiceRunning)

        // Start blocked records error cleanly
        coordinator.onStartBlocked("ForegroundServiceStartNotAllowedException")
        assertEquals(PersistentSessionPhase.START_BLOCKED_ERROR, coordinator.state.value.phase)
        assertFalse(coordinator.state.value.isServiceRunning)

        // Start again and verify revocation stops active session
        coordinator.startSession(SessionNetworkState.WIFI_CONNECTED)
        advanceTimeBy(200L)
        assertTrue(coordinator.state.value.isServiceRunning)
        coordinator.onIdentityRevoked()
        assertEquals(PersistentSessionPhase.STOPPED, coordinator.state.value.phase)
        assertFalse(coordinator.state.value.isServiceRunning)

        // Start again and disconnect by owner
        coordinator.startSession(SessionNetworkState.WIFI_CONNECTED)
        advanceTimeBy(200L)
        coordinator.disconnect("Disconnected from notification")
        assertEquals(PersistentSessionPhase.STOPPED, coordinator.state.value.phase)
        assertFalse(coordinator.state.value.isServiceRunning)
        assertEquals("Disconnected from notification", coordinator.state.value.lastStopReason)
    }

    @Test
    fun `readiness audit and capability registry reflect persistent session and battery optimization states`() {
        val activeSession = PersistentSessionState(
            phase = PersistentSessionPhase.BACKOFF_WAITING,
            isServiceRunning = true,
            networkState = SessionNetworkState.WIFI_CONNECTED,
            probeCount = 3,
            retryAttempt = 2,
            maxRetries = 6,
            statusMessage = "Next local availability check 2/6 in 4s"
        )
        val unrestrictedBattery = BatteryOptimizationSnapshot(
            ignoringBatteryOptimizations = MetricReading.Available(true, "2026-12-13T14:15:00Z"),
            sampledAtUtc = "2026-12-13T14:15:00Z"
        )
        val optimizedBattery = BatteryOptimizationSnapshot(
            ignoringBatteryOptimizations = MetricReading.Available(false, "2026-12-13T14:15:00Z"),
            sampledAtUtc = "2026-12-13T14:15:00Z"
        )

        val capabilities = CapabilityRegistry.buildCapabilities(
            setupStatus = SetupStatus.NotPaired,
            telemetry = DeviceTelemetrySnapshot(),
            sessionState = activeSession
        )
        val persistentCap = capabilities.first { it.domain == CapabilityDomain.PERSISTENT_SESSION }
        assertEquals(ReadinessState.READY, persistentCap.state)
        assertTrue(persistentCap.summary.contains("Wi-Fi Active"))
        assertTrue(persistentCap.detailNote.contains("local probes", ignoreCase = true))
        assertTrue(persistentCap.detailNote.contains("No authenticated peer heartbeat", ignoreCase = true))
        assertFalse(persistentCap.detailNote.contains("15s", ignoreCase = true))

        val checksUnrestricted = ReadinessAuditBuilder.buildChecks(
            keystoreAvailable = true,
            setupStatus = SetupStatus.NotPaired,
            connectionState = CompanionConnectionState.Disconnected(),
            telemetry = DeviceTelemetrySnapshot(),
            androidVersionLabel = "Android 15 (API 35)",
            sessionState = activeSession,
            batteryOptimization = unrestrictedBattery
        )
        assertEquals(
            ReadinessState.READY,
            checksUnrestricted.first { it.id == "battery_optimization" }.state
        )
        assertEquals(
            ReadinessState.ACTION_REQUIRED,
            checksUnrestricted.first { it.id == "persistent_session" }.state
        )

        val checksOptimized = ReadinessAuditBuilder.buildChecks(
            keystoreAvailable = true,
            setupStatus = SetupStatus.NotPaired,
            connectionState = CompanionConnectionState.Disconnected(),
            telemetry = DeviceTelemetrySnapshot(),
            androidVersionLabel = "Android 15 (API 35)",
            sessionState = activeSession.copy(phase = PersistentSessionPhase.BACKOFF_EXHAUSTED),
            batteryOptimization = optimizedBattery
        )
        assertEquals(
            ReadinessState.ACTION_REQUIRED,
            checksOptimized.first { it.id == "battery_optimization" }.state
        )
        assertEquals(
            ReadinessState.FAILED,
            checksOptimized.first { it.id == "persistent_session" }.state
        )
    }
}
