package mark33.shared.protocol.pairing

import kotlinx.serialization.Serializable

/**
 * Shared protocol models for MARK 33 secure QR pairing.
 * These models are compiled into both Android (Kotlin) and Windows (via shared library or manual port).
 * Keep field names stable for wire compatibility.
 */
@Serializable
data class PairingOfferEnvelope(
    val protocolVersion: Int = 1,
    val project: String = "MARK 33",
    val app: String = "Coconut",
    val deviceId: String,
    val deviceModel: String,
    val fingerprintSha256: String,
    val verificationCode: String,
    val nonce: String,
    val issuedAtUtc: String,
    val expiresAtUtc: String,
    val publicKeySpkiB64: String? = null
)

@Serializable
data class PairingOffer(
    val protocolVersion: Int = 1,
    val deviceId: String,
    val verificationCode: String,
    val nonce: String,
    val fingerprintSha256: String,
    val issuedAtUtc: String,
    val expiresAtUtc: String,
    val ttlSeconds: Int,
    val qrPayloadJson: String
)

@Serializable
data class PairingChallenge(
    val requestId: String,
    val deviceId: String,
    val nonce: String,
    val issuedAtUtc: String
)

@Serializable
data class PairingConfirm(
    val requestId: String,
    val deviceId: String,
    val challengeNonce: String,
    val signature: String, // Base64-encoded signature over canonical challenge payload
    val verifiedAtUtc: String
)

@Serializable
data class PairingComplete(
    val protocolVersion: Int = 1,
    val sessionId: String,
    val deviceId: String,
    val peerDeviceId: String,
    val establishedAtUtc: String,
    val capabilities: List<String> = emptyList()
)

@Serializable
data class RevokeTrust(
    val deviceId: String,
    val revokedDeviceId: String,
    val revokedAtUtc: String,
    val signature: String // Signed by the revoking device's identity key
)

@Serializable
sealed interface PairingMessage {
    val messageType: String
}

@Serializable
data class PairingOfferMessage(
    override val messageType: String = "PairingOffer",
    val payload: PairingOffer
) : PairingMessage

@Serializable
data class PairingChallengeMessage(
    override val messageType: String = "PairingChallenge",
    val payload: PairingChallenge
) : PairingMessage

@Serializable
data class PairingConfirmMessage(
    override val messageType: String = "PairingConfirm",
    val payload: PairingConfirm
) : PairingMessage

@Serializable
data class PairingCompleteMessage(
    override val messageType: String = "PairingComplete",
    val payload: PairingComplete
) : PairingMessage

@Serializable
data class RevokeTrustMessage(
    override val messageType: String = "RevokeTrust",
    val payload: RevokeTrust
) : PairingMessage

@Serializable
data class PairingErrorMessage(
    override val messageType: String = "PairingError",
    val code: String,
    val userMessage: String,
    val diagnosticDetail: String?,
    val retryable: Boolean,
    val requiredAction: String?,
    val component: String,
    val timestampUtc: String,
    val correlationId: String
) : PairingMessage

/**
 * Trusted device record stored on each peer.
 */
@Serializable
data class TrustedDeviceRecord(
    val deviceId: String,
    val deviceModel: String,
    val fingerprintSha256: String,
    val platform: String, // "android" | "windows"
    val pairedAtUtc: String,
    val lastSeenAtUtc: String,
    val isRevoked: Boolean = false,
    val revokedAtUtc: String? = null,
    val capabilities: List<String> = emptyList()
)

/**
 * Pairing state machine states.
 */
sealed class PairingState {
    object Idle : PairingState()
    data class IdentityGenerated(val deviceIdentity: DeviceIdentitySummary) : PairingState()
    data class OfferActive(val offer: PairingOffer, val secondsRemaining: Int) : PairingState()
    data class ChallengeReceived(val challenge: PairingChallenge) : PairingState()
    data class ConfirmSent(val confirm: PairingConfirm) : PairingState()
    data class Completed(val sessionId: String, val peerRecord: TrustedDeviceRecord) : PairingState()
    data class Error(val error: PairingErrorMessage) : PairingState()
}

@Serializable
data class DeviceIdentitySummary(
    val alias: String,
    val deviceId: String,
    val algorithm: String,
    val fingerprintSha256: String,
    val shortFingerprint: String,
    val createdAtUtc: String
)

/**
 * Constants for pairing protocol.
 */
object PairingConstants {
    const val PROTOCOL_VERSION = 1
    const val PROJECT_IDENTITY = "MARK 33"
    const val APP_DISPLAY_NAME = "Coconut"
    const val COMPANION_NAME = "MARK 33 Companion"
    const val DEFAULT_OFFER_TTL_SECONDS = 120
    const val CHALLENGE_TTL_SECONDS = 30
    const val KEY_ALIAS = "mark33_coconut_device_identity_v1"
    const val KEY_ALGORITHM = "EC"
    const val KEY_SPEC = "secp256r1"
    const val SIGNATURE_ALGORITHM = "SHA256withECDSA"
    const val KEYSTORE_PROVIDER = "AndroidKeyStore"
}