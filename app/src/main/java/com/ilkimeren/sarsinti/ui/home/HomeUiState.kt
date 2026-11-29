package com.ilkimeren.sarsinti.ui.home

import com.ilkimeren.sarsinti.data.model.CircleBoard
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.NearbyAssemblyArea
import com.ilkimeren.sarsinti.data.repository.KitStatus
import com.ilkimeren.sarsinti.util.DaySummary

/** Ana Sayfa'nın deprem kartları (16). */
data class HomeEarthquakes(
    /** Önbellek okundu mu? Okunana kadar kartlar gösterilmez. */
    val isLoaded: Boolean = false,
    /** En yeni deprem; önbellek boşsa `null`. */
    val latest: Earthquake? = null,
    /** En yeni depremin Konumum'a uzaklığı; Konumum yoksa `null`. */
    val latestDistanceKm: Double? = null,
    val lastDay: DaySummary? = null,
    val lastUpdatedMillis: Long? = null,
    val nowMillis: Long = 0L,
)

data class HomeUiState(
    val isLoaded: Boolean = false,
    val earthquakes: HomeEarthquakes = HomeEarthquakes(),
    /** Afet Çantam kartı (09); hane bilgileri girilmediyse `null`. */
    val kit: KitStatus? = null,
    /** Aile Çemberi kartı (12): `false` iken (yükleniyor / sunucuya ulaşılamadı) kart gösterilmez. */
    val circleKnown: Boolean = false,
    /** Deprem panosu (12d); çemberde değilse `null`. */
    val circleBoard: CircleBoard? = null,
    /** Konumum'a en yakın toplanma alanı (15), cihazdaki veriden; 10 km içinde yoksa `null`. */
    val nearestAssembly: NearbyAssemblyArea? = null,
) {
    /** Açık yardım isteği varsa Aile Çemberi kartı en üste çıkar. */
    val hasOpenHelp: Boolean get() = circleBoard?.openHelps?.isNotEmpty() == true
}
