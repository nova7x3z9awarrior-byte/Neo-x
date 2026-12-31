package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val KinoXShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val NexaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.1).sp
    ),
    titleMedium = TextStyle(
        fontFamily = OutfitFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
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
    bodySmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun resolveIsDark(themeMode: ThemeMode): Boolean {
    return when (themeMode) {
        ThemeMode.ADAPTIVE -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
}

@Composable
fun KinoXTheme(
    themeMode: ThemeMode = ThemeMode.ADAPTIVE,
    accentColor: Color = AccentPreset.INDIGO.color,
    content: @Composable () -> Unit
) {
    val isDark = resolveIsDark(themeMode)
    val palette = buildNexaPalette(isDark = isDark, accent = accentColor)
    val onAccent = onAccentColor(accentColor)

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accentColor,
            onPrimary = onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.inkPrimary,
            secondary = accentColor,
            onSecondary = onAccent,
            secondaryContainer = palette.pillBg,
            onSecondaryContainer = palette.inkPrimary,
            tertiary = accentColor,
            onTertiary = onAccent,
            background = palette.bgPlain,
            onBackground = palette.inkPrimary,
            surface = palette.bgPlain,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.inkSecondary,
            surfaceContainerLowest = palette.bgPlain,
            surfaceContainerLow = palette.surfaceElevated,
            surfaceContainer = palette.surfaceElevated,
            surfaceContainerHigh = palette.surfaceHover,
            surfaceContainerHighest = palette.pillBg,
            outline = palette.borderPopover,
            outlineVariant = palette.lineSubtle,
            error = palette.danger,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = accentColor,
            onPrimary = onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.inkPrimary,
            secondary = accentColor,
            onSecondary = onAccent,
            secondaryContainer = palette.pillBg,
            onSecondaryContainer = palette.inkPrimary,
            tertiary = accentColor,
            onTertiary = onAccent,
            background = palette.bgPlain,
            onBackground = palette.inkPrimary,
            surface = palette.bgPlain,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.inkSecondary,
            surfaceContainerLowest = palette.bgPlain,
            surfaceContainerLow = palette.surfaceElevated,
            surfaceContainer = palette.surfaceElevated,
            surfaceContainerHigh = palette.surfaceHover,
            surfaceContainerHighest = palette.pillBg,
            outline = palette.borderPopover,
            outlineVariant = palette.lineSubtle,
            error = palette.danger,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalNexaPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NexaTypography,
            shapes = KinoXShapes,
            content = content
        )
    }
}
