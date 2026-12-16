package com.duitflow.pro.ui.theme

import androidx.compose.ui.graphics.Color

val BackgroundDark: Color
    get() = if (DuitFlowThemeState.isDark) Color(0xFF0B0F14) else Color(0xFFF8FAFC)

val SurfaceDark: Color
    get() = if (DuitFlowThemeState.isDark) Color(0xFF151B23) else Color(0xFFFFFFFF)

val SurfaceElevated: Color
    get() = if (DuitFlowThemeState.isDark) Color(0xFF1C2331) else Color(0xFFF1F5F9)

val BorderSubtle: Color
    get() = if (DuitFlowThemeState.isDark) Color(0xFF232C3D) else Color(0xFFE2E8F0)

val EmeraldPrimary = Color(0xFF10B981)
val EmeraldSoft = Color(0xFF10B981).copy(alpha = 0.16f)
val RoseExpense = Color(0xFFEF4444)
val RoseSoft = Color(0xFFEF4444).copy(alpha = 0.15f)
val AmberWarning = Color(0xFFF59E0B)
val BlueAccent = Color(0xFF3B82F6)
val VioletAccent = Color(0xFF8B5CF6)

val TextPrimary: Color
    get() = if (DuitFlowThemeState.isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)

val TextSecondary: Color
    get() = if (DuitFlowThemeState.isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

val TextMuted: Color
    get() = if (DuitFlowThemeState.isDark) Color(0xFF64748B) else Color(0xFF94A3B8)
