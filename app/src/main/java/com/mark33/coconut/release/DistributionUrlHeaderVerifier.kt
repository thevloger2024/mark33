package com.mark33.coconut.release

import com.mark33.coconut.core.TimeFormatting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

sealed interface DistributionUrlCheckState {
    data object Idle : DistributionUrlCheckState
    data class Checking(val targetUrl: String) : DistributionUrlCheckState
    data class Verified(
        val targetUrl: String,
        val httpStatusCode: Int,
        val contentType: String?,
        val contentDisposition: String?,
        val cacheControl: String?,
        val contentLengthBytes: Long?,
        val latencyMs: Long,
        val headersValid: Boolean,
        val checksSummary: String,
        val checkedAtUtc: String
    ) : DistributionUrlCheckState

    data class Failed(
        val targetUrl: String,
        val httpStatusCode: Int? = null,
        val errorMessage: String,
        val remediationHint: String,
        val checkedAtUtc: String
    ) : DistributionUrlCheckState
}

interface DistributionUrlVerifier {
    suspend fun verifyHeaders(
        targetUrl: String = ClassHubDistributionSpec.TARGET_DOWNLOAD_URL
    ): DistributionUrlCheckState
}

object HeaderValidationEvaluator {
    fun evaluateResponse(
        targetUrl: String,
        httpStatusCode: Int,
        contentType: String?,
        contentDisposition: String?,
        cacheControl: String?,
        contentLengthBytes: Long?,
        latencyMs: Long,
        checkedAtUtc: String
    ): DistributionUrlCheckState {
        if (httpStatusCode == 404) {
            return DistributionUrlCheckState.Failed(
                targetUrl = targetUrl,
                httpStatusCode = 404,
                errorMessage = "HTTP 404 Not Found — Coconut APK is not yet published at this Class Hub route.",
                remediationHint = "Complete all Phase 8/9 gates, copy the owner-signed APK to public/downloads/coconut.apk in Class Hub, and deploy Firebase Hosting.",
                checkedAtUtc = checkedAtUtc
            )
        }
        if (httpStatusCode !in 200..299) {
            return DistributionUrlCheckState.Failed(
                targetUrl = targetUrl,
                httpStatusCode = httpStatusCode,
                errorMessage = "Unexpected HTTP $httpStatusCode response from Class Hub download URL.",
                remediationHint = "Verify Firebase Hosting rewrites do not intercept /downloads/coconut.apk with an HTML fallback or redirect.",
                checkedAtUtc = checkedAtUtc
            )
        }

        val normalizedType = contentType.orEmpty().lowercase(Locale.US)
        val normalizedDisposition = contentDisposition.orEmpty().lowercase(Locale.US)
        val mimeOk = normalizedType.contains(ClassHubDistributionSpec.EXPECTED_CONTENT_TYPE)
        val dispositionOk = normalizedDisposition.contains("attachment") &&
            normalizedDisposition.contains("coconut.apk")

        val issues = buildList {
            if (!mimeOk) {
                add("Content-Type must be ${ClassHubDistributionSpec.EXPECTED_CONTENT_TYPE}")
            }
            if (!dispositionOk) {
                add("Content-Disposition must be ${ClassHubDistributionSpec.EXPECTED_CONTENT_DISPOSITION}")
            }
        }

        val headersValid = issues.isEmpty()
        val summary = if (headersValid) {
            "HTTP $httpStatusCode OK · APK MIME & attachment filename verified."
        } else {
            "HTTP $httpStatusCode reachable, header mismatch: ${issues.joinToString("; ")}"
        }

        return DistributionUrlCheckState.Verified(
            targetUrl = targetUrl,
            httpStatusCode = httpStatusCode,
            contentType = contentType,
            contentDisposition = contentDisposition,
            cacheControl = cacheControl,
            contentLengthBytes = contentLengthBytes?.takeIf { it >= 0L },
            latencyMs = latencyMs.coerceAtLeast(0L),
            headersValid = headersValid,
            checksSummary = summary,
            checkedAtUtc = checkedAtUtc
        )
    }

    fun validateHttpsUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return "Target URL is empty."
        if (!trimmed.startsWith("https://", ignoreCase = true)) {
            return "Only HTTPS URLs are permitted for public APK distribution verification."
        }
        return try {
            val parsed = URL(trimmed)
            if (parsed.host.isNullOrBlank()) "Target URL is missing a host name." else null
        } catch (_: Exception) {
            "Target URL is malformed."
        }
    }
}

/**
 * Explicit, user-triggered HTTPS HEAD verifier using standard Android HttpsURLConnection
 * (system TLS trust store, no automatic HTTP downgrade redirects, zero body download).
 */
class AndroidDistributionUrlVerifier(
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() },
    private val connectTimeoutMs: Int = 8_000,
    private val readTimeoutMs: Int = 8_000
) : DistributionUrlVerifier {

    override suspend fun verifyHeaders(targetUrl: String): DistributionUrlCheckState =
        withContext(Dispatchers.IO) {
            val checkedAt = nowUtcProvider()
            val urlError = HeaderValidationEvaluator.validateHttpsUrl(targetUrl)
            if (urlError != null) {
                return@withContext DistributionUrlCheckState.Failed(
                    targetUrl = targetUrl,
                    errorMessage = urlError,
                    remediationHint = "Use ${ClassHubDistributionSpec.TARGET_DOWNLOAD_URL}.",
                    checkedAtUtc = checkedAt
                )
            }

            var connection: HttpsURLConnection? = null
            val startNs = System.nanoTime()
            try {
                val url = URL(targetUrl.trim())
                connection = (url.openConnection() as? HttpsURLConnection)
                    ?: return@withContext DistributionUrlCheckState.Failed(
                        targetUrl = targetUrl,
                        errorMessage = "Connection is not HTTPS.",
                        remediationHint = "Verify the URL uses https://.",
                        checkedAtUtc = checkedAt
                    )

                connection.requestMethod = "HEAD"
                connection.connectTimeout = connectTimeoutMs
                connection.readTimeout = readTimeoutMs
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.setRequestProperty("Accept", "*/*")

                val statusCode = connection.responseCode
                val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
                val contentType = connection.getHeaderField("Content-Type")
                val contentDisposition = connection.getHeaderField("Content-Disposition")
                val cacheControl = connection.getHeaderField("Cache-Control")
                val contentLength = connection.getHeaderField("Content-Length")?.toLongOrNull()

                HeaderValidationEvaluator.evaluateResponse(
                    targetUrl = targetUrl.trim(),
                    httpStatusCode = statusCode,
                    contentType = contentType,
                    contentDisposition = contentDisposition,
                    cacheControl = cacheControl,
                    contentLengthBytes = contentLength,
                    latencyMs = latencyMs,
                    checkedAtUtc = checkedAt
                )
            } catch (ex: IOException) {
                DistributionUrlCheckState.Failed(
                    targetUrl = targetUrl,
                    errorMessage = "Network error while probing URL (${ex.javaClass.simpleName}).",
                    remediationHint = "Confirm internet connectivity on the phone and retry Verify Live URL.",
                    checkedAtUtc = checkedAt
                )
            } catch (ex: Exception) {
                DistributionUrlCheckState.Failed(
                    targetUrl = targetUrl,
                    errorMessage = "Header probe failed (${ex.javaClass.simpleName}).",
                    remediationHint = "Retry once Class Hub Firebase Hosting is reachable.",
                    checkedAtUtc = checkedAt
                )
            } finally {
                connection?.disconnect()
            }
        }
}
