package com.mark33.coconut.media

import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.files.FileChecksumResult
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

@Serializable
data class CapturePayload(
    val messageType: String,
    val sessionPhase: String? = null,
    val lensFacing: String? = null,
    val torchEnabled: Boolean? = null,
    val withAudio: Boolean? = null,
    val foregroundOnly: Boolean? = null,
    val mediaKind: String? = null,
    val fileName: String? = null,
    val mimeType: String? = null,
    val sizeBytes: Long? = null,
    val durationMs: Long? = null,
    val chunkSizeBytes: Int? = null,
    val totalChunks: Int? = null,
    val sha256Hex: String? = null,
    val reason: String? = null,
    val referenceTag: String? = null
)

@Serializable
data class CanonicalCaptureSigningInput(
    val protocolVersion: Int,
    val requestId: String,
    val deviceId: String,
    val capability: String,
    val issuedAtUtc: String,
    val sequence: Long,
    val nonce: String,
    val payload: CapturePayload
)

@Serializable
data class CaptureEnvelopeV1(
    val protocolVersion: Int,
    val requestId: String,
    val deviceId: String,
    val capability: String,
    val issuedAtUtc: String,
    val sequence: Long,
    val nonce: String,
    val payload: CapturePayload,
    val authentication: String
)

data class SignedCaptureEnvelope(
    val messageType: String,
    val capability: String,
    val envelope: CaptureEnvelopeV1,
    val prettyJson: String,
    val verifiedLocally: Boolean,
    val signatureAlgorithm: String = "ECDSA-SHA256"
)

/**
 * Signs and locally verifies all 8 MARK 33 Protocol v1 Phase 6 Capture message families:
 * RequestCameraSession, CameraSessionState, CapturePhoto, StartVideo, StopVideo,
 * StartAudio, StopAudio, and MediaReady.
 */
