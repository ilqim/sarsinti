package com.ilkimeren.sarsinti.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.syncDataStore: DataStore<Preferences> by preferencesDataStore(name = "sync")

/** Son başarılı yenilemenin zamanı ve önbelleğin hangi kurallarla doldurulduğu. */
data class EarthquakeSyncState(
    val lastRefreshMillis: Long?,
    /** `EarthquakeSyncPolicy.CACHE_VERSION`; hiç yazılmadıysa `null` (Oturum 02 önbelleği). */
    val cacheVersion: Int?,
)

/**
 * Veri eşitleme bilgileri ("Son güncelleme: ..."). Kullanıcı ayarları burada değil,
 * Oturum 06'daki `SettingsRepository`'de tutulur.
 */
class SyncPreferences(context: Context) {

    private val dataStore = context.applicationContext.syncDataStore

    /** AFAD'dan en son başarıyla veri alınan an (epoch milisaniye); hiç alınmadıysa `null`. */
    val lastEarthquakeRefreshMillis: Flow<Long?> =
        dataStore.data.map { it[LAST_EARTHQUAKE_REFRESH] }

    suspend fun earthquakeSyncState(): EarthquakeSyncState {
        val prefs = dataStore.data.first()
        return EarthquakeSyncState(
            lastRefreshMillis = prefs[LAST_EARTHQUAKE_REFRESH],
            cacheVersion = prefs[EARTHQUAKE_CACHE_VERSION],
        )
    }

    /** Başarılı yenilemeden sonra zaman ve önbellek sürümü birlikte yazılır. */
    suspend fun setEarthquakeRefreshed(epochMillis: Long, cacheVersion: Int) {
        dataStore.edit {
            it[LAST_EARTHQUAKE_REFRESH] = epochMillis
            it[EARTHQUAKE_CACHE_VERSION] = cacheVersion
        }
    }

    private companion object {
        val LAST_EARTHQUAKE_REFRESH = longPreferencesKey("last_earthquake_refresh")
        val EARTHQUAKE_CACHE_VERSION = intPreferencesKey("earthquake_cache_version")
    }
}
