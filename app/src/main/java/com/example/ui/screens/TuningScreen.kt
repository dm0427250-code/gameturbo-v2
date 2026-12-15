package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CallPopupSize
import com.example.data.model.GlobalTurboSettings
import com.example.data.model.NotificationBannerPosition
import com.example.data.model.NotificationBannerSize
import com.example.data.model.SidebarEdge
import com.example.data.model.TurboProfileMode
import com.example.data.repository.TurboPreferencesRepository
import com.example.ui.GameTurboUiState
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TurboEmerald
import com.example.ui.theme.turboAccent
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TuningScreen(
    state: GameTurboUiState,
    onSelectMode: (TurboProfileMode) -> Unit,
    onTogglePerformanceMode: () -> Unit,
    onSetTargetFpsLock: (Int) -> Unit,
    onSetDndEnabled: (Boolean) -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onSetMediaVolume: (Int) -> Unit,
    onSetSidebarEdge: (SidebarEdge) -> Unit,
    onToggleSidebarQuickApp: (String) -> Unit,
    onMoveSidebarQuickApp: (String, Int) -> Unit,
    onCleanMemory: () -> Unit,
    onTestTurboSound: () -> Unit,
    onPreviewGamingNotification: () -> Unit,
    onPreviewCallPopup: () -> Unit,
    onUpdateGlobalSettings: ((GlobalTurboSettings) -> GlobalTurboSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val global = state.globalSettings
    val accent = MaterialTheme.turboAccent
    var showQuickAppSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Game Turbo Settings",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "FPS stability lock, background cleanup, sidebar edge, and permissions",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Performance Mode & FPS Stability Target
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Speed,
                                contentDescription = null,
                                tint = if (global.performanceModeEnabled) CrimsonAlert else TurboEmerald
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Performance & FPS Stability Lock", style = MaterialTheme.typography.titleMedium)
                        }

                        // Dedicated Red Performance Boost Switch
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (global.performanceModeEnabled) CrimsonAlert.copy(alpha = 0.22f) else ObsidianSurface,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (global.performanceModeEnabled) CrimsonAlert else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onTogglePerformanceMode)
                                .testTag("tuning_performance_mode_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (global.performanceModeEnabled) "Performance Mode: ON (Max Boost)" else "Performance Mode Boost",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (global.performanceModeEnabled) CrimsonAlert else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Prioritizes highest FPS & stability for gaming. Battery drain and device heat will increase while enabled.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (global.performanceModeEnabled) Color(0xFFFFB3BE) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Switch(
                                    checked = global.performanceModeEnabled,
                                    onCheckedChange = { onTogglePerformanceMode() },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = CrimsonAlert,
                                        checkedBorderColor = CrimsonAlert
                                    ),
                                    modifier = Modifier.testTag("tuning_performance_mode_switch")
                                )
                            }
                        }

                        TurboProfileMode.entries.forEach { mode ->
                            val selected = global.activeMode == mode
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) accent.copy(alpha = 0.14f) else ObsidianSurface,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (selected) accent else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectMode(mode) }
                                    .testTag("tuning_preset_${mode.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mode.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = mode.tagline,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Active preset",
                                            tint = accent
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Display Refresh & Frame Rate Target",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val options = (listOf(0) + state.telemetry.supportedRefreshRates).distinct()
                            options.forEach { fps ->
                                FilterChip(
                                    selected = global.targetFpsLock == fps,
                                    onClick = { onSetTargetFpsLock(fps) },
                                    label = { Text(if (fps == 0) "Auto" else "$fps FPS") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Memory & Cache Cleaner Card
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.CleaningServices, contentDescription = null, tint = TurboEmerald)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Memory & Cache Cleanup", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = state.lastCleanResult?.let {
                                            "Last run: ${it.freedRamMb} MB freed • ${it.clearedCacheKb} KB cache"
                                        } ?: "Trims background processes & clears app cache",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onCleanMemory,
                                enabled = !state.isCleaningMemory,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_clean_now_button")
                            ) {
                                Text(if (state.isCleaningMemory) "..." else "Clean")
                            }
                        }

                        SettingToggleRow(
                            icon = Icons.Default.Tune,
                            title = "Auto-Clean When Game Launches",
                            subtitle = "Automatically trims background processes before game starts",
                            checked = global.autoCleanOnGameLaunch,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(autoCleanOnGameLaunch = checked) }
                            },
                            testTag = "auto_clean_switch"
                        )
                    }
                }
            }

            // Sidebar & Detection Behavior
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ViewSidebar, contentDescription = null, tint = accent)
                            Spacer(Modifier.width(8.dp))
                            Text("Sidebar & Launch Behavior", style = MaterialTheme.typography.titleMedium)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Edge Bar Side", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SidebarEdge.entries.forEach { edge ->
                                    FilterChip(
                                        selected = global.sidebarEdge == edge,
                                        onClick = { onSetSidebarEdge(edge) },
                                        label = { Text(if (edge == SidebarEdge.LEFT) "Left" else "Right") },
                                        modifier = Modifier.testTag("edge_${edge.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        // Live Floating Edge Bar Size & Touch Zone Customizer
                        EdgeHandleCustomizerPanel(
                            global = global,
                            accent = accent,
                            onUpdateGlobalSettings = onUpdateGlobalSettings
                        )

                        SettingToggleRow(
                            icon = Icons.Default.ScreenRotation,
                            title = "Landscape Top-Corner Auto-Dock",
                            subtitle = "Automatically parks edge bar in the top-left/top-right corner during landscape gaming",
                            checked = global.landscapeTopCornerDock,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(landscapeTopCornerDock = checked) }
                            },
                            testTag = "landscape_corner_dock_switch"
                        )

                        SettingToggleRow(
                            icon = Icons.Default.Lock,
                            title = "Lock Top Status & Notification Bar",
                            subtitle = "Active ONLY while playing a game — prevents the top bar from dropping down in landscape",
                            checked = global.shadeLockEnabled,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(shadeLockEnabled = checked) }
                            },
                            testTag = "shade_lock_switch"
                        )

                        SettingToggleRow(
                            icon = Icons.Default.TouchApp,
                            title = "Bottom Home Gesture Guard (Optional)",
                            subtitle = "Off by default so Home swipe works normally. Turn on only to block bottom swipes (double-tap unlocks 3.5s)",
                            checked = global.bottomMistouchGuardEnabled,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(bottomMistouchGuardEnabled = checked) }
                            },
                            testTag = "bottom_mistouch_guard_switch"
                        )

                        SettingToggleRow(
                            icon = Icons.Default.CenterFocusStrong,
                            title = "Pro Aim Crosshair Overlay",
                            subtitle = "Displays a centered precision aiming reticle over games",
                            checked = global.crosshairEnabled,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(crosshairEnabled = checked) }
                            },
                            testTag = "crosshair_switch"
                        )

                        SettingToggleRow(
                            icon = Icons.Default.Speed,
                            title = "Live Mini FPS & Temp Pill",
                            subtitle = "Shows a compact draggable FPS & battery-heat badge over gameplay",
                            checked = global.miniFpsHudEnabled,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(miniFpsHudEnabled = checked) }
                            },
                            testTag = "mini_fps_hud_switch"
                        )

                        SettingToggleRow(
                            icon = Icons.Default.OpenInNew,
                            title = "Mini-Window Sidebar Apps",
                            subtitle = "Launch sidebar apps in a compact floating window while gaming",
                            checked = global.miniWindowLaunchEnabled,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(miniWindowLaunchEnabled = checked) }
                            },
                            testTag = "mini_window_launch_switch"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Apps, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Sidebar Quick-Launch Apps", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${state.sidebarQuickApps.size} / ${TurboPreferencesRepository.MAX_SIDEBAR_QUICK_APPS} apps pinned to sidebar rail",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { showQuickAppSheet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("customize_quick_apps_button")
                            ) {
                                Text("Customize")
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingToggleRow(
                                icon = Icons.Default.GraphicEq,
                                title = "Aggressive V10 Engine Launch Roar",
                                subtitle = "Plays twin-turbo V10 rev & exhaust pop roar when Game Turbo activates",
                                checked = global.launchSoundEnabled,
                                onCheckedChange = { checked ->
                                    onUpdateGlobalSettings { it.copy(launchSoundEnabled = checked) }
                                },
                                testTag = "launch_sound_switch"
                            )
                            SettingToggleRow(
                                icon = Icons.Default.ViewSidebar,
                                title = "Sidebar Slide-Open Whoosh",
                                subtitle = "Plays crisp hydraulic cyber-whoosh when pulling out the sidebar",
                                checked = global.sidebarOpenSoundEnabled,
                                onCheckedChange = { checked ->
                                    onUpdateGlobalSettings { it.copy(sidebarOpenSoundEnabled = checked) }
                                },
                                testTag = "sidebar_whoosh_switch"
                            )
                            OutlinedButton(
                                onClick = onTestTurboSound,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("test_turbo_sound_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Test Engine Launch Sound")
                            }
                        }

                        SettingToggleRow(
                            icon = Icons.Default.Radar,
                            title = "Auto-Detect External Game Launches",
                            subtitle = "Activate Gaming Mode & edge bar when a game opens from home screen",
                            checked = global.autoDetectGames,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(autoDetectGames = checked) }
                            },
                            testTag = "auto_detect_switch"
                        )

                        SettingToggleRow(
                            icon = Icons.Default.ScreenLockPortrait,
                            title = "Keep Cockpit Screen Awake",
                            subtitle = "Applies FLAG_KEEP_SCREEN_ON while monitoring",
                            checked = global.keepScreenOnInApp,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(keepScreenOnInApp = checked) }
                            },
                            testTag = "keep_awake_switch"
                        )

                        SettingToggleRow(
                            icon = Icons.Default.BrightnessHigh,
                            title = "Cockpit Brightness Override",
                            subtitle = "Locks in-app display brightness level",
                            checked = global.useWindowBrightnessOverride,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(useWindowBrightnessOverride = checked) }
                            },
                            testTag = "brightness_override_switch"
                        )

                        if (global.useWindowBrightnessOverride) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Brightness Level", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "${(global.windowBrightness * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent
                                    )
                                }
                                Slider(
                                    value = global.windowBrightness,
                                    onValueChange = { level ->
                                        onUpdateGlobalSettings { it.copy(windowBrightness = level) }
                                    },
                                    valueRange = 0.1f..1.0f
                                )
                            }
                        }

                        SettingToggleRow(
                            icon = Icons.Default.Vibration,
                            title = "Haptic Launch Feedback",
                            subtitle = "Tactile confirmation on Turbo Launch",
                            checked = global.hapticOnLaunch,
                            onCheckedChange = { checked ->
                                onUpdateGlobalSettings { it.copy(hapticOnLaunch = checked) }
                            },
                            testTag = "haptic_launch_switch"
                        )
                    }
                }
            }

            // System Media Audio & Focus DND
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Default.DoNotDisturbOn,
                                    contentDescription = null,
                                    tint = if (state.dndCurrentlyActive) TurboEmerald else accent
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Focus Mode (Do Not Disturb)", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (state.dndAccessGranted) {
                                            if (state.dndCurrentlyActive) "Active — manual DND enabled"
                                            else "Off by default — toggle manually when desired"
                                        } else {
                                            "Optional — grant DND access in permissions below"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (state.dndAccessGranted) MaterialTheme.colorScheme.onSurfaceVariant else AmberAlert
                                    )
                                }
                            }
                            if (state.dndAccessGranted) {
                                Switch(
                                    checked = state.dndCurrentlyActive,
                                    onCheckedChange = onSetDndEnabled,
                                    modifier = Modifier.testTag("dnd_toggle_switch")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (state.mediaVolumePercent == 0) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                    contentDescription = null,
                                    tint = TurboEmerald
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("System Media Volume", style = MaterialTheme.typography.titleMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${state.mediaVolumePercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent
                                )
                                IconButton(
                                    onClick = { onSetMediaVolume(if (state.mediaVolumePercent == 0) 70 else 0) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (state.mediaVolumePercent == 0) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                        contentDescription = "Toggle mute"
                                    )
                                }
                            }
                        }
                        Slider(
                            value = state.mediaVolumePercent.toFloat(),
                            onValueChange = { onSetMediaVolume(it.roundToInt()) },
                            valueRange = 0f..100f
                        )
                    }
                }
            }

            // Gaming Notifications & Call Popup Customizer
            item {
                GamingAlertsCustomizerCard(
                    global = global,
                    notificationAccessGranted = state.notificationAccessGranted,
                    accent = accent,
                    onOpenNotificationAccess = onOpenNotificationAccess,
                    onPreviewGamingNotification = onPreviewGamingNotification,
                    onPreviewCallPopup = onPreviewCallPopup,
                    onUpdateGlobalSettings = onUpdateGlobalSettings
                )
            }

            // Unified Permissions Hub
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("System Permissions", style = MaterialTheme.typography.titleMedium)
                        PermissionActionRow(
                            icon = Icons.Default.Radar,
                            title = "Usage Access (App Detection)",
                            granted = state.usageAccessGranted,
                            onAction = onOpenUsageAccess
                        )
                        PermissionActionRow(
                            icon = Icons.Default.Layers,
                            title = "Display Over Other Apps (Sidebar)",
                            granted = state.overlayPermissionGranted,
                            onAction = onOpenOverlaySettings
                        )
                        PermissionActionRow(
                            icon = Icons.Default.NotificationsActive,
                            title = "Notification Listener (Compact Banners & Calls)",
                            granted = state.notificationAccessGranted,
                            onAction = onOpenNotificationAccess
                        )
                        PermissionActionRow(
                            icon = Icons.Default.DoNotDisturbOn,
                            title = "Do Not Disturb Policy Access",
                            granted = state.dndAccessGranted,
                            onAction = onOpenDndSettings
                        )
                        PermissionActionRow(
                            icon = Icons.Default.Mic,
                            title = "Microphone (Voice Changer & Recording)",
                            granted = state.micPermissionGranted,
                            onAction = onRequestMicPermission
                        )
                    }
                }
            }
        }
    }

    if (showQuickAppSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickAppSheet = false },
            containerColor = ObsidianSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Sidebar Quick Apps (${state.sidebarQuickApps.size} / ${TurboPreferencesRepository.MAX_SIDEBAR_QUICK_APPS})",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Select up to 20 apps to display in the vertical scrollable edge sidebar for mini-window launch.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val pinnedOrder = state.sidebarQuickApps
                    val orderedApps = state.allLaunchableApps.sortedWith(
                        compareBy<com.example.data.model.InstalledAppInfo> { app ->
                            val idx = pinnedOrder.indexOf(app.packageName)
                            if (idx >= 0) idx else Int.MAX_VALUE
                        }.thenBy { it.label.lowercase() }
                    )
                    items(orderedApps, key = { it.packageName }) { app ->
                        val isAdded = app.packageName in state.sidebarQuickApps
                        val limitReached = state.sidebarQuickApps.size >= TurboPreferencesRepository.MAX_SIDEBAR_QUICK_APPS
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (isAdded) accent.copy(alpha = 0.14f) else ObsidianSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = isAdded || !limitReached) {
                                    onToggleSidebarQuickApp(app.packageName)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconAvatar(drawable = app.icon, contentDescription = app.label)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        app.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isAdded) {
                                    IconButton(
                                        onClick = { onMoveSidebarQuickApp(app.packageName, -1) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = accent)
                                    }
                                    IconButton(
                                        onClick = { onMoveSidebarQuickApp(app.packageName, +1) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = accent)
                                    }
                                }
                                Checkbox(
                                    checked = isAdded,
                                    enabled = isAdded || !limitReached,
                                    onCheckedChange = { onToggleSidebarQuickApp(app.packageName) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = if (granted) TurboEmerald else AmberAlert, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium)
        }
        if (granted) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Check, contentDescription = "Granted", tint = TurboEmerald, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Granted", style = MaterialTheme.typography.labelSmall, color = TurboEmerald)
            }
        } else {
            Button(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Grant", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.turboAccent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun EdgeHandleCustomizerPanel(
    global: GlobalTurboSettings,
    accent: Color,
    onUpdateGlobalSettings: ((GlobalTurboSettings) -> GlobalTurboSettings) -> Unit
) {
    val isLeft = global.sidebarEdge == SidebarEdge.LEFT
    val lengthDp = global.edgeHandleLengthDp.coerceIn(44, 140)
    val thicknessDp = global.edgeHandleThicknessDp.coerceIn(4, 14)
    val touchWidthDp = global.edgeHandleTouchWidthDp.coerceIn(16, 36).coerceAtLeast(thicknessDp + 8)

    Surface(
        shape = MaterialTheme.shapes.small,
        color = ObsidianSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Edge Bar Size & Touch Zone",
                    style = MaterialTheme.typography.titleSmall,
                    color = accent
                )
                Text(
                    text = "${thicknessDp}dp × ${lengthDp}dp • Touch ${touchWidthDp}dp",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Live Edge Handle Preview Window
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBg)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = if (global.landscapeTopCornerDock) {
                        "Preview (${if (isLeft) "Left" else "Right"} • Top-Corner in Landscape)"
                    } else {
                        "Preview (${if (isLeft) "Left Edge" else "Right Edge"})"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center)
                )

                val align = if (global.landscapeTopCornerDock) {
                    if (isLeft) Alignment.TopStart else Alignment.TopEnd
                } else {
                    if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
                }

                // Translucent swipe touch hit-zone + glowing visual bar inside
                Box(
                    modifier = Modifier
                        .align(align)
                        .padding(vertical = if (global.landscapeTopCornerDock) 8.dp else 0.dp)
                        .width(touchWidthDp.dp)
                        .height((lengthDp.coerceAtMost(84) + 12).dp)
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 2.dp),
                    contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .width(thicknessDp.dp)
                            .height(lengthDp.coerceAtMost(84).dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent)
                    )
                }
            }

            EdgeSliderRow(
                label = "Bar Length",
                valueText = "${lengthDp} dp",
                value = lengthDp.toFloat(),
                range = 44f..140f,
                accent = accent,
                onValueChange = { v ->
                    onUpdateGlobalSettings { it.copy(edgeHandleLengthDp = v.roundToInt().coerceIn(44, 140)) }
                }
            )
            EdgeSliderRow(
                label = "Bar Thickness",
                valueText = "${thicknessDp} dp",
                value = thicknessDp.toFloat(),
                range = 4f..14f,
                accent = accent,
                onValueChange = { v ->
                    onUpdateGlobalSettings { it.copy(edgeHandleThicknessDp = v.roundToInt().coerceIn(4, 14)) }
                }
            )
            EdgeSliderRow(
                label = "Swipe Touch Zone (Safe Cap)",
                valueText = "${touchWidthDp} dp",
                value = touchWidthDp.toFloat(),
                range = 16f..36f,
                accent = accent,
                onValueChange = { v ->
                    onUpdateGlobalSettings { it.copy(edgeHandleTouchWidthDp = v.roundToInt().coerceIn(16, 36)) }
                }
            )
        }
    }
}

