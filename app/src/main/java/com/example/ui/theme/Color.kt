package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Matte Obsidian Palette — zero glassmorphism, plain crisp surfaces
val ObsidianBg = Color(0xFF070709)
val SurfaceCarbon = Color(0xFF111216)
val SurfaceElevated = Color(0xFF191B20)
val SurfaceCard = Color(0xFF14151A)
val SurfaceBorder = Color(0xFF262830)
val SurfacePill = Color(0xFF21232A)

// Signature Accents inspired by reference designs
val VoltLime = Color(0xFFB8F846)
val SignalGreen = Color(0xFF1FF56B)
val SignalCoral = Color(0xFFFF4D1E)
val TealPulse = Color(0xFF29C7B8)
val SolarYellow = Color(0xFFF6E625)
val RoseRed = Color(0xFFFF2657)

// Typography Inks
val InkPrimary = Color(0xFFF5F6F8)
val InkSecondary = Color(0xFF9498A4)
val InkMuted = Color(0xFF5D616D)
val InkOnAccent = Color(0xFF080A06)

// Folder-Tab Vivid Color Presets (solid matte, never glassy)
val FolderPalette: List<Color> = listOf(
    VoltLime,
    SignalCoral,
    TealPulse,
    SignalGreen,
    SolarYellow,
    RoseRed
)

enum class AccentPreset(val label: String, val color: Color) {
    VOLT_LIME("Volt Lime", VoltLime),
    SIGNAL_GREEN("Signal Green", SignalGreen),
    SIGNAL_CORAL("Signal Coral", SignalCoral),
    TEAL_PULSE("Teal Pulse", TealPulse),
    SOLAR_YELLOW("Solar Yellow", SolarYellow)
}
