package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.AssemblyArea
import com.ilkimeren.sarsinti.data.model.NearbyAssemblyArea
import java.util.Locale

/** Arama sonucu: alanların bulunduğu yarıçap ve en yakından uzağa alanlar (boş olabilir). */
data class AssemblySearch(val radiusMeters: Int, val areas: List<NearbyAssemblyArea>)

/**
 * Toplanma alanı arama kuralları (bağlam 3.10, 15). Saf Kotlin, birim testli.
 * - Önce 3 km, alan yoksa 10 km (15 kararı).
 * - Arama cihazdaki veriyle yapılır (uygulamayla gelen liste + Overpass önbelleği).
 * - Overpass güncellemesi bölge başına 7 günde bir, 10 km için; bölge ~1 km'lik ızgaraya yuvarlanır.
 */
object AssemblyAreaPolicy {

    val SEARCH_RADII_METERS: List<Int> = listOf(3_000, 10_000)

    /** Overpass güncellemesi en geniş arama yarıçapıyla yapılır; tek sorgu iki yarıçapı da kapsar. */
    val FETCH_RADIUS_METERS: Int = SEARCH_RADII_METERS.last()

    const val CACHE_MILLIS: Long = 7L * 24 * 60 * 60 * 1000

    /** Listede en çok bu kadar alan gösterilir. */
    const val MAX_RESULTS = 30

    /** Overpass sorgusu: nokta (node) ya da alan (way/relation, merkeziyle). */
    fun query(latitude: Double, longitude: Double, radiusMeters: Int): String {
        val around = "around:$radiusMeters,${format(latitude)},${format(longitude)}"
        return "[out:json][timeout:25];(" +
            "node[\"emergency\"=\"assembly_point\"]($around);" +
            "way[\"emergency\"=\"assembly_point\"]($around);" +
            "relation[\"emergency\"=\"assembly_point\"]($around);" +
            ");out center tags;"
    }

    /** Önbellek anahtarı: merkez 0,01° (~1 km) ızgaraya yuvarlanır, yarıçap eklenir. */
    fun cacheKey(latitude: Double, longitude: Double, radiusMeters: Int): String =
        String.format(Locale.ROOT, "%.2f,%.2f,%d", latitude, longitude, radiusMeters)

    fun isFresh(fetchedAtMillis: Long, nowMillis: Long): Boolean = nowMillis - fetchedAtMillis <= CACHE_MILLIS

    /** OSM etiketlerinden gösterilecek ad: önce Türkçe ad, sonra ad. */
    fun displayName(tags: Map<String, String>): String? =
        listOf("name:tr", "name", "official_name").firstNotNullOfOrNull { key -> tags[key]?.trim()?.takeIf { it.isNotEmpty() } }

    /** [radiusKm] içindeki alanlar, en yakın önce, en çok [MAX_RESULTS]. Aynı alan iki kez gelmez. */
    fun nearest(areas: List<AssemblyArea>, latitude: Double, longitude: Double, radiusKm: Double): List<NearbyAssemblyArea> =
        areas.distinctBy { it.osmKey }
            .map { NearbyAssemblyArea(it, Distance.km(latitude, longitude, it.latitude, it.longitude)) }
            .filter { it.distanceKm <= radiusKm }
            .sortedBy { it.distanceKm }
            .take(MAX_RESULTS)

    /**
     * Önce 3 km; boşsa 10 km. Aynı alan listede iki kez varsa (önbellek + uygulamayla gelen) ilki
     * kullanılır, bu yüzden daha yeni kaynak listenin başına konmalıdır.
     */
    fun search(areas: List<AssemblyArea>, latitude: Double, longitude: Double): AssemblySearch {
        for (radius in SEARCH_RADII_METERS) {
            val found = nearest(areas, latitude, longitude, radius / 1000.0)
            if (found.isNotEmpty()) return AssemblySearch(radius, found)
        }
        return AssemblySearch(SEARCH_RADII_METERS.last(), emptyList())
    }

    /** Harita uygulaması için `geo:` adresi; ad etiket olarak gösterilir. */
    fun geoUri(latitude: Double, longitude: Double, label: String): String {
        val lat = format(latitude)
        val lon = format(longitude)
        return "geo:$lat,$lon?q=$lat,$lon(${encodeLabel(label)})"
    }

    /** Harita uygulaması yoksa tarayıcıda yol tarifi. */
    fun directionsUrl(latitude: Double, longitude: Double): String =
        "https://www.google.com/maps/dir/?api=1&destination=${format(latitude)},${format(longitude)}"

    /** 1 km altı mesafeler metre olarak gösterilir; 10 m'ye yuvarlanır (en az 10 m). */
    fun roundedMeters(distanceKm: Double): Int = maxOf(10, (Math.round(distanceKm * 100) * 10).toInt())

    /** Parantez etiket sözdizimini bozmasın diye çıkarılır; geri kalanı URI kodlanır. */
    private fun encodeLabel(label: String): String =
        java.net.URLEncoder.encode(label.replace(Regex("[()]"), " ").replace(Regex("\\s+"), " ").trim(), "UTF-8").replace("+", "%20")

    private fun format(value: Double): String = String.format(Locale.ROOT, "%.5f", value)
}
