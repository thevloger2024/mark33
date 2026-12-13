package com.mark33.coconut.remotecontrol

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

@Serializable
data class PcControlPayload(
    val messageType: String,
    val dx: Int? = null,
    val dy: Int? = null,
    val button: String? = null,
    val buttonAction: String? = null,
    val scrollDeltaY: Int? = null,
    val text: String? = null,
    val mediaKey: String? = null,
    val powerAction: String? = null,
    val confirmedByOwner: Boolean? = null,
    val appId: String? = null,
    val macAddress: String? = null,
    val broadcastAddress: String? = null,
    val port: Int? = null,
    val referenceTag: String? = null
)

@Serializable
data class CanonicalPcControlSigningInput(
    val protocolVersion: Int,
    val requestId: String,
    val deviceId: String,
    val capability: String,
    val issuedAtUtc: String,
    val sequence: Long,
    val nonce: String,
    val payload: PcControlPayload
)

@Serializable
data class PcControlEnvelopeV1(
    val protocolVersion: Int,
    val requestId: String,
    val deviceId: String,
    val capability: String,
    val issuedAtUtc: String,
    val sequence: Long,
    val nonce: String,
    val payload: PcControlPayload,
    val authentication: String
)

data class SignedPcControlRequest(
    val action: PcControlAction,
    val envelope: PcControlEnvelopeV1,
    val prettyJson: String,
    val verifiedLocally: Boolean,
    val signatureAlgorithm: String = "ECDSA-SHA256"
)

/**
 * Signs and locally verifies MARK 33 Protocol v1 Phone -> Windows control envelopes
 * using the AndroidKeyStore EC P-256 identity key.
 */
class PcControlProtocolSigner(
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

    suspend fun signAction(
        identity: DeviceIdentitySummary,
        action: PcControlAction,
        referenceTag: String = ""
    ): SignedPcControlRequest {
        val payload = buildValidatedPayload(action, referenceTag)
        val sequence = sequenceCounter.incrementAndGet()
        val nonceBytes = ByteArray(16).also { secureRandom.nextBytes(it) }
        val nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes)
        val issuedAt = nowProvider().toString()
        val requestId = uuidProvider()

        val signingInput = CanonicalPcControlSigningInput(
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

        val envelope = PcControlEnvelopeV1(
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

        return SignedPcControlRequest(
            action = action,
            envelope = envelope,
            prettyJson = prettyJson.encodeToString(envelope),
            verifiedLocally = verified
        )
    }

    suspend fun verifyEnvelope(envelope: PcControlEnvelopeV1): Boolean {
        if (envelope.protocolVersion != ProtocolContractInfo.PROTOCOL_VERSION) return false
        if (!envelope.authentication.startsWith("ecdsa-sha256:")) return false
        val rawB64 = envelope.authentication.removePrefix("ecdsa-sha256:")
        val signatureBytes = try {
            Base64.getUrlDecoder().decode(rawB64)
        } catch (_: IllegalArgumentException) {
            return false
        }

        val signingInput = CanonicalPcControlSigningInput(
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

    private fun buildValidatedPayload(action: PcControlAction, referenceTag: String): PcControlPayload {
        val cleanTag = referenceTag.trim().take(64).takeIf { it.isNotEmpty() }
        return when (action) {
            is PcControlAction.PointerMove -> PcControlPayload(
                messageType = action.messageType,
                dx = action.dx.coerceIn(-MAX_POINTER_DELTA, MAX_POINTER_DELTA),
                dy = action.dy.coerceIn(-MAX_POINTER_DELTA, MAX_POINTER_DELTA),
                referenceTag = cleanTag
            )

            is PcControlAction.PointerButton -> PcControlPayload(
                messageType = action.messageType,
                button = action.button.wireValue,
                buttonAction = action.buttonAction,
                referenceTag = cleanTag
            )

            is PcControlAction.Scroll -> PcControlPayload(
                messageType = action.messageType,
                scrollDeltaY = action.deltaY.coerceIn(-MAX_SCROLL_DELTA, MAX_SCROLL_DELTA),
                referenceTag = cleanTag
            )

            is PcControlAction.TextInput -> {
                val trimmed = action.text
                require(trimmed.isNotEmpty()) { "Text input cannot be empty." }
                require(trimmed.length <= MAX_TEXT_LENGTH) { "Text input exceeds $MAX_TEXT_LENGTH characters." }
                PcControlPayload(
                    messageType = action.messageType,
                    text = trimmed,
                    referenceTag = cleanTag
                )
            }

            is PcControlAction.MediaKey -> PcControlPayload(
                messageType = action.messageType,
                mediaKey = action.key.wireValue,
                referenceTag = cleanTag
            )

            is PcControlAction.LockLaptop -> PcControlPayload(
                messageType = action.messageType,
                referenceTag = cleanTag
            )

            is PcControlAction.ConfirmedPowerAction -> {
                require(action.confirmedByOwner) { "ConfirmedPowerAction requires explicit owner confirmation." }
                PcControlPayload(
                    messageType = action.messageType,
                    powerAction = action.powerAction.wireValue,
                    confirmedByOwner = true,
                    referenceTag = cleanTag
                )
            }

            is PcControlAction.LaunchAllowedApp -> {
                val check = AllowlistValidator.validate(action.appId, "placeholder")
                require(check is AllowlistValidationResult.Valid) {
                    (check as AllowlistValidationResult.Invalid).reason
                }
                PcControlPayload(
                    messageType = action.messageType,
                    appId = check.normalizedAppId,
                    referenceTag = cleanTag
                )
            }

            is PcControlAction.WakeLaptop -> {
                val normalizedMac = WakeOnLanMagicPacket.normalizeMac(action.macAddress)
                    ?: throw IllegalArgumentException("Invalid MAC address for WakeLaptop.")
                require(WakeOnLanMagicPacket.isAllowedLocalBroadcastTarget(action.broadcastAddress)) {
                    "Wake target IP must be a local private IPv4 or 255.255.255.255 broadcast address."
                }
                require(WakeOnLanMagicPacket.isAllowedPort(action.port)) {
                    "Wake-on-LAN port must be 9 or 7."
                }
                PcControlPayload(
                    messageType = action.messageType,
                    macAddress = normalizedMac,
                    broadcastAddress = action.broadcastAddress.trim(),
                    port = action.port,
                    referenceTag = cleanTag
                )
            }
        }
    }

    companion object {
        const val MAX_TEXT_LENGTH = 512
        const val MAX_POINTER_DELTA = 250
        const val MAX_SCROLL_DELTA = 120
    }
}
