package com.ilkimeren.sarsinti.data.repository

import com.ilkimeren.sarsinti.data.local.EarthquakeDao
import com.ilkimeren.sarsinti.data.local.EarthquakeEntity
import com.ilkimeren.sarsinti.data.local.SyncPreferences
import com.ilkimeren.sarsinti.data.local.toModel
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.EarthquakeQuery
import com.ilkimeren.sarsinti.data.model.NearbyEarthquake
import com.ilkimeren.sarsinti.data.remote.AfadApi
import com.ilkimeren.sarsinti.data.remote.AfadDateTime
import com.ilkimeren.sarsinti.data.remote.toEntityOrNull
import com.ilkimeren.sarsinti.util.Distance
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.Collator
import java.util.Locale

/**
 * Deprem verisinin tek kaynağı: AFAD'dan çeker, Room'a yazar, ekranlara Room'dan okutur.
 * İnternet yokken ekranlar son kaydedilen veriyi göstermeye devam eder.
 */
interface EarthquakeRepository {

    /** Filtreye uyan önbellekteki depremler, en yenisi önce. */
    fun observeEarthquakes(query: EarthquakeQuery): Flow<List<Earthquake>>

    /** Tek bir deprem; önbellekte yoksa (ör. saklama süresini geçip silindiyse) `null`. */
    fun observeEarthquake(eventId: String): Flow<Earthquake?>

    /**
     * [center] depreminin merkez üssüne [radiusKm] içinde ve deprem zamanından [windowMillis]
     * önce/sonra olan diğer depremler, en yenisi önce.
     */
    fun observeNearby(center: Earthquake, radiusKm: Double, windowMillis: Long): Flow<List<NearbyEarthquake>>

    /** Önbellekte deprem bulunan iller, Türkçe alfabe sırasıyla (il filtresi seçenekleri). */
    val provinces: Flow<List<String>>

    /** Önbellekteki toplam (gösterilebilir) deprem sayısı. */
    val cachedCount: Flow<Int>

    /** AFAD'dan en son başarıyla veri alınan an (epoch milisaniye); hiç alınmadıysa `null`. */
    val lastUpdatedMillis: Flow<Long?>

    /** Önbellekte [sinceMillis] anından sonraki tüm (M2+) depremler, tek seferlik okuma (bildirim kontrolü). */
    suspend fun recentEarthquakes(sinceMillis: Long): List<Earthquake>

    /**
     * AFAD'dan güncel veriyi çekip önbelleğe yazar. Geçici ağ hatalarında birkaç kez yeniden dener;
     * aynı anda gelen çağrılar sırayla çalışır ve bekleyen çağrı, bu sırada biten bir yenileme
     * varsa yeniden istek atmaz. Sonunda da başarısız olursa ağ hatasında `IOException`,
     * beklenmeyen yanıtta başka bir istisna fırlatır.
     */
    suspend fun refresh()

    /** Geliştirici araçları (07): bildirim denemesi için sahte deprem yazar (`eventId` "test-" ile başlar). */
    suspend fun insertTestEarthquake(earthquake: Earthquake)

    /** Geliştirici araçları (07): sahte depremleri siler. */
    suspend fun deleteTestEarthquakes()
}

