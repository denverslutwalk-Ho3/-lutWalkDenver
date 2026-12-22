package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SlutWalkColorScheme = darkColorScheme(
    primary = Magenta,
    onPrimary = Cream,
    primaryContainer = Burgundy,
    onPrimaryContainer = Cream,
    secondary = Gold,
    onSecondary = Obsidian,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = Gold,
    tertiary = MagentaBright,
    onTertiary = Cream,
    background = Obsidian,
    onBackground = Cream,
    surface = SurfaceCard,
    onSurface = Cream,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = MutedCream,
    outline = LineSubtle,
    outlineVariant = LineStrong,
    error = Danger,
    onError = Cream,
    errorContainer = NoticeDangerBg,
    onErrorContainer = DangerLight,
    surfaceContainerLowest = Obsidian,
    surfaceContainerLow = SurfaceCard,
    surfaceContainer = SurfaceCard,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = BurgundyDeep,
)

@Composable
fun SlutWalkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SlutWalkColorScheme,
        typography = SlutWalkTypography,
        shapes = SlutWalkShapes,
        content = content,
    )
}
