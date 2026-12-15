package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val ObsidianBg = Color(0xFF0B0E14)
val ObsidianSurface = Color(0xFF121722)
val ObsidianSurfaceElevated = Color(0xFF192130)
val ObsidianSurfaceHighest = Color(0xFF222D40)
val ElectricCyan = Color(0xFF00E5FF)
val TurboEmerald = Color(0xFF00E676)
val AmberAlert = Color(0xFFFFB300)
val CrimsonAlert = Color(0xFFFF3D57)
val TextPrimary = Color(0xFFF2F6FC)
val TextSecondary = Color(0xFF94A3B8)
val OutlineSubtle = Color(0xFF283449)

val LocalTurboAccent = staticCompositionLocalOf { ElectricCyan }

val MaterialTheme.turboAccent: Color
    @Composable get() = LocalTurboAccent.current

private val StandardColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF002026),
    primaryContainer = Color(0xFF003B47),
    onPrimaryContainer = Color(0xFFB4F8FF),
    secondary = TurboEmerald,
    onSecondary = Color(0xFF002411),
    secondaryContainer = Color(0xFF004221),
    onSecondaryContainer = Color(0xFF9BFFBF),
    tertiary = AmberAlert,
    onTertiary = Color(0xFF2B1C00),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = OutlineSubtle,
    error = CrimsonAlert,
    onError = Color(0xFF330008)
)

private val PerformanceRedColorScheme = darkColorScheme(
    primary = CrimsonAlert,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4A0E1B),
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = AmberAlert,
    onSecondary = Color(0xFF2B1C00),
    secondaryContainer = Color(0xFF3E181E),
    onSecondaryContainer = Color(0xFFFFC1C9),
    tertiary = AmberAlert,
    onTertiary = Color(0xFF2B1C00),
    background = Color(0xFF0F090C),
    onBackground = TextPrimary,
    surface = Color(0xFF170E13),
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF24141B),
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = Color(0xFF170E13),
    surfaceContainer = Color(0xFF24141B),
    surfaceContainerHigh = Color(0xFF321A24),
    outline = Color(0xFF56232F),
    error = CrimsonAlert,
    onError = Color(0xFF330008)
)

val SpaceGroteskFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val InterFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

val GameTurboTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp
    ),
    titleSmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = SpaceGroteskFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val GameTurboShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun GameTurboTheme(
    performanceMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val accent = if (performanceMode) CrimsonAlert else ElectricCyan
    val scheme = if (performanceMode) PerformanceRedColorScheme else StandardColorScheme
    CompositionLocalProvider(LocalTurboAccent provides accent) {
        MaterialTheme(
            colorScheme = scheme,
            typography = GameTurboTypography,
            shapes = GameTurboShapes,
            content = content
        )
    }
}
