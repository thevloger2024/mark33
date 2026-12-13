package com.mark33.coconut

import com.mark33.coconut.diagnostics.DeviceQaChecklist
import com.mark33.coconut.release.ApkDigestUtils
import com.mark33.coconut.release.ApkReleaseSnapshot
import com.mark33.coconut.release.ClassHubDistributionSpec
import com.mark33.coconut.release.ClassHubReleaseGateEvaluator
import com.mark33.coconut.release.DistributionUrlCheckState
import com.mark33.coconut.release.HeaderValidationEvaluator
import com.mark33.coconut.release.ReleaseManifestExporter
import com.mark33.coconut.release.ReleaseManifestReportV1
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class CoconutPhase9ReleaseDistributionTest {

    private val json = Json { ignoreUnknownKeys = false }

    @Test
    fun apkDigestUtilsComputesAccurateSha256AndColonFingerprint() {
        val sampleBytes = "mark33-coconut-release-candidate".toByteArray(Charsets.UTF_8)
        val (hexDigest, totalBytes) = ApkDigestUtils.computeStreamSha256Hex(
            ByteArrayInputStream(sampleBytes)
        )
        assertEquals(sampleBytes.size.toLong(), totalBytes)
        assertEquals(64, hexDigest.length)
        assertTrue(hexDigest.all { it in '0'..'9' || it in 'a'..'f' })

        val colonFingerprint = ApkDigestUtils.sha256ColonFingerprint(sampleBytes)
        // 32 SHA-256 bytes -> 64 hex chars + 31 colons = 95 chars
        assertEquals(95, colonFingerprint.length)
        assertEquals(hexDigest.uppercase(), colonFingerprint.replace(":", ""))
        assertEquals("1.50 MB", ApkDigestUtils.formatBytes(1_572_864L))
    }

    @Test
    fun releaseGatesBlockDebuggableApkAndAutoUnlockWhenSignedAndQaComplete() {
        val allOwnerGateIds = ClassHubReleaseGateEvaluator.gates
            .filter { ClassHubReleaseGateEvaluator.isToggleable(it.id) }
            .map { it.id }
            .toSet()

        // 1. Debuggable build MUST fail owner_release_signing even if all owner gates & QA are complete
        val debugArtifact = ApkReleaseSnapshot(
            packageName = "com.aistudio.coconut.m33kvt",
            versionName = "0.8.0-rc1",
            versionCode = 2L,
            isDebuggable = true,
            signingCertSha256 = "AA:BB:CC:DD:EE:FF",
            signingCertificateCount = 1,
            apkSizeBytes = 12_345_678L,
            apkSha256Hex = "a".repeat(64)
        )
        val debugEvals = ClassHubReleaseGateEvaluator.evaluateAll(
            artifact = debugArtifact,
            completedDeviceQaIds = DeviceQaChecklist.validIds,
            ownerConfirmedGateIds = allOwnerGateIds + "owner_release_signing",
            urlCheckState = DistributionUrlCheckState.Idle
        )
        assertEquals(8, debugEvals.size)
        val debugSigningGate = debugEvals.first { it.definition.id == "owner_release_signing" }
        assertFalse("Debuggable APK must never pass release signing gate", debugSigningGate.passed)
        assertFalse(ClassHubReleaseGateEvaluator.isToggleable("owner_release_signing"))
        assertFalse(ClassHubReleaseGateEvaluator.isToggleable("poco_device_qa"))

        // 2. Non-debuggable release-signed APK with 11/12 QA keeps poco_device_qa pending
        val releaseArtifact = debugArtifact.copy(isDebuggable = false)
        val partialQaIds = DeviceQaChecklist.validIds.drop(1).toSet()
        val partialEvals = ClassHubReleaseGateEvaluator.evaluateAll(
            artifact = releaseArtifact,
            completedDeviceQaIds = partialQaIds,
            ownerConfirmedGateIds = allOwnerGateIds,
            urlCheckState = DistributionUrlCheckState.Idle
        )
        assertTrue(partialEvals.first { it.definition.id == "owner_release_signing" }.passed)
        assertFalse(partialEvals.first { it.definition.id == "poco_device_qa" }.passed)

        // 3. Full 12/12 QA + valid live URL HEAD probe -> all 8/8 gates pass
        val liveVerified = DistributionUrlCheckState.Verified(
            targetUrl = ClassHubDistributionSpec.TARGET_DOWNLOAD_URL,
            httpStatusCode = 200,
            contentType = ClassHubDistributionSpec.EXPECTED_CONTENT_TYPE,
            contentDisposition = ClassHubDistributionSpec.EXPECTED_CONTENT_DISPOSITION,
            cacheControl = ClassHubDistributionSpec.RECOMMENDED_CACHE_CONTROL,
            contentLengthBytes = 12_345_678L,
            latencyMs = 118L,
            headersValid = true,
            checksSummary = "HTTP 200 OK · APK MIME & attachment filename verified.",
            checkedAtUtc = "2026-12-13T15:30:00Z"
        )
        val fullEvals = ClassHubReleaseGateEvaluator.evaluateAll(
            artifact = releaseArtifact,
            completedDeviceQaIds = DeviceQaChecklist.validIds,
            ownerConfirmedGateIds = allOwnerGateIds - "firebase_hosting_verified",
            urlCheckState = liveVerified
        )
        assertEquals(8, fullEvals.count { it.passed })
    }

    @Test
    fun headerValidationEvaluatorEnforcesHttpsAndClassHubApkHeaders() {
        assertNotNull(HeaderValidationEvaluator.validateHttpsUrl("http://classhub4u.web.app/downloads/coconut.apk"))
        assertNotNull(HeaderValidationEvaluator.validateHttpsUrl(""))
        assertNull(HeaderValidationEvaluator.validateHttpsUrl(ClassHubDistributionSpec.TARGET_DOWNLOAD_URL))

        val valid = HeaderValidationEvaluator.evaluateResponse(
            targetUrl = ClassHubDistributionSpec.TARGET_DOWNLOAD_URL,
            httpStatusCode = 200,
            contentType = "application/vnd.android.package-archive",
            contentDisposition = "attachment; filename=\"Coconut.apk\"",
            cacheControl = "public, max-age=300",
            contentLengthBytes = 14_000_000L,
            latencyMs = 92L,
            checkedAtUtc = "2026-12-13T15:30:00Z"
        )
        assertTrue(valid is DistributionUrlCheckState.Verified && valid.headersValid)

        val htmlRewriteMistake = HeaderValidationEvaluator.evaluateResponse(
            targetUrl = ClassHubDistributionSpec.TARGET_DOWNLOAD_URL,
            httpStatusCode = 200,
            contentType = "text/html; charset=utf-8",
            contentDisposition = null,
            cacheControl = null,
            contentLengthBytes = 1024L,
            latencyMs = 60L,
            checkedAtUtc = "2026-12-13T15:30:00Z"
        )
        assertTrue(htmlRewriteMistake is DistributionUrlCheckState.Verified && !htmlRewriteMistake.headersValid)

        val notPublished = HeaderValidationEvaluator.evaluateResponse(
            targetUrl = ClassHubDistributionSpec.TARGET_DOWNLOAD_URL,
            httpStatusCode = 404,
            contentType = "text/html",
            contentDisposition = null,
            cacheControl = null,
            contentLengthBytes = null,
            latencyMs = 45L,
            checkedAtUtc = "2026-12-13T15:30:00Z"
        )
        assertTrue(notPublished is DistributionUrlCheckState.Failed && notPublished.httpStatusCode == 404)
    }

    @Test
    fun releaseManifestExporterGeneratesValidRedactedJsonAndPreservesHostingSpec() {
        val artifact = ApkReleaseSnapshot(
            packageName = "com.aistudio.coconut.m33kvt",
            versionName = "0.8.0-rc1",
            versionCode = 2L,
            isDebuggable = false,
            signingCertSha256 = "11:22:33:44:55:66",
            signingCertificateCount = 1,
            apkSizeBytes = 15_000_000L,
            apkSha256Hex = "f".repeat(64)
        )
        val allOwnerGateIds = ClassHubReleaseGateEvaluator.gates
            .filter { ClassHubReleaseGateEvaluator.isToggleable(it.id) }
            .map { it.id }
            .toSet()

        val rawJson = ReleaseManifestExporter.exportRedactedJson(
            artifact = artifact,
            completedDeviceQaIds = DeviceQaChecklist.validIds,
            ownerConfirmedGateIds = allOwnerGateIds,
            urlCheckState = DistributionUrlCheckState.Idle,
            generatedAtUtc = "2026-12-13T15:35:00Z"
        )
        val parsed = json.decodeFromString<ReleaseManifestReportV1>(rawJson)
        assertEquals("mark33.coconut.release.manifest.v1", parsed.schemaVersion)
        assertEquals("com.aistudio.coconut.m33kvt", parsed.packageName)
        assertEquals("0.8.0-rc1", parsed.versionName)
        assertEquals(2L, parsed.versionCode)
        assertEquals(ClassHubDistributionSpec.TARGET_DOWNLOAD_URL, parsed.hostingSpec.targetDownloadUrl)
        assertEquals(ClassHubDistributionSpec.PRESERVED_CLASSHUB_APK_ROUTE, parsed.hostingSpec.preservedClassHubRoute)
        assertEquals(8, parsed.releaseGatesTotal)
        assertEquals(8, parsed.releaseGatesPassed)
        assertTrue(parsed.readyForPublicDistribution)
        assertEquals("coconut-release-manifest-0.8.0-rc1.json", ReleaseManifestExporter.suggestedFileName("0.8.0-rc1"))
    }
}
