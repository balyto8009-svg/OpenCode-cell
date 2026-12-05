package com.agencia.envios.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "agencia_settings")

data class AppSettings(
    val supabaseUrl: String = "",
    val supabaseKey: String = "",
    val deliveryPerson: String = "",
    val deviceId: String = "",
    val lastPullAt: String = "1970-01-01T00:00:00Z",
    val lastSyncAt: String? = null,
    val lastSyncSummary: String? = null,
) {
    val isConfigured: Boolean
        get() = supabaseUrl.isNotBlank() && supabaseKey.isNotBlank()
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val url = stringPreferencesKey("supabase_url")
        val key = stringPreferencesKey("supabase_key")
        val deliveryPerson = stringPreferencesKey("delivery_person")
        val deviceId = stringPreferencesKey("device_id")
        val lastPullAt = stringPreferencesKey("last_pull_at")
        val lastSyncAt = stringPreferencesKey("last_sync_at")
        val lastSyncSummary = stringPreferencesKey("last_sync_summary")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs ->
            AppSettings(
                supabaseUrl = prefs[Keys.url].orEmpty(),
                supabaseKey = prefs[Keys.key].orEmpty(),
                deliveryPerson = prefs[Keys.deliveryPerson].orEmpty(),
                deviceId = prefs[Keys.deviceId].orEmpty(),
                lastPullAt = prefs[Keys.lastPullAt] ?: "1970-01-01T00:00:00Z",
                lastSyncAt = prefs[Keys.lastSyncAt],
                lastSyncSummary = prefs[Keys.lastSyncSummary],
            )
        }

    suspend fun saveConnection(url: String, key: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.url] = url.trim().trimEnd('/')
            prefs[Keys.key] = key.trim()
        }
    }

    suspend fun saveDeliveryPerson(person: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.deliveryPerson] = person.trim()
        }
    }

    suspend fun ensureDeviceId(): String {
        val current = settings.first().deviceId
        if (current.isNotBlank()) return current
        val generated = UUID.randomUUID().toString()
        context.settingsDataStore.edit { prefs ->
            if (prefs[Keys.deviceId].isNullOrBlank()) prefs[Keys.deviceId] = generated
        }
        return settings.first().deviceId.ifBlank { generated }
    }

    suspend fun saveLastPullAt(value: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.lastPullAt] = value
        }
    }

    suspend fun saveLastSync(at: String, summary: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.lastSyncAt] = at
            prefs[Keys.lastSyncSummary] = summary
        }
    }
}
