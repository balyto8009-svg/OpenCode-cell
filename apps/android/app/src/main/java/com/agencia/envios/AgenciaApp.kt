package com.agencia.envios

import android.app.Application
import com.agencia.envios.data.local.AgenciaDatabase
import com.agencia.envios.data.prefs.SettingsRepository
import com.agencia.envios.data.repository.AppRepository
import com.agencia.envios.data.sync.SyncManager
import com.agencia.envios.data.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration

class AgenciaApp : Application() {
    val database: AgenciaDatabase by lazy { AgenciaDatabase.get(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val repository: AppRepository by lazy {
        AppRepository(this, database, settingsRepository)
    }
    val syncManager: SyncManager by lazy {
        SyncManager(this, database, settingsRepository)
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()

        Configuration.getInstance().load(
            this,
            getSharedPreferences("osmdroid", MODE_PRIVATE),
        )
        Configuration.getInstance().userAgentValue = packageName

        SyncScheduler.schedule(this)
        SyncScheduler.syncNow(this)

        appScope.launch {
            repository.seedIfEmpty()
        }
    }
}
