package com.mark33.coconut.app

import android.content.Context
import com.mark33.coconut.connection.AndroidMediaProjectionController
import com.mark33.coconut.connection.AndroidSessionServiceController
import com.mark33.coconut.connection.MediaProjectionController
import com.mark33.coconut.connection.MediaProjectionRuntimeState
import com.mark33.coconut.connection.PersistentSessionCoordinator
import com.mark33.coconut.connection.SessionServiceController
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import com.mark33.coconut.multidevice.AndroidTargetHostServiceController
import com.mark33.coconut.multidevice.TargetHostCoordinator
import com.mark33.coconut.multidevice.TargetHostServiceController
import com.mark33.coconut.pairing.KeystoreIdentityManager

/**
 * Process-scoped runtime graph shared between MainActivity/ViewModel and Coconut foreground services.
 * Decouples foreground service state and diagnostics from Activity UI lifecycle.
 */
class CoconutRuntime private constructor(appContext: Context) {

    val diagnosticsRecorder: DiagnosticsRecorder = DiagnosticsRecorder()
    val identityManager: KeystoreIdentityManager = KeystoreIdentityManager()

    val sessionCoordinator: PersistentSessionCoordinator = PersistentSessionCoordinator(
        diagnostics = diagnosticsRecorder,
        hasLocalIdentityProvider = { identityManager.loadExistingIdentity() != null }
    )

    val sessionServiceController: SessionServiceController = AndroidSessionServiceController(
        context = appContext,
        coordinator = sessionCoordinator
    )

    val mediaProjectionRuntimeState: MediaProjectionRuntimeState = MediaProjectionRuntimeState(
        diagnostics = diagnosticsRecorder
    )

    val mediaProjectionController: MediaProjectionController = AndroidMediaProjectionController(
        context = appContext,
        runtimeState = mediaProjectionRuntimeState
    )

    val targetHostCoordinator: TargetHostCoordinator = TargetHostCoordinator(
        diagnostics = diagnosticsRecorder
    )

    val targetHostServiceController: TargetHostServiceController = AndroidTargetHostServiceController(
        context = appContext,
        coordinator = targetHostCoordinator
    )

    companion object {
        @Volatile
        private var instance: CoconutRuntime? = null

        fun get(context: Context): CoconutRuntime {
            return instance ?: synchronized(this) {
                instance ?: CoconutRuntime(context.applicationContext).also { instance = it }
            }
        }
    }
}
