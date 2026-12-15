package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CleanMemoryResult
import com.example.data.model.DeviceTelemetry
import com.example.data.model.GameProfile
import com.example.data.model.GlobalTurboSettings
import com.example.data.model.HardwareRecordingProfile
import com.example.data.model.InstalledAppInfo
import com.example.data.model.PingProbeState
import com.example.data.model.RecordingFileItem
import com.example.data.model.RecordingSettings
import com.example.data.model.RecordingStatus
import com.example.data.model.SidebarEdge
import com.example.data.model.TurboProfileMode
import com.example.data.model.TurboSessionStatus
import com.example.data.model.VoicePreset
import com.example.data.repository.TurboPreferencesRepository
import com.example.data.system.HardwareCapabilityDetector
import com.example.data.system.MemoryCleaner
import com.example.data.system.SystemControlManager
import com.example.data.system.SystemTelemetryMonitor
import com.example.data.system.TurboSoundEngine
import com.example.data.system.VoiceChangerEngine
import com.example.data.system.VoiceEngineState
import com.example.service.GameTurboOverlayService
import com.example.service.GameTurboSessionState
import com.example.service.ScreenRecordConsentActivity
import com.example.service.ScreenRecordService
import com.example.service.ScreenRecordState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PinnedGameItem(
    val app: InstalledAppInfo,
    val profile: GameProfile
)

data class GameTurboUiState(
    val isLoadingApps: Boolean = true,
    val allLaunchableApps: List<InstalledAppInfo> = emptyList(),
    val pinnedGames: List<PinnedGameItem> = emptyList(),
    val pinnedPackageNames: Set<String> = emptySet(),
    val sidebarQuickApps: List<String> = emptyList(),
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val pingState: PingProbeState = PingProbeState.Idle,
    val globalSettings: GlobalTurboSettings = GlobalTurboSettings(),
    val recordingSettings: RecordingSettings = RecordingSettings(),
    val hardwareRecordingProfile: HardwareRecordingProfile? = null,
    val recordingStatus: RecordingStatus = RecordingStatus(),
    val savedRecordings: List<RecordingFileItem> = emptyList(),
    val voiceState: VoiceEngineState = VoiceEngineState(),
    val lastCleanResult: CleanMemoryResult? = null,
    val isCleaningMemory: Boolean = false,
    val dndAccessGranted: Boolean = false,
    val dndCurrentlyActive: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val micPermissionGranted: Boolean = false,
    val notificationAccessGranted: Boolean = false,
    val mediaVolumePercent: Int = 70,
    val sessionStatus: TurboSessionStatus = TurboSessionStatus()
)

class GameTurboViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = TurboPreferencesRepository(application)
    private val telemetryMonitor = SystemTelemetryMonitor(application)
    private val controlManager = SystemControlManager(application)
    private val capabilityDetector = HardwareCapabilityDetector(application)
    private val memoryCleaner = MemoryCleaner(application)

    private val installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val isLoadingApps = MutableStateFlow(true)
    private val telemetry = MutableStateFlow(telemetryMonitor.readSnapshot())
    private val pingState = MutableStateFlow<PingProbeState>(PingProbeState.Idle)
    private val hardwareProfile = MutableStateFlow(capabilityDetector.detectRecordingProfile())
    private val savedRecordings = MutableStateFlow<List<RecordingFileItem>>(emptyList())
    private val lastCleanResult = MutableStateFlow<CleanMemoryResult?>(null)
    private val isCleaningMemory = MutableStateFlow(false)
    private val systemControlState = MutableStateFlow(readSystemControlSnapshot())

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val appInventoryFlow = combine(
        isLoadingApps,
        installedApps,
        repository.pinnedPackagesFlow,
        repository.gameProfilesFlow,
        repository.sidebarQuickAppsFlow
    ) { loading, apps, pinnedPackages, profiles, quickApps ->
        val pinnedItems = apps
            .filter { it.packageName in pinnedPackages }
            .map { app ->
                val profile = profiles[app.packageName] ?: GameProfile(packageName = app.packageName)
                PinnedGameItem(app = app, profile = profile)
            }
            .sortedWith(
                compareByDescending<PinnedGameItem> { it.profile.lastLaunchedMillis }
                    .thenBy { it.app.label.lowercase() }
            )
        InventorySnapshot(loading, apps, pinnedItems, pinnedPackages, quickApps)
    }

    private val mediaAndCleanFlow = combine(
        repository.recordingSettingsFlow,
        hardwareProfile,
        ScreenRecordState.status,
        savedRecordings,
        VoiceChangerEngine.state,
        lastCleanResult,
        isCleaningMemory
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        MediaSnapshot(
            recSettings = values[0] as RecordingSettings,
            hwProfile = values[1] as HardwareRecordingProfile,
            recStatus = values[2] as RecordingStatus,
            savedList = values[3] as List<RecordingFileItem>,
            voice = values[4] as VoiceEngineState,
            cleanResult = values[5] as CleanMemoryResult?,
            isCleaning = values[6] as Boolean
        )
    }

    val uiState: StateFlow<GameTurboUiState> = combine(
        appInventoryFlow,
        telemetry,
        pingState,
        repository.globalSettingsFlow,
        systemControlState,
        GameTurboSessionState.status,
        mediaAndCleanFlow
    ) { values ->
        val inventory = values[0] as InventorySnapshot
        val deviceTelemetry = values[1] as DeviceTelemetry
        val ping = values[2] as PingProbeState
        val global = values[3] as GlobalTurboSettings
        val sysState = values[4] as SystemControlSnapshot
        val session = values[5] as TurboSessionStatus
        val media = values[6] as MediaSnapshot

        GameTurboUiState(
            isLoadingApps = inventory.isLoading,
            allLaunchableApps = inventory.apps,
            pinnedGames = inventory.pinnedItems,
            pinnedPackageNames = inventory.pinnedPackages,
            sidebarQuickApps = inventory.quickApps,
            telemetry = deviceTelemetry,
            pingState = ping,
            globalSettings = global,
            recordingSettings = media.recSettings,
            hardwareRecordingProfile = media.hwProfile,
            recordingStatus = media.recStatus,
            savedRecordings = media.savedList,
            voiceState = media.voice,
            lastCleanResult = media.cleanResult,
            isCleaningMemory = media.isCleaning,
            dndAccessGranted = sysState.dndGranted,
            dndCurrentlyActive = sysState.dndActive,
            usageAccessGranted = sysState.usageGranted,
            overlayPermissionGranted = sysState.overlayGranted,
            micPermissionGranted = sysState.micGranted,
            notificationAccessGranted = sysState.notificationAccessGranted,
            mediaVolumePercent = sysState.mediaVolumePercent,
            sessionStatus = session
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GameTurboUiState()
    )

    init {
        refreshInstalledApps()
        refreshSavedRecordings()
        startTelemetryPolling()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            isLoadingApps.value = true
            val apps = telemetryMonitor.loadLaunchableApps()
            installedApps.value = apps
            val detectedGames = apps.filter { it.isGameCategory }.map { it.packageName }
            repository.ensureDefaultGamesPinned(detectedGames)
            repository.ensureDefaultSidebarQuickApps(apps.take(6).map { it.packageName })
            isLoadingApps.value = false
        }
    }

    fun refreshSavedRecordings() {
        viewModelScope.launch {
            savedRecordings.value = ScreenRecordState.loadSavedRecordings(appContext)
        }
    }

    fun refreshSystemControlState() {
        systemControlState.value = readSystemControlSnapshot()
        telemetry.value = telemetryMonitor.readSnapshot()
        hardwareProfile.value = capabilityDetector.detectRecordingProfile()
        refreshSavedRecordings()
    }

    private fun startTelemetryPolling() {
        viewModelScope.launch {
            var prevRecording = false
            while (isActive) {
                telemetry.value = telemetryMonitor.readSnapshot()
                systemControlState.value = readSystemControlSnapshot()
                val recNow = ScreenRecordState.status.value.isRecording
                if (prevRecording && !recNow) {
                    refreshSavedRecordings()
                }
                prevRecording = recNow
                delay(1500L)
            }
        }
    }

    private fun readSystemControlSnapshot(): SystemControlSnapshot {
        val micGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        return SystemControlSnapshot(
            dndGranted = controlManager.isDndAccessGranted(),
            dndActive = controlManager.isDndEnabled(),
            usageGranted = controlManager.isUsageStatsGranted(),
            overlayGranted = controlManager.isOverlayPermissionGranted(),
            micGranted = micGranted,
            notificationAccessGranted = controlManager.isNotificationListenerEnabled(),
            mediaVolumePercent = controlManager.getMediaVolumePercent()
        )
    }

    fun togglePinApp(packageName: String, pinned: Boolean) {
        viewModelScope.launch {
            repository.setAppPinned(packageName, pinned)
        }
    }

    fun saveGameProfile(profile: GameProfile) {
        viewModelScope.launch {
            repository.saveGameProfile(profile)
            _events.tryEmit("Saved ${profile.profileMode.title} profile")
        }
    }

    fun launchGameWithTurbo(item: PinnedGameItem) {
        viewModelScope.launch {
            val global = uiState.value.globalSettings
            val profile = item.profile

            if (global.autoApplyProfileOnLaunch) {
                controlManager.setMediaVolumePercent(profile.mediaVolumePercent)
                if (profile.enableDndOnLaunch && controlManager.isDndAccessGranted()) {
                    controlManager.setDndEnabled(true)
                }
            }

            if (global.autoCleanOnGameLaunch) {
                memoryCleaner.cleanMemoryAndCache(protectedPackages = setOf(item.app.packageName))
            }

            if (global.launchSoundEnabled) {
                TurboSoundEngine.playTurboRev(appContext)
            }

            GameTurboOverlayService.notifyGameLaunched(
                context = appContext,
                packageName = item.app.packageName,
                label = item.app.label
            )

            repository.recordGameLaunch(item.app.packageName)
            systemControlState.value = readSystemControlSnapshot()

            val launched = controlManager.launchInstalledApp(item.app.packageName)
            if (!launched) {
                _events.tryEmit("Unable to launch ${item.app.label}")
            }
        }
    }

    fun playTestTurboSound() {
        TurboSoundEngine.playTurboRev(appContext, forceTest = true)
    }

    fun launchAnyInstalledApp(app: InstalledAppInfo) {
        viewModelScope.launch {
            val existing = uiState.value.pinnedGames.find { it.app.packageName == app.packageName }
            if (existing != null) {
                launchGameWithTurbo(existing)
            } else {
                val launched = controlManager.launchInstalledApp(app.packageName)
                _events.tryEmit(if (launched) "Launched ${app.label}" else "Unable to launch ${app.label}")
            }
        }
    }

    fun cleanMemoryNow() {
        if (isCleaningMemory.value) return
        viewModelScope.launch {
            isCleaningMemory.value = true
            val activePkg = uiState.value.sessionStatus.detectedPackageName
            val protected = activePkg?.let { setOf(it) } ?: emptySet()
            val result = memoryCleaner.cleanMemoryAndCache(protectedPackages = protected)
            lastCleanResult.value = result
            telemetry.value = telemetryMonitor.readSnapshot()
            isCleaningMemory.value = false
            _events.tryEmit(
                "Cleaned ${result.clearedCacheKb} KB cache • ${result.freedRamMb} MB RAM freed"
            )
        }
    }

    fun startMonitorService() {
        GameTurboOverlayService.sendAction(appContext, GameTurboOverlayService.ACTION_START_MONITOR)
        _events.tryEmit("Game Turbo detector active")
    }

    fun stopMonitorService() {
        GameTurboOverlayService.sendAction(appContext, GameTurboOverlayService.ACTION_STOP_MONITOR)
        _events.tryEmit("Game Turbo detector stopped")
    }

    fun togglePreviewOverlay() {
        if (!controlManager.isOverlayPermissionGranted()) {
            controlManager.openOverlayPermissionSettings()
            _events.tryEmit("Grant Display Over Other Apps to use the floating edge bar")
            return
        }
        val active = uiState.value.sessionStatus.previewOverlayActive
        val action = if (active) {
            GameTurboOverlayService.ACTION_HIDE_PREVIEW
        } else {
            GameTurboOverlayService.ACTION_SHOW_PREVIEW
        }
        GameTurboOverlayService.sendAction(appContext, action)
    }

    fun setSidebarEdge(edge: SidebarEdge) {
        viewModelScope.launch {
            repository.updateGlobalSettings { it.copy(sidebarEdge = edge) }
            if (uiState.value.sessionStatus.serviceRunning) {
                GameTurboOverlayService.sendAction(appContext, GameTurboOverlayService.ACTION_REFRESH_EDGE)
            }
        }
    }

    fun selectGlobalMode(mode: TurboProfileMode) {
        viewModelScope.launch {
            val supportedMax = uiState.value.telemetry.displayRefreshHz
            val lockedFps = minOf(mode.preferredFps, supportedMax).coerceAtLeast(60)
            repository.updateGlobalSettings { current ->
                current.copy(
                    activeMode = mode,
                    keepScreenOnInApp = mode.defaultKeepAwake,
                    windowBrightness = mode.defaultBrightnessBoost,
                    targetFpsLock = lockedFps
                )
            }
            controlManager.setMediaVolumePercent(mode.defaultVolumePercent)
            systemControlState.value = readSystemControlSnapshot()
            _events.tryEmit("${mode.title} mode ($lockedFps FPS target) applied")
        }
    }

    fun setTargetFpsLock(fps: Int) {
        viewModelScope.launch {
            repository.updateGlobalSettings { it.copy(targetFpsLock = fps) }
            _events.tryEmit(if (fps == 0) "FPS Target: Auto" else "FPS Stability Target: $fps FPS")
        }
    }

    fun togglePerformanceMode() {
        viewModelScope.launch {
            val current = uiState.value.globalSettings
            val enable = !current.performanceModeEnabled
            val maxHz = uiState.value.telemetry.supportedRefreshRates.maxOrNull() ?: 60
            repository.updateGlobalSettings { settings ->
                if (enable) {
                    settings.copy(
                        performanceModeEnabled = true,
                        activeMode = TurboProfileMode.ESPORTS,
                        targetFpsLock = maxHz,
                        keepScreenOnInApp = true
                    )
                } else {
                    settings.copy(
                        performanceModeEnabled = false,
                        activeMode = TurboProfileMode.BALANCED,
                        targetFpsLock = minOf(60, maxHz)
                    )
                }
            }
            if (enable) {
                val activePkg = uiState.value.sessionStatus.detectedPackageName
                val protected = activePkg?.let { setOf(it) } ?: emptySet()
                memoryCleaner.cleanMemoryAndCache(protectedPackages = protected)
                telemetry.value = telemetryMonitor.readSnapshot()
                _events.tryEmit("Performance Mode ON ($maxHz Hz) • Higher battery drain & heat expected")
            } else {
                _events.tryEmit("Performance Mode OFF • Balanced power mode restored")
            }
        }
    }

    fun toggleSidebarQuickApp(packageName: String) {
        viewModelScope.launch {
            val currentCount = uiState.value.sidebarQuickApps.size
            val alreadyAdded = packageName in uiState.value.sidebarQuickApps
            if (!alreadyAdded && currentCount >= TurboPreferencesRepository.MAX_SIDEBAR_QUICK_APPS) {
                _events.tryEmit("Sidebar limit reached (${TurboPreferencesRepository.MAX_SIDEBAR_QUICK_APPS} apps max)")
                return@launch
            }
            repository.toggleSidebarQuickApp(packageName)
        }
    }

    fun moveSidebarQuickApp(packageName: String, delta: Int) {
        viewModelScope.launch {
            repository.moveSidebarQuickApp(packageName, delta)
        }
    }

    fun setDndEnabled(enabled: Boolean) {
        if (!controlManager.isDndAccessGranted()) {
            controlManager.openDndAccessSettings()
            return
        }
        controlManager.setDndEnabled(enabled)
        systemControlState.value = readSystemControlSnapshot()
    }

    fun openDndAccessSettings() {
        controlManager.openDndAccessSettings()
    }

    fun openUsageAccessSettings() {
        controlManager.openUsageAccessSettings()
    }

    fun openOverlaySettings() {
        controlManager.openOverlayPermissionSettings()
    }

    fun openNotificationAccessSettings() {
        controlManager.openNotificationListenerSettings()
    }

    fun previewGamingNotification() {
        if (!controlManager.isOverlayPermissionGranted()) {
            controlManager.openOverlayPermissionSettings()
            _events.tryEmit("Grant Display Over Other Apps to preview floating notifications")
            return
        }
        GameTurboOverlayService.sendAction(appContext, GameTurboOverlayService.ACTION_PREVIEW_NOTIFICATION)
    }

    fun previewIncomingCallPopup() {
        if (!controlManager.isOverlayPermissionGranted()) {
            controlManager.openOverlayPermissionSettings()
            _events.tryEmit("Grant Display Over Other Apps to preview call popup")
            return
        }
        GameTurboOverlayService.sendAction(appContext, GameTurboOverlayService.ACTION_PREVIEW_CALL_POPUP)
    }

    fun setMediaVolumePercent(percent: Int) {
        controlManager.setMediaVolumePercent(percent)
        systemControlState.value = readSystemControlSnapshot()
    }

    fun updateGlobalSettings(transform: (GlobalTurboSettings) -> GlobalTurboSettings) {
        viewModelScope.launch {
            repository.updateGlobalSettings(transform)
        }
    }

    fun updateRecordingSettings(transform: (RecordingSettings) -> RecordingSettings) {
        viewModelScope.launch {
            repository.updateRecordingSettings(transform)
        }
    }

    fun toggleScreenRecording() {
        if (ScreenRecordState.status.value.isRecording) {
            ScreenRecordService.stopRecording(appContext)
            refreshSavedRecordings()
        } else {
            ScreenRecordConsentActivity.launch(appContext)
        }
    }

    fun toggleRecordPause() {
        if (ScreenRecordState.status.value.isRecording) {
            ScreenRecordService.togglePause(appContext)
        }
    }

    fun toggleRecordMicMute() {
        if (ScreenRecordState.status.value.isRecording) {
            ScreenRecordService.toggleMic(appContext)
        }
    }

    fun deleteRecording(uriString: String) {
        viewModelScope.launch {
            val deleted = ScreenRecordState.deleteRecording(appContext, uriString)
            if (deleted) {
                refreshSavedRecordings()
                _events.tryEmit("Recording deleted")
            }
        }
    }

    fun selectVoicePreset(preset: VoicePreset) {
        VoiceChangerEngine.setPreset(preset)
        viewModelScope.launch {
            repository.updateGlobalSettings { it.copy(voicePreset = preset) }
        }
    }

    fun toggleVoiceMonitor() {
        val current = VoiceChangerEngine.state.value
        if (current.isMonitorActive) {
            VoiceChangerEngine.stopAndSaveIfRecording(appContext)
        } else {
            VoiceChangerEngine.startVoiceMonitor(appContext, recordClip = false)
        }
    }

    fun toggleVoiceClipRecording() {
        val current = VoiceChangerEngine.state.value
        if (current.isRecordingClip) {
            VoiceChangerEngine.stopAndSaveIfRecording(appContext)
            _events.tryEmit("Voice clip saved to Music/GameTurbo")
        } else {
            VoiceChangerEngine.startVoiceMonitor(appContext, recordClip = true)
        }
    }

    fun shareLastVoiceClip() {
        val launched = VoiceChangerEngine.shareLastSavedClip(appContext)
        if (!launched) {
            _events.tryEmit("Record a voice clip first to share")
        }
    }

    fun measurePing() {
        viewModelScope.launch {
            pingState.value = PingProbeState.Measuring
            telemetry.value = telemetryMonitor.readSnapshot()
            pingState.value = telemetryMonitor.measureTcpPing()
        }
    }

    private data class InventorySnapshot(
        val isLoading: Boolean,
        val apps: List<InstalledAppInfo>,
        val pinnedItems: List<PinnedGameItem>,
        val pinnedPackages: Set<String>,
        val quickApps: List<String>
    )

    private data class MediaSnapshot(
        val recSettings: RecordingSettings,
        val hwProfile: HardwareRecordingProfile,
        val recStatus: RecordingStatus,
        val savedList: List<RecordingFileItem>,
        val voice: VoiceEngineState,
        val cleanResult: CleanMemoryResult?,
        val isCleaning: Boolean
    )

    private data class SystemControlSnapshot(
        val dndGranted: Boolean,
        val dndActive: Boolean,
        val usageGranted: Boolean,
        val overlayGranted: Boolean,
        val micGranted: Boolean,
        val notificationAccessGranted: Boolean,
        val mediaVolumePercent: Int
    )
}
