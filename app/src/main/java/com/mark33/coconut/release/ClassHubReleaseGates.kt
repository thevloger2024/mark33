package com.mark33.coconut.release

import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.core.ThirdPartyLicenseRegistry
import com.mark33.coconut.diagnostics.DeviceQaChecklist
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object ClassHubDistributionSpec {
    const val SOURCE_REPO = "https://github.com/thevloger2024/mark33"
    const val DISTRIBUTION_REPO = "https://github.com/thevloger2024/class-hub"
    const val TARGET_DOWNLOAD_URL = "https://classhub4u.web.app/downloads/coconut.apk"
    const val CLASSHUB_REPO_ASSET_PATH = "public/downloads/coconut.apk"
    const val PRESERVED_CLASSHUB_APK_ROUTE = "/downloads/classhub.apk"
    const val EXPECTED_CONTENT_TYPE = "application/vnd.android.package-archive"
    const val EXPECTED_CONTENT_DISPOSITION = "attachment; filename=\"Coconut.apk\""
    const val RECOMMENDED_CACHE_CONTROL = "public, max-age=300, must-revalidate"
}

enum class ReleaseGateMode(val label: String) {
    AUTO_ON_DEVICE("Auto-Checked On Device"),
    OWNER_CONFIRMED("Owner Confirmed")
}

data class ReleaseGateDefinition(
    val id: String,
    val title: String,
    val requirement: String,
    val mode: ReleaseGateMode
)

data class ReleaseGateEvaluation(
    val definition: ReleaseGateDefinition,
    val passed: Boolean,
    val statusReason: String
)

object ClassHubReleaseGateEvaluator {
    val gates: List<ReleaseGateDefinition> = listOf(
        ReleaseGateDefinition(
            id = "ci_build_tests",
            title = "Clean GitHub CI Build & JVM Tests",
            requirement = "MARK 33 clean GitHub Actions checkout builds and passes all required JVM unit tests.",
            mode = ReleaseGateMode.OWNER_CONFIRMED
        ),
        ReleaseGateDefinition(
            id = "android_lint_clean",
            title = "Android Lint & License Audit Clean",
            requirement = "Android Lint passes with zero release blockers and all bundled third-party licenses are audited.",
            mode = ReleaseGateMode.OWNER_CONFIRMED
        ),
        ReleaseGateDefinition(
            id = "owner_release_signing",
            title = "Owner Release Certificate Signing",
            requirement = "Installed APK is non-debuggable and signed with the stable owner-controlled release keystore (never an ephemeral debug key).",
            mode = ReleaseGateMode.AUTO_ON_DEVICE
        ),
        ReleaseGateDefinition(
            id = "poco_device_qa",
            title = "POCO M6 5G / Android 15 Hardware QA",
            requirement = "All 12 real-device hardware QA checks pass on the owner's POCO M6 5G running Android 15.",
            mode = ReleaseGateMode.AUTO_ON_DEVICE
        ),
        ReleaseGateDefinition(
            id = "release_notes_checksum",
            title = "Release Notes, Fingerprint & SHA-256 Recorded",
            requirement = "Package ID, versionCode, versionName, signing cert SHA-256, and APK SHA-256 are recorded in release notes.",
            mode = ReleaseGateMode.OWNER_CONFIRMED
        ),
        ReleaseGateDefinition(
            id = "classhub_asset_route",
            title = "Class Hub /downloads/coconut.apk Asset Added",
            requirement = "Approved signed APK placed at public/downloads/coconut.apk with public download link; /downloads/classhub.apk untouched.",
            mode = ReleaseGateMode.OWNER_CONFIRMED
        ),
        ReleaseGateDefinition(
            id = "firebase_hosting_verified",
            title = "Firebase Hosting Live URL & Headers Verified",
            requirement = "Deployed to classhub4u.web.app with APK MIME type and attachment Content-Disposition verified.",
            mode = ReleaseGateMode.OWNER_CONFIRMED
        ),
        ReleaseGateDefinition(
            id = "no_unrelated_changes",
            title = "Class Hub Auth, Data & Hosting Guardrails Intact",
            requirement = "Zero changes to Class Hub auth/OAuth, Firestore/Storage rules, course data, PWA precache, Netlify, or Vercel.",
            mode = ReleaseGateMode.OWNER_CONFIRMED
        )
    )

