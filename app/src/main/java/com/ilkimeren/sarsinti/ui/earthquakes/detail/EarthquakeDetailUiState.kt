package com.ilkimeren.sarsinti.ui.earthquakes.detail

import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.NearbyEarthquake

/** Deprem detay ekranının durumu. */
data class EarthquakeDetailUiState(
    val isLoading: Boolean = true,
    /** `null` ve yükleme bittiyse deprem önbellekte yok (ör. saklama süresini geçip silindi). */
    val earthquake: Earthquake? = null,
    /** Aynı bölgedeki diğer depremler, en yenisi önce. */
    val nearby: List<NearbyEarthquake> = emptyList(),
    /** "x dk önce" metinleri için şimdiki zaman; dakikada bir güncellenir. */
    val nowMillis: Long = 0L,
    /** Konumum'a uzaklık; Konumum seçilmemişse `null`. */
    val distanceFromHomeKm: Double? = null,
) {
    val isNotFound: Boolean
        get() = !isLoading && earthquake == null
}
