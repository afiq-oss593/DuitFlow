package com.duitflow.pro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DuitFlowDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = BackgroundDark,
    primaryContainer = SurfaceElevated,
    onPrimaryContainer = TextPrimary,
    secondary = BlueAccent,
    onSecondary = TextPrimary,
    tertiary = AmberWarning,
    background = BackgroundDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    error = RoseExpense,
    onError = TextPrimary,
    outline = BorderSubtle
)

@Composable
fun DuitFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DuitFlowDarkColorScheme,
        typography = DuitFlowTypography,
        content = content
    )
}