    fun evaluateAll(
        artifact: ApkReleaseSnapshot,
        completedDeviceQaIds: Set<String>,
        ownerConfirmedGateIds: Set<String>,
        urlCheckState: DistributionUrlCheckState,
        allLicensesAudited: Boolean = ThirdPartyLicenseRegistry.allLicensesAudited()
    ): List<ReleaseGateEvaluation> {
        val qaDone = completedDeviceQaIds.count { it in DeviceQaChecklist.validIds }
        val qaTotal = DeviceQaChecklist.items.size

        return gates.map { gate ->
            when (gate.id) {
                "owner_release_signing" -> {
                    val passed = artifact.isReleaseSigningReady
                    val reason = when {
                        artifact.inspectionError != null -> artifact.inspectionError
                        artifact.isDebuggable -> "Blocked: running APK has FLAG_DEBUGGABLE=true. Sign with owner release keystore outside repo."
                        artifact.signingCertSha256.isNullOrBlank() -> "Blocked: signing certificate SHA-256 could not be read."
                        else -> "Verified non-debuggable signing cert ${artifact.signingCertSha256.take(23)}…"
                    }
                    ReleaseGateEvaluation(gate, passed, reason)
                }

                "poco_device_qa" -> {
                    val passed = qaDone >= qaTotal && qaTotal > 0
                    val reason = if (passed) {
                        "All $qaTotal of $qaTotal POCO M6 5G real-device QA checks marked complete."
                    } else {
                        "$qaDone of $qaTotal POCO M6 5G checks completed in Diagnostics."
                    }
                    ReleaseGateEvaluation(gate, passed, reason)
                }

                "android_lint_clean" -> {
                    val ownerConfirmed = gate.id in ownerConfirmedGateIds
                    val passed = ownerConfirmed && allLicensesAudited
                    val reason = when {
                        !allLicensesAudited -> "Blocked: third-party license audit has incomplete entries."
                        ownerConfirmed -> "Owner confirmed clean CI lint + ${ThirdPartyLicenseRegistry.runtimeNotices.size} audited runtime licenses."
                        else -> "${ThirdPartyLicenseRegistry.runtimeNotices.size} licenses audited on-device; confirm after clean CI lint run."
                    }
                    ReleaseGateEvaluation(gate, passed, reason)
                }

                "release_notes_checksum" -> {
                    val ownerConfirmed = gate.id in ownerConfirmedGateIds
                    val hash = artifact.apkSha256Hex?.takeIf { it.isNotBlank() }
                    val reason = when {
                        ownerConfirmed && hash != null -> "Confirmed with computed APK SHA-256 ${hash.take(16)}…"
                        ownerConfirmed -> "Owner confirmed release notes & checksum recorded."
                        hash != null -> "APK SHA-256 computed; export manifest and confirm once published in release notes."
                        else -> "Compute APK SHA-256 above, export manifest JSON, then confirm."
                    }
                    ReleaseGateEvaluation(gate, ownerConfirmed, reason)
                }

                "firebase_hosting_verified" -> {
                    val liveHeadersValid = urlCheckState is DistributionUrlCheckState.Verified && urlCheckState.headersValid
                    val ownerConfirmed = gate.id in ownerConfirmedGateIds
                    val passed = liveHeadersValid || ownerConfirmed
                    val reason = when {
                        liveHeadersValid -> "Live HTTPS HEAD verified HTTP 200 with APK MIME & attachment headers."
                        ownerConfirmed -> "Owner confirmed Firebase Hosting deployment & direct phone download."
                        else -> "Run Verify Live URL after Class Hub Firebase Hosting deploy or confirm manually."
                    }
                    ReleaseGateEvaluation(gate, passed, reason)
                }

                else -> {
                    val ownerConfirmed = gate.id in ownerConfirmedGateIds
                    val reason = if (ownerConfirmed) {
                        "Confirmed by owner."
                    } else {
                        "Pending owner verification outside this Android workspace."
                    }
                    ReleaseGateEvaluation(gate, ownerConfirmed, reason)
                }
            }
        }
    }

    fun isToggleable(gateId: String): Boolean {
        val def = gates.firstOrNull { it.id == gateId } ?: return false
        return def.mode == ReleaseGateMode.OWNER_CONFIRMED
    }
}

@Serializable
data class ReleaseManifestGateEntry(
    val id: String,
    val title: String,
    val mode: String,
    val passed: Boolean,
    val statusReason: String
)

@Serializable
data class ReleaseManifestHostingSpec(
    val targetDownloadUrl: String,
    val classHubRepoAssetPath: String,
    val preservedClassHubRoute: String,
    val expectedContentType: String,
    val expectedContentDisposition: String,
    val recommendedCacheControl: String
)

