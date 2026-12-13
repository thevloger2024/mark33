package com.mark33.coconut.release

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mark33.coconut.R
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
fun ReleaseDistributionCenterCard(
    artifact: ApkReleaseSnapshot,
    gateEvaluations: List<ReleaseGateEvaluation>,
    urlCheckState: DistributionUrlCheckState,
    completedDeviceQaIds: Set<String>,
    ownerConfirmedGateIds: Set<String>,
    onComputeApkSha256: () -> Unit,
    onVerifyLiveUrl: () -> Unit,
    onToggleReleaseGate: (String) -> Unit,
    onResetReleaseGates: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val semantics = LocalCoconutSemanticColors.current

    var gatesExpanded by rememberSaveable { mutableStateOf(false) }
    var hostingSpecExpanded by rememberSaveable { mutableStateOf(false) }
    var isSavingManifest by rememberSaveable { mutableStateOf(false) }

    val passedCount = gateEvaluations.count { it.passed }
    val totalCount = gateEvaluations.size.coerceAtLeast(1)
    val allPassed = passedCount == totalCount && artifact.isReleaseSigningReady

    val readinessState = when {
        allPassed -> ReadinessState.READY
        artifact.isDebuggable || artifact.inspectionError != null -> ReadinessState.FAILED
        else -> ReadinessState.ACTION_REQUIRED
    }
    val statusPillLabel = when {
        allPassed -> "Ready to Publish"
        artifact.isDebuggable -> "Blocked · Debug Build"
        artifact.inspectionError != null -> "Audit Error"
        else -> "$passedCount / $totalCount Gates"
    }

    val saveManifestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isSavingManifest = true
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val payload = ReleaseManifestExporter.exportRedactedJson(
                        artifact = artifact,
                        completedDeviceQaIds = completedDeviceQaIds,
                        ownerConfirmedGateIds = ownerConfirmedGateIds,
                        urlCheckState = urlCheckState,
                        generatedAtUtc = TimeFormatting.nowUtcIso()
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: throw IOException("Unable to open output stream for release manifest.")
                    Result.success(payload.length)
                } catch (ex: Exception) {
                    Result.failure(ex)
                }
            }
            isSavingManifest = false
            result.onSuccess { bytes ->
                onShowMessage("Saved Phase 9 release manifest ($bytes bytes).")
            }.onFailure { err ->
                onShowMessage("Could not save manifest: ${err.message ?: err.javaClass.simpleName}")
            }
        }
    }

    CoconutCard(modifier = modifier.testTag("settings_release_center_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudDone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Phase 9 · Class Hub Release Center",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "APK signing audit, 8-gate tracker & live URL check",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(label = statusPillLabel, state = readinessState)
        }

        if (artifact.isDebuggable) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Debuggable APK detected. Do not publish to Class Hub until rebuilt and signed externally with your stable owner release keystore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        ReleaseAuditRow("Package ID", artifact.packageName)
        ReleaseAuditRow("Version", "${artifact.versionName} (code ${artifact.versionCode})")
        ReleaseAuditRow("Signing Posture", artifact.signingPostureLabel)
        ReleaseAuditRow("APK Size", ApkDigestUtils.formatBytes(artifact.apkSizeBytes))

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Signing Certificate SHA-256",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = artifact.signingCertSha256 ?: artifact.inspectionError ?: "Inspecting package signature…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("release_signing_cert_sha256")
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Installed APK SHA-256",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = artifact.apkSha256Hex ?: "Not computed yet · tap Compute APK SHA-256 below",
            style = MaterialTheme.typography.bodySmall,
            color = if (artifact.apkSha256Hex != null) {
                semantics.ready
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.testTag("release_apk_sha256_value")
        )

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onComputeApkSha256,
                enabled = !artifact.isComputingApkHash,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("release_compute_sha256_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (artifact.isComputingApkHash) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Fingerprint,
                        contentDescription = stringResource(R.string.cd_compute_apk_sha256),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (artifact.isComputingApkHash) "Hashing…" else "APK SHA-256")
            }

            OutlinedButton(
                onClick = onVerifyLiveUrl,
                enabled = urlCheckState !is DistributionUrlCheckState.Checking,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("release_verify_live_url_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                if (urlCheckState is DistributionUrlCheckState.Checking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Http,
                        contentDescription = stringResource(R.string.cd_verify_classhub_url),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (urlCheckState is DistributionUrlCheckState.Checking) "Checking…" else "Verify URL")
            }
        }

        // Live URL Verification Status Block
        if (urlCheckState !is DistributionUrlCheckState.Idle) {
            Spacer(modifier = Modifier.height(10.dp))
            UrlVerificationStatusBox(state = urlCheckState)
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val jsonPayload = ReleaseManifestExporter.exportRedactedJson(
                        artifact = artifact,
                        completedDeviceQaIds = completedDeviceQaIds,
                        ownerConfirmedGateIds = ownerConfirmedGateIds,
                        urlCheckState = urlCheckState,
                        generatedAtUtc = TimeFormatting.nowUtcIso()
                    )
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Coconut Release Manifest", jsonPayload))
                    onShowMessage("Copied Phase 9 release manifest JSON.")
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("release_copy_manifest_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = stringResource(R.string.cd_copy_release_manifest),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Manifest")
            }

            OutlinedButton(
                onClick = {
                    saveManifestLauncher.launch(ReleaseManifestExporter.suggestedFileName(artifact.versionName))
                },
                enabled = !isSavingManifest,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("release_save_manifest_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.Filled.SaveAlt,
                    contentDescription = stringResource(R.string.cd_save_release_manifest),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isSavingManifest) "Saving…" else "Save JSON")
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(modifier = Modifier.height(10.dp))

        // 8-Gate Acceptance Progress Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable { gatesExpanded = !gatesExpanded }
                .padding(vertical = 4.dp)
                .testTag("release_gates_toggle_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Class Hub 8-Gate Acceptance Checklist ($passedCount/$totalCount)",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = if (gatesExpanded) "Tap to collapse gates" else "Tap to review & confirm external CI / hosting gates",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (ownerConfirmedGateIds.isNotEmpty()) {
                IconButton(
                    onClick = onResetReleaseGates,
                    modifier = Modifier.testTag("release_gates_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = stringResource(R.string.cd_reset_release_gates),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = if (gatesExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (gatesExpanded) "Collapse release gates" else "Expand release gates",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { passedCount.toFloat() / totalCount.toFloat() },
            modifier = Modifier.fillMaxWidth()
        )

        AnimatedVisibility(visible = gatesExpanded) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                gateEvaluations.forEach { eval ->
                    val toggleable = eval.definition.mode == ReleaseGateMode.OWNER_CONFIRMED
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (eval.passed) {
                            semantics.ready.copy(alpha = 0.10f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (eval.passed) semantics.ready.copy(alpha = 0.45f) else semantics.cardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .then(
                                if (toggleable) {
                                    Modifier.clickable { onToggleReleaseGate(eval.definition.id) }
                                } else {
                                    Modifier
                                }
                            )
                            .testTag("release_gate_item_${eval.definition.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (eval.passed) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.Filled.RadioButtonUnchecked
                                },
                                contentDescription = if (eval.passed) "Gate passed" else "Gate pending",
                                tint = if (eval.passed) semantics.ready else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = eval.definition.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = eval.definition.mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = eval.statusReason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable { hostingSpecExpanded = !hostingSpecExpanded }
                .padding(vertical = 4.dp)
                .testTag("release_hosting_spec_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Class Hub Firebase Hosting Spec",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Icon(
                imageVector = if (hostingSpecExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (hostingSpecExpanded) "Collapse hosting spec" else "Expand hosting spec",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(visible = hostingSpecExpanded) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, semantics.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "URL: ${ClassHubDistributionSpec.TARGET_DOWNLOAD_URL}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        text = "Repo Path: ${ClassHubDistributionSpec.CLASSHUB_REPO_ASSET_PATH}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        text = "Content-Type: ${ClassHubDistributionSpec.EXPECTED_CONTENT_TYPE}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        text = "Content-Disposition: ${ClassHubDistributionSpec.EXPECTED_CONTENT_DISPOSITION}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        text = "Guardrail: Preserve ${ClassHubDistributionSpec.PRESERVED_CLASSHUB_APK_ROUTE}; exclude APK from PWA precache; zero auth/Firestore changes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun Phase9ReleaseSummaryCard(
    artifact: ApkReleaseSnapshot,
    gateEvaluations: List<ReleaseGateEvaluation>,
    urlCheckState: DistributionUrlCheckState,
    onOpenSettingsReleaseCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val passedCount = gateEvaluations.count { it.passed }
    val totalCount = gateEvaluations.size.coerceAtLeast(1)
    val state = when {
        passedCount == totalCount && artifact.isReleaseSigningReady -> ReadinessState.READY
        artifact.isDebuggable -> ReadinessState.FAILED
        else -> ReadinessState.ACTION_REQUIRED
    }
    val urlSummary = when (urlCheckState) {
        is DistributionUrlCheckState.Idle -> "Live Class Hub URL not probed yet"
        is DistributionUrlCheckState.Checking -> "Probing classhub4u.web.app…"
        is DistributionUrlCheckState.Verified -> urlCheckState.checksSummary
        is DistributionUrlCheckState.Failed -> urlCheckState.errorMessage
    }

    CoconutCard(modifier = modifier.testTag("diagnostics_phase9_summary_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Phase 9 · Class Hub Distribution",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "$passedCount of $totalCount release gates passed · ${artifact.signingPostureLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                label = if (artifact.isDebuggable) "Debug Blocked" else "$passedCount/$totalCount",
                state = state
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { passedCount.toFloat() / totalCount.toFloat() },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = urlSummary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenSettingsReleaseCenter,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("diagnostics_open_release_center_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Open Release & Distribution Center in Settings")
        }
    }
}

@Composable
private fun UrlVerificationStatusBox(state: DistributionUrlCheckState) {
    val semantics = LocalCoconutSemanticColors.current
    val (borderColor, icon, title, detail) = when (state) {
        is DistributionUrlCheckState.Checking -> Quadruple(
            MaterialTheme.colorScheme.primary,
            Icons.Filled.Http,
            "Probing ${state.targetUrl}…",
            "Sending read-only HTTPS HEAD request (8s timeout, zero body download)."
        )
        is DistributionUrlCheckState.Verified -> Quadruple(
            if (state.headersValid) semantics.ready else semantics.warning,
            if (state.headersValid) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            state.checksSummary,
            "Latency ${state.latencyMs} ms · Type=${state.contentType ?: "missing"} · Disposition=${state.contentDisposition ?: "missing"} · Size=${ApkDigestUtils.formatBytes(state.contentLengthBytes)}"
        )
        is DistributionUrlCheckState.Failed -> Quadruple(
            MaterialTheme.colorScheme.error,
            Icons.Filled.ErrorOutline,
            state.errorMessage,
            state.remediationHint
        )
        is DistributionUrlCheckState.Idle -> return
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("release_url_verification_box")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = borderColor,
                modifier = Modifier.size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReleaseAuditRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
