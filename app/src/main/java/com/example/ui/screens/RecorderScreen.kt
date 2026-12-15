package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.GlobalTurboSettings
import com.example.data.model.RecordingAudioSource
import com.example.data.model.RecordingResolution
import com.example.data.model.RecordingSettings
import com.example.data.model.VoicePreset
import com.example.ui.GameTurboUiState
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecorderScreen(
    state: GameTurboUiState,
    onToggleScreenRecord: () -> Unit,
    onToggleRecordPause: () -> Unit,
    onToggleRecordMicMute: () -> Unit,
    onUpdateRecordingSettings: ((RecordingSettings) -> RecordingSettings) -> Unit,
    onUpdateGlobalSettings: ((GlobalTurboSettings) -> GlobalTurboSettings) -> Unit,
    onDeleteRecording: (String) -> Unit,
    onSelectVoicePreset: (VoicePreset) -> Unit,
    onToggleVoiceMonitor: () -> Unit,
    onToggleVoiceClipRecord: () -> Unit,
    onShareVoiceClip: () -> Unit,
    onRequestMicPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hw = state.hardwareRecordingProfile
    val recSettings = state.recordingSettings
    val recStatus = state.recordingStatus
    val voice = state.voiceState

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
                Column {
                    Text(
                        text = "Screen Recorder & Voice Studio",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Internal game audio, mic mixing, pause/resume & floating timer pill",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Screen Recording Action + Pause / Mic / Stop Controls
            item {
                val accent = MaterialTheme.turboAccent
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (recStatus.isRecording) CrimsonAlert else accent.copy(alpha = 0.45f),
                            MaterialTheme.shapes.medium
                        )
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = null,
                                    tint = if (recStatus.isRecording) {
                                        if (recStatus.isPaused) AmberAlert else CrimsonAlert
                                    } else accent
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = when {
                                            recStatus.isRecording && recStatus.isPaused -> "Recording Paused"
                                            recStatus.isRecording -> "Recording Active"
                                            else -> "Game Screen Recorder"
                                        },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (recStatus.isRecording) {
                                            String.format(
                                                Locale.US,
                                                "%02d:%02d • %s @ %d FPS • %s",
                                                recStatus.elapsedSeconds / 60,
                                                recStatus.elapsedSeconds % 60,
                                                recStatus.activeResolutionLabel,
                                                recStatus.activeFps,
                                                recStatus.activeAudioSource.label
                                            )
                                        } else {
                                            recStatus.lastSavedMessage ?: "Saves MP4 to Movies/GameTurbo with dim timer pill"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (recStatus.isRecording) {
                                            if (recStatus.isPaused) AmberAlert else CrimsonAlert
                                        } else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (recStatus.isRecording) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onToggleRecordPause,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("pause_resume_record_button")
                                ) {
                                    Icon(
                                        imageVector = if (recStatus.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        contentDescription = null,
                                        tint = if (recStatus.isPaused) TurboEmerald else AmberAlert,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (recStatus.isPaused) "Resume" else "Pause")
                                }

                                if (recStatus.activeAudioSource == RecordingAudioSource.MIC ||
                                    recStatus.activeAudioSource == RecordingAudioSource.INTERNAL_AND_MIC
                                ) {
                                    OutlinedButton(
                                        onClick = onToggleRecordMicMute,
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("mute_record_mic_button")
                                    ) {
                                        Icon(
                                            imageVector = if (recStatus.isMicMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                            contentDescription = null,
                                            tint = if (recStatus.isMicMuted) MaterialTheme.colorScheme.onSurfaceVariant else accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (recStatus.isMicMuted) "Mic Off" else "Mic On")
                                    }
                                }

                                Button(
                                    onClick = onToggleScreenRecord,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CrimsonAlert,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("stop_record_button")
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Stop")
                                }
                            }
                        } else {
                            TurboGradientButton(
                                text = "Start Screen Recording",
                                icon = Icons.Default.FiberManualRecord,
                                onClick = {
                                    val needsMic = recSettings.audioSource == RecordingAudioSource.MIC ||
                                        recSettings.audioSource == RecordingAudioSource.INTERNAL_AND_MIC
                                    if (needsMic && !state.micPermissionGranted) {
                                        onRequestMicPermission()
                                    } else {
                                        onToggleScreenRecord()
                                    }
                                },
                                accentColor = accent,
                                secondaryColor = if (accent == CrimsonAlert) Color(0xFFD51E3A) else Color(0xFF00B8D4),
                                contentColor = if (accent == CrimsonAlert) Color.White else Color(0xFF03181E),
                                testTag = "toggle_screen_record_button"
                            )
                        }
                    }
                }
            }

            // Dedicated Recording Settings Section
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
                        Text("Recording Settings", style = MaterialTheme.typography.titleMedium)

                        if (hw != null) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = TurboEmerald.copy(alpha = 0.12f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, TurboEmerald.copy(alpha = 0.4f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = TurboEmerald,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = hw.deviceTierLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TurboEmerald
                                        )
                                    }
                                    Text(
                                        text = hw.reason,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Stable Hardware Quality", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Automatically selects lag-free resolution & FPS for this device",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = recSettings.autoDetectStable,
                                onCheckedChange = { checked ->
                                    onUpdateRecordingSettings { current ->
                                        if (checked && hw != null) {
                                            current.copy(
                                                autoDetectStable = true,
                                                resolution = hw.recommendedResolution,
                                                fps = hw.recommendedFps,
                                                bitrateMbps = hw.recommendedBitrateMbps
                                            )
                                        } else {
                                            current.copy(autoDetectStable = checked)
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("auto_stable_recording_switch")
                            )
                        }

                        Text(
                            text = if (recSettings.autoDetectStable) {
                                "Active Auto Preset: ${hw?.recommendedResolution?.label ?: recSettings.resolution.label} @ ${hw?.recommendedFps ?: recSettings.fps} FPS"
                            } else {
                                "Resolution (Capped at ${hw?.maxSafeResolution?.label ?: "1080p"} to prevent lag)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.turboAccent
                        )

                        if (!recSettings.autoDetectStable) {
                            val maxShortSide = hw?.maxSafeResolution?.shortSidePx ?: 1080
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RecordingResolution.entries.forEach { res ->
                                    val allowed = res.shortSidePx <= maxShortSide
                                    FilterChip(
                                        selected = recSettings.resolution == res,
                                        enabled = allowed,
                                        onClick = {
                                            onUpdateRecordingSettings {
                                                it.copy(
                                                    resolution = res,
                                                    bitrateMbps = res.recommendedBitrateMbps
                                                )
                                            }
                                        },
                                        label = { Text(res.label) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            val maxFps = hw?.maxSafeFps ?: 60
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(30, 45, 60).filter { it <= maxFps || it == 30 }.forEach { fpsOption ->
                                    FilterChip(
                                        selected = recSettings.fps == fpsOption,
                                        onClick = {
                                            onUpdateRecordingSettings { it.copy(fps = fpsOption) }
                                        },
                                        label = { Text("$fpsOption FPS") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Video Bitrate (Safe Cap 12 Mbps)", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "${recSettings.bitrateMbps} Mbps",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.turboAccent
                                    )
                                }
                                Slider(
                                    value = recSettings.bitrateMbps.toFloat(),
                                    onValueChange = { mbps ->
                                        onUpdateRecordingSettings { it.copy(bitrateMbps = mbps.roundToInt()) }
                                    },
                                    valueRange = 2f..12f
                                )
                            }
                        }

                        // Audio Source Selection (Silent / Internal Only / Mic Only / Internal + Mic)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Audio Capture Mode", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Choose Internal Audio for game & teammates only (mic off), or Internal + Mic to record both.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RecordingAudioSource.entries.forEach { src ->
                                    FilterChip(
                                        selected = recSettings.audioSource == src,
                                        onClick = {
                                            onUpdateRecordingSettings { it.copy(audioSource = src) }
                                        },
                                        label = { Text(src.label) },
                                        modifier = Modifier.testTag("audio_src_${src.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        // Rainbow Screen-Edge Recording Glow Effect + Brightness Slider
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Rainbow Display-Edge Glow", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Subtle touch-passthrough rainbow halo around the entire screen while recording",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = recSettings.rainbowEdgeGlowEnabled,
                                    onCheckedChange = { checked ->
                                        onUpdateRecordingSettings { it.copy(rainbowEdgeGlowEnabled = checked) }
                                    },
                                    modifier = Modifier.testTag("rainbow_edge_glow_switch")
                                )
                            }

                            if (recSettings.rainbowEdgeGlowEnabled) {
                                val glowAlpha = recSettings.edgeGlowBrightness.coerceIn(0.10f, 1.0f)
                                val rainbowBrush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFFFF2E63).copy(alpha = glowAlpha),
                                        Color(0xFFFF9100).copy(alpha = glowAlpha),
                                        Color(0xFFFFD600).copy(alpha = glowAlpha),
                                        Color(0xFF00E676).copy(alpha = glowAlpha),
                                        Color(0xFF00E5FF).copy(alpha = glowAlpha),
                                        Color(0xFF2979FF).copy(alpha = glowAlpha),
                                        Color(0xFFD500F9).copy(alpha = glowAlpha)
                                    )
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ObsidianBg)
                                        .border(3.dp, rainbowBrush, RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Edge Glow Brightness: ${(glowAlpha * 100).roundToInt()}% (Zero-Touch)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Slider(
                                    value = glowAlpha,
                                    onValueChange = { level ->
                                        onUpdateRecordingSettings {
                                            it.copy(edgeGlowBrightness = level.coerceIn(0.10f, 1.0f))
                                        }
                                    },
                                    valueRange = 0.10f..1.0f,
                                    modifier = Modifier.testTag("rainbow_glow_brightness_slider")
                                )
                            }
                        }
                    }
                }
            }

            // Voice Changer DSP Studio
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
                        val accent = MaterialTheme.turboAccent
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = accent)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Voice Changer Studio", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Real-time Kid, Little Girl, Woman, Man, Elder & Robot DSP",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!state.micPermissionGranted) {
                            OutlinedButton(
                                onClick = onRequestMicPermission,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("grant_mic_button")
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Grant Microphone Permission")
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VoicePreset.entries.forEach { preset ->
                                val selected = voice.activePreset == preset
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectVoicePreset(preset) },
                                    label = { Text("${preset.label} (${preset.badge})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accent.copy(alpha = 0.2f),
                                        selectedLabelColor = accent
                                    ),
                                    modifier = Modifier.testTag("voice_preset_${preset.name.lowercase()}")
                                )
                            }
                        }

                        if (voice.isMonitorActive || voice.isRecordingClip) {
                            LinearProgressIndicator(
                                progress = { voice.inputLevel },
                                color = if (state.globalSettings.performanceModeEnabled) CrimsonAlert else TurboEmerald,
                                trackColor = ObsidianSurface,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                            )
                        }

                        voice.errorMessage?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodyMedium, color = AmberAlert)
                        }
                        if (voice.micSilencedByCall) {
                            Text(
                                text = "Another active call/app currently has exclusive Android mic priority — speaker monitor paused by OS until the call releases mic.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AmberAlert
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Apply Preset to Screen Recording Mic", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Replaces your raw voice in recorded gameplay videos with ${voice.activePreset.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.globalSettings.voiceChangerInRecordingEnabled,
                                onCheckedChange = { checked ->
                                    onUpdateGlobalSettings { it.copy(voiceChangerInRecordingEnabled = checked) }
                                },
                                modifier = Modifier.testTag("voice_in_recording_switch")
                            )
                        }

                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = ObsidianSurface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Screen recordings, speaker/splitter live bridge, and shared voice notes output your transformed voice with zero original-voice leak. Standard non-root Android blocks replacing raw microphone hardware directly inside external VoIP/call apps.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        voice.lastSavedClipName?.let { saved ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Saved: $saved",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TurboEmerald,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = onShareVoiceClip,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("share_voice_clip_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Send to App", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (!state.micPermissionGranted) onRequestMicPermission()
                                    else onToggleVoiceMonitor()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("voice_live_monitor_button")
                            ) {
                                Text(if (voice.isMonitorActive) "Stop Bridge" else "Live Bridge")
                            }
                            val clipAccent = if (voice.isRecordingClip) CrimsonAlert else accent
                            TurboGradientButton(
                                text = if (voice.isRecordingClip) "Save Voice Note" else "Record Voice Note",
                                icon = if (voice.isRecordingClip) Icons.Default.Stop else Icons.Default.Mic,
                                onClick = {
                                    if (!state.micPermissionGranted) onRequestMicPermission()
                                    else onToggleVoiceClipRecord()
                                },
                                accentColor = clipAccent,
                                contentColor = if (voice.isRecordingClip || accent == CrimsonAlert) Color.White else Color(0xFF03181E),
                                modifier = Modifier.weight(1f),
                                testTag = "voice_record_clip_button"
                            )
                        }
                    }
                }
            }

            // Saved Screen Recordings List
            item {
                Text(
                    text = "Saved Screen Recordings (${state.savedRecordings.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (state.savedRecordings.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                    ) {
                        Text(
                            text = "No recordings yet. Start screen recording above or from the edge sidebar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(state.savedRecordings, key = { it.id }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(Uri.parse(item.uriString), "video/mp4")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(viewIntent) }
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = MaterialTheme.turboAccent)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%ds • %.1f MB",
                                        item.durationSec,
                                        item.sizeMb
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeleteRecording(item.uriString) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete recording",
                                    tint = CrimsonAlert
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
