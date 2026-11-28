package com.ilkimeren.sarsinti.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.syncDataStore: DataStore<Preferences> by preferencesDataStore(name = "sync")

/**
 * Veri eşitleme bilgileri ("Son güncelleme: ..."). Kullanıcı ayarları burada değil,
 * Oturum 06'daki `SettingsRepository`'de tutulur.
 */
class SyncPreferences(context: Context) {

    private val dataStore = context.applicationContext.syncDataStore

    /** AFAD'dan en son başarıyla veri alınan an (epoch milisaniye); hiç alınmadıysa `null`. */
    val lastEarthquakeRefreshMillis: Flow<Long?> =
        dataStore.data.map { it[LAST_EARTHQUAKE_REFRESH] }

    suspend fun setLastEarthquakeRefreshMillis(epochMillis: Long) {
        dataStore.edit { it[LAST_EARTHQUAKE_REFRESH] = epochMillis }
    }

    private companion object {
        val LAST_EARTHQUAKE_REFRESH = longPreferencesKey("last_earthquake_refresh")
    }
}
