package com.mark33.coconut.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mark33.coconut.R
import com.mark33.coconut.app.ui.SettingsScreen
import com.mark33.coconut.app.ui.theme.CoconutTheme
import com.mark33.coconut.connection.ScreenControlScreen
import com.mark33.coconut.dashboard.DashboardScreen
import com.mark33.coconut.diagnostics.DiagnosticsScreen
import com.mark33.coconut.files.DeviceFilesScreen
import com.mark33.coconut.media.CaptureStudioScreen
import com.mark33.coconut.multidevice.DeviceRole
import com.mark33.coconut.multidevice.TargetHostScreen
import com.mark33.coconut.pairing.PairingScreen
import com.mark33.coconut.remotecontrol.PcControlScreen
import com.mark33.coconut.remotecontrol.WakeOnLanMagicPacket
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object DashboardRoute

@Serializable
data object ScreenControlRoute

@Serializable
data object PcControlRoute

@Serializable
data object FilesRoute

@Serializable
data object CaptureRoute

@Serializable
data object TargetHostRoute

@Serializable
data object PairingRoute

@Serializable
data object DiagnosticsRoute

@Serializable
data object SettingsRoute

private data class TopLevelDestination(
    val route: Any,
    val routeClass: kotlin.reflect.KClass<*>,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_LEVEL_DESTINATIONS = listOf(
    TopLevelDestination(
        route = DashboardRoute,
        routeClass = DashboardRoute::class,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_dashboard"
    ),
    TopLevelDestination(
        route = ScreenControlRoute,
        routeClass = ScreenControlRoute::class,
        labelRes = R.string.nav_screen,
        selectedIcon = Icons.Filled.Cast,
        unselectedIcon = Icons.Outlined.Cast,
        testTag = "nav_screen"
    ),
    TopLevelDestination(
        route = PairingRoute,
        routeClass = PairingRoute::class,
        labelRes = R.string.nav_pairing,
        selectedIcon = Icons.Filled.QrCode2,
        unselectedIcon = Icons.Outlined.QrCode2,
        testTag = "nav_pairing"
    ),
    TopLevelDestination(
        route = DiagnosticsRoute,
        routeClass = DiagnosticsRoute::class,
        labelRes = R.string.nav_diagnostics,
        selectedIcon = Icons.Filled.Build,
        unselectedIcon = Icons.Outlined.Build,
        testTag = "nav_diagnostics"
    ),
    TopLevelDestination(
        route = SettingsRoute,
        routeClass = SettingsRoute::class,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoconutApp(viewModel: CoconutViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val diagnosticEvents by viewModel.diagnosticEvents.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(preferences.refreshInterval, lifecycleOwner) {
        val intervalMs = preferences.refreshInterval.intervalMillis ?: return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(intervalMs)
                viewModel.refreshTelemetry(logEvent = false)
            }
        }
    }

    CoconutTheme(themeMode = preferences.themeMode) {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination
        val snackbarHostState = remember { SnackbarHostState() }
        val coroutineScope = rememberCoroutineScope()

        fun navigateTopLevel(route: Any) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        fun showMessage(message: String) {
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isPcControlRoute = currentDestination?.hasRoute(PcControlRoute::class) == true
            val isFilesRoute = currentDestination?.hasRoute(FilesRoute::class) == true
            val isCaptureRoute = currentDestination?.hasRoute(CaptureRoute::class) == true
            val isTargetHostRoute = currentDestination?.hasRoute(TargetHostRoute::class) == true
            val isSubWorkspaceRoute = isPcControlRoute || isFilesRoute || isCaptureRoute || isTargetHostRoute
            val useNavigationRail = maxWidth >= 600.dp && !isSubWorkspaceRoute

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            val titleRes = when {
                                isPcControlRoute -> R.string.title_pc_control
                                isFilesRoute -> R.string.title_device_files
                                isCaptureRoute -> R.string.title_capture_studio
                                isTargetHostRoute -> R.string.title_target_host
                                else -> R.string.app_name
                            }
                            Text(
                                text = stringResource(titleRes),
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        navigationIcon = {
                            if (isSubWorkspaceRoute) {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier.testTag(
                                        when {
                                            isFilesRoute -> "files_back_button"
                                            isCaptureRoute -> "capture_back_button"
                                            isTargetHostRoute -> "target_host_back_button"
                                            else -> "pc_control_back_button"
                                        }
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_navigate_back)
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                },
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail && !isSubWorkspaceRoute) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            TOP_LEVEL_DESTINATIONS.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.routeClass) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            TOP_LEVEL_DESTINATIONS.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.routeClass) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = DashboardRoute,
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxSize()
                        ) {
                            composable<DashboardRoute> {
                                DashboardScreen(
                                    uiState = uiState,
                                    allowlistedAppCount = preferences.allowlistedApps.size,
                                    hasWakeMac = WakeOnLanMagicPacket.normalizeMac(preferences.wakeProfile.macAddress) != null,
                                    grantedFolder = preferences.grantedFolder,
                                    onNavigateToPairing = { navigateTopLevel(PairingRoute) },
                                    onOpenPcControl = {
                                        navController.navigate(PcControlRoute) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenDeviceFiles = {
                                        navController.navigate(FilesRoute) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenCaptureStudio = {
                                        navController.navigate(CaptureRoute) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onRefreshTelemetry = {
                                        viewModel.refreshTelemetry(logEvent = true)
                                        showMessage("Hardware telemetry refreshed.")
                                    },
                                    onSignDeviceSnapshot = {
                                        viewModel.signDeviceTelemetrySnapshot()
                                    },
                                    onStartSession = { viewModel.startPersistentSession() },
                                    onReconnectSession = { viewModel.reconnectPersistentSession() },
                                    onDisconnectSession = { viewModel.disconnectPersistentSession() },
                                    onShowMessage = ::showMessage,
                                    selectedDeviceRole = preferences.deviceRole,
                                    selectedTargetPlatform = preferences.preferredTargetPlatform,
                                    onSelectDeviceRole = { role ->
                                        viewModel.setDeviceRole(role)
                                        showMessage("Device role set to ${role.displayName}.")
                                    },
                                    onSelectTargetPlatform = { platform ->
                                        viewModel.selectTargetPlatform(platform)
                                    },
                                    allowedTargetScopeCount = preferences.targetAllowedScopes.size,
                                    onOpenTargetHost = {
                                        navController.navigate(TargetHostRoute) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable<TargetHostRoute> {
                                TargetHostScreen(
                                    uiState = uiState,
                                    preferences = preferences,
                                    onStartHost = { viewModel.startTargetHostStandby() },
                                    onStopHost = {
                                        viewModel.stopTargetHostStandby("Stopped by owner in Target Host workspace")
                                        showMessage("Target Host standby stopped.")
                                    },
                                    onRevokeHostAndGrants = { viewModel.revokeTargetHostGrants() },
                                    onRefreshAudit = { viewModel.refreshLocalTargetAudit(logEvent = true) },
                                    onSwitchToDualRole = { viewModel.setDeviceRole(DeviceRole.BOTH) },
                                    onNavigateToPairing = {
                                        navController.popBackStack()
                                        navigateTopLevel(PairingRoute)
                                    },
                                    onToggleAllowedScope = { viewModel.toggleTargetAllowedScope(it) },
                                    onClearAllScopes = { viewModel.clearAllTargetAllowedScopes() },
                                    onShowMessage = ::showMessage
                                )
                            }
                            composable<CaptureRoute> {
                                CaptureStudioScreen(
                                    uiState = uiState,
                                    onSyncPermissions = { cam, mic ->
                                        viewModel.syncCapturePermissions(cam, mic)
                                    },
                                    onSelectMode = { viewModel.selectCaptureMode(it) },
                                    onSetIncludeVideoAudio = { viewModel.setIncludeVideoAudio(it) },
                                    onRequestStartCameraSession = { viewModel.requestStartCameraSession() },
                                    onCloseCameraSession = { viewModel.closeCameraSession() },
                                    onToggleLens = { viewModel.toggleCameraLens() },
                                    onToggleTorch = { viewModel.toggleStandaloneTorch() },
                                    onCreateOutputFile = { viewModel.createCaptureOutputFile(it) },
                                    onPhotoTriggered = { viewModel.onPhotoCaptureTriggered() },
                                    onVideoStarted = { viewModel.onVideoRecordingStarted() },
                                    onVideoTick = { viewModel.onVideoRecordingTick(it) },
                                    onAudioStarted = { viewModel.onAudioRecordingStarted() },
                                    onAudioTick = { sec, amp -> viewModel.onAudioRecordingTick(sec, amp) },
                                    onCaptureFinalized = { file, kind, duration ->
                                        viewModel.onCaptureFinalized(file, kind, duration)
                                    },
                                    onCaptureError = { viewModel.onCaptureError(it) },
                                    onAppBackgrounded = { viewModel.onCaptureAppBackgrounded() },
                                    onVerifyAssetIntegrity = { viewModel.verifyCapturedAssetIntegrity(it) },
                                    onDeleteAsset = { viewModel.deleteCapturedAsset(it) },
                                    onShowMessage = ::showMessage
                                )
                            }
                            composable<FilesRoute> {
                                DeviceFilesScreen(
                                    uiState = uiState,
                                    preferences = preferences,
                                    onFolderTreeGranted = { viewModel.onFolderTreeGranted(it) },
                                    onLoadFolderRoot = { viewModel.loadGrantedFolderRoot() },
                                    onOpenSubfolder = { viewModel.openSubfolder(it) },
                                    onNavigateUp = { viewModel.navigateFolderUp() },
                                    onNavigateBreadcrumb = { viewModel.navigateToBreadcrumb(it) },
                                    onRefreshFolder = { viewModel.refreshCurrentFolder() },
                                    onRevokeFolder = { viewModel.revokeGrantedFolder() },
                                    onStageTransferOffer = { viewModel.stageTransferOffer(it) },
                                    onConfirmDeleteFile = { item, confirmed ->
                                        viewModel.confirmAndDeleteFile(item, confirmed)
                                    },
                                    onShowMessage = ::showMessage
                                )
                            }
                            composable<PcControlRoute> {
                                PcControlScreen(
                                    uiState = uiState,
                                    preferences = preferences,
                                    onSignPcControlAction = { viewModel.signPcControlAction(it) },
                                    onAddAllowlistedApp = { appId, displayName, category ->
                                        viewModel.addAllowlistedApp(appId, displayName, category)
                                    },
                                    onRemoveAllowlistedApp = { viewModel.removeAllowlistedApp(it) },
                                    onSaveWakeProfile = { host, mac, ip, port ->
                                        viewModel.saveWakeTargetProfile(host, mac, ip, port)
                                    },
                                    onToggleWakeChecklist = { viewModel.toggleWakeChecklistItem(it) },
                                    onRefreshNetworkAudit = { viewModel.refreshDebuggingReadiness(logEvent = false) },
                                    onSendMagicPacket = { viewModel.sendWakeOnLanMagicPacket() },
                                    onNavigateToPairing = {
                                        navController.popBackStack()
                                        navigateTopLevel(PairingRoute)
                                    },
                                    onShowMessage = ::showMessage
                                )
                            }
                            composable<ScreenControlRoute> {
                                ScreenControlScreen(
                                    uiState = uiState,
                                    onSelectTransport = { viewModel.selectPreferredScreenTransport(it) },
                                    onRefreshDebuggingChecks = { viewModel.refreshDebuggingReadiness(logEvent = true) },
                                    onSignScreenCommand = {
                                        viewModel.signScreenCommand(it)
                                        showMessage("Signed ${it.messageType} locally (Windows companion offline).")
                                    },
                                    onSignFallbackEnvelope = { viewModel.signScreenFallbackEnvelope(it) },
                                    onMediaProjectionConsentGranted = { resultCode, data ->
                                        viewModel.startMediaProjectionFallback(resultCode, data)
                                    },
                                    onMediaProjectionConsentDenied = { reason ->
                                        viewModel.onMediaProjectionConsentDenied(reason)
                                    },
                                    onStopMediaProjection = {
                                        viewModel.stopMediaProjectionFallback("Stopped by owner in Screen tab")
                                    },
                                    onNavigateToPairing = { navigateTopLevel(PairingRoute) },
                                    onInspectScrcpyFailover = { viewModel.inspectScrcpyFailoverStep() },
                                    onInspectConsentGate = { viewModel.inspectConsentGatePreview() },
                                    onInspectConsentDenied = { viewModel.inspectDegradedRecoveryPreview() },
                                    onResetFailoverState = {
                                        viewModel.resetScreenFailoverState()
                                        showMessage("Screen failover state reset to Idle.")
                                    },
                                    onShowMessage = ::showMessage
                                )
                            }
                            composable<PairingRoute> {
                                PairingScreen(
                                    uiState = uiState,
                                    onGenerateIdentity = { viewModel.generateIdentity() },
                                    onStartPairingOffer = { viewModel.startPairingOffer() },
                                    onCancelPairingOffer = { viewModel.cancelPairingOffer() },
                                    onRevokeIdentity = { viewModel.revokeIdentity() },
                                    onSignPairingChallenge = { viewModel.signPairingChallenge(it) },
                                    onClearSignedPairingResponse = { viewModel.clearSignedPairingResponse() },
                                    onCreateWindowsProofChallenge = { viewModel.createWindowsProofChallenge(it) },
                                    onClearWindowsProofChallenge = { viewModel.clearWindowsProofChallenge() },
                                    onTrustWindowsPeer = { viewModel.trustWindowsPeer(it) },
                                    onForgetWindowsPeer = { viewModel.forgetWindowsPeer(it) },
                                    onShowMessage = ::showMessage
                                )
                            }
                            composable<DiagnosticsRoute> {
                                DiagnosticsScreen(
                                    uiState = uiState,
                                    events = diagnosticEvents,
                                    completedDeviceQaIds = preferences.completedDeviceQaIds,
                                    onRunSelfCheck = {
                                        viewModel.runDiagnosticsSelfCheck()
                                        showMessage("Diagnostics self-check complete.")
                                    },
                                    onRefreshBatteryAudit = {
                                        viewModel.refreshBatteryOptimization(logEvent = false)
                                    },
                                    onToggleDeviceQaItem = { viewModel.toggleDeviceQaItem(it) },
                                    onResetDeviceQaChecklist = { viewModel.resetDeviceQaChecklist() },
                                    onOpenSettingsReleaseCenter = { navigateTopLevel(SettingsRoute) },
                                    onClearLogs = {
                                        viewModel.clearDiagnosticsLog()
                                        showMessage("Local diagnostic log cleared.")
                                    },
                                    onShowMessage = ::showMessage
                                )
                            }
                            composable<SettingsRoute> {
                                SettingsScreen(
                                    uiState = uiState,
                                    preferences = preferences,
                                    onSelectTheme = { viewModel.setThemeMode(it) },
                                    onSelectRefreshInterval = { viewModel.setRefreshInterval(it) },
                                    onSaveReferenceTag = { viewModel.setCompanionReferenceTag(it) },
                                    onResetPreferences = { viewModel.resetPreferences() },
                                    onShowMessage = ::showMessage,
                                    onComputeApkSha256 = { viewModel.computeInstalledApkSha256() },
                                    onVerifyLiveUrl = { viewModel.verifyClassHubDownloadUrl() },
                                    onToggleReleaseGate = { viewModel.toggleReleaseGateConfirmation(it) },
                                    onResetReleaseGates = { viewModel.resetReleaseGateConfirmations() },
                                    onSelectDeviceRole = { viewModel.setDeviceRole(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
