package com.ilkimeren.sarsinti.data.repository

import android.util.Log
import com.ilkimeren.sarsinti.data.local.AssemblyAreaAssets
import com.ilkimeren.sarsinti.data.local.AssemblyAreaDao
import com.ilkimeren.sarsinti.data.local.AssemblyAreaEntity
import com.ilkimeren.sarsinti.data.local.AssemblyQueryEntity
import com.ilkimeren.sarsinti.data.model.AssemblyArea
import com.ilkimeren.sarsinti.data.remote.OverpassApi
import com.ilkimeren.sarsinti.data.remote.toAssemblyArea
import com.ilkimeren.sarsinti.util.AssemblyAreaPolicy
import com.ilkimeren.sarsinti.util.AssemblySearch
import com.ilkimeren.sarsinti.util.Distance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/**
 * Toplanma alanları (bağlam 3.10, 15).
 *
 * Arama **cihazdaki veriyle** yapılır: uygulamayla gelen liste ([AssemblyAreaAssets]) + Overpass
 * önbelleği (Room). İnternet gerekmez. Overpass ([refreshAround]) yalnızca listeyi tazeler; hata
 * olursa sessizce geçilir (15b: ana Overpass sunucusu yoğunlukta 406/429 döndürüyor).
 */
interface AssemblyAreaRepository {
    /** En yakın alanlar: önce 3 km, yoksa 10 km. İnternete çıkmaz. */
    suspend fun nearest(latitude: Double, longitude: Double): AssemblySearch

    /**
     * Bölgeyi Overpass'tan tazeler (10 km; aynı bölge 7 günde bir, [force] ile hemen).
     * @return Yeni veri indirildiyse `true`; sorgu gerekmediyse ya da sunuculara ulaşılamadıysa `false`.
     */
    suspend fun refreshAround(latitude: Double, longitude: Double, force: Boolean = false): Boolean

    /** Harita katmanı ve Ana Sayfa: uygulamayla gelenler + önbellek. */
    val allAreas: Flow<List<AssemblyArea>>
}

/**
 * @param apis Sırayla denenen Overpass sunucuları; ilki yanıt vermezse (406, 429, 504, bağlantı)
 * bir sonrakine geçilir. Aynı sunucu tekrar tekrar zorlanmaz (sık hata alan istemci engelleniyor).
 */
class DefaultAssemblyAreaRepository(
    private val apis: List<OverpassApi>,
    private val dao: AssemblyAreaDao,
    private val assets: AssemblyAreaAssets,
    private val clock: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AssemblyAreaRepository {

    /** Son başarısız deneme; sunucuları sık hatayla zorlamamak için bir süre beklenir (bellekte). */
    @Volatile
    private var lastFailureAt: Long? = null

    // Önbellek önce: aynı alan iki kaynakta varsa daha yeni olan (Overpass) kullanılır.
    override val allAreas: Flow<List<AssemblyArea>> = combine(
        dao.observeAll(),
        flow { emit(assets.areas()) },
    ) { cached, bundled -> (cached.map { it.toModel() } + bundled).distinctBy { it.osmKey } }

    override suspend fun nearest(latitude: Double, longitude: Double): AssemblySearch =
        withContext(ioDispatcher) {
            val radiusKm = AssemblyAreaPolicy.SEARCH_RADII_METERS.last() / 1000.0
            val box = Distance.boundsAround(latitude, longitude, radiusKm)
            val cached = dao.inBox(box.minLatitude, box.maxLatitude, box.minLongitude, box.maxLongitude)
                .map { it.toModel() }
            AssemblyAreaPolicy.search(cached + assets.areas(), latitude, longitude)
        }

    override suspend fun refreshAround(latitude: Double, longitude: Double, force: Boolean): Boolean =
        withContext(ioDispatcher) {
            val radius = AssemblyAreaPolicy.FETCH_RADIUS_METERS
            val key = AssemblyAreaPolicy.cacheKey(latitude, longitude, radius)
            val last = dao.findQuery(key)
            if (!force && last != null && AssemblyAreaPolicy.isFresh(last.fetchedAt, clock())) return@withContext false
            val failedAt = lastFailureAt
            if (failedAt != null && clock() - failedAt < RETRY_AFTER_FAILURE_MILLIS) return@withContext false
            val query = AssemblyAreaPolicy.query(latitude, longitude, radius)
            for ((index, api) in apis.withIndex()) {
                try {
                    val areas = api.query(query).elements.mapNotNull { it.toAssemblyArea() }
                    save(areas, key)
                    lastFailureAt = null
                    return@withContext true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Overpass sunucusu ${index + 1} yanıt vermedi", e)
                }
            }
            lastFailureAt = clock()
            false
        }

    private suspend fun save(areas: List<AssemblyArea>, key: String) {
        val now = clock()
        dao.upsertAreas(areas.map { AssemblyAreaEntity(it.osmKey, it.name, it.latitude, it.longitude, now) })
        dao.upsertQuery(AssemblyQueryEntity(key, now))
        // Çok eski kayıtlar silinir (30 gün); uygulamayla gelen liste yerinde kalır.
        dao.deleteOlderThan(now - PRUNE_MILLIS)
        dao.deleteQueriesOlderThan(now - PRUNE_MILLIS)
    }

    private companion object {
        const val TAG = "AssemblyAreaRepository"
        const val PRUNE_MILLIS = 30L * 24 * 60 * 60 * 1000
        const val RETRY_AFTER_FAILURE_MILLIS = 60L * 60 * 1000
    }
}
