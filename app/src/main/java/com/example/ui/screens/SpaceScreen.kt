package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.GameProfile
import com.example.data.model.InstalledAppInfo
import com.example.data.model.TurboProfileMode
import com.example.ui.GameTurboUiState
import com.example.ui.PinnedGameItem
import com.example.ui.components.SpeedometerFpsGauge
import com.example.ui.components.TurboGradientButton
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TurboEmerald
import com.example.ui.theme.turboAccent
import java.util.Locale
import kotlin.math.roundToInt

private enum class AppListFilter {
    ALL,
    GAMES_ONLY,
    TURBO_ONLY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpaceScreen(
    state: GameTurboUiState,
    onLaunchGame: (PinnedGameItem) -> Unit,
    onLaunchAnyApp: (InstalledAppInfo) -> Unit,
    onTogglePinApp: (String, Boolean) -> Unit,
    onSaveGameProfile: (GameProfile) -> Unit,
    onSelectGlobalMode: (TurboProfileMode) -> Unit,
    onTogglePerformanceMode: () -> Unit,
    onRefreshApps: () -> Unit,
    onStartMonitor: () -> Unit,
    onStopMonitor: () -> Unit,
    onTogglePreviewOverlay: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onCleanMemory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingProfileItem by remember { mutableStateOf<PinnedGameItem?>(null) }
    var showAddAppsSheet by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HeroCockpitBanner(
                    state = state,
                    onSelectMode = onSelectGlobalMode,
                    onTogglePerformanceMode = onTogglePerformanceMode,
                    onCleanMemory = onCleanMemory
                )
            }

            item {
                AutoDetectAndOverlayCard(
                    state = state,
                    onToggleMonitor = { enabled ->
                        if (enabled) onStartMonitor() else onStopMonitor()
                    },
                    onTogglePreviewOverlay = onTogglePreviewOverlay,
                    onOpenUsageAccess = onOpenUsageAccessSettings,
                    onOpenOverlaySettings = onOpenOverlaySettings
                )
            }

