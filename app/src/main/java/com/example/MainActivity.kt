package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.GameTurboViewModel
import com.example.ui.screens.RecorderScreen
import com.example.ui.screens.SpaceScreen
import com.example.ui.screens.TelemetryScreen
import com.example.ui.screens.TuningScreen
import com.example.ui.theme.GameTurboTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
sealed interface TurboRoute {
    @Serializable
    data object Space : TurboRoute

    @Serializable
    data object Telemetry : TurboRoute

    @Serializable
    data object Recorder : TurboRoute

    @Serializable
    data object Settings : TurboRoute
}

private data class NavDestinationItem(
    val route: TurboRoute,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {

    private var requestedTabState by mutableStateOf<String?>(null)
    private var lastKeepAwake: Boolean? = null
    private var lastSustainedMode: Boolean? = null
    private var lastAppliedBrightness: Float? = null
    private var lastAppliedDisplayModeId: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedTabState = intent?.getStringExtra(EXTRA_OPEN_TAB)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianSurface.toArgb())
        )
        setContent {
            val sharedViewModel: GameTurboViewModel = viewModel()
            val rootState by sharedViewModel.uiState.collectAsStateWithLifecycle()
            GameTurboTheme(performanceMode = rootState.globalSettings.performanceModeEnabled) {
                GameTurboApp(
                    requestedTab = requestedTabState,
                    onConsumedRequestedTab = { requestedTabState = null },
                    onApplyWindowSettings = { keepAwake, useBrightnessOverride, brightness, targetFps, performanceMode ->
                        if (lastKeepAwake != keepAwake) {
                            lastKeepAwake = keepAwake
                            if (keepAwake) {
                                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            } else {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            }
                        }
                        val desiredSustained = !performanceMode && keepAwake
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && lastSustainedMode != desiredSustained) {
                            lastSustainedMode = desiredSustained
                            runCatching {
                                window.setSustainedPerformanceMode(desiredSustained)
                            }
                        }
                        val desiredBrightness = if (useBrightnessOverride) {
                            brightness.coerceIn(0.05f, 1.0f)
                        } else {
                            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                        }
                        val desiredModeId = if (targetFps > 0) {
                            val dm = getSystemService(DISPLAY_SERVICE) as DisplayManager
                            val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
                            display?.supportedModes?.firstOrNull {
                                it.refreshRate.roundToInt() == targetFps
                            }?.modeId ?: 0
                        } else {
                            0
                        }
                        if (lastAppliedBrightness != desiredBrightness || lastAppliedDisplayModeId != desiredModeId) {
                            lastAppliedBrightness = desiredBrightness
                            lastAppliedDisplayModeId = desiredModeId
                            val lp = window.attributes
                            lp.screenBrightness = desiredBrightness
                            lp.preferredDisplayModeId = desiredModeId
                            window.attributes = lp
                        }
                    },
                    viewModel = sharedViewModel
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requestedTabState = intent.getStringExtra(EXTRA_OPEN_TAB)
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
    }
}

