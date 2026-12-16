package com.duitflow.pro.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class AppThemeMode(val label: String, val subtitle: String) {
    SYSTEM("System Default", "Ikut tetapan peranti"),
    DARK("Dark Mode", "Latar gelap selesa malam"),
    LIGHT("Day Mode", "Latar cerah mod siang")
}

object ThemeStorage {
    private const val PREFS = "duitflow_theme_prefs"
    private const val KEY_MODE = "app_theme_mode"

    fun getMode(context: Context): AppThemeMode {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MODE, null)
        return raw?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() } ?: AppThemeMode.SYSTEM
    }

    fun setMode(context: Context, mode: AppThemeMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_MODE, mode.name).apply()
        DuitFlowThemeState.currentMode = mode
        DuitFlowThemeState.isDark = isDarkEffective(context)
    }

    fun isDarkEffective(context: Context): Boolean {
        return when (getMode(context)) {
            AppThemeMode.DARK -> true
            AppThemeMode.LIGHT -> false
            AppThemeMode.SYSTEM -> {
                val mask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                mask == Configuration.UI_MODE_NIGHT_YES
            }
        }
    }
}

object DuitFlowThemeState {
    var currentMode by mutableStateOf(AppThemeMode.SYSTEM)
    var isDark by mutableStateOf(true)

    fun syncFromContext(context: Context) {
        currentMode = ThemeStorage.getMode(context)
        isDark = ThemeStorage.isDarkEffective(context)
    }
}
