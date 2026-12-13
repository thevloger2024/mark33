package com.mark33.coconut.files

import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.dashboard.DeviceTelemetrySnapshot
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

@Serializable
data class FileOrTelemetryPayload(
    val messageType: String,
    // DeviceSnapshot telemetry fields (populated when available)
    val deviceModel: String? = null,
    val androidVersion: String? = null,
    val batteryPercent: Int? = null,
    val batteryCharging: Boolean? = null,
    val storageFreeBytes: Long? = null,
    val storageTotalBytes: Long? = null,
    val memoryFreeBytes: Long? = null,
    val memoryTotalBytes: Long? = null,
    val thermalStatus: String? = null,
    val networkTransport: String? = null,
    val networkDownKbps: Int? = null,
    val networkUpKbps: Int? = null,
    val signalRssiDbm: Int? = null,
    val signalQuality: String? = null,
    val trafficRxBytesPerSec: Long? = null,
    val trafficTxBytesPerSec: Long? = null,
    val brightnessPercent: Int? = null,
    val availableSensorCount: Int? = null,
    // Files & Transfer fields
    val folderLabel: String? = null,
    val entryCount: Int? = null,
    val fileName: String? = null,
    val mimeType: String? = null,
    val sizeBytes: Long? = null,
    val chunkSizeBytes: Int? = null,
    val totalChunks: Int? = null,
    val sha256Hex: String? = null,
    val confirmedByOwner: Boolean? = null,
    val deletedLocally: Boolean? = null,
    val referenceTag: String? = null
)

@Serializable
data class CanonicalFileOrTelemetrySigningInput(
    val protocolVersion: Int,
    val requestId: String,
    val deviceId: String,
    val capability: String,
    val issuedAtUtc: String,
    val sequence: Long,
    val nonce: String,
    val payload: FileOrTelemetryPayload
)

@Serializable
data class FileOrTelemetryEnvelopeV1(
    val protocolVersion: Int,
    val requestId: String,
    val deviceId: String,
    val capability: String,
    val issuedAtUtc: String,
    val sequence: Long,
    val nonce: String,
    val payload: FileOrTelemetryPayload,
    val authentication: String
)

data class SignedFileOrTelemetryEnvelope(
    val messageType: String,
    val capability: String,
    val envelope: FileOrTelemetryEnvelopeV1,
    val prettyJson: String,
    val verifiedLocally: Boolean,
    val signatureAlgorithm: String = "ECDSA-SHA256"
)

/**
 * Signs and locally verifies MARK 33 Protocol v1 DeviceSnapshot and Files & Transfer envelopes
 * using the AndroidKeyStore EC P-256 identity key.
 */
