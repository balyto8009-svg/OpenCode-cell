package com.agencia.envios.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.agencia.envios.data.local.AgenciaDatabase
import com.agencia.envios.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.first

class SyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = SettingsRepository(applicationContext)
        val config = settings.settings.first()
        if (!config.isConfigured) return Result.success()

        return try {
            val manager = SyncManager(
                context = applicationContext,
                database = AgenciaDatabase.get(applicationContext),
                settingsRepository = settings,
            )
            val result = manager.sync()
            if (result.errors.isEmpty()) Result.success() else Result.retry()
        } catch (error: Exception) {
            Result.retry()
        }
    }
}
