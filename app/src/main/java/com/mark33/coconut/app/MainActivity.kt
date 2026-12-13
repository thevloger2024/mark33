package com.mark33.coconut.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.mark33.coconut.connection.AndroidBatteryOptimizationAuditProvider
import com.mark33.coconut.connection.AndroidDebuggingAuditProvider
import com.mark33.coconut.core.CoconutPreferencesRepository
import com.mark33.coconut.dashboard.AndroidDeviceTelemetryProvider
import com.mark33.coconut.files.AndroidScopedFileRepository
import com.mark33.coconut.media.AndroidCaptureMediaRepository
import com.mark33.coconut.multidevice.AndroidLocalTargetAuditReader
import com.mark33.coconut.release.AndroidApkReleaseInspector
import com.mark33.coconut.release.AndroidDistributionUrlVerifier
import com.mark33.coconut.remotecontrol.AndroidWakeOnLanDispatcher

class MainActivity : ComponentActivity() {

    private val viewModel: CoconutViewModel by viewModels {
        val runtime = CoconutRuntime.get(applicationContext)
        CoconutViewModel.Factory(
            identityStore = runtime.identityManager,
            telemetryProvider = AndroidDeviceTelemetryProvider(
                context = applicationContext,
                diagnostics = runtime.diagnosticsRecorder
            ),
            debuggingAuditProvider = AndroidDebuggingAuditProvider(
                context = applicationContext,
                diagnostics = runtime.diagnosticsRecorder
            ),
            preferencesRepository = CoconutPreferencesRepository(applicationContext),
            diagnostics = runtime.diagnosticsRecorder,
            sessionController = runtime.sessionServiceController,
            batteryOptimizationProvider = AndroidBatteryOptimizationAuditProvider(
                context = applicationContext,
                diagnostics = runtime.diagnosticsRecorder
            ),
            wakeOnLanDispatcher = AndroidWakeOnLanDispatcher(
                diagnostics = runtime.diagnosticsRecorder
            ),
            scopedFileRepository = AndroidScopedFileRepository(
                context = applicationContext,
                diagnostics = runtime.diagnosticsRecorder
            ),
            captureMediaRepository = AndroidCaptureMediaRepository(
                context = applicationContext,
                diagnostics = runtime.diagnosticsRecorder
            ),
            mediaProjectionController = runtime.mediaProjectionController,
            releaseArtifactInspector = AndroidApkReleaseInspector(applicationContext),
            distributionUrlVerifier = AndroidDistributionUrlVerifier(),
            targetHostController = runtime.targetHostServiceController,
            targetHostCoordinator = runtime.targetHostCoordinator,
            localTargetAuditReader = AndroidLocalTargetAuditReader(applicationContext)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CoconutApp(viewModel = viewModel)
        }
    }
}