            // Clean Pinned Turbo Games Header + Add Apps Button
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "My Turbo Games",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (state.pinnedGames.isEmpty()) {
                                "Tap + Add Apps to pin games for quick Turbo launch"
                            } else {
                                "${state.pinnedGames.size} pinned • Cached (${state.allLaunchableApps.size} apps)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = onRefreshApps,
                            enabled = !state.isLoadingApps,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("refresh_apps_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Rescan installed apps",
                                tint = MaterialTheme.turboAccent
                            )
                        }
                        FilledTonalButton(
                            onClick = { showAddAppsSheet = true },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.turboAccent.copy(alpha = 0.16f),
                                contentColor = MaterialTheme.turboAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_apps_sheet_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Add Apps", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (state.isLoadingApps && state.pinnedGames.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.turboAccent
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Loading your installed games...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else if (state.pinnedGames.isEmpty()) {
                item {
                    EmptyTurboGamesCard(
                        totalAppsCount = state.allLaunchableApps.size,
                        onOpenPicker = { showAddAppsSheet = true }
                    )
                }
            } else {
                items(state.pinnedGames, key = { it.app.packageName }) { pinnedItem ->
                    PinnedGameCard(
                        item = pinnedItem,
                        isCurrentlyDetected = state.sessionStatus.turboActivated &&
                            state.sessionStatus.detectedPackageName == pinnedItem.app.packageName,
                        onLaunch = {
                            if (state.globalSettings.hapticOnLaunch) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            onLaunchGame(pinnedItem)
                        },
                        onEditProfile = { editingProfileItem = pinnedItem },
                        onUnpin = { onTogglePinApp(pinnedItem.app.packageName, false) }
                    )
                }
            }
        }
    }

    if (showAddAppsSheet) {
        AddAppsPickerSheet(
            allApps = state.allLaunchableApps,
            pinnedPackageNames = state.pinnedPackageNames,
            isLoadingApps = state.isLoadingApps,
            onRefreshApps = onRefreshApps,
            onTogglePinApp = onTogglePinApp,
            onLaunchAnyApp = { app ->
                if (state.globalSettings.hapticOnLaunch) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                showAddAppsSheet = false
                onLaunchAnyApp(app)
            },
            onDismiss = { showAddAppsSheet = false }
        )
    }

    editingProfileItem?.let { item ->
        EditGameProfileSheet(
            item = item,
            dndGranted = state.dndAccessGranted,
            supportedRefreshRates = state.telemetry.supportedRefreshRates,
            onSave = { updated ->
                onSaveGameProfile(updated)
                editingProfileItem = null
            },
            onDismiss = { editingProfileItem = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAppsPickerSheet(
    allApps: List<InstalledAppInfo>,
    pinnedPackageNames: Set<String>,
    isLoadingApps: Boolean,
    onRefreshApps: () -> Unit,
    onTogglePinApp: (String, Boolean) -> Unit,
    onLaunchAnyApp: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(AppListFilter.ALL) }
    val accent = MaterialTheme.turboAccent

    val displayedApps = remember(allApps, pinnedPackageNames, searchQuery, selectedFilter) {
        allApps.filter { app ->
            val matchesFilter = when (selectedFilter) {
                AppListFilter.ALL -> true
                AppListFilter.GAMES_ONLY -> app.isGameCategory
                AppListFilter.TURBO_ONLY -> app.packageName in pinnedPackageNames
            }
            val matchesQuery = searchQuery.isBlank() ||
                app.label.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }.sortedWith(
            compareByDescending<InstalledAppInfo> { it.packageName in pinnedPackageNames }
                .thenByDescending { it.isGameCategory }
                .thenBy { it.label.lowercase() }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Add Games & Apps to Turbo", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${allApps.size} installed • ${pinnedPackageNames.size} pinned on Home",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefreshApps,
                    enabled = !isLoadingApps,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh app list",
                        tint = accent
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search installed apps or games...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("space_app_search")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == AppListFilter.ALL,
                    onClick = { selectedFilter = AppListFilter.ALL },
                    label = { Text("All (${allApps.size})") },
                    modifier = Modifier.testTag("filter_all_apps")
                )
                FilterChip(
                    selected = selectedFilter == AppListFilter.GAMES_ONLY,
                    onClick = { selectedFilter = AppListFilter.GAMES_ONLY },
                    label = { Text("Games (${allApps.count { it.isGameCategory }})") },
                    modifier = Modifier.testTag("filter_games_only")
                )
                FilterChip(
                    selected = selectedFilter == AppListFilter.TURBO_ONLY,
                    onClick = { selectedFilter = AppListFilter.TURBO_ONLY },
                    label = { Text("Pinned (${pinnedPackageNames.size})") },
                    modifier = Modifier.testTag("filter_turbo_apps")
                )
            }

            if (isLoadingApps && allApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = accent)
                }
            } else if (displayedApps.isEmpty()) {
                EmptyFilterCard(
                    selectedFilter = selectedFilter,
                    onShowAll = {
                        searchQuery = ""
                        selectedFilter = AppListFilter.ALL
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp, max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(displayedApps, key = { it.packageName }) { app ->
                        val isPinned = app.packageName in pinnedPackageNames
                        InstalledAppRowCard(
                            app = app,
                            isPinned = isPinned,
                            onTogglePin = { onTogglePinApp(app.packageName, !isPinned) },
                            onLaunch = { onLaunchAnyApp(app) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoDetectAndOverlayCard(
    state: GameTurboUiState,
    onToggleMonitor: (Boolean) -> Unit,
    onTogglePreviewOverlay: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenOverlaySettings: () -> Unit
) {
    val session = state.sessionStatus
    val accent = MaterialTheme.turboAccent
    val statusColor = when {
        state.globalSettings.performanceModeEnabled -> CrimsonAlert
        session.turboActivated -> TurboEmerald
        session.serviceRunning -> accent
        else -> AmberAlert
    }
    val allCorePermissionsReady = state.usageAccessGranted && state.overlayPermissionGranted

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, statusColor.copy(alpha = 0.55f), MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    Icon(
                        imageVector = Icons.Default.Radar,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Auto Game Detector & Edge Bar",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = when {
                                session.turboActivated && session.detectedAppLabel != null ->
                                    "GAMING MODE ON: ${session.detectedAppLabel}"
                                session.serviceRunning && state.usageAccessGranted ->
                                    "Ready — launches auto-activate Gaming Mode & top lock"
                                session.serviceRunning ->
                                    "Active — grant App Detect below to auto-start on launch"
                                else ->
                                    "Enable to detect game launches & show thin drag sidebar"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor
                        )
                    }
                }
                Switch(
                    checked = session.serviceRunning,
                    onCheckedChange = onToggleMonitor,
                    modifier = Modifier.testTag("monitor_service_switch")
                )
            }

            if (!allCorePermissionsReady) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PermissionStatusChip(
                        label = if (state.usageAccessGranted) "App Detect: Ready" else "Grant App Detect",
                        granted = state.usageAccessGranted,
                        onClick = onOpenUsageAccess,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("usage_access_chip")
                    )
                    PermissionStatusChip(
                        label = if (state.overlayPermissionGranted) "Edge Overlay: Ready" else "Grant Overlay",
                        granted = state.overlayPermissionGranted,
                        onClick = onOpenOverlaySettings,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("overlay_access_chip")
                    )
                }
            }

            val barColor = if (session.previewOverlayActive) TurboEmerald else accent
            val barSecondary = if (session.previewOverlayActive) Color(0xFF00B865) else accent.copy(alpha = 0.72f)
            val barTextColor = if (state.globalSettings.performanceModeEnabled && !session.previewOverlayActive) Color.White else Color(0xFF03181E)
            TurboGradientButton(
                text = if (session.previewOverlayActive) {
                    "Hide Thin Edge Bar"
                } else {
                    "Show Thin Edge Bar"
                },
                icon = Icons.Default.Layers,
                onClick = onTogglePreviewOverlay,
                accentColor = barColor,
                secondaryColor = barSecondary,
                contentColor = barTextColor,
                testTag = "preview_floating_overlay_button"
            )
        }
    }
}

