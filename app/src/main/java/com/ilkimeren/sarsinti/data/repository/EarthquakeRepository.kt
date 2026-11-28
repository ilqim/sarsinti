package com.ilkimeren.sarsinti.data.repository

import com.ilkimeren.sarsinti.data.local.EarthquakeDao
import com.ilkimeren.sarsinti.data.local.SyncPreferences
import com.ilkimeren.sarsinti.data.local.toModel
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.remote.AfadApi
import com.ilkimeren.sarsinti.data.remote.AfadDateTime
import com.ilkimeren.sarsinti.data.remote.toEntityOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Deprem verisinin tek kaynağı: AFAD'dan çeker, Room'a yazar, ekranlara Room'dan okutur.
 * İnternet yokken ekranlar son kaydedilen veriyi göstermeye devam eder.
 */
interface EarthquakeRepository {

    /** Önbellekteki depremler, en yenisi önce. */
    val earthquakes: Flow<List<Earthquake>>

    /** AFAD'dan en son başarıyla veri alınan an (epoch milisaniye); hiç alınmadıysa `null`. */
    val lastUpdatedMillis: Flow<Long?>

    /**
     * AFAD'dan güncel veriyi çekip önbelleğe yazar.
     * Ağ hatasında `IOException`, beklenmeyen yanıtta başka bir istisna fırlatır.
     */
    suspend fun refresh()
}

class DefaultEarthquakeRepository(
    private val api: AfadApi,
    private val dao: EarthquakeDao,
    private val syncPreferences: SyncPreferences,
    private val clock: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : EarthquakeRepository {

    override val earthquakes: Flow<List<Earthquake>> =
        dao.observeAll().map { list -> list.map { it.toModel() } }

    override val lastUpdatedMillis: Flow<Long?> = syncPreferences.lastEarthquakeRefreshMillis

    override suspend fun refresh() = withContext(ioDispatcher) {
        val now = clock()
        val lastRefresh = syncPreferences.lastEarthquakeRefreshMillis.first()
        val events = api.getEvents(
            start = AfadDateTime.formatUtc(EarthquakeSyncPolicy.windowStart(now, lastRefresh)),
            end = AfadDateTime.formatUtc(now + EarthquakeSyncPolicy.END_MARGIN_MILLIS),
            minMagnitude = EarthquakeSyncPolicy.MIN_MAGNITUDE,
        )
        dao.upsertAndPrune(
            earthquakes = events.mapNotNull { it.toEntityOrNull() },
            cutoffMillis = now - EarthquakeSyncPolicy.RETENTION_MILLIS,
        )
        syncPreferences.setLastEarthquakeRefreshMillis(now)
    }
}
