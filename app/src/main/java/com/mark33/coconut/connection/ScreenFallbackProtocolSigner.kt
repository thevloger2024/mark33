package com.mark33.coconut.connection

import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.dashboard.MetricReading
import com.mark33.coconut.pairing.DeviceIdentityStore
import com.mark33.coconut.pairing.DeviceIdentitySummary
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

enum class FallbackEnvelopeKind(
    val messageType: String,
    val capability: String,
    val displayLabel: String
) {
    SCREEN_SESSION_STATUS(
        messageType = "ScreenSessionStatus",
        capability = "screen.status",
        displayLabel = "ScreenSessionStatus"
    ),
    ENGINE_HEALTH(
        messageType = "EngineHealth",
        capability = "screen.engine.health",
        displayLabel = "EngineHealth"
    ),
    ENGINE_FAILURE(
        messageType = "EngineFailure",
        capability = "screen.engine.failure",
        displayLabel = "EngineFailure"
    )
}

@Serializable
data class ScreenFallbackPayload(
    val messageType: String,
    val activeEngine: String,
    val sessionPhase: String,
    val supportsLiveVideo: Boolean,
    val supportsRemoteInput: Boolean,
    val supportsClipboard: Boolean,
    val parityLabel: String,
    val isLiveMirrorActive: Boolean,
    val isDegradedMode: Boolean,
    val requiresFreshConsent: Boolean,
    val isPreviewOnly: Boolean,
    val captureWidth: Int? = null,
    val captureHeight: Int? = null,
    val frameCount: Long? = null,
    val sampledFps: Double? = null,
    val developerOptionsEnabled: Boolean? = null,
    val usbDebuggingEnabled: Boolean? = null,
    val usbCableConnected: Boolean? = null,
    val wifiTransportActive: Boolean? = null,
    val failureCode: String? = null,
    val failureSummary: String? = null,
    val referenceTag: String? = null
)

@Serializable
data class CanonicalFallbackSigningInput(
    val protocolVersion: Int,
    val requestId: String,
    val deviceId: String,
    val capability: String,
    val issuedAtUtc: String,
    val sequence: Long,
    val nonce: String,
    val payload: ScreenFallbackPayload
)

@Serializable
data class ProtocolFallbackEnvelopeV1(
    val protocolVersion: Int,
    val requestId: String,
    val deviceId: String,
    val capability: String,
    val issuedAtUtc: String,
    val sequence: Long,
    val nonce: String,
    val payload: ScreenFallbackPayload,
    val authentication: String
)

data class SignedScreenFallbackEnvelope(
    val kind: FallbackEnvelopeKind,
    val envelope: ProtocolFallbackEnvelopeV1,
    val prettyJson: String,
    val verifiedLocally: Boolean,
    val signatureAlgorithm: String = "ECDSA-SHA256"
)

/**
 * Signs MARK 33 Protocol v1 fallback status, engine health, and engine failure envelopes
 * using AndroidKeyStore ECDSA-SHA256.
 */
