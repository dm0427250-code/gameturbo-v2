package com.example.ui.screens

import android.view.Choreographer
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PingProbeState
import com.example.data.model.ThermalSeverity
import com.example.ui.GameTurboUiState
import com.example.ui.components.SpeedometerFpsGauge
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TurboEmerald
import com.example.ui.theme.turboAccent
import java.util.Locale

@Composable
fun TelemetryScreen(
    state: GameTurboUiState,
    onMeasurePing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val telemetry = state.telemetry
    var liveFps by remember { mutableIntStateOf(telemetry.displayRefreshHz) }
    var avgFrameMs by remember { mutableFloatStateOf(1000f / telemetry.displayRefreshHz.coerceAtLeast(1)) }

    DisposableEffect(Unit) {
        val choreographer = Choreographer.getInstance()
        var frameCount = 0
        var windowStartNs = 0L
        var lastFrameNs = 0L
        var accumulatedFrameDeltaNs = 0L

        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (windowStartNs == 0L) {
                    windowStartNs = frameTimeNanos
                    lastFrameNs = frameTimeNanos
                } else {
                    frameCount++
                    accumulatedFrameDeltaNs += (frameTimeNanos - lastFrameNs)
                    lastFrameNs = frameTimeNanos
                    val elapsedNs = frameTimeNanos - windowStartNs
                    if (elapsedNs >= 500_000_000L && frameCount > 0) {
                        liveFps = ((frameCount * 1_000_000_000.0) / elapsedNs).toInt().coerceAtLeast(1)
                        avgFrameMs = (accumulatedFrameDeltaNs / frameCount) / 1_000_000f
                        frameCount = 0
                        accumulatedFrameDeltaNs = 0L
                        windowStartNs = frameTimeNanos
                    }
                }
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(callback)
        onDispose { choreographer.removeFrameCallback(callback) }
    }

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
                        text = "Hardware Telemetry",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Live Android system readings • ${telemetry.cpuCores} CPU cores • ${telemetry.socAbi}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live FPS Speedometer & Display Card
            item {
                val perfOn = state.globalSettings.performanceModeEnabled
                val accent = MaterialTheme.turboAccent
                val maxScale = telemetry.supportedRefreshRates.maxOrNull() ?: telemetry.displayRefreshHz
                MetricCard(
                    icon = Icons.Default.Speed,
                    title = "FPS Tachometer & Frame Pacing",
                    accent = if (perfOn) CrimsonAlert else TurboEmerald,
                    badge = "${telemetry.displayRefreshHz} Hz Panel"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SpeedometerFpsGauge(
                            currentFps = liveFps,
                            maxScaleFps = maxScale,
                            performanceMode = perfOn,
                            subtitle = "LIVE FPS",
                            size = 148.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatPill(
                                label = "FRAME TIME",
                                value = String.format(Locale.US, "%.1f ms", avgFrameMs),
                                valueColor = accent,
                                modifier = Modifier.fillMaxWidth()
                            )
                            StatPill(
                                label = "TARGET LOCK",
                                value = if (perfOn) "${maxScale} Hz MAX" else if (state.globalSettings.targetFpsLock > 0) "${state.globalSettings.targetFpsLock} Hz" else "Auto",
                                valueColor = if (perfOn) CrimsonAlert else TurboEmerald,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Supported display modes: ${telemetry.supportedRefreshRates.joinToString(" / ") { "${it}Hz" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Memory Card
            item {
                val accent = MaterialTheme.turboAccent
                val ramPercent = (telemetry.ramUsageFraction * 100).toInt()
                val ramAccent = if (state.globalSettings.performanceModeEnabled || telemetry.isLowMemory || ramPercent > 88) CrimsonAlert else accent
                MetricCard(
                    icon = Icons.Default.Memory,
                    title = "System Memory (RAM)",
                    accent = ramAccent,
                    badge = if (telemetry.isLowMemory) "Low Memory" else "$ramPercent% Used"
                ) {
                    LinearProgressIndicator(
                        progress = { telemetry.ramUsageFraction },
                        color = ramAccent,
                        trackColor = ObsidianSurface,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Used: ${telemetry.ramUsedMb} MB",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "Free: ${telemetry.ramAvailableMb} MB",
                            style = MaterialTheme.typography.labelMedium,
                            color = TurboEmerald
                        )
                        Text(
                            text = "Total: ${telemetry.ramTotalMb} MB",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Thermal & Battery Card
            item {
                val thermalColor = when (telemetry.thermalSeverity) {
                    ThermalSeverity.NOMINAL -> TurboEmerald
                    ThermalSeverity.ELEVATED -> AmberAlert
                    ThermalSeverity.HIGH, ThermalSeverity.CRITICAL -> CrimsonAlert
                    ThermalSeverity.UNAVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                MetricCard(
                    icon = Icons.Default.Thermostat,
                    title = "Thermal & Power",
                    accent = thermalColor,
                    badge = telemetry.thermalStatusLabel
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatPill(
                            label = "BATTERY",
                            value = "${telemetry.batteryPercent}% (${telemetry.chargingSource})",
                            valueColor = MaterialTheme.turboAccent,
                            modifier = Modifier.weight(1f)
                        )
                        StatPill(
                            label = "TEMPERATURE",
                            value = String.format(Locale.US, "%.1f °C", telemetry.batteryTempCelsius),
                            valueColor = thermalColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.BatteryChargingFull,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Health: ${telemetry.batteryHealth}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${telemetry.batteryVoltageMv} mV",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Network & Real TCP Ping Probe Card
            item {
                val accent = MaterialTheme.turboAccent
                MetricCard(
                    icon = Icons.Default.NetworkCheck,
                    title = "Network & Latency Probe",
                    accent = accent,
                    badge = telemetry.networkType
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatPill(
                            label = "DOWNLINK CAP",
                            value = if (telemetry.downstreamMbps > 0) "${telemetry.downstreamMbps} Mbps" else "N/A",
                            valueColor = accent,
                            modifier = Modifier.weight(1f)
                        )
                        StatPill(
                            label = "UPLINK CAP",
                            value = if (telemetry.upstreamMbps > 0) "${telemetry.upstreamMbps} Mbps" else "N/A",
                            valueColor = TurboEmerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            when (val ping = state.pingState) {
                                PingProbeState.Idle -> {
                                    Text(
                                        text = "Tap Measure Ping to test real TCP RTT",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                PingProbeState.Measuring -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Probing latency...", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                is PingProbeState.Success -> {
                                    val pingColor = when {
                                        ping.rttMs < 50 -> TurboEmerald
                                        ping.rttMs < 120 -> AmberAlert
                                        else -> CrimsonAlert
                                    }
                                    Text(
                                        text = "${ping.rttMs} ms",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = pingColor
                                    )
                                    Text(
                                        text = ping.targetLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                is PingProbeState.Unavailable -> {
                                    Text(
                                        text = ping.reason,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CrimsonAlert
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = onMeasurePing,
                            enabled = state.pingState !is PingProbeState.Measuring,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("measure_ping_button")
                        ) {
                            Text(stringResource(R.string.action_measure_ping))
                        }
                    }
                }
            }

            // Internal Storage Card
            item {
                val accent = MaterialTheme.turboAccent
                MetricCard(
                    icon = Icons.Default.Storage,
                    title = "Internal Storage",
                    accent = accent,
                    badge = String.format(Locale.US, "%.1f / %.1f GB", telemetry.storageUsedGb, telemetry.storageTotalGb)
                ) {
                    LinearProgressIndicator(
                        progress = { telemetry.storageUsageFraction },
                        color = accent,
                        trackColor = ObsidianSurface,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.1f GB free for game assets and shader caches",
                            (telemetry.storageTotalGb - telemetry.storageUsedGb).coerceAtLeast(0f)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    icon: ImageVector,
    title: String,
    accent: Color,
    badge: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = ObsidianSurface
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = valueColor
            )
        }
    }
}
