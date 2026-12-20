package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// KinoX Dark-Orange Palette (matching HTML reference exactly)
val ObsidianBg = Color(0xFF0A0A0C)
val SurfaceCarbon = Color(0xFF0E0E10)
val SurfaceCard = Color(0xFF131317)
val SurfaceElevated = Color(0xFF1A1A1E)
val SurfacePill = Color(0xFF1E1E24)
val SurfaceBorder = Color(0x24FFFFFF) // rgba(255, 255, 255, 0.14)
val SurfaceDivider = Color(0x1AFFFFFF) // rgba(255, 255, 255, 0.10)

// Primary Accent (#FF4518) & related badge/hover inks
val KinoXOrange = Color(0xFFFF4518)
val KinoXOrangeSoft = Color(0x38FF4518) // rgba(255, 69, 24, 0.22)
val KinoXOrangeLight = Color(0xFFFF6B4A)
val KinoXOrangeText = Color(0xFFFF8B6C)
val HwBadgeFill = Color(0x6BA52A18) // rgba(165, 42, 24, 0.42)
val HwBadgeBorder = Color(0x73FF6E52) // rgba(255, 110, 82, 0.45)

// Status / highlight ink aligned to the new palette
val SignalCoral = KinoXOrangeLight

// Typography Inks
val InkPrimary = Color(0xFFFFFFFF)
val InkSecondary = Color(0xC7FFFFFF) // rgba(255, 255, 255, 0.78)
val InkMuted = Color(0x8AFFFFFF)
val InkOnAccent = Color(0xFFFFFFFF)

// Unified dark-orange folder swatch tones
val FolderPalette: List<Color> = listOf(
    KinoXOrange,
    Color(0xFFE03A12),
    KinoXOrangeLight,
    Color(0xFFC73310),
    Color(0xFFFF5930),
    Color(0xFFD64522)
)

enum class ThemeMode(val label: String) {
    ADAPTIVE("Adaptive (System)"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AccentPreset(val label: String, val color: Color) {
    ORANGE("Orange", Color(0xFFFF4518)),
    LIME("Lime Green", Color(0xFF65A30D)),
    ELECTRIC_BLUE("Electric Blue", Color(0xFF2563EB)),
    CYAN("Cyan", Color(0xFF0891B2)),
    VIOLET("Violet", Color(0xFF7C3AED)),
    ROSE("Rose", Color(0xFFE11D48))
}
