package com.mark33.coconut.connection

import com.mark33.coconut.core.ProtocolContractInfo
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

enum class PreferredScreenTransport(val wireValue: String, val displayLabel: String) {
    USB_ADB("usb_adb", "USB / ADB"),
    WIRELESS_ADB("wireless_adb", "Wireless Debugging")
}

enum class ScreenCommandAction(
    val messageType: String,
    val capability: String,
    val displayLabel: String
) {
    OPEN_PHONE_SCREEN(
        messageType = "OpenPhoneScreen",
        capability = "screen.open",
        displayLabel = "Open Phone Screen"
    ),
    CLOSE_PHONE_SCREEN(
        messageType = "ClosePhoneScreen",
        capability = "screen.close",
        displayLabel = "Close Phone Screen"
    )
}

@Serializable
data class ScreenControlPayload(
    val messageType: String,
    val preferredEngine: String,
    val preferredTransport: String,
    val requestInputControl: Boolean,
    val referenceTag: String? = null
)

@Serializable
data class CanonicalEnvelopeSigningInput(
    val protocolVersion: Int,
    val requestId: String,
    val deviceId: String,
    val capability: String,
    val issuedAtUtc: String,
    val sequence: Long,
    val nonce: String,
    val payload: ScreenControlPayload
)

@Serializable
data class ProtocolEnvelopeV1(
    val protocolVersion: Int,
    val requestId: String,
    val deviceId: String,
    val capability: String,
    val issuedAtUtc: String,
    val sequence: Long,
    val nonce: String,
    val payload: ScreenControlPayload,
    val authentication: String
)

data class SignedScreenRequest(
    val action: ScreenCommandAction,
    val envelope: ProtocolEnvelopeV1,
    val prettyJson: String,
    val verifiedLocally: Boolean,
    val signatureAlgorithm: String = "ECDSA-SHA256"
)

class ProtocolV1EnvelopeSigner(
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

    suspend fun signScreenCommand(
        identity: DeviceIdentitySummary,
        action: ScreenCommandAction,
        preferredTransport: PreferredScreenTransport,
        referenceTag: String = ""
    ): SignedScreenRequest {
        val sequence = sequenceCounter.incrementAndGet()
        val nonceBytes = ByteArray(16).also { secureRandom.nextBytes(it) }
        val nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes)
        val issuedAt = nowProvider().toString()
        val requestId = uuidProvider()

        val payload = ScreenControlPayload(
            messageType = action.messageType,
            preferredEngine = ScreenEngineType.SCRCPY_WINDOWS.wireValue,
            preferredTransport = preferredTransport.wireValue,
            requestInputControl = action == ScreenCommandAction.OPEN_PHONE_SCREEN,
            referenceTag = referenceTag.trim().takeIf { it.isNotEmpty() }
        )

        val signingInput = CanonicalEnvelopeSigningInput(
            protocolVersion = ProtocolContractInfo.PROTOCOL_VERSION,
            requestId = requestId,
            deviceId = identity.deviceId,
            capability = action.capability,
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

        val envelope = ProtocolEnvelopeV1(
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

        return SignedScreenRequest(
            action = action,
            envelope = envelope,
            prettyJson = prettyJson.encodeToString(envelope),
            verifiedLocally = verified
        )
    }

    suspend fun verifyEnvelope(envelope: ProtocolEnvelopeV1): Boolean {
        if (envelope.protocolVersion != ProtocolContractInfo.PROTOCOL_VERSION) return false
        if (!envelope.authentication.startsWith("ecdsa-sha256:")) return false
        val rawB64 = envelope.authentication.removePrefix("ecdsa-sha256:")
        val signatureBytes = try {
            Base64.getUrlDecoder().decode(rawB64)
        } catch (_: IllegalArgumentException) {
            return false
        }

        val signingInput = CanonicalEnvelopeSigningInput(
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
