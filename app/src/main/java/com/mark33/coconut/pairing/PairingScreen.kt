package com.mark33.coconut.pairing

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.core.content.ContextCompat
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mark33.coconut.R
import com.mark33.coconut.app.CoconutUiState
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.PairingQrCanvas
import com.mark33.coconut.app.ui.components.SectionHeader
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.CoconutTextStyles
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors
import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.pairing.PairingChallenge
import com.mark33.coconut.pairing.PairingChallengeValidator
import com.mark33.coconut.pairing.PairingChallengeValidationResult

@Composable
fun PairingScreen(
    uiState: CoconutUiState,
    onGenerateIdentity: () -> Unit,
    onStartPairingOffer: () -> Unit,
    onCancelPairingOffer: () -> Unit,
    onRevokeIdentity: () -> Unit,
    onSignPairingChallenge: (PairingChallenge) -> Unit,
    onClearSignedPairingResponse: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantics = LocalCoconutSemanticColors.current
    var showRevokeDialog by rememberSaveable { mutableStateOf(false) }
    var showQrScanner by rememberSaveable { mutableStateOf(false) }
    var showCameraPermissionHelp by rememberSaveable { mutableStateOf(false) }
    var scannedOffer by remember { mutableStateOf<PairingOfferValidationResult?>(null) }
    var challengeToApprove by remember { mutableStateOf<PairingChallenge?>(null) }
    var scanErrorMessage by remember { mutableStateOf<String?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        showQrScanner = granted
        showCameraPermissionHelp = !granted
    }
    val scanPeerQr = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            showQrScanner = true
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val activeIdentity = when (val status = uiState.setupStatus) {
        is SetupStatus.IdentityReadyAwaitingPeer -> status.identity
        is SetupStatus.PairingOfferActive -> status.identity
        is SetupStatus.OfferExpired -> status.identity
        else -> null
    }


    if (showQrScanner) {
        PairingQrScannerDialog(
            onQrDecoded = { payload ->
                showQrScanner = false
                val offerResult = PairingOfferValidator().validate(payload)
                if (offerResult is PairingOfferValidationResult.Valid) {
                    scannedOffer = offerResult
                } else {
                    val identityId = activeIdentity?.deviceId
                    if (identityId == null) {
                        scanErrorMessage = "Generate the Android Keystore identity before scanning a Windows challenge."
                    } else {
                        when (val challengeResult = PairingChallengeValidator().validate(payload, identityId)) {
                            is PairingChallengeValidationResult.Valid -> challengeToApprove = challengeResult.challenge
                            is PairingChallengeValidationResult.Invalid -> scanErrorMessage = challengeResult.message
                        }
                    }
                }
            },
            onDismiss = { showQrScanner = false }
        )
    }

    scannedOffer?.let { result ->
        AlertDialog(
            onDismissRequest = { scannedOffer = null },
            icon = {
                Icon(
                    imageVector = if (result is PairingOfferValidationResult.Valid) Icons.Filled.Shield else Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = if (result is PairingOfferValidationResult.Valid) MaterialTheme.colorScheme.primary else semantics.danger
                )
            },
            title = {
                Text(
                    if (result is PairingOfferValidationResult.Valid) {
                        "QR identity validated · Not paired"
                    } else {
                        "Pairing QR rejected"
                    }
                )
            },
            text = {
                when (result) {
                    is PairingOfferValidationResult.Valid -> Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Device: ${result.envelope.deviceModel}")
                        Text("Device ID: ${result.envelope.deviceId}")
                        Text("Fingerprint: ${result.envelope.fingerprintSha256}")
                        Text("Verification code: ${result.envelope.verificationCode}")
                        Text(
                            "Compare the six-digit code with the target screen. The QR key and fingerprint match only; trust, authenticated transport and pairing are still incomplete, and this device has not been saved or connected.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is PairingOfferValidationResult.Invalid -> Text(
                        "${result.message} No device was trusted or saved.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { scannedOffer = null }) { Text("Close") }
            }
        )
    }

    challengeToApprove?.let { challenge ->
        AlertDialog(
            onDismissRequest = { challengeToApprove = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Approve one-time pairing signature?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Request ID: ${challenge.requestId}")
                    Text("Target device: ${challenge.deviceId}")
                    Text(
                        "The Windows Companion is asking Coconut to sign this 30-second challenge with the Android Keystore private key. This proves possession of this device identity; it does not enable remote control or start a connection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Continue only when you initiated pairing with your own Windows Companion and both screens showed the same six-digit verification code.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !uiState.isBusy,
                    onClick = {
                        val approved = challenge
                        challengeToApprove = null
                        onSignPairingChallenge(approved)
                    }
                ) { Text("Sign with device key") }
            },
            dismissButton = {
                TextButton(onClick = { challengeToApprove = null }) { Text("Cancel") }
            }
        )
    }

    scanErrorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { scanErrorMessage = null },
            title = { Text("Pairing challenge rejected") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { scanErrorMessage = null }) { Text("Close") }
            }
        )
    }

    if (showCameraPermissionHelp) {
        AlertDialog(
            onDismissRequest = { showCameraPermissionHelp = false },
            title = { Text("Camera permission required") },
            text = {
                Text("Allow Coconut to use the camera to scan a peer pairing QR. Camera access is used only while the scanner is open.")
            },
            confirmButton = {
                TextButton(onClick = { showCameraPermissionHelp = false }) { Text("OK") }
            }
        )
    }

    if (showRevokeDialog) {
        AlertDialog(
            onDismissRequest = { showRevokeDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = semantics.danger
                )
            },
            title = { Text("Revoke & Delete Keystore Identity?") },
            text = {
                Text(
                    "This permanently deletes Coconut's EC P-256 private key from AndroidKeyStore " +
                        "and invalidates any active pairing code. You will need to pair again with " +
                        "the Windows MARK 33 Companion."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRevokeDialog = false
                        onRevokeIdentity()
                        onShowMessage("Android Keystore identity revoked and deleted.")
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("pairing_confirm_revoke_button")
                ) {
                    Text("Revoke Identity")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevokeDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "pairing_header") {
            SectionHeader(
                title = "Secure Device Pairing",
                subtitle = "MARK 33 Protocol v${ProtocolContractInfo.PROTOCOL_VERSION} · AndroidKeyStore local identity"
            )
        }

        if (uiState.setupStatus is SetupStatus.Error) {
            item(key = "pairing_error") {
                val err = uiState.setupStatus.error
                CoconutCard(containerColor = semantics.dangerContainer) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = semantics.danger
                        )
                        Text(
                            text = "${err.code} (${err.correlationId})",
                            style = MaterialTheme.typography.titleMedium,
                            color = semantics.danger
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = err.userMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = err.requiredAction,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Step 1: Android Keystore Identity
        item(key = "step_identity") {
            CoconutCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "1. Device Cryptographic Identity",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    StatusPill(
                        label = if (activeIdentity != null) "Ready" else "Not Created",
                        state = if (activeIdentity != null) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (activeIdentity == null) {
                    Text(
                        text = if (uiState.setupStatus is SetupStatus.Revoked) {
                            "Previous identity was revoked at ${TimeFormatting.formatLocalClock(uiState.setupStatus.revokedAtUtc)}. Generate a fresh AndroidKeyStore EC P-256 key pair to prepare pairing."
                        } else {
                            "No Coconut key pair exists in AndroidKeyStore yet. Private keys are generated inside Android's protected keystore and never leave this device."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onGenerateIdentity,
                        enabled = !uiState.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pairing_generate_identity_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Keystore Identity")
                    }
                } else {
                    Text(
                        text = "Device ID: ${activeIdentity.deviceId}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${activeIdentity.algorithm} · Created ${TimeFormatting.formatLocalClock(activeIdentity.createdAtUtc)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, semantics.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PUBLIC KEY SHA-256 FINGERPRINT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = activeIdentity.fingerprintSha256,
                                    style = CoconutTextStyles.monoFingerprint,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Public Fingerprint", activeIdentity.fingerprintSha256))
                                    onShowMessage("Public fingerprint copied to clipboard.")
                                },
                                modifier = Modifier.testTag("pairing_copy_fingerprint_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.cd_copy_fingerprint),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Step 2: Pairing Offer & QR Verification
        item(key = "step_offer") {
            CoconutCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "2. Mutual Verification Offer",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    val offerState = when (uiState.setupStatus) {
                        is SetupStatus.PairingOfferActive -> ReadinessState.ACTION_REQUIRED
                        is SetupStatus.OfferExpired -> ReadinessState.FAILED
                        else -> ReadinessState.NOT_CONFIGURED
                    }
                    StatusPill(
                        label = when (uiState.setupStatus) {
                            is SetupStatus.PairingOfferActive -> "Awaiting Peer"
                            is SetupStatus.OfferExpired -> "Expired"
                            else -> "Idle"
                        },
                        state = offerState
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = scanPeerQr,
                    enabled = !uiState.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("pairing_scan_peer_qr_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.QrCode2,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan peer QR · Android / Windows")
                }
                Text(
                    text = "A valid scan checks the peer's public-key fingerprint only. It does not yet establish trust or a network connection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                when (val status = uiState.setupStatus) {
                    is SetupStatus.PairingOfferActive -> {
                        val offer = status.offer
                        val formattedCode = "${offer.verificationCode.take(3)} ${offer.verificationCode.drop(3)}"
                        val progress = (status.secondsRemaining.toFloat() / offer.ttlSeconds.toFloat()).coerceIn(0f, 1f)

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = semantics.warningContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Waiting for Windows ${ProtocolContractInfo.COMPANION_NAME}. " +
                                    "Compare both fingerprints and enter or scan this short-lived offer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantics.warning,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        uiState.activeQrMatrix?.let { qr ->
                            BoxCentered {
                                PairingQrCanvas(
                                    qrMatrix = qr,
                                    contentDesc = stringResource(R.string.cd_pairing_qr),
                                    modifier = Modifier
                                        .widthIn(max = 220.dp)
                                        .fillMaxWidth(0.72f)
                                        .testTag("pairing_qr_canvas")
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, semantics.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "6-DIGIT VERIFICATION CODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = formattedCode,
                                        style = CoconutTextStyles.monoPairingCode,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("pairing_code_value")
                                    )
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("Pairing Code", offer.verificationCode))
                                            onShowMessage("Pairing code copied.")
                                        },
                                        modifier = Modifier.testTag("pairing_copy_code_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = stringResource(R.string.cd_copy_pairing_code),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(MaterialTheme.shapes.small)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Expires in ${status.secondsRemaining}s · Nonce ${offer.nonce.take(10)}…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText("Coconut Pairing Offer JSON", offer.qrPayloadJson)
                                )
                                onShowMessage("Short-lived pairing offer data copied. Share it only with the intended MARK 33 Companion.")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .testTag("pairing_copy_offer_json_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Copy QR data for desktop Companion")
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onCancelPairingOffer,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pairing_cancel_offer_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = onStartPairingOffer,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pairing_regenerate_offer_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Regenerate")
                            }
                        }
                    }

                    is SetupStatus.OfferExpired -> {
                        Text(
                            text = "The previous pairing code expired at ${TimeFormatting.formatLocalClock(status.expiredAtUtc)} before a Windows peer completed handshake. Generate a new 120-second code when ready.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onStartPairingOffer,
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pairing_create_offer_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text("Generate Fresh 120s Offer")
                        }
                    }

                    else -> {
                        Text(
                            text = "Generate a short-lived 120-second cryptographic nonce, QR payload, and 6-digit verification code for the Windows MARK 33 Companion. Coconut stays strictly Disconnected until mutual verification succeeds.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onStartPairingOffer,
                            enabled = activeIdentity != null && !uiState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pairing_create_offer_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = if (activeIdentity != null) {
                                    "Generate 120s Pairing Offer"
                                } else {
                                    "Complete Step 1 First"
                                }
                            )
                        }
                    }
                }
            }
        }

        item(key = "step_signed_pairing_response") {
            uiState.signedPairingResponse?.let { response ->
                CoconutCard {
                    Text(
                        text = "Signed Android identity response",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "This one-time ECDSA signature is ready for Windows verification. It does not grant any remote capabilities and expires with the challenge.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    BoxCentered {
                        PairingQrCanvas(
                            qrMatrix = response.qrMatrix,
                            contentDesc = "One-time signed Android pairing response",
                            modifier = Modifier
                                .widthIn(max = 220.dp)
                                .fillMaxWidth(0.72f)
                                .testTag("pairing_signed_response_qr")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(
                                ClipData.newPlainText("Coconut signed pairing response", response.payloadJson)
                            )
                            onShowMessage("Signed response copied. Paste it into the Windows Companion that issued the challenge.")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("pairing_copy_signed_response_button")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Copy signed response for Windows")
                    }
                    TextButton(
                        onClick = onClearSignedPairingResponse,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Clear response")
                    }
                }
            }
        }

        // Step 3: Trust & Revocation Controls
        item(key = "step_revoke") {
            CoconutCard {
                Text(
                    text = "3. Trust & Revocation Controls",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Revoking permanently removes the local AndroidKeyStore key pair and invalidates any pending pairing offers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showRevokeDialog = true },
                    enabled = activeIdentity != null && !uiState.isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = semantics.danger
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (activeIdentity != null) semantics.danger.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pairing_revoke_identity_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteForever,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Revoke & Delete Identity")
                }
            }
        }

        item(key = "pairing_bottom_note") {
            Text(
                text = "ADB USB/Wireless Debugging authorization is managed separately by Android and the Windows companion.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun BoxCentered(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}