class CaptureProtocolSigner(
    private val identityStore: DeviceIdentityStore,
    private val secureRandom: SecureRandom = SecureRandom(),
    private val nowProvider: () -> Instant = { Instant.now() },
    private val uuidProvider: () -> String = { UUID.randomUUID().toString() }
) {
    private val sequenceCounter = AtomicLong(0L)
    private val canonicalJson = Json { encodeDefaults = false }
    private val prettyJson = Json {
        encodeDefaults = false
        prettyPrint = true
    }

    suspend fun signRequestCameraSession(
        identity: DeviceIdentitySummary,
        lensFacing: CameraLensFacing,
        referenceTag: String = ""
    ): SignedCaptureEnvelope = signEnvelope(
        identity = identity,
        capability = "capture.camera.request",
        payload = CapturePayload(
            messageType = "RequestCameraSession",
            lensFacing = lensFacing.wireValue,
            foregroundOnly = true,
            referenceTag = cleanTag(referenceTag)
        )
    )

    suspend fun signCameraSessionState(
        identity: DeviceIdentitySummary,
        phase: CaptureSessionPhase,
        lensFacing: CameraLensFacing,
        torchEnabled: Boolean,
        reason: String? = null,
        referenceTag: String = ""
    ): SignedCaptureEnvelope = signEnvelope(
        identity = identity,
        capability = "capture.camera.state",
        payload = CapturePayload(
            messageType = "CameraSessionState",
            sessionPhase = phase.name,
            lensFacing = lensFacing.wireValue,
            torchEnabled = torchEnabled,
            foregroundOnly = true,
            reason = reason?.take(160),
            referenceTag = cleanTag(referenceTag)
        )
    )

    suspend fun signCapturePhoto(
        identity: DeviceIdentitySummary,
        lensFacing: CameraLensFacing,
        torchEnabled: Boolean,
        referenceTag: String = ""
    ): SignedCaptureEnvelope = signEnvelope(
        identity = identity,
        capability = "capture.photo",
        payload = CapturePayload(
            messageType = "CapturePhoto",
            lensFacing = lensFacing.wireValue,
            torchEnabled = torchEnabled,
            foregroundOnly = true,
            referenceTag = cleanTag(referenceTag)
        )
    )

    suspend fun signStartVideo(
        identity: DeviceIdentitySummary,
        lensFacing: CameraLensFacing,
        withAudio: Boolean,
        referenceTag: String = ""
    ): SignedCaptureEnvelope = signEnvelope(
        identity = identity,
        capability = "capture.video.start",
        payload = CapturePayload(
            messageType = "StartVideo",
            lensFacing = lensFacing.wireValue,
            withAudio = withAudio,
            foregroundOnly = true,
            referenceTag = cleanTag(referenceTag)
        )
    )

    suspend fun signStopVideo(
        identity: DeviceIdentitySummary,
        durationMs: Long?,
        referenceTag: String = ""
    ): SignedCaptureEnvelope = signEnvelope(
        identity = identity,
        capability = "capture.video.stop",
        payload = CapturePayload(
            messageType = "StopVideo",
            durationMs = durationMs?.coerceAtLeast(0L),
            foregroundOnly = true,
            referenceTag = cleanTag(referenceTag)
        )
    )

    suspend fun signStartAudio(
        identity: DeviceIdentitySummary,
        referenceTag: String = ""
    ): SignedCaptureEnvelope = signEnvelope(
        identity = identity,
        capability = "capture.audio.start",
        payload = CapturePayload(
            messageType = "StartAudio",
            foregroundOnly = true,
            referenceTag = cleanTag(referenceTag)
        )
    )

    suspend fun signStopAudio(
        identity: DeviceIdentitySummary,
        durationMs: Long?,
        referenceTag: String = ""
    ): SignedCaptureEnvelope = signEnvelope(
        identity = identity,
        capability = "capture.audio.stop",
        payload = CapturePayload(
            messageType = "StopAudio",
            durationMs = durationMs?.coerceAtLeast(0L),
            foregroundOnly = true,
            referenceTag = cleanTag(referenceTag)
        )
    )

    suspend fun signMediaReady(
        identity: DeviceIdentitySummary,
        mediaKind: CaptureMode,
        fileName: String,
        mimeType: String,
        sizeBytes: Long,
        durationMs: Long?,
        checksum: FileChecksumResult,
        referenceTag: String = ""
    ): SignedCaptureEnvelope {
        val cleanName = fileName.trim().take(255)
        require(cleanName.isNotEmpty()) { "Media fileName cannot be empty." }
        require(sizeBytes > 0L) { "Media file size must be greater than zero." }
        require(SHA256_REGEX.matches(checksum.sha256Hex)) { "SHA-256 digest must be 64 hex characters." }

        return signEnvelope(
            identity = identity,
            capability = "capture.media.ready",
            payload = CapturePayload(
                messageType = "MediaReady",
                mediaKind = mediaKind.wireValue,
                fileName = cleanName,
                mimeType = mimeType.ifBlank { mediaKind.mimeType },
                sizeBytes = sizeBytes,
                durationMs = durationMs?.coerceAtLeast(0L),
                chunkSizeBytes = checksum.chunkSizeBytes,
                totalChunks = checksum.totalChunks,
                sha256Hex = checksum.sha256Hex.lowercase(),
                foregroundOnly = true,
                referenceTag = cleanTag(referenceTag)
            )
        )
    }

    suspend fun verifyEnvelope(envelope: CaptureEnvelopeV1): Boolean {
        if (envelope.protocolVersion != ProtocolContractInfo.PROTOCOL_VERSION) return false
        if (!envelope.authentication.startsWith("ecdsa-sha256:")) return false
        val rawB64 = envelope.authentication.removePrefix("ecdsa-sha256:")
        val signatureBytes = try {
            Base64.getUrlDecoder().decode(rawB64)
        } catch (_: IllegalArgumentException) {
            return false
        }

        val signingInput = CanonicalCaptureSigningInput(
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

    private suspend fun signEnvelope(
        identity: DeviceIdentitySummary,
        capability: String,
        payload: CapturePayload
    ): SignedCaptureEnvelope {
        val sequence = sequenceCounter.incrementAndGet()
        val nonceBytes = ByteArray(16).also { secureRandom.nextBytes(it) }
        val nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes)
        val issuedAt = nowProvider().toString()
        val requestId = uuidProvider()

        val signingInput = CanonicalCaptureSigningInput(
            protocolVersion = ProtocolContractInfo.PROTOCOL_VERSION,
            requestId = requestId,
            deviceId = identity.deviceId,
            capability = capability,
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

        val envelope = CaptureEnvelopeV1(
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

        return SignedCaptureEnvelope(
            messageType = payload.messageType,
            capability = capability,
            envelope = envelope,
            prettyJson = prettyJson.encodeToString(envelope),
            verifiedLocally = verified
        )
    }

    private fun cleanTag(referenceTag: String): String? =
        referenceTag.trim().take(64).takeIf { it.isNotEmpty() }

    companion object {
        private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")
    }
}
