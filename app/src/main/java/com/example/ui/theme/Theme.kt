package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val KinoXShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun KinoXTheme(
    accentColor: Color = VoltLime,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = accentColor,
        onPrimary = InkOnAccent,
        primaryContainer = SurfaceElevated,
        onPrimaryContainer = accentColor,
        secondary = SignalCoral,
        onSecondary = InkPrimary,
        secondaryContainer = SurfaceCarbon,
        onSecondaryContainer = InkPrimary,
        tertiary = TealPulse,
        onTertiary = InkOnAccent,
        background = ObsidianBg,
        onBackground = InkPrimary,
        surface = ObsidianBg,
        onSurface = InkPrimary,
        surfaceVariant = SurfaceCarbon,
        onSurfaceVariant = InkSecondary,
        surfaceContainerLowest = ObsidianBg,
        surfaceContainerLow = SurfaceCarbon,
        surfaceContainer = SurfaceCard,
        surfaceContainerHigh = SurfaceElevated,
        surfaceContainerHighest = SurfacePill,
        outline = SurfaceBorder,
        outlineVariant = Color(0xFF1D1F26),
        error = RoseRed,
        onError = InkPrimary
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KinoXTypography,
        shapes = KinoXShapes,
        content = content
    )
}
