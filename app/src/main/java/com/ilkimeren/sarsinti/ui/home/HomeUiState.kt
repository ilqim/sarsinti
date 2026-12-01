package com.ilkimeren.sarsinti.ui.home

import com.ilkimeren.sarsinti.data.model.CircleBoard
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.NearbyAssemblyArea
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.data.repository.KitStatus
import com.ilkimeren.sarsinti.util.DaySummary
import com.ilkimeren.sarsinti.util.EarthquakeAlert

/**
 * Ana Sayfa'nın en üstündeki kişisel durum kartı (17): bildirim kuralına göre yakında deprem var mı.
 * Metinlerde "kural" sözcüğü geçmez (kullanıcı kararı).
 */
data class PersonalStatus(
    val rule: NotificationRule,
    val hasHome: Boolean,
    val followedProvinceCount: Int,
    /** Kurala uyan son 7 günün en yeni depremi; yoksa `null`. */
    val match: EarthquakeAlert?,
    /**
     * 17i: AFAD'dan hiç veri alınmadıysa (temiz kurulum + internet yok) `false`; o zaman "deprem olmadı"
     * yerine verinin henüz alınamadığı yazılır.
     */
    val hasData: Boolean = true,
) {
    /** Konumum da takip edilen il de yoksa kişisel durum hesaplanamaz. */
    val hasRule: Boolean get() = hasHome || followedProvinceCount > 0
}

/** Ana Sayfa'nın deprem kartları (16, 17). */
data class HomeEarthquakes(
    /** Önbellek okundu mu? Okunana kadar kartlar gösterilmez. */
    val isLoaded: Boolean = false,
    val status: PersonalStatus? = null,
    /** Türkiye'deki en yeni deprem; önbellek boşsa `null`. */
    val latest: Earthquake? = null,
    /** En yeni depremin Konumum'a uzaklığı; Konumum yoksa `null`. */
    val latestDistanceKm: Double? = null,
    val lastDay: DaySummary? = null,
    val lastUpdatedMillis: Long? = null,
    val nowMillis: Long = 0L,
)

data class HomeUiState(
    val isLoaded: Boolean = false,
    /** Başlıktaki konum hapı ("Çankaya, Ankara"); Konumum yoksa `null`. */
    val locationLabel: String? = null,
    val earthquakes: HomeEarthquakes = HomeEarthquakes(),
    /** Afet Çantası kartı (09); hane bilgileri girilmediyse `null`. */
    val kit: KitStatus? = null,
    /** Aile Çemberi (12): `false` iken (yükleniyor / sunucuya ulaşılamadı) satır gösterilmez. */
    val circleKnown: Boolean = false,
    /** Deprem panosu (12d); çemberde değilse `null`. */
    val circleBoard: CircleBoard? = null,
    /** Konumum'a en yakın toplanma alanı (15), cihazdaki veriden; 10 km içinde yoksa `null`. */
    val nearestAssembly: NearbyAssemblyArea? = null,
) {
    /** Açık yardım isteği varsa kırmızı Aile Çemberi kartı en üste çıkar. */
    val hasOpenHelp: Boolean get() = circleBoard?.openHelps?.isNotEmpty() == true
}