@Composable
private fun PermissionStatusChip(
    label: String,
    granted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = if (granted) TurboEmerald.copy(alpha = 0.14f) else AmberAlert.copy(alpha = 0.16f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (granted) TurboEmerald.copy(alpha = 0.55f) else AmberAlert.copy(alpha = 0.65f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.Check else Icons.Default.Bolt,
                contentDescription = null,
                tint = if (granted) TurboEmerald else AmberAlert,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) TurboEmerald else AmberAlert,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeroCockpitBanner(
    state: GameTurboUiState,
    onSelectMode: (TurboProfileMode) -> Unit,
    onTogglePerformanceMode: () -> Unit,
    onCleanMemory: () -> Unit
) {
    val telemetry = state.telemetry
    val perfOn = state.globalSettings.performanceModeEnabled
    val accent = MaterialTheme.turboAccent
    val maxScaleHz = telemetry.supportedRefreshRates.maxOrNull() ?: telemetry.displayRefreshHz
    val targetDisplayFps = if (perfOn) maxScaleHz else if (state.globalSettings.targetFpsLock > 0) state.globalSettings.targetFpsLock else telemetry.displayRefreshHz
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (perfOn) CrimsonAlert.copy(alpha = 0.85f) else MaterialTheme.colorScheme.outline,
                MaterialTheme.shapes.large
            )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_turbo_banner),
                contentDescription = "Game Turbo cockpit banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.45f),
                                ObsidianBg.copy(alpha = 0.88f),
                                ObsidianSurface.copy(alpha = 0.97f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "GAME TURBO",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${state.globalSettings.activeMode.title} Engine",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = state.globalSettings.activeMode.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val cleanAccent = if (perfOn) CrimsonAlert else TurboEmerald
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cleanAccent.copy(alpha = 0.16f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, cleanAccent.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .minimumInteractiveComponentSize()
                            .clickable(enabled = !state.isCleaningMemory, onClick = onCleanMemory)
                            .testTag("hero_clean_memory_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CleaningServices,
                                contentDescription = "Clean memory",
                                tint = cleanAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (state.isCleaningMemory) "Cleaning..." else "Clean",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = cleanAccent
                            )
                        }
                    }
                }

                // Speedometer FPS Gauge + Telemetry Stack
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpeedometerFpsGauge(
                        currentFps = targetDisplayFps,
                        maxScaleFps = maxScaleHz,
                        performanceMode = perfOn,
                        subtitle = if (perfOn) "MAX HZ" else "PANEL HZ",
                        size = 106.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryBadge(
                            icon = Icons.Default.Memory,
                            label = "FREE RAM",
                            value = "${telemetry.ramAvailableMb} MB",
                            accent = accent,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TelemetryBadge(
                            icon = Icons.Default.Thermostat,
                            label = "THERMAL • PANEL",
                            value = String.format(
                                Locale.US,
                                "%.1f°C • %dHz",
                                telemetry.batteryTempCelsius,
                                telemetry.displayRefreshHz
                            ),
                            accent = if (perfOn || telemetry.batteryTempCelsius >= 41f) CrimsonAlert
                            else if (telemetry.batteryTempCelsius >= 37f) AmberAlert
                            else TurboEmerald,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TurboProfileMode.entries.forEach { mode ->
                        val selected = state.globalSettings.activeMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectMode(mode) },
                            label = {
                                Text(
                                    text = mode.title,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.18f),
                                selectedLabelColor = accent,
                                selectedLeadingIconColor = accent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("preset_chip_${mode.name.lowercase()}")
                        )
                    }
                }

                // Performance Mode Switch
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (perfOn) CrimsonAlert.copy(alpha = 0.22f) else ObsidianSurfaceElevated.copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (perfOn) CrimsonAlert else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onTogglePerformanceMode)
                        .testTag("hero_performance_mode_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = "Performance Mode",
                                tint = if (perfOn) CrimsonAlert else accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (perfOn) "PERFORMANCE MODE: MAX ON" else "Performance Boost Mode",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (perfOn) CrimsonAlert else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (perfOn) {
                                        "Max FPS & boost active • Higher battery drain & heat"
                                    } else {
                                        "Unlock max FPS (DND stays off unless you toggle it)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (perfOn) Color(0xFFFFB3BE) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = perfOn,
                            onCheckedChange = { onTogglePerformanceMode() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = CrimsonAlert,
                                checkedBorderColor = CrimsonAlert
                            ),
                            modifier = Modifier.testTag("hero_performance_mode_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = ObsidianSurfaceElevated.copy(alpha = 0.85f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PinnedGameCard(
    item: PinnedGameItem,
    isCurrentlyDetected: Boolean,
    onLaunch: () -> Unit,
    onEditProfile: () -> Unit,
    onUnpin: () -> Unit
) {
    val accent = MaterialTheme.turboAccent
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isCurrentlyDetected) TurboEmerald else accent.copy(alpha = 0.45f),
                MaterialTheme.shapes.medium
            )
            .testTag("game_card_${item.app.packageName}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconAvatar(drawable = item.app.icon, contentDescription = item.app.label)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.app.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isCurrentlyDetected) TurboEmerald.copy(alpha = 0.2f)
                            else accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (isCurrentlyDetected) "ACTIVE" else "TURBO",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCurrentlyDetected) TurboEmerald else accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append("${item.profile.profileMode.title} • Vol ${item.profile.mediaVolumePercent}%")
                            if (item.profile.targetFps > 0) append(" • ${item.profile.targetFps} FPS")
                            if (item.profile.enableDndOnLaunch) append(" • DND")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onEditProfile,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_profile_${item.app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Configure ${item.app.label} profile",
                        tint = accent
                    )
                }
                IconButton(
                    onClick = onUnpin,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("unpin_${item.app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove ${item.app.label} from Turbo Dock",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            TurboGradientButton(
                text = stringResource(R.string.action_turbo_launch),
                icon = Icons.Default.PlayArrow,
                onClick = onLaunch,
                accentColor = accent,
                secondaryColor = if (accent == CrimsonAlert) Color(0xFFD51E3A) else Color(0xFF00B8D4),
                contentColor = if (accent == CrimsonAlert) Color.White else Color(0xFF03181E),
                testTag = "launch_${item.app.packageName}"
            )
        }
    }
}

