package com.mark33.coconut.diagnostics

import com.mark33.coconut.BuildConfig
import com.mark33.coconut.app.CoconutUiState
import com.mark33.coconut.core.ProtocolContractInfo
import com.mark33.coconut.core.ThirdPartyLibraryNotice
import com.mark33.coconut.core.ThirdPartyLicenseRegistry
import com.mark33.coconut.core.TimeFormatting
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ExportedReadinessCheck(
    val id: String,
    val title: String,
    val state: String,
    val detail: String
)

@Serializable
data class ExportedPermissionEntry(
    val permissionName: String,
    val featureScope: String,
    val state: String
)

@Serializable
data class ExportedQaSummary(
    val completedCount: Int,
    val totalCount: Int,
    val allHardwareChecksVerified: Boolean,
    val completedIds: List<String>,
    val remainingIds: List<String>
)

@Serializable
data class ExportedDiagnosticEvent(
    val correlationId: String,
    val timestampUtc: String,
    val severity: String,
    val component: String,
    val message: String,
    val repairHint: String
)

@Serializable
data class DiagnosticBundleReportV1(
    val reportFormat: String = "mark33-coconut-diagnostic-bundle-v1",
    val generatedAtUtc: String,
    val projectIdentity: String,
    val appDisplayName: String,
    val applicationId: String,
    val versionName: String,
    val versionCode: Int,
    val protocolVersion: Int,
    val firebaseStatus: String,
    val deviceModel: String,
    val androidVersionLabel: String,
    val setupStatus: String,
    val companionConnection: String,
    val persistentSessionPhase: String,
    val activeScreenEngine: String,
    val screenSessionPhase: String,
    val allLicensesAudited: Boolean,
    val qaSummary: ExportedQaSummary,
    val readinessChecks: List<ExportedReadinessCheck>,
    val permissionAudit: List<ExportedPermissionEntry>,
    val thirdPartyLicenses: List<ThirdPartyLibraryNotice>,
    val recentEvents: List<ExportedDiagnosticEvent>
)

/**
 * Generates a redacted JSON diagnostic and release-readiness bundle for sharing or
 * saving via Android SAF CreateDocument. Never includes private keys, tokens, or media bytes.
 */
object DiagnosticBundleExporter {

    private val prettyJson = Json {
        encodeDefaults = true
        prettyPrint = true
    }

    fun buildReport(
        uiState: CoconutUiState,
        events: List<DiagnosticEvent>,
        completedDeviceQaIds: Set<String>,
        generatedAtUtc: String = TimeFormatting.nowUtcIso(),
        applicationId: String = BuildConfig.APPLICATION_ID,
        versionName: String = BuildConfig.VERSION_NAME,
        versionCode: Int = BuildConfig.VERSION_CODE
    ): DiagnosticBundleReportV1 {
        val qaProgress = DeviceQaChecklist.evaluateProgress(completedDeviceQaIds)
        return DiagnosticBundleReportV1(
            generatedAtUtc = generatedAtUtc,
            projectIdentity = ProtocolContractInfo.PROJECT_IDENTITY,
            appDisplayName = ProtocolContractInfo.APP_DISPLAY_NAME,
            applicationId = applicationId,
            versionName = versionName,
            versionCode = versionCode,
            protocolVersion = ProtocolContractInfo.PROTOCOL_VERSION,
            firebaseStatus = ProtocolContractInfo.FIREBASE_STATUS,
            deviceModel = uiState.telemetry.deviceModel.ifBlank { "Android Device" },
            androidVersionLabel = uiState.telemetry.androidVersionLabel.ifBlank { "Android" },
            setupStatus = uiState.setupStatus.label,
            companionConnection = "${uiState.connectionState.label} (${uiState.connectionState.transport.label})",
            persistentSessionPhase = uiState.persistentSession.phase.label,
            activeScreenEngine = uiState.screenSessionState.activeEngine.wireValue,
            screenSessionPhase = uiState.screenSessionState.phaseWireValue,
            allLicensesAudited = ThirdPartyLicenseRegistry.allLicensesAudited(),
            qaSummary = ExportedQaSummary(
                completedCount = qaProgress.completedCount,
                totalCount = qaProgress.totalCount,
                allHardwareChecksVerified = qaProgress.isAllVerified,
                completedIds = qaProgress.completedIds.sorted(),
                remainingIds = qaProgress.remainingIds
            ),
            readinessChecks = uiState.readinessChecks.map { check ->
                ExportedReadinessCheck(
                    id = check.id,
                    title = check.title,
                    state = check.state.name,
                    detail = DiagnosticsRecorder.redactSensitivePatterns(check.detail)
                )
            },
            permissionAudit = uiState.permissionAudit.map { perm ->
                ExportedPermissionEntry(
                    permissionName = perm.permissionName,
                    featureScope = perm.featureScope,
                    state = perm.state.name
                )
            },
            thirdPartyLicenses = ThirdPartyLicenseRegistry.runtimeNotices,
            recentEvents = events.take(50).map { ev ->
                ExportedDiagnosticEvent(
                    correlationId = ev.correlationId,
                    timestampUtc = ev.timestampUtc,
                    severity = ev.severity.name,
                    component = ev.component,
                    message = DiagnosticsRecorder.redactSensitivePatterns(ev.message),
                    repairHint = DiagnosticsRecorder.redactSensitivePatterns(ev.repairHint)
                )
            }
        )
    }

    fun exportRedactedJson(
        uiState: CoconutUiState,
        events: List<DiagnosticEvent>,
        completedDeviceQaIds: Set<String>,
        generatedAtUtc: String = TimeFormatting.nowUtcIso(),
        applicationId: String = BuildConfig.APPLICATION_ID,
        versionName: String = BuildConfig.VERSION_NAME,
        versionCode: Int = BuildConfig.VERSION_CODE
    ): String {
        val report = buildReport(
            uiState = uiState,
            events = events,
            completedDeviceQaIds = completedDeviceQaIds,
            generatedAtUtc = generatedAtUtc,
            applicationId = applicationId,
            versionName = versionName,
            versionCode = versionCode
        )
        val encoded = prettyJson.encodeToString(report)
        // Final defense-in-depth scrub pass across the complete serialized JSON output
        return DiagnosticsRecorder.redactSensitivePatterns(encoded)
    }

    fun suggestedFileName(versionName: String = BuildConfig.VERSION_NAME): String {
        val safeVersion = versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "coconut_diagnostics_${safeVersion}.json"
    }
}
