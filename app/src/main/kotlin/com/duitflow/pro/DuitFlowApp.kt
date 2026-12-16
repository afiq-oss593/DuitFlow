package com.duitflow.pro

import android.app.Application
import android.content.res.Configuration
import com.duitflow.pro.data.local.DuitFlowDatabase
import com.duitflow.pro.data.local.SettingsDataStore
import com.duitflow.pro.data.remote.SupabaseProvider
import com.duitflow.pro.data.repository.DuitFlowRepository
import com.duitflow.pro.service.DuitFlowNotificationHelper
import com.duitflow.pro.ui.theme.DuitFlowThemeState
import com.duitflow.pro.widget.DuitFlowWidgetUpdater
import io.github.jan.supabase.SupabaseClient

class DuitFlowApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        DuitFlowThemeState.syncFromContext(this)
        container = AppContainer(this)
        DuitFlowNotificationHelper.ensureChannels(this)
        DuitFlowNotificationHelper.scheduleAllSummaries(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        DuitFlowThemeState.syncFromContext(this)
        DuitFlowWidgetUpdater.refreshAll(this)
    }
}

class AppContainer(application: Application) {
    private val database: DuitFlowDatabase = DuitFlowDatabase.create(application)
    private val settingsStore: SettingsDataStore = SettingsDataStore(application)
    val supabaseClient: SupabaseClient = SupabaseProvider.createClient()
    val repository: DuitFlowRepository = DuitFlowRepository(
        db = database,
        settingsStore = settingsStore,
        supabase = supabaseClient,
        onDataChanged = {
            DuitFlowWidgetUpdater.refreshAll(application)
            DuitFlowNotificationHelper.checkDailyBudgetAlert(application)
        }
    )
}
