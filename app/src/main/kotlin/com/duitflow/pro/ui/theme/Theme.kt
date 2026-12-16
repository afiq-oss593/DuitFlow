package com.duitflow.pro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private fun buildDarkColorScheme() = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF0B0F14),
    primaryContainer = Color(0xFF1C2331),
    onPrimaryContainer = Color(0xFFF8FAFC),
    secondary = BlueAccent,
    onSecondary = Color(0xFFF8FAFC),
    tertiary = AmberWarning,
    background = Color(0xFF0B0F14),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF151B23),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1C2331),
    onSurfaceVariant = Color(0xFF94A3B8),
    error = RoseExpense,
    onError = Color.White,
    outline = Color(0xFF232C3D)
)

private fun buildLightColorScheme() = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF1F5F9),
    onPrimaryContainer = Color(0xFF0F172A),
    secondary = BlueAccent,
    onSecondary = Color.White,
    tertiary = AmberWarning,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF64748B),
    error = RoseExpense,
    onError = Color.White,
    outline = Color(0xFFE2E8F0)
)

@Composable
fun DuitFlowTheme(content: @Composable () -> Unit) {
    val scheme = if (DuitFlowThemeState.isDark) buildDarkColorScheme() else buildLightColorScheme()
    MaterialTheme(
        colorScheme = scheme,
        typography = DuitFlowTypography,
        content = content
    )
}