class DefaultEarthquakeRepository(
    private val api: AfadApi,
    private val dao: EarthquakeDao,
    private val syncPreferences: SyncPreferences,
    private val clock: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : EarthquakeRepository {

    private val minMagnitude = EarthquakeSyncPolicy.MIN_MAGNITUDE

    override fun observeEarthquakes(query: EarthquakeQuery): Flow<List<Earthquake>> =
        dao.observeFiltered(
            sinceMillis = query.sinceMillis,
            // Filtre ne olursa olsun taban büyüklüğün altı gösterilmez.
            minMagnitude = maxOf(query.minMagnitude, minMagnitude),
            province = query.province,
        ).map { list ->
            val area = query.area
            if (area == null) {
                list.map { it.toModel() }
            } else {
                // Önbellek ~8 günlük M2+ veridir; uzaklık süzmesi bellekte yapılır (önce kutu, sonra Haversine).
                val bounds = Distance.boundsAround(area.latitude, area.longitude, area.radiusKm)
                list.filter { entity ->
                    bounds.contains(entity.latitude, entity.longitude) &&
                        Distance.km(area.latitude, area.longitude, entity.latitude, entity.longitude) <= area.radiusKm
                }.map { it.toModel() }
            }
        }

    override fun observeEarthquake(eventId: String): Flow<Earthquake?> =
        dao.observeById(eventId).map { entity -> entity?.takeIf { it.magnitude >= minMagnitude }?.toModel() }

    override fun observeNearby(
        center: Earthquake,
        radiusKm: Double,
        windowMillis: Long,
    ): Flow<List<NearbyEarthquake>> {
        val bounds = Distance.boundsAround(center.latitude, center.longitude, radiusKm)
        return dao.observeInArea(
            minLatitude = bounds.minLatitude,
            maxLatitude = bounds.maxLatitude,
            minLongitude = bounds.minLongitude,
            maxLongitude = bounds.maxLongitude,
            fromMillis = center.timeMillis - windowMillis,
            toMillis = center.timeMillis + windowMillis,
            minMagnitude = minMagnitude,
            excludeEventId = center.eventId,
        ).map { candidates ->
            candidates.mapNotNull { entity ->
                val distanceKm = Distance.km(center.latitude, center.longitude, entity.latitude, entity.longitude)
                if (distanceKm <= radiusKm) NearbyEarthquake(entity.toModel(), distanceKm) else null
            }
        }
    }

    override val provinces: Flow<List<String>> =
        dao.observeProvinces(minMagnitude).map { list ->
            // "Çanakkale", "İzmir", "Şanlıurfa" gibi adlar doğru yere sıralansın.
            list.sortedWith(Collator.getInstance(TURKISH))
        }

    override val cachedCount: Flow<Int> = dao.observeCount(minMagnitude)

    override val lastUpdatedMillis: Flow<Long?> = syncPreferences.lastEarthquakeRefreshMillis

    override suspend fun recentEarthquakes(sinceMillis: Long): List<Earthquake> =
        observeEarthquakes(EarthquakeQuery(sinceMillis = sinceMillis, minMagnitude = minMagnitude, province = null)).first()

    private val refreshMutex = Mutex()

    /** Son başarılı yenilemenin bittiği an (bu süreç içinde); bekleyen çağrıların tekrar istek atmaması için. */
    @Volatile
    private var lastSuccessMillis = 0L

    override suspend fun refresh() = withContext(ioDispatcher) {
        val requestedAt = clock()
        refreshMutex.withLock {
            if (lastSuccessMillis >= requestedAt) return@withLock
            var attempt = 0
            while (true) {
                try {
                    fetchAndStore()
                    lastSuccessMillis = clock()
                    break
                } catch (e: IOException) {
                    // Telefon uykudan yeni çıkmışken ağ birkaç saniye hazır olmayabilir; AFAD da bazen geç yanıt verir.
                    if (attempt >= RETRY_DELAYS_MILLIS.size) throw e
                    delay(RETRY_DELAYS_MILLIS[attempt])
                    attempt++
                }
            }
        }
    }

    override suspend fun insertTestEarthquake(earthquake: Earthquake) = withContext(ioDispatcher) {
        require(earthquake.eventId.startsWith(TEST_EVENT_PREFIX))
        dao.upsertAll(
            listOf(
                EarthquakeEntity(
                    eventId = earthquake.eventId,
                    dateUtc = earthquake.timeMillis,
                    latitude = earthquake.latitude,
                    longitude = earthquake.longitude,
                    depthKm = earthquake.depthKm,
                    magnitude = earthquake.magnitude,
                    magnitudeType = earthquake.magnitudeType,
                    location = earthquake.location,
                    province = earthquake.province,
                    district = earthquake.district,
                ),
            ),
        )
    }

    override suspend fun deleteTestEarthquakes() = withContext(ioDispatcher) { dao.deleteTestEarthquakes() }

    private suspend fun fetchAndStore() {
        val now = clock()
        val syncState = syncPreferences.earthquakeSyncState()
        val events = api.getEvents(
            start = AfadDateTime.formatUtc(
                EarthquakeSyncPolicy.windowStart(now, syncState.lastRefreshMillis, syncState.cacheVersion),
            ),
            end = AfadDateTime.formatUtc(now + EarthquakeSyncPolicy.END_MARGIN_MILLIS),
            minMagnitude = minMagnitude,
        )
        dao.upsertAndPrune(
            earthquakes = events.mapNotNull { it.toEntityOrNull() },
            cutoffMillis = now - EarthquakeSyncPolicy.RETENTION_MILLIS,
            minMagnitude = minMagnitude,
        )
        syncPreferences.setEarthquakeRefreshed(now, EarthquakeSyncPolicy.CACHE_VERSION)
    }

    companion object {
        /** Sahte (deneme) depremlerin kimlik öneki. */
        const val TEST_EVENT_PREFIX = "test-"

        /** Geçici ağ hatasında yeniden deneme beklemeleri: 2 sn, sonra 5 sn (toplam 3 deneme). */
        private val RETRY_DELAYS_MILLIS = listOf(2_000L, 5_000L)

        private val TURKISH: Locale = Locale.forLanguageTag("tr")
    }
}
