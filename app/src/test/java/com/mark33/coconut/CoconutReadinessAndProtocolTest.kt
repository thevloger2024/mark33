package com.mark33.coconut

import com.mark33.coconut.connection.CompanionConnectionState
import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
import com.mark33.coconut.diagnostics.ReadinessAuditBuilder
import com.mark33.coconut.media.MediaCaptureContract
import com.mark33.coconut.pairing.DeviceIdentitySummary
import com.mark33.coconut.pairing.PairingOfferEnvelope
import com.mark33.coconut.pairing.SetupStatus
import com.mark33.coconut.permissions.PermissionAuditRegistry
import com.mark33.coconut.remotecontrol.RemoteControlContract
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoconutReadinessAndProtocolTest {

    @Test
    fun `readiness audit accurately reflects keystore and local-first policy`() {
        val checksWhenUnpaired = ReadinessAuditBuilder.buildChecks(
            keystoreAvailable = true,
            setupStatus = SetupStatus.NotPaired,
            connectionState = CompanionConnectionState.Disconnected(),
            telemetry = DeviceTelemetrySnapshot(),
            androidVersionLabel = "Android 15 (API 35)"
        )

        val keystoreCheck = checksWhenUnpaired.first { it.id == "keystore_identity" }
        val companionCheck = checksWhenUnpaired.first { it.id == "windows_companion" }
        val firebaseCheck = checksWhenUnpaired.first { it.id == "firebase_policy" }

        assertEquals(ReadinessState.ACTION_REQUIRED, keystoreCheck.state)
        assertEquals(ReadinessState.ACTION_REQUIRED, companionCheck.state)
        assertEquals(ReadinessState.READY, firebaseCheck.state)

        val identity = DeviceIdentitySummary(
            alias = "mark33_coconut_device_identity_v1",
            deviceId = "coconut-0123456789ab",
            algorithm = "EC P-256 (AndroidKeyStore)",
            fingerprintSha256 = "01:23:45:67",
            shortFingerprint = "0123-4567",
            createdAtUtc = "2026-12-13T12:00:00Z"
        )
        val checksWhenReady = ReadinessAuditBuilder.buildChecks(
            keystoreAvailable = true,
            setupStatus = SetupStatus.IdentityReadyAwaitingPeer(identity),
            connectionState = CompanionConnectionState.Disconnected(),
            telemetry = DeviceTelemetrySnapshot(),
            androidVersionLabel = "Android 15 (API 35)"
        )
        assertEquals(
            ReadinessState.READY,
            checksWhenReady.first { it.id == "keystore_identity" }.state
        )
    }

    @Test
    fun `pairing offer envelope round-trips via kotlinx serialization with protocol v1`() {
        val envelope = PairingOfferEnvelope(
            protocolVersion = ProtocolContractInfo.PROTOCOL_VERSION,
            project = ProtocolContractInfo.PROJECT_IDENTITY,
            app = ProtocolContractInfo.APP_DISPLAY_NAME,
            deviceId = "coconut-abcdef123456",
            deviceModel = "POCO M6 5G",
            fingerprintSha256 = "AA:BB:CC:DD",
            verificationCode = "482910",
            nonce = "random-nonce-value",
            issuedAtUtc = "2026-12-13T12:00:00Z",
            expiresAtUtc = "2026-12-13T12:02:00Z"
        )
        val encoded = Json.encodeToString(envelope)
        val decoded = Json.decodeFromString<PairingOfferEnvelope>(encoded)

        assertEquals(1, decoded.protocolVersion)
        assertEquals("MARK 33", decoded.project)
        assertEquals("Coconut", decoded.app)
        assertEquals("482910", decoded.verificationCode)
    }

    @Test
    fun `planned remote control media and permission contracts enforce safe defaults`() {
        assertFalse(RemoteControlContract.plannedProtocolMessages.any { it.contains("Shell", ignoreCase = true) })
        assertTrue(RemoteControlContract.plannedProtocolMessages.contains("LaunchAllowedApp"))
        assertTrue(MediaCaptureContract.plannedCaptureMessages.contains("RequestCameraSession"))

        val permissions = PermissionAuditRegistry.currentAudit()
        assertEquals(ReadinessState.READY, permissions[0].state)
        assertEquals(ReadinessState.READY, permissions[1].state)
        assertEquals(ReadinessState.READY, permissions[2].state)
        assertEquals(ReadinessState.ACTION_REQUIRED, permissions[3].state)
        assertEquals(ReadinessState.READY, permissions[4].state)
        assertEquals(ReadinessState.ACTION_REQUIRED, permissions[5].state)
        assertEquals(ReadinessState.ACTION_REQUIRED, permissions[6].state)
        assertEquals(ReadinessState.READY, permissions[7].state)
    }
}
