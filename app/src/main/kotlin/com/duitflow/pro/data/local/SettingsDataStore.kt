package com.duitflow.pro.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.duitflow.pro.data.model.UserSettings
import com.duitflow.pro.data.model.WeekStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "duitflow_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val DAILY_LIMIT = doublePreferencesKey("daily_limit")
        val ALLOC_NEEDS = intPreferencesKey("alloc_needs")
        val ALLOC_WANTS = intPreferencesKey("alloc_wants")
        val ALLOC_INVEST = intPreferencesKey("alloc_invest")
        val WEEK_START = stringPreferencesKey("week_start")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val SEEDED_DEFAULTS = booleanPreferencesKey("seeded_defaults")
        val LAST_SYNC_MS = longPreferencesKey("last_sync_ms")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            dailyLimit = prefs[Keys.DAILY_LIMIT] ?: 100.0,
            allocNeeds = prefs[Keys.ALLOC_NEEDS] ?: 50,
            allocWants = prefs[Keys.ALLOC_WANTS] ?: 30,
            allocInvest = prefs[Keys.ALLOC_INVEST] ?: 20,
            weekStart = prefs[Keys.WEEK_START]?.let {
                runCatching { WeekStart.valueOf(it) }.getOrNull()
            } ?: WeekStart.MON,
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "RM"
        )
    }

    val lastSyncMsFlow: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_SYNC_MS] ?: 0L
    }

    suspend fun isSeeded(): Boolean {
        return context.dataStore.data.first()[Keys.SEEDED_DEFAULTS] ?: false
    }

    suspend fun markSeeded() {
        context.dataStore.edit { it[Keys.SEEDED_DEFAULTS] = true }
    }

    suspend fun updateSettings(settings: UserSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DAILY_LIMIT] = settings.dailyLimit
            prefs[Keys.ALLOC_NEEDS] = settings.allocNeeds
            prefs[Keys.ALLOC_WANTS] = settings.allocWants
            prefs[Keys.ALLOC_INVEST] = settings.allocInvest
            prefs[Keys.WEEK_START] = settings.weekStart.name
            prefs[Keys.CURRENCY_SYMBOL] = settings.currencySymbol
        }
    }

    suspend fun updateLastSyncMs(epochMs: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_MS] = epochMs }
    }
}
