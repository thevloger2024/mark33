package com.mark33.coconut.pairing

import kotlinx.serialization.Serializable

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
    val signature: String,
    val verifiedAtUtc: String
)

data class SignedPairingResponse(
    val confirm: PairingConfirm,
    val payloadJson: String,
    val qrMatrix: QrMatrix
)