@Composable
private fun EdgeSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = accent)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@Composable
private fun GamingAlertsCustomizerCard(
    global: GlobalTurboSettings,
    notificationAccessGranted: Boolean,
    accent: Color,
    onOpenNotificationAccess: () -> Unit,
    onPreviewGamingNotification: () -> Unit,
    onPreviewCallPopup: () -> Unit,
    onUpdateGlobalSettings: ((GlobalTurboSettings) -> GlobalTurboSettings) -> Unit
) {
    val widthPercent = global.notificationWidthPercent.coerceIn(40, 92)
    val durationSec = global.notificationDurationSec.coerceIn(2, 8)

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = accent)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Gaming Notifications & Call Popup", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (notificationAccessGranted) {
                                "Notification interceptor active"
                            } else {
                                "Grant Notification Access for live alerts & call popups"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (notificationAccessGranted) TurboEmerald else AmberAlert
                        )
                    }
                }
                if (!notificationAccessGranted) {
                    Button(
                        onClick = onOpenNotificationAccess,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("grant_notification_access_button")
                    ) {
                        Text("Grant", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            SettingToggleRow(
                icon = Icons.Default.NotificationsActive,
                title = "Compact Floating Gaming Notifications",
                subtitle = "Shows incoming messages as a slim customizable floating banner over your game",
                checked = global.gamingNotificationBannerEnabled,
                onCheckedChange = { checked ->
                    onUpdateGlobalSettings { it.copy(gamingNotificationBannerEnabled = checked) }
                },
                testTag = "gaming_banner_switch"
            )

            // Banner Size Selector
            Text("Notification Banner Size", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NotificationBannerSize.entries.forEach { size ->
                    FilterChip(
                        selected = global.notificationBannerSize == size,
                        onClick = {
                            onUpdateGlobalSettings { it.copy(notificationBannerSize = size) }
                        },
                        label = { Text(size.label) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("banner_size_${size.name.lowercase()}")
                    )
                }
            }

            // Screen Placement Selector
            Text("Banner Placement on Screen", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NotificationBannerPosition.entries.forEach { pos ->
                    FilterChip(
                        selected = global.notificationBannerPosition == pos,
                        onClick = {
                            onUpdateGlobalSettings { it.copy(notificationBannerPosition = pos) }
                        },
                        label = { Text(pos.label) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("banner_pos_${pos.name.lowercase()}")
                    )
                }
            }

            EdgeSliderRow(
                label = "Banner Width",
                valueText = "$widthPercent%",
                value = widthPercent.toFloat(),
                range = 40f..92f,
                accent = accent,
                onValueChange = { v ->
                    onUpdateGlobalSettings { it.copy(notificationWidthPercent = v.roundToInt().coerceIn(40, 92)) }
                }
            )

            EdgeSliderRow(
                label = "Auto-Hide Timer",
                valueText = "${durationSec}s",
                value = durationSec.toFloat(),
                range = 2f..8f,
                accent = accent,
                onValueChange = { v ->
                    onUpdateGlobalSettings { it.copy(notificationDurationSec = v.roundToInt().coerceIn(2, 8)) }
                }
            )

            // Live Placement & Width Visual Preview Box
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    Text(
                        text = "Banner Preview • ${global.notificationBannerSize.label} (${widthPercent}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    val previewAlign = when (global.notificationBannerPosition) {
                        NotificationBannerPosition.TOP_CENTER -> Alignment.TopCenter
                        NotificationBannerPosition.TOP_LEFT -> Alignment.TopStart
                        NotificationBannerPosition.TOP_RIGHT -> Alignment.TopEnd
                        NotificationBannerPosition.BOTTOM_CENTER -> Alignment.BottomCenter
                    }
                    val previewHeight = when (global.notificationBannerSize) {
                        NotificationBannerSize.MINI_TICKER -> 18.dp
                        NotificationBannerSize.COMPACT -> 24.dp
                        NotificationBannerSize.STANDARD -> 32.dp
                    }
                    Box(
                        modifier = Modifier
                            .align(previewAlign)
                            .fillMaxWidth(widthPercent / 100f)
                            .height(previewHeight)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianSurface)
                            .border(1.dp, accent, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "SquadMate: Ready to push!",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onPreviewGamingNotification,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("preview_gaming_notification_button")
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Preview Floating Notification")
            }

            Spacer(Modifier.height(4.dp))

            SettingToggleRow(
                icon = Icons.Default.Call,
                title = "Floating Mini-Window Call Popup",
                subtitle = "Handles incoming voice/app calls in a floating box so your game never minimizes",
                checked = global.callPopupEnabled,
                onCheckedChange = { checked ->
                    onUpdateGlobalSettings { it.copy(callPopupEnabled = checked) }
                },
                testTag = "call_popup_switch"
            )

            Text("Call Popup Size", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CallPopupSize.entries.forEach { size ->
                    FilterChip(
                        selected = global.callPopupSize == size,
                        onClick = {
                            onUpdateGlobalSettings { it.copy(callPopupSize = size) }
                        },
                        label = { Text(size.label) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("call_popup_size_${size.name.lowercase()}")
                    )
                }
            }

            OutlinedButton(
                onClick = onPreviewCallPopup,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("preview_call_popup_button")
            ) {
                Icon(Icons.Default.Call, contentDescription = null, tint = TurboEmerald, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Preview Call Popup Window")
            }
        }
    }
}

