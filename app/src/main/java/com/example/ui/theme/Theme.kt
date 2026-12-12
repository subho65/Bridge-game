package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DropTheBridgeColorScheme = darkColorScheme(
    primary = BallCyan,
    onPrimary = MatteObsidian,
    primaryContainer = ObsidianSurfaceVariant,
    onPrimaryContainer = PureWhite,
    secondary = Ramp1Start,
    onSecondary = MatteObsidian,
    secondaryContainer = ObsidianSurfaceVariant,
    onSecondaryContainer = PureWhite,
    tertiary = Ramp5End,
    onTertiary = MatteObsidian,
    background = MatteObsidian,
    onBackground = PureWhite,
    surface = ObsidianSurface,
    onSurface = PureWhite,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = MutedGrey,
    outline = SubtleBorder,
    outlineVariant = DimGrey
)

@Composable
fun DropTheBridgeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DropTheBridgeColorScheme,
        typography = AppTypography,
        content = content
    )
}
