package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// KinoX Primary HTML Palette (Obsidian + Acid Lime)
val ObsidianBg = Color(0xFF0A0A0A)
val SurfaceCarbon = Color(0xFF151618)
val SurfaceCard = Color(0xFF121316)
val SurfaceElevated = Color(0xFF151618)
val SurfacePill = Color(0xFF151618)
val SurfaceHover = Color(0xFF1D1F22)
val SurfaceBorder = Color(0xFF222428)
val SurfaceDivider = Color(0xFF16181B)

// Primary Accent (Acid Lime #C7FF2E) & supporting inks
val AcidLime = Color(0xFFC7FF2E)
val KinoXOrange = Color(0xFFFF4518)
val KinoXOrangeSoft = Color(0x38FF4518)
val KinoXOrangeLight = Color(0xFFFF6B4A)
val KinoXOrangeText = Color(0xFFFF8B6C)
val HwBadgeFill = Color(0x33FFFFFF)
val HwBadgeBorder = Color(0x40FFFFFF)

// Status / Accent Tokens from HTML Me Dashboard & Screenshots
val SignalCoral = Color(0xFFFF3E5E)
val VaultViolet = Color(0xFF8B5CFF)
val ContinueGreen = Color(0xFF3BE268)
val TutorialsBlue = Color(0xFF2E8BFF)

// Typography Inks
val InkPrimary = Color(0xFFF7F7F1)
val InkSecondary = Color(0xFF6F7780)
val InkSilver = Color(0xFFC9D0D6)
val InkMuted = Color(0xFF6F7780)
val InkOnAccent = Color(0xFF0A0A0A)

fun onAccentColor(accent: Color): Color =
    if (accent.luminance() > 0.45f) Color(0xFF0A0A0A) else Color(0xFFFFFFFF)

// Curated HTML folder tab gradient pairs (primary, secondary)
val FolderGradientPairs: List<Pair<Color, Color>> = listOf(
    Color(0xFFC7FF2E) to Color(0xFF98CC14),
    Color(0xFFC9D0D6) to Color(0xFF8B949E),
    Color(0xFFC7FF2E) to Color(0xFF6F7780),
    Color(0xFFC9D0D6) to Color(0xFF6F7780),
    Color(0xFF6F7780) to Color(0xFF484F58),
    Color(0xFFC7FF2E) to Color(0xFFA3D91E),
    Color(0xFFC9D0D6) to Color(0xFF575E66),
    Color(0xFF6F7780) to Color(0xFF3B4048)
)

// Backwards-compatible swatch list
val FolderPalette: List<Color> = FolderGradientPairs.map { it.first }

enum class ThemeMode(val label: String) {
    ADAPTIVE("Adaptive (System)"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AccentPreset(val label: String, val color: Color) {
    ACID_LIME("Acid Lime", Color(0xFFC7FF2E)),
    ORANGE("Orange", Color(0xFFFF4518)),
    ELECTRIC_BLUE("Electric Blue", Color(0xFF2E8BFF)),
    CYAN("Cyan", Color(0xFF06B6D4)),
    VIOLET("Violet", Color(0xFF8B5CFF)),
    ROSE("Rose", Color(0xFFFF3E5E))
}