class ScreenFallbackProtocolSigner(
    private val identityStore: DeviceIdentityStore,
    private val secureRandom: SecureRandom = SecureRandom(),
    private val nowProvider: () -> Instant = { Instant.now() },
    private val uuidProvider: () -> String = { UUID.randomUUID().toString() }
) {
    private val sequenceCounter = AtomicLong(0L)
    private val canonicalJson = Json { encodeDefaults = true }
    private val prettyJson = Json {
        encodeDefaults = true
        prettyPrint = true
    }

    suspend fun signFallbackEnvelope(
        identity: DeviceIdentitySummary,
        kind: FallbackEnvelopeKind,
        sessionState: ScreenSessionState,
        debuggingReadiness: DebuggingReadinessSnapshot,
        referenceTag: String = ""
    ): SignedScreenFallbackEnvelope {
        val sequence = sequenceCounter.incrementAndGet()
        val nonceBytes = ByteArray(16).also { secureRandom.nextBytes(it) }
        val nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes)
        val issuedAt = nowProvider().toString()
        val requestId = uuidProvider()

        val engine = sessionState.activeEngine
        val activeProjection = sessionState as? ScreenSessionState.MediaProjectionActive
        val engineFailure = sessionState as? ScreenSessionState.EngineFailure
        val previewFlag = when (sessionState) {
            is ScreenSessionState.EngineFailure -> sessionState.isPreviewOnly
            is ScreenSessionState.FallbackConsentRequired -> sessionState.isPreviewOnly
            is ScreenSessionState.DegradedRecovery -> sessionState.isPreviewOnly
            else -> false
        }

        val failureCode = when (sessionState) {
            is ScreenSessionState.EngineFailure -> sessionState.error.code
            is ScreenSessionState.FallbackConsentRequired -> "FALLBACK_CONSENT_REQUIRED"
            is ScreenSessionState.MediaProjectionRevoked ->
                if (sessionState.revokedBySystem) "PROJECTION_REVOKED_BY_OS" else "PROJECTION_STOPPED_BY_USER"
            is ScreenSessionState.DegradedRecovery -> "DEGRADED_ADB_RECOVERY"
            else -> if (kind == FallbackEnvelopeKind.ENGINE_FAILURE) "COMPANION_OFFLINE" else null
        }

        val failureSummary = when (sessionState) {
            is ScreenSessionState.EngineFailure -> sessionState.error.userMessage
            is ScreenSessionState.FallbackConsentRequired -> sessionState.reason
            is ScreenSessionState.MediaProjectionRevoked -> sessionState.reason
            is ScreenSessionState.DegradedRecovery -> sessionState.reason
            is ScreenSessionState.AwaitingCompanionDispatch -> sessionState.reason
            else -> if (kind == FallbackEnvelopeKind.ENGINE_FAILURE) {
                "Windows MARK 33 Companion is disconnected; primary scrcpy stream unavailable."
            } else {
                null
            }
        }

        val payload = ScreenFallbackPayload(
            messageType = kind.messageType,
            activeEngine = engine.wireValue,
            sessionPhase = sessionState.phaseWireValue,
            supportsLiveVideo = engine.supportsLiveVideo,
            supportsRemoteInput = engine.supportsRemoteInput,
            supportsClipboard = engine.supportsClipboard,
            parityLabel = engine.parityBadgeLabel,
            isLiveMirrorActive = sessionState.isLiveMirrorActive,
            isDegradedMode = sessionState.isDegradedMode,
            requiresFreshConsent = sessionState.requiresFreshConsent,
            isPreviewOnly = previewFlag,
            captureWidth = activeProjection?.width,
            captureHeight = activeProjection?.height,
            frameCount = activeProjection?.frameCount,
            sampledFps = activeProjection?.sampledFps,
            developerOptionsEnabled = (debuggingReadiness.developerOptionsEnabled as? MetricReading.Available)?.value,
            usbDebuggingEnabled = (debuggingReadiness.usbDebuggingEnabled as? MetricReading.Available)?.value,
            usbCableConnected = (debuggingReadiness.usbCableConnected as? MetricReading.Available)?.value,
            wifiTransportActive = (debuggingReadiness.wifiTransportActive as? MetricReading.Available)?.value,
            failureCode = failureCode,
            failureSummary = failureSummary,
            referenceTag = referenceTag.trim().takeIf { it.isNotEmpty() }
        )

        val signingInput = CanonicalFallbackSigningInput(
            protocolVersion = ProtocolContractInfo.PROTOCOL_VERSION,
            requestId = requestId,
            deviceId = identity.deviceId,
            capability = kind.capability,
            issuedAtUtc = issuedAt,
            sequence = sequence,
            nonce = nonce,
            payload = payload
        )

        val canonicalBytes = canonicalJson
            .encodeToString(signingInput)
            .toByteArray(StandardCharsets.UTF_8)

        val signatureBytes = identityStore.signPayload(canonicalBytes)
        val verified = identityStore.verifySignature(canonicalBytes, signatureBytes)
        val signatureB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(signatureBytes)

        val envelope = ProtocolFallbackEnvelopeV1(
            protocolVersion = signingInput.protocolVersion,
            requestId = signingInput.requestId,
            deviceId = signingInput.deviceId,
            capability = signingInput.capability,
            issuedAtUtc = signingInput.issuedAtUtc,
            sequence = signingInput.sequence,
            nonce = signingInput.nonce,
            payload = signingInput.payload,
            authentication = "ecdsa-sha256:$signatureB64"
        )

        return SignedScreenFallbackEnvelope(
            kind = kind,
            envelope = envelope,
            prettyJson = prettyJson.encodeToString(envelope),
            verifiedLocally = verified
        )
    }

    suspend fun verifyEnvelope(envelope: ProtocolFallbackEnvelopeV1): Boolean {
        if (envelope.protocolVersion != ProtocolContractInfo.PROTOCOL_VERSION) return false
        if (!envelope.authentication.startsWith("ecdsa-sha256:")) return false
        val rawB64 = envelope.authentication.removePrefix("ecdsa-sha256:")
        val signatureBytes = try {
            Base64.getUrlDecoder().decode(rawB64)
        } catch (_: IllegalArgumentException) {
            return false
        }

        val signingInput = CanonicalFallbackSigningInput(
            protocolVersion = envelope.protocolVersion,
            requestId = envelope.requestId,
            deviceId = envelope.deviceId,
            capability = envelope.capability,
            issuedAtUtc = envelope.issuedAtUtc,
            sequence = envelope.sequence,
            nonce = envelope.nonce,
            payload = envelope.payload
        )
        val canonicalBytes = canonicalJson
            .encodeToString(signingInput)
            .toByteArray(StandardCharsets.UTF_8)

        return identityStore.verifySignature(canonicalBytes, signatureBytes)
    }
}
