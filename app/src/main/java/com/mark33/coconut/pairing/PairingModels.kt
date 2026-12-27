package com.mark33.coconut.pairing

import com.mark33.coconut.core.Mark33Error
import kotlinx.serialization.Serializable

data class DeviceIdentitySummary(
    val alias: String,
    val deviceId: String,
    val algorithm: String,
    val fingerprintSha256: String,
    val shortFingerprint: String,
    val createdAtUtc: String
)

@Serializable
data class PairingOfferEnvelope(
    val protocolVersion: Int,
    val project: String,
    val app: String,
    val deviceId: String,
    val deviceModel: String,
    val fingerprintSha256: String,
    val verificationCode: String,
    val nonce: String,
    val issuedAtUtc: String,
    val expiresAtUtc: String,
    val publicKeySpkiB64: String? = null
)

data class PairingOffer(
    val protocolVersion: Int,
    val deviceId: String,
    val verificationCode: String,
    val nonce: String,
    val fingerprintSha256: String,
    val issuedAtUtc: String,
    val expiresAtUtc: String,
    val ttlSeconds: Int,
    val qrPayloadJson: String
)

sealed interface SetupStatus {
    val label: String
    val isPaired: Boolean
        get() = false

    data object NotPaired : SetupStatus {
        override val label: String = "Not Paired"
    }

    data class IdentityReadyAwaitingPeer(
        val identity: DeviceIdentitySummary
    ) : SetupStatus {
        override val label: String = "Identity Ready · Not Paired"
    }

    data class PairingOfferActive(
        val identity: DeviceIdentitySummary,
        val offer: PairingOffer,
        val secondsRemaining: Int
    ) : SetupStatus {
        override val label: String = "Awaiting Windows Peer"
    }

    data class OfferExpired(
        val identity: DeviceIdentitySummary,
        val expiredAtUtc: String
    ) : SetupStatus {
        override val label: String = "Pairing Code Expired"
    }

    data class Revoked(
        val revokedAtUtc: String
    ) : SetupStatus {
        override val label: String = "Identity Revoked"
    }

    data class Error(
        val error: Mark33Error
    ) : SetupStatus {
        override val label: String = "Identity Error"
    }
}
