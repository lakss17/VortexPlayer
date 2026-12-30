package com.vortex.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val VortexColorScheme = darkColorScheme(
    primary = VortexCyan,
    onPrimary = VortexObsidian,
    primaryContainer = VortexSurfaceHighlight,
    onPrimaryContainer = VortexCyan,
    secondary = VortexViolet,
    onSecondary = VortexObsidian,
    secondaryContainer = VortexSurfaceElevated,
    onSecondaryContainer = VortexTextPrimary,
    tertiary = VortexEmerald,
    onTertiary = VortexObsidian,
    background = VortexObsidian,
    onBackground = VortexTextPrimary,
    surface = VortexSurface,
    onSurface = VortexTextPrimary,
    surfaceVariant = VortexSurfaceElevated,
    onSurfaceVariant = VortexTextSecondary,
    outline = VortexOutline,
    error = VortexRed,
    onError = VortexObsidian
)

@Composable
fun VortexPlayerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VortexColorScheme,
        typography = VortexTypography,
        content = content
    )
}