class FileAndTelemetryProtocolSigner(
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

    suspend fun signDeviceSnapshot(
        identity: DeviceIdentitySummary,
        telemetry: DeviceTelemetrySnapshot,
        referenceTag: String = ""
    ): SignedFileOrTelemetryEnvelope {
        val battery = (telemetry.battery as? MetricReading.Available)?.value
        val storage = (telemetry.storage as? MetricReading.Available)?.value
        val memory = (telemetry.memory as? MetricReading.Available)?.value
        val thermal = (telemetry.thermal as? MetricReading.Available)?.value
        val network = (telemetry.network as? MetricReading.Available)?.value
        val signal = (telemetry.signal as? MetricReading.Available)?.value
        val traffic = (telemetry.traffic as? MetricReading.Available)?.value
        val brightness = (telemetry.brightness as? MetricReading.Available)?.value

        val payload = FileOrTelemetryPayload(
            messageType = "DeviceSnapshot",
            deviceModel = telemetry.deviceModel.ifBlank { null },
            androidVersion = telemetry.androidVersionLabel.ifBlank { null },
            batteryPercent = battery?.levelPercent,
            batteryCharging = battery?.isCharging,
            storageFreeBytes = storage?.availableBytes,
            storageTotalBytes = storage?.totalBytes,
            memoryFreeBytes = memory?.availableBytes,
            memoryTotalBytes = memory?.totalBytes,
            thermalStatus = thermal?.statusLabel,
            networkTransport = network?.transportLabel,
            networkDownKbps = network?.downstreamKbps,
            networkUpKbps = network?.upstreamKbps,
            signalRssiDbm = signal?.rssiDbm,
            signalQuality = signal?.qualityLabel,
            trafficRxBytesPerSec = traffic?.rxBytesPerSec,
            trafficTxBytesPerSec = traffic?.txBytesPerSec,
            brightnessPercent = brightness?.percent,
            availableSensorCount = telemetry.allReadings().count { it is MetricReading.Available },
            referenceTag = referenceTag.trim().take(64).takeIf { it.isNotEmpty() }
        )

        return signEnvelope(
            identity = identity,
            capability = "phone.telemetry.snapshot",
            payload = payload
        )
    }

    suspend fun signBrowseRequest(
        identity: DeviceIdentitySummary,
        folderLabel: String,
        entryCount: Int,
        referenceTag: String = ""
    ): SignedFileOrTelemetryEnvelope {
        val cleanLabel = folderLabel.trim().take(128)
        require(cleanLabel.isNotEmpty()) { "Folder label cannot be empty." }
        require(entryCount >= 0) { "Entry count cannot be negative." }

        return signEnvelope(
            identity = identity,
            capability = "files.browse",
            payload = FileOrTelemetryPayload(
                messageType = "BrowseRequest",
                folderLabel = cleanLabel,
                entryCount = entryCount,
                referenceTag = referenceTag.trim().take(64).takeIf { it.isNotEmpty() }
            )
        )
    }

    suspend fun signTransferOffer(
        identity: DeviceIdentitySummary,
        fileName: String,
        mimeType: String,
        sizeBytes: Long,
        checksum: FileChecksumResult,
        referenceTag: String = ""
    ): SignedFileOrTelemetryEnvelope {
        val cleanName = fileName.trim().take(255)
        require(cleanName.isNotEmpty()) { "File name cannot be empty." }
        require(sizeBytes >= 0L) { "File size cannot be negative." }
        require(SHA256_REGEX.matches(checksum.sha256Hex)) { "SHA-256 checksum must be 64 hex characters." }

        return signEnvelope(
            identity = identity,
            capability = "files.transfer.offer",
            payload = FileOrTelemetryPayload(
                messageType = "TransferOffer",
                fileName = cleanName,
                mimeType = mimeType.ifBlank { "application/octet-stream" },
                sizeBytes = sizeBytes,
                chunkSizeBytes = checksum.chunkSizeBytes,
                totalChunks = checksum.totalChunks,
                sha256Hex = checksum.sha256Hex.lowercase(),
                referenceTag = referenceTag.trim().take(64).takeIf { it.isNotEmpty() }
            )
        )
    }

    suspend fun signDeleteRequest(
        identity: DeviceIdentitySummary,
        fileName: String,
        sizeBytes: Long,
        referenceTag: String = ""
    ): SignedFileOrTelemetryEnvelope {
        val cleanName = fileName.trim().take(255)
        require(cleanName.isNotEmpty()) { "File name cannot be empty." }
        require(sizeBytes >= 0L) { "File size cannot be negative." }

        return signEnvelope(
            identity = identity,
            capability = "files.delete.request",
            payload = FileOrTelemetryPayload(
                messageType = "DeleteRequest",
                fileName = cleanName,
                sizeBytes = sizeBytes,
                referenceTag = referenceTag.trim().take(64).takeIf { it.isNotEmpty() }
            )
        )
    }

    suspend fun signDeleteConfirmation(
        identity: DeviceIdentitySummary,
        fileName: String,
        sizeBytes: Long,
        confirmedByOwner: Boolean,
        deletedLocally: Boolean,
        referenceTag: String = ""
    ): SignedFileOrTelemetryEnvelope {
        val cleanName = fileName.trim().take(255)
        require(cleanName.isNotEmpty()) { "File name cannot be empty." }
        require(confirmedByOwner) { "DeleteConfirmation requires explicit owner confirmation." }
        require(sizeBytes >= 0L) { "File size cannot be negative." }

        return signEnvelope(
            identity = identity,
            capability = "files.delete.confirm",
            payload = FileOrTelemetryPayload(
                messageType = "DeleteConfirmation",
                fileName = cleanName,
                sizeBytes = sizeBytes,
                confirmedByOwner = true,
                deletedLocally = deletedLocally,
                referenceTag = referenceTag.trim().take(64).takeIf { it.isNotEmpty() }
            )
        )
    }

    suspend fun verifyEnvelope(envelope: FileOrTelemetryEnvelopeV1): Boolean {
        if (envelope.protocolVersion != ProtocolContractInfo.PROTOCOL_VERSION) return false
        if (!envelope.authentication.startsWith("ecdsa-sha256:")) return false
        val rawB64 = envelope.authentication.removePrefix("ecdsa-sha256:")
        val signatureBytes = try {
            Base64.getUrlDecoder().decode(rawB64)
        } catch (_: IllegalArgumentException) {
            return false
        }

        val signingInput = CanonicalFileOrTelemetrySigningInput(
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
        payload: FileOrTelemetryPayload
    ): SignedFileOrTelemetryEnvelope {
        val sequence = sequenceCounter.incrementAndGet()
        val nonceBytes = ByteArray(16).also { secureRandom.nextBytes(it) }
        val nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes)
        val issuedAt = nowProvider().toString()
        val requestId = uuidProvider()

        val signingInput = CanonicalFileOrTelemetrySigningInput(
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

        val envelope = FileOrTelemetryEnvelopeV1(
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

        return SignedFileOrTelemetryEnvelope(
            messageType = payload.messageType,
            capability = capability,
            envelope = envelope,
            prettyJson = prettyJson.encodeToString(envelope),
            verifiedLocally = verified
        )
    }

    companion object {
        private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")
    }
}
