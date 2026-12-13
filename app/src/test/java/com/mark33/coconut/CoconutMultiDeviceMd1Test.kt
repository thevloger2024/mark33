package com.mark33.coconut

import com.mark33.coconut.connection.ScreenSessionState
import com.mark33.coconut.core.CoconutPreferences
import com.mark33.coconut.files.GrantedFolderInfo
import com.mark33.coconut.media.CaptureSessionState
import com.mark33.coconut.multidevice.DeviceRole
import com.mark33.coconut.multidevice.MultiDeviceCapabilityCoordinator
import com.mark33.coconut.multidevice.MultiDeviceConnectionState
import com.mark33.coconut.multidevice.MultiDeviceReadinessState
import com.mark33.coconut.multidevice.SemanticCapabilityId
import com.mark33.coconut.multidevice.StableTargetIdentity
import com.mark33.coconut.multidevice.TargetEvaluationContext
import com.mark33.coconut.multidevice.TargetPlatform
import com.mark33.coconut.pairing.DeviceIdentitySummary
import com.mark33.coconut.pairing.SetupStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoconutMultiDeviceMd1Test {

    private val coordinator = MultiDeviceCapabilityCoordinator()

    private fun sampleIdentity(): DeviceIdentitySummary = DeviceIdentitySummary(
        alias = "mark33_coconut_ec_p256",
        deviceId = "android-poco-m6",
        algorithm = "EC_P256",
        fingerprintSha256 = "AA:BB:CC:DD:EE:FF:11:22:33:44:55:66:77:88:99:00",
        shortFingerprint = "AA:BB:CC:DD",
        createdAtUtc = "2026-12-13T10:00:00Z"
    )

    @Test
    fun canonicalCatalogAndDefaultsMatchMultiDeviceArchitectureSpec() {
        assertEquals(20, SemanticCapabilityId.entries.size)
        assertEquals(20, SemanticCapabilityId.entries.map { it.canonicalId }.toSet().size)
        assertEquals(12, MultiDeviceReadinessState.entries.size)
        assertEquals(12, MultiDeviceConnectionState.entries.size)

        // Default role is Controller (owner preference) and default target is Windows
        val defaults = CoconutPreferences()
        assertEquals(DeviceRole.CONTROLLER, defaults.deviceRole)
        assertEquals(TargetPlatform.WINDOWS, defaults.preferredTargetPlatform)

        // Canonical lookup round-trip works for every ID
        SemanticCapabilityId.entries.forEach { cap ->
            assertEquals(cap, SemanticCapabilityId.fromCanonicalId(cap.canonicalId))
        }
        assertNull(SemanticCapabilityId.fromCanonicalId("unknown.capability"))
    }

    @Test
    fun stableLocalTargetIdIsDeterministicAndRejectsShortInputs() {
        val idA = StableTargetIdentity.deriveLocalTargetId("AA:BB:CC:DD:EE:FF:11:22")
        val idB = StableTargetIdentity.deriveLocalTargetId("aabbccddeeff1122")
        val idC = StableTargetIdentity.deriveLocalTargetId("aa-bb-cc-dd-ee-ff-99-00")

        assertEquals("android-m33-aabbccddeeff", idA)
        assertEquals(idA, idB)
        assertEquals(idA, idC)

        assertNull(StableTargetIdentity.deriveLocalTargetId(null))
        assertNull(StableTargetIdentity.deriveLocalTargetId(""))
        assertNull(StableTargetIdentity.deriveLocalTargetId("AB:CD:EF"))
    }

    @Test
    fun windowsAdapterReportsUnsupportedMobileHardwareAndNeverFalselyReportsOfflinePeerReady() {
        val snapshot = coordinator.evaluate(
            targetPlatform = TargetPlatform.WINDOWS,
            context = TargetEvaluationContext(
                localRole = DeviceRole.CONTROLLER,
                setupStatus = SetupStatus.IdentityReadyAwaitingPeer(sampleIdentity()),
                allowlistedAppCount = 2,
                hasWakeMac = true,
                grantedFolder = GrantedFolderInfo(
                    treeUriString = "content://example/tree/docs",
                    displayName = "Docs",
                    grantedAtUtc = "2026-12-13T10:00:00Z"
                ),
                telemetryAvailableCount = 6,
                nowUtc = "2026-12-13T10:05:00Z"
            )
        )

        assertEquals(TargetPlatform.WINDOWS, snapshot.targetPlatform)
        assertEquals(20, snapshot.capabilities.size)
        assertEquals("android-m33-aabbccddeeff", snapshot.localTargetId)

        // Mobile-only hardware & touch gestures are strictly UNSUPPORTED on Windows
        val expectedUnsupported = setOf(
            SemanticCapabilityId.INPUT_GESTURE,
            SemanticCapabilityId.FLASHLIGHT_TOGGLE,
            SemanticCapabilityId.CAMERA_PHOTO,
            SemanticCapabilityId.CAMERA_VIDEO,
            SemanticCapabilityId.AUDIO_CAPTURE
        )
        expectedUnsupported.forEach { cap ->
            assertEquals(
                "Expected $cap to be UNSUPPORTED on Windows",
                MultiDeviceReadinessState.UNSUPPORTED,
                snapshot.statusFor(cap)?.state
            )
        }

        // Local redacted diagnostics is READY, whereas Windows host remote tools remain ACTION_REQUIRED (peer offline)
        assertEquals(
            MultiDeviceReadinessState.READY,
            snapshot.statusFor(SemanticCapabilityId.DIAGNOSTICS_READ)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.ACTION_REQUIRED,
            snapshot.statusFor(SemanticCapabilityId.SCREEN_VIEW)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.ACTION_REQUIRED,
            snapshot.statusFor(SemanticCapabilityId.APPS_LAUNCH_ALLOWLISTED)?.state
        )
        assertFalse(snapshot.statusFor(SemanticCapabilityId.POWER_SHUTDOWN_CONFIRMED)?.isUsableNow ?: true)
    }

    @Test
    fun androidAdapterReportsDistinctOsConstraintsAndFreshConsentRequirements() {
        val snapshotNoFlash = coordinator.evaluate(
            targetPlatform = TargetPlatform.ANDROID,
            context = TargetEvaluationContext(
                localRole = DeviceRole.BOTH,
                setupStatus = SetupStatus.IdentityReadyAwaitingPeer(sampleIdentity()),
                screenSessionState = ScreenSessionState.Idle(),
                captureState = CaptureSessionState(
                    cameraPermissionGranted = false,
                    audioPermissionGranted = false
                ),
                telemetryAvailableCount = 5,
                hasCameraFlashHardware = false,
                targetAccessibilityGestureEnabled = false,
                nowUtc = "2026-12-13T10:06:00Z"
            )
        )

        assertEquals(TargetPlatform.ANDROID, snapshotNoFlash.targetPlatform)
        assertEquals(20, snapshotNoFlash.capabilities.size)

        // Non-root Android never supports remote power sleep/shutdown or raw hardware mouse pointer
        assertEquals(
            MultiDeviceReadinessState.UNSUPPORTED,
            snapshotNoFlash.statusFor(SemanticCapabilityId.INPUT_POINTER)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.UNSUPPORTED,
            snapshotNoFlash.statusFor(SemanticCapabilityId.POWER_SLEEP)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.UNSUPPORTED,
            snapshotNoFlash.statusFor(SemanticCapabilityId.POWER_SHUTDOWN_CONFIRMED)?.state
        )

        // No flash hardware -> UNSUPPORTED
        assertEquals(
            MultiDeviceReadinessState.UNSUPPORTED,
            snapshotNoFlash.statusFor(SemanticCapabilityId.FLASHLIGHT_TOGGLE)?.state
        )

        // Android 14+ MediaProjection requires fresh per-session consent
        assertEquals(
            MultiDeviceReadinessState.FRESH_CONSENT_REQUIRED,
            snapshotNoFlash.statusFor(SemanticCapabilityId.SCREEN_VIEW)?.state
        )

        // Accessibility gesture & camera/audio permissions are explicitly gated
        assertEquals(
            MultiDeviceReadinessState.PERMISSION_REQUIRED,
            snapshotNoFlash.statusFor(SemanticCapabilityId.INPUT_GESTURE)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.PERMISSION_REQUIRED,
            snapshotNoFlash.statusFor(SemanticCapabilityId.CAMERA_PHOTO)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.PERMISSION_REQUIRED,
            snapshotNoFlash.statusFor(SemanticCapabilityId.AUDIO_CAPTURE)?.state
        )

        // Local telemetry & diagnostics are READY when sampled
        assertEquals(
            MultiDeviceReadinessState.READY,
            snapshotNoFlash.statusFor(SemanticCapabilityId.METRICS_READ)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.READY,
            snapshotNoFlash.statusFor(SemanticCapabilityId.DIAGNOSTICS_READ)?.state
        )
    }

    @Test
    fun universalGuardrailsEnforceRevocationStalenessAndLockWithoutMaskingUnsupported() {
        // 1. Trust revoked flips every non-UNSUPPORTED capability to REVOKED
        val revoked = coordinator.evaluate(
            targetPlatform = TargetPlatform.ANDROID,
            context = TargetEvaluationContext(
                setupStatus = SetupStatus.Revoked(revokedAtUtc = "2026-12-13T10:10:00Z"),
                telemetryAvailableCount = 8,
                trustRevoked = true
            )
        )
        assertTrue(revoked.isTrustRevoked)
        assertEquals(MultiDeviceConnectionState.TRUST_REVOKED, revoked.connectionState)
        assertEquals(
            MultiDeviceReadinessState.REVOKED,
            revoked.statusFor(SemanticCapabilityId.DIAGNOSTICS_READ)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.UNSUPPORTED,
            revoked.statusFor(SemanticCapabilityId.POWER_SHUTDOWN_CONFIRMED)?.state
        )
        assertEquals(0, revoked.readyCount)

        // 2. Stale snapshot (> 120s) marks every non-UNSUPPORTED capability STALE
        val stale = coordinator.evaluate(
            targetPlatform = TargetPlatform.WINDOWS,
            context = TargetEvaluationContext(
                snapshotAgeSeconds = 180L,
                maxFreshnessSeconds = 120L,
                telemetryAvailableCount = 4
            )
        )
        assertTrue(stale.isStale)
        assertEquals(
            MultiDeviceReadinessState.STALE,
            stale.statusFor(SemanticCapabilityId.DIAGNOSTICS_READ)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.UNSUPPORTED,
            stale.statusFor(SemanticCapabilityId.FLASHLIGHT_TOGGLE)?.state
        )

        // 3. Target locked marks lock-sensitive tools LOCKED while preserving non-lock-sensitive diagnostics
        val locked = coordinator.evaluate(
            targetPlatform = TargetPlatform.ANDROID,
            context = TargetEvaluationContext(
                telemetryAvailableCount = 6,
                targetLocked = true
            )
        )
        assertEquals(
            MultiDeviceReadinessState.LOCKED,
            locked.statusFor(SemanticCapabilityId.SCREEN_VIEW)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.LOCKED,
            locked.statusFor(SemanticCapabilityId.INPUT_GESTURE)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.LOCKED,
            locked.statusFor(SemanticCapabilityId.CAMERA_PHOTO)?.state
        )
        assertEquals(
            MultiDeviceReadinessState.READY,
            locked.statusFor(SemanticCapabilityId.DIAGNOSTICS_READ)?.state
        )
    }

    @Test
    fun negotiateIntersectionReturnsExactRequestedSubsetWithoutFalsePromotion() {
        val snapshot = coordinator.evaluate(
            targetPlatform = TargetPlatform.ANDROID,
            context = TargetEvaluationContext(
                telemetryAvailableCount = 4,
                hasCameraFlashHardware = true
            )
        )
        val requested = setOf(
            SemanticCapabilityId.SCREEN_VIEW,
            SemanticCapabilityId.POWER_SHUTDOWN_CONFIRMED,
            SemanticCapabilityId.DIAGNOSTICS_READ
        )
        val negotiated = snapshot.negotiateIntersection(requested)
        assertEquals(3, negotiated.size)
        assertEquals(requested, negotiated.map { it.capability }.toSet())

        val screen = negotiated.first { it.capability == SemanticCapabilityId.SCREEN_VIEW }
        val shutdown = negotiated.first { it.capability == SemanticCapabilityId.POWER_SHUTDOWN_CONFIRMED }
        val diag = negotiated.first { it.capability == SemanticCapabilityId.DIAGNOSTICS_READ }

        assertEquals(MultiDeviceReadinessState.FRESH_CONSENT_REQUIRED, screen.state)
        assertEquals(MultiDeviceReadinessState.UNSUPPORTED, shutdown.state)
        assertEquals(MultiDeviceReadinessState.READY, diag.state)
        assertNotNull(shutdown.unavailableReason)
        assertFalse(shutdown.isUsableNow)
        assertTrue(diag.isUsableNow)
    }
}