@Serializable
data class ReleaseManifestReportV1(
    val schemaVersion: String = "mark33.coconut.release.manifest.v1",
    val generatedAtUtc: String,
    val projectIdentity: String,
    val appDisplayName: String,
    val protocolVersion: Int,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val isDebuggable: Boolean,
    val signingPosture: String,
    val signingCertificateSha256: String?,
    val signingCertificateCount: Int,
    val apkSizeBytes: Long?,
    val apkSha256Hex: String?,
    val firebasePolicy: String,
    val auditedThirdPartyNoticeCount: Int,
    val deviceQaCompleted: Int,
    val deviceQaTotal: Int,
    val releaseGatesPassed: Int,
    val releaseGatesTotal: Int,
    val readyForPublicDistribution: Boolean,
    val liveUrlVerificationSummary: String,
    val hostingSpec: ReleaseManifestHostingSpec,
    val gates: List<ReleaseManifestGateEntry>
)

object ReleaseManifestExporter {
    private val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun suggestedFileName(versionName: String): String {
        val safeVersion = versionName
            .replace(Regex("[^A-Za-z0-9._-]"), "-")
            .ifBlank { "candidate" }
        return "coconut-release-manifest-$safeVersion.json"
    }

    fun exportRedactedJson(
        artifact: ApkReleaseSnapshot,
        completedDeviceQaIds: Set<String>,
        ownerConfirmedGateIds: Set<String>,
        urlCheckState: DistributionUrlCheckState,
        generatedAtUtc: String
    ): String {
        val evaluations = ClassHubReleaseGateEvaluator.evaluateAll(
            artifact = artifact,
            completedDeviceQaIds = completedDeviceQaIds,
            ownerConfirmedGateIds = ownerConfirmedGateIds,
            urlCheckState = urlCheckState
        )
        val passedCount = evaluations.count { it.passed }
        val urlSummary = when (urlCheckState) {
            is DistributionUrlCheckState.Idle -> "NOT_CHECKED"
            is DistributionUrlCheckState.Checking -> "CHECKING"
            is DistributionUrlCheckState.Verified ->
                "HTTP ${urlCheckState.httpStatusCode} · headersValid=${urlCheckState.headersValid} · ${urlCheckState.checksSummary}"
            is DistributionUrlCheckState.Failed ->
                "FAILED (${urlCheckState.httpStatusCode ?: "NETWORK"}): ${urlCheckState.errorMessage}"
        }

        val report = ReleaseManifestReportV1(
            generatedAtUtc = generatedAtUtc,
            projectIdentity = ProtocolContractInfo.PROJECT_IDENTITY,
            appDisplayName = ProtocolContractInfo.APP_DISPLAY_NAME,
            protocolVersion = ProtocolContractInfo.PROTOCOL_VERSION,
            packageName = artifact.packageName,
            versionName = artifact.versionName,
            versionCode = artifact.versionCode,
            minSdk = artifact.minSdk,
            targetSdk = artifact.targetSdk,
            isDebuggable = artifact.isDebuggable,
            signingPosture = artifact.signingPostureLabel,
            signingCertificateSha256 = artifact.signingCertSha256,
            signingCertificateCount = artifact.signingCertificateCount,
            apkSizeBytes = artifact.apkSizeBytes,
            apkSha256Hex = artifact.apkSha256Hex,
            firebasePolicy = ProtocolContractInfo.FIREBASE_STATUS,
            auditedThirdPartyNoticeCount = ThirdPartyLicenseRegistry.runtimeNotices.size,
            deviceQaCompleted = completedDeviceQaIds.count { it in DeviceQaChecklist.validIds },
            deviceQaTotal = DeviceQaChecklist.items.size,
            releaseGatesPassed = passedCount,
            releaseGatesTotal = evaluations.size,
            readyForPublicDistribution = passedCount == evaluations.size && artifact.isReleaseSigningReady,
            liveUrlVerificationSummary = urlSummary,
            hostingSpec = ReleaseManifestHostingSpec(
                targetDownloadUrl = ClassHubDistributionSpec.TARGET_DOWNLOAD_URL,
                classHubRepoAssetPath = ClassHubDistributionSpec.CLASSHUB_REPO_ASSET_PATH,
                preservedClassHubRoute = ClassHubDistributionSpec.PRESERVED_CLASSHUB_APK_ROUTE,
                expectedContentType = ClassHubDistributionSpec.EXPECTED_CONTENT_TYPE,
                expectedContentDisposition = ClassHubDistributionSpec.EXPECTED_CONTENT_DISPOSITION,
                recommendedCacheControl = ClassHubDistributionSpec.RECOMMENDED_CACHE_CONTROL
            ),
            gates = evaluations.map { eval ->
                ReleaseManifestGateEntry(
                    id = eval.definition.id,
                    title = eval.definition.title,
                    mode = eval.definition.mode.name,
                    passed = eval.passed,
                    statusReason = DiagnosticsRecorder.redactSensitivePatterns(eval.statusReason)
                )
            }
        )
        return DiagnosticsRecorder.redactSensitivePatterns(prettyJson.encodeToString(report))
    }
}