@Composable
private fun InstalledAppRowCard(
    app: InstalledAppInfo,
    isPinned: Boolean,
    onTogglePin: () -> Unit,
    onLaunch: () -> Unit
) {
    val accent = MaterialTheme.turboAccent
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isPinned) accent.copy(alpha = 0.08f) else ObsidianSurfaceElevated
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isPinned) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline,
                MaterialTheme.shapes.medium
            )
            .testTag("installed_app_${app.packageName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconAvatar(drawable = app.icon, contentDescription = app.label)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.isGameCategory) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = TurboEmerald.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "GAME",
                                style = MaterialTheme.typography.labelSmall,
                                color = TurboEmerald,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = onTogglePin,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("pin_app_${app.packageName}")
            ) {
                Text(
                    text = if (isPinned) "Pinned" else "Add",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPinned) TurboEmerald else accent
                )
            }
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = onLaunch,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("quick_launch_${app.packageName}")
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Launch ${app.label}",
                    tint = accent
                )
            }
        }
    }
}

@Composable
private fun EmptyTurboGamesCard(
    totalAppsCount: Int,
    onOpenPicker: () -> Unit
) {
    val accent = MaterialTheme.turboAccent
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SportsEsports,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "Your Turbo Dock Is Clean & Ready",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Add only the games you play from your $totalAppsCount installed apps so your Home screen stays fast and uncluttered.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onOpenPicker,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Browse Installed Apps")
            }
        }
    }
}

