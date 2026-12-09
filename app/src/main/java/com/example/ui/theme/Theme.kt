package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KodaDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF042029),
    primaryContainer = CyanContainer,
    onPrimaryContainer = OnCyanContainer,
    secondary = EmeraldMint,
    onSecondary = Color(0xFF032318),
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = OnEmeraldContainer,
    tertiary = IndigoPulse,
    onTertiary = Color(0xFF101336),
    tertiaryContainer = IndigoContainer,
    onTertiaryContainer = OnIndigoContainer,
    error = CoralRed,
    onError = Color(0xFF31070A),
    errorContainer = CoralContainer,
    onErrorContainer = OnCoralContainer,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF1E293B)
)

private val KodaLightColorScheme = lightColorScheme(
    primary = ElectricCyanDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF083344),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFF4F46E5),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0E7FF),
    onTertiaryContainer = Color(0xFF1E1B4B),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = DaylightBackground,
    onBackground = DaylightTextPrimary,
    surface = DaylightSurface,
    onSurface = DaylightTextPrimary,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = DaylightTextSecondary,
    outline = DaylightOutline
)

val KodaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

fun Modifier.kodaAuroraBackdrop(
    primaryGlow: Color = ElectricCyan,
    secondaryGlow: Color = IndigoPulse
): Modifier = drawBehind {
    drawRect(ObsidianBackground)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primaryGlow.copy(alpha = 0.13f), Color.Transparent),
            center = Offset(size.width * 0.18f, size.height * 0.12f),
            radius = size.maxDimension * 0.55f
        ),
        center = Offset(size.width * 0.18f, size.height * 0.12f),
        radius = size.maxDimension * 0.55f
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(secondaryGlow.copy(alpha = 0.11f), Color.Transparent),
            center = Offset(size.width * 0.86f, size.height * 0.78f),
            radius = size.maxDimension * 0.52f
        ),
        center = Offset(size.width * 0.86f, size.height * 0.78f),
        radius = size.maxDimension * 0.52f
    )
}

@Composable
fun KodaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) KodaDarkColorScheme else KodaLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = KodaTypography,
        shapes = KodaShapes,
        content = content
    )
}