@Composable
private fun GameTurboApp(
    requestedTab: String?,
    onConsumedRequestedTab: () -> Unit,
    onApplyWindowSettings: (Boolean, Boolean, Float, Int, Boolean) -> Unit,
    viewModel: GameTurboViewModel
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.startMonitorService()
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshSystemControlState()
        if (!granted) {
            // Surface helpful hint via Snackbar
        }
    }

    val startMonitorWithPermissionCheck: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startMonitorService()
        }
    }

    val requestMicPermission: () -> Unit = {
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemControlState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.globalSettings, state.telemetry.supportedRefreshRates) {
        val maxHz = state.telemetry.supportedRefreshRates.maxOrNull() ?: 60
        val effectiveKeepAwake = state.globalSettings.keepScreenOnInApp || state.globalSettings.performanceModeEnabled
        val effectiveFps = if (state.globalSettings.performanceModeEnabled) maxHz else state.globalSettings.targetFpsLock
        onApplyWindowSettings(
            effectiveKeepAwake,
            state.globalSettings.useWindowBrightnessOverride,
            state.globalSettings.windowBrightness,
            effectiveFps,
            state.globalSettings.performanceModeEnabled
        )
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val destinations = remember {
        listOf(
            NavDestinationItem(
                route = TurboRoute.Space,
                labelRes = R.string.nav_space,
                selectedIcon = Icons.Filled.SportsEsports,
                unselectedIcon = Icons.Outlined.SportsEsports,
                testTag = "nav_space"
            ),
            NavDestinationItem(
                route = TurboRoute.Telemetry,
                labelRes = R.string.nav_telemetry,
                selectedIcon = Icons.Filled.MonitorHeart,
                unselectedIcon = Icons.Outlined.MonitorHeart,
                testTag = "nav_telemetry"
            ),
            NavDestinationItem(
                route = TurboRoute.Recorder,
                labelRes = R.string.nav_recorder,
                selectedIcon = Icons.Filled.FiberManualRecord,
                unselectedIcon = Icons.Outlined.FiberManualRecord,
                testTag = "nav_recorder"
            ),
            NavDestinationItem(
                route = TurboRoute.Settings,
                labelRes = R.string.nav_settings,
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_settings"
            )
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val navigateTo: (TurboRoute) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(requestedTab) {
        when (requestedTab) {
            "settings" -> {
                navigateTo(TurboRoute.Settings)
                onConsumedRequestedTab()
            }
            "recorder" -> {
                navigateTo(TurboRoute.Recorder)
                onConsumedRequestedTab()
            }
            "telemetry" -> {
                navigateTo(TurboRoute.Telemetry)
                onConsumedRequestedTab()
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(containerColor = ObsidianSurface) {
                        destinations.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(item.route::class)
                            } == true
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(item.testTag)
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
                    NavigationRail(containerColor = ObsidianSurface) {
                        destinations.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(item.route::class)
                            } == true
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = TurboRoute.Space,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<TurboRoute.Space> {
                        SpaceScreen(
                            state = state,
                            onLaunchGame = viewModel::launchGameWithTurbo,
                            onLaunchAnyApp = viewModel::launchAnyInstalledApp,
                            onTogglePinApp = viewModel::togglePinApp,
                            onSaveGameProfile = viewModel::saveGameProfile,
                            onSelectGlobalMode = viewModel::selectGlobalMode,
                            onTogglePerformanceMode = viewModel::togglePerformanceMode,
                            onRefreshApps = viewModel::refreshInstalledApps,
                            onStartMonitor = startMonitorWithPermissionCheck,
                            onStopMonitor = viewModel::stopMonitorService,
                            onTogglePreviewOverlay = viewModel::togglePreviewOverlay,
                            onOpenUsageAccessSettings = viewModel::openUsageAccessSettings,
                            onOpenOverlaySettings = viewModel::openOverlaySettings,
                            onCleanMemory = viewModel::cleanMemoryNow
                        )
                    }
                    composable<TurboRoute.Telemetry> {
                        TelemetryScreen(
                            state = state,
                            onMeasurePing = viewModel::measurePing
                        )
                    }
                    composable<TurboRoute.Recorder> {
                        RecorderScreen(
                            state = state,
                            onToggleScreenRecord = viewModel::toggleScreenRecording,
                            onToggleRecordPause = viewModel::toggleRecordPause,
                            onToggleRecordMicMute = viewModel::toggleRecordMicMute,
                            onUpdateRecordingSettings = viewModel::updateRecordingSettings,
                            onUpdateGlobalSettings = viewModel::updateGlobalSettings,
                            onDeleteRecording = viewModel::deleteRecording,
                            onSelectVoicePreset = viewModel::selectVoicePreset,
                            onToggleVoiceMonitor = viewModel::toggleVoiceMonitor,
                            onToggleVoiceClipRecord = viewModel::toggleVoiceClipRecording,
                            onShareVoiceClip = viewModel::shareLastVoiceClip,
                            onRequestMicPermission = requestMicPermission
                        )
                    }
                    composable<TurboRoute.Settings> {
                        TuningScreen(
                            state = state,
                            onSelectMode = viewModel::selectGlobalMode,
                            onTogglePerformanceMode = viewModel::togglePerformanceMode,
                            onSetTargetFpsLock = viewModel::setTargetFpsLock,
                            onSetDndEnabled = viewModel::setDndEnabled,
                            onOpenDndSettings = viewModel::openDndAccessSettings,
                            onOpenUsageAccess = viewModel::openUsageAccessSettings,
                            onOpenOverlaySettings = viewModel::openOverlaySettings,
                            onOpenNotificationAccess = viewModel::openNotificationAccessSettings,
                            onRequestMicPermission = requestMicPermission,
                            onSetMediaVolume = viewModel::setMediaVolumePercent,
                            onSetSidebarEdge = viewModel::setSidebarEdge,
                            onToggleSidebarQuickApp = viewModel::toggleSidebarQuickApp,
                            onMoveSidebarQuickApp = viewModel::moveSidebarQuickApp,
                            onCleanMemory = viewModel::cleanMemoryNow,
                            onTestTurboSound = viewModel::playTestTurboSound,
                            onPreviewGamingNotification = viewModel::previewGamingNotification,
                            onPreviewCallPopup = viewModel::previewIncomingCallPopup,
                            onUpdateGlobalSettings = viewModel::updateGlobalSettings
                        )
                    }
                }
            }
        }
    }
}
