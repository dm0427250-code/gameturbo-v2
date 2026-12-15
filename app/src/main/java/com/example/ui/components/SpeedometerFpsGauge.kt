package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TurboEmerald
import com.example.ui.theme.turboAccent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Automotive tachometer / speedometer style FPS gauge with animated needle,
 * tick scale, redline zone, and digital readout.
 */
@Composable
fun SpeedometerFpsGauge(
    currentFps: Int,
    maxScaleFps: Int,
    performanceMode: Boolean,
    subtitle: String = "LIVE FPS",
    size: Dp = 158.dp,
    modifier: Modifier = Modifier
) {
    val safeMax = maxScaleFps.coerceAtLeast(60)
    val fractionTarget = (currentFps.toFloat() / safeMax.toFloat()).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = fractionTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "fps_needle_fraction"
    )

    val accent = MaterialTheme.turboAccent
    val activeBrush = if (performanceMode) {
        Brush.sweepGradient(
            colors = listOf(AmberAlert, CrimsonAlert, Color(0xFFFF1744))
        )
    } else {
        Brush.sweepGradient(
            colors = listOf(accent, TurboEmerald, accent)
        )
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = this.size.minDimension * 0.095f
            val pad = strokePx * 1.15f
            val arcSize = Size(this.size.width - pad * 2f, this.size.height - pad * 2f)
            val topLeft = Offset(pad, pad)
            val startAngle = 145f
            val totalSweep = 250f

            // Outer bezel ring
            drawArc(
                color = ObsidianSurface,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Redline zone (last 22% of speedometer)
            drawArc(
                color = CrimsonAlert.copy(alpha = if (performanceMode) 0.35f else 0.24f),
                startAngle = startAngle + totalSweep * 0.78f,
                sweepAngle = totalSweep * 0.22f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx * 0.55f, cap = StrokeCap.Butt)
            )

            // Active speed/FPS sweep bar
            val activeSweep = (totalSweep * animatedFraction).coerceAtLeast(4f)
            drawArc(
                brush = activeBrush,
                startAngle = startAngle,
                sweepAngle = activeSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Tachometer tick marks
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerR = (this.size.minDimension / 2f) - pad - strokePx * 0.75f
            val tickCount = 12
            for (i in 0..tickCount) {
                val frac = i.toFloat() / tickCount
                val angleDeg = startAngle + totalSweep * frac
                val rad = angleDeg * (PI / 180.0)
                val isMajor = i % 3 == 0
                val innerR = outerR - (if (isMajor) strokePx * 0.85f else strokePx * 0.45f)
                val p1 = Offset(
                    center.x + (cos(rad) * innerR).toFloat(),
                    center.y + (sin(rad) * innerR).toFloat()
                )
                val p2 = Offset(
                    center.x + (cos(rad) * outerR).toFloat(),
                    center.y + (sin(rad) * outerR).toFloat()
                )
                drawLine(
                    color = when {
                        frac <= animatedFraction -> accent
                        frac >= 0.78f -> CrimsonAlert.copy(alpha = 0.6f)
                        else -> Color(0xFF475569)
                    },
                    start = p1,
                    end = p2,
                    strokeWidth = if (isMajor) 3.5f else 2f,
                    cap = StrokeCap.Round
                )
            }

            // Sweeping car speedometer needle
            val needleAngle = startAngle + totalSweep * animatedFraction
            val needleRad = needleAngle * (PI / 180.0)
            val needleLength = outerR * 0.86f
            val needleEnd = Offset(
                center.x + (cos(needleRad) * needleLength).toFloat(),
                center.y + (sin(needleRad) * needleLength).toFloat()
            )
            drawLine(
                color = if (performanceMode) CrimsonAlert else accent,
                start = center,
                end = needleEnd,
                strokeWidth = 5f,
                cap = StrokeCap.Round
            )
            // Center hub cap
            drawCircle(
                color = if (performanceMode) CrimsonAlert else accent,
                radius = strokePx * 0.45f,
                center = center
            )
            drawCircle(
                color = ObsidianSurface,
                radius = strokePx * 0.22f,
                center = center
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 12.dp)
        ) {
            Text(
                text = "$currentFps",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp
                ),
                color = if (performanceMode) CrimsonAlert else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (performanceMode) Color(0xFFFFB3BE) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
