package com.duitflow.pro

import android.app.Application
import com.duitflow.pro.data.local.DuitFlowDatabase
import com.duitflow.pro.data.local.SettingsDataStore
import com.duitflow.pro.data.remote.SupabaseProvider
import com.duitflow.pro.data.repository.DuitFlowRepository
import io.github.jan.supabase.SupabaseClient

class DuitFlowApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(application: Application) {
    private val database: DuitFlowDatabase = DuitFlowDatabase.create(application)
    private val settingsStore: SettingsDataStore = SettingsDataStore(application)
    val supabaseClient: SupabaseClient = SupabaseProvider.createClient()
    val repository: DuitFlowRepository = DuitFlowRepository(
        db = database,
        settingsStore = settingsStore,
        supabase = supabaseClient
    )
}
