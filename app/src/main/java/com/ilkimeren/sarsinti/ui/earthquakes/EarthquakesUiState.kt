package com.ilkimeren.sarsinti.ui.earthquakes

import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.EarthquakeFilter
import com.ilkimeren.sarsinti.data.model.HomeLocation

/** Depremler listesi ekranının tüm durumu. */
data class EarthquakesUiState(
    /** Seçili filtreye uyan depremler, en yenisi önce. */
    val earthquakes: List<Earthquake> = emptyList(),
    val filter: EarthquakeFilter = EarthquakeFilter(),
    /** İl filtresi seçenekleri (önbellekte deprem bulunan iller). */
    val provinces: List<String> = emptyList(),
    /** Önbellekte filtreden bağımsız en az bir deprem var mı? */
    val hasCachedData: Boolean = false,
    /** Önbellek (Room) ilk kez okundu mu? Okunana kadar ekran "yükleniyor" gösterir. */
    val isCacheLoaded: Boolean = false,
    val isRefreshing: Boolean = false,
    val lastUpdatedMillis: Long? = null,
    /** Son yenileme başarısız olduysa nedeni; başarılı yenilemede temizlenir. */
    val refreshError: RefreshError? = null,
    /**
     * Hata kırmızı uyarı olarak gösterilsin mi (17): veri 10 dakikadan yeniyse tek bir başarısız
     * yenileme gösterilmez (`EarthquakeSyncPolicy.shouldShowRefreshError`).
     */
    val showRefreshError: Boolean = refreshError != null,
    /** "x dk önce" metinleri için şimdiki zaman; dakikada bir güncellenir. */
    val nowMillis: Long = 0L,
    /** Konumum; varsa kartlarda uzaklık gösterilir ve uzaklık filtresi açılır. */
    val homeLocation: HomeLocation? = null,
) {
    /** Uzaklık filtresi yalnızca Konumum varken uygulanır; ekrandaki kutular ve rozet buna bakar. */
    val appliedFilter: EarthquakeFilter
        get() = if (homeLocation == null) filter.copy(maxDistanceKm = null) else filter

    /** Gösterilecek hiçbir veri yokken ilk yükleme sürüyor: tam ekran yükleniyor göstergesi. */
    val isInitialLoading: Boolean
        get() = !isCacheLoaded || (!hasCachedData && lastUpdatedMillis == null && isRefreshing)

    /** Liste gösteriliyor mu? Önbellekte hiç veri yokken filtrelerin anlamı yok; düğme ve kutular gizlenir. */
    val showsList: Boolean
        get() = !isInitialLoading && hasCachedData
}

enum class RefreshError {
    /** İnternet yok ya da AFAD'a ulaşılamadı. */
    NETWORK,

    /** AFAD'dan beklenmeyen bir yanıt geldi. */
    SERVER,
}
