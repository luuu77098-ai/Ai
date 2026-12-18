package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnCyanDark,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = StudioIndigo,
    onSecondary = ObsidianCanvas,
    secondaryContainer = StudioIndigoContainer,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = ExportEmerald,
    onTertiary = ObsidianCanvas,
    tertiaryContainer = ExportEmeraldContainer,
    onTertiaryContainer = ExportEmerald,
    background = ObsidianCanvas,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateSurfaceHigh,
    surfaceContainerHighest = SlateBorderSubtle,
    outline = SlateBorder,
    outlineVariant = SlateBorderSubtle,
    error = ErrorCoral,
    onError = ObsidianCanvas,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorCoral
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AppForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
