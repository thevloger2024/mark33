package com.mark33.coconut.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.mark33.coconut.connection.AndroidDebuggingAuditProvider
import com.mark33.coconut.core.CoconutPreferencesRepository
import com.mark33.coconut.dashboard.AndroidDeviceTelemetryProvider
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import com.mark33.coconut.pairing.KeystoreIdentityManager

class MainActivity : ComponentActivity() {

    private val diagnosticsRecorder by lazy { DiagnosticsRecorder() }

    private val viewModel: CoconutViewModel by viewModels {
        CoconutViewModel.Factory(
            identityStore = KeystoreIdentityManager(),
            telemetryProvider = AndroidDeviceTelemetryProvider(
                context = applicationContext,
                diagnostics = diagnosticsRecorder
            ),
            debuggingAuditProvider = AndroidDebuggingAuditProvider(
                context = applicationContext,
                diagnostics = diagnosticsRecorder
            ),
            preferencesRepository = CoconutPreferencesRepository(applicationContext),
            diagnostics = diagnosticsRecorder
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