@Composable
private fun EmptyFilterCard(
    selectedFilter: AppListFilter,
    onShowAll: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val accent = MaterialTheme.turboAccent
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (selectedFilter == AppListFilter.GAMES_ONLY) Icons.Default.SportsEsports else Icons.Default.Apps,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = when (selectedFilter) {
                    AppListFilter.TURBO_ONLY -> "No Turbo Apps Pinned Yet"
                    AppListFilter.GAMES_ONLY -> "No Tagged Games Found"
                    AppListFilter.ALL -> "No Matching Apps"
                },
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Tap below to browse all installed apps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onShowAll,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Show All Apps")
            }
        }
    }
}

@Composable
fun AppIconAvatar(
    drawable: Drawable?,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(drawable) {
        drawable?.let {
            val width = it.intrinsicWidth.coerceIn(64, 144)
            val height = it.intrinsicHeight.coerceIn(64, 144)
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            it.setBounds(0, 0, canvas.width, canvas.height)
            it.draw(canvas)
            bmp.asImageBitmap()
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        val accent = MaterialTheme.turboAccent
        Box(
            modifier = modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.SportsEsports,
                contentDescription = contentDescription,
                tint = accent
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditGameProfileSheet(
    item: PinnedGameItem,
    dndGranted: Boolean,
    supportedRefreshRates: List<Int>,
    onSave: (GameProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableStateOf(item.profile.profileMode) }
    var dndOnLaunch by remember { mutableStateOf(item.profile.enableDndOnLaunch) }
    var volumePercent by remember { mutableFloatStateOf(item.profile.mediaVolumePercent.toFloat()) }
    var keepScreenOn by remember { mutableStateOf(item.profile.keepScreenOn) }
    var targetFps by remember { mutableIntStateOf(item.profile.targetFps) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "${item.app.label} Profile",
                style = MaterialTheme.typography.headlineSmall
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TurboProfileMode.entries.forEach { candidate ->
                    FilterChip(
                        selected = mode == candidate,
                        onClick = {
                            mode = candidate
                            dndOnLaunch = candidate.defaultDnd
                            volumePercent = candidate.defaultVolumePercent.toFloat()
                            keepScreenOn = candidate.defaultKeepAwake
                        },
                        label = { Text(candidate.title) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Per-Game FPS Stability Target
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Frame Rate Stability Target", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val fpsChoices = (listOf(0) + supportedRefreshRates).distinct()
                    fpsChoices.forEach { fps ->
                        FilterChip(
                            selected = targetFps == fps,
                            onClick = { targetFps = fps },
                            label = { Text(if (fps == 0) "Auto" else "$fps Hz") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.DoNotDisturbOn, contentDescription = null, tint = MaterialTheme.turboAccent)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Focus DND on Launch", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (dndGranted) "Silences non-priority alerts" else "Requires DND policy access in Settings",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(checked = dndOnLaunch, onCheckedChange = { dndOnLaunch = it })
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VolumeUp, contentDescription = null, tint = TurboEmerald)
                        Spacer(Modifier.width(8.dp))
                        Text("Media Volume on Launch", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        text = "${volumePercent.roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.turboAccent
                    )
                }
                Slider(
                    value = volumePercent,
                    onValueChange = { volumePercent = it },
                    valueRange = 0f..100f
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Keep Cockpit Screen Awake", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Prevents screen timeout while Game Turbo is open",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = keepScreenOn, onCheckedChange = { keepScreenOn = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(
                            item.profile.copy(
                                profileMode = mode,
                                enableDndOnLaunch = dndOnLaunch,
                                mediaVolumePercent = volumePercent.roundToInt(),
                                keepScreenOn = keepScreenOn,
                                targetFps = targetFps
                            )
                        )
                    },
                    modifier = Modifier.testTag("save_game_profile_button")
                ) {
                    Text("Save Profile")
                }
            }
        }
    }
}
