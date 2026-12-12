package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Obsidian & Metallic Palette
val MatteObsidian = Color(0xFF08080A)
val ObsidianSurface = Color(0xFF111116)
val ObsidianSurfaceVariant = Color(0xFF1A1B23)
val SubtleBorder = Color(0xFF282A36)
val PureWhite = Color(0xFFFFFFFF)
val MutedGrey = Color(0xFF9A9FA8)
val DimGrey = Color(0xFF646A75)

// Metallic / Pale-Blue Ramp Rails & Bumper Walls
val RailBase = Color(0xFF93B8E8)
val RailHighlight = Color(0xFFDCEBFF)
val RailShadow = Color(0xFF3E5678)
val BumperWall = Color(0xFF7B9CC6)

// Glass Jar Palette
val JarOutline = Color(0xFFEAF3FF)
val JarGlassTint = Color(0x18CFE4FF)
val JarHighlight = Color(0x45FFFFFF)

// 5 Ramp Neon Gradient Endpoints
val Ramp1Start = Color(0xFFD4FF00) // Lime yellow-green
val Ramp1End = Color(0xFF76FF03)

val Ramp2Start = Color(0xFF00E676) // Emerald mint green
val Ramp2End = Color(0xFF1DE9B6)

val Ramp3Start = Color(0xFF00E5FF) // Cyan sky blue
val Ramp3End = Color(0xFF2979FF)

val Ramp4Start = Color(0xFF651FFF) // Indigo violet
val Ramp4End = Color(0xFFB388FF)

val Ramp5Start = Color(0xFFE040FB) // Magenta pink
val Ramp5End = Color(0xFFFF2E93)

// Ball Wave Neon Colors (Gold, Red, Blue, Green, Cyan)
val BallGold = Color(0xFFFFD54F)
val BallRed = Color(0xFFFF3D5A)
val BallBlue = Color(0xFF3D8BFF)
val BallGreen = Color(0xFF00E676)
val BallCyan = Color(0xFF00E5FF)

val BallWavePalette = listOf(
    BallGold,
    BallRed,
    BallBlue,
    BallGreen,
    BallCyan
)

val ConfettiPalette = listOf(
    Ramp1Start,
    Ramp2Start,
    Ramp3Start,
    Ramp4Start,
    Ramp5End,
    BallGold,
    BallRed,
    PureWhite
)
