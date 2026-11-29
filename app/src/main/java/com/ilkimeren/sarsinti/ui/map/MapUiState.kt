package com.ilkimeren.sarsinti.ui.map

import com.ilkimeren.sarsinti.data.model.AssemblyArea
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.TimeRange

/** Harita ekranının durumu. */
data class MapUiState(
    val timeRange: TimeRange = TimeRange.LAST_7_DAYS,
    /** Seçili zaman aralığındaki depremler (M2+). */
    val earthquakes: List<Earthquake> = emptyList(),
    /** İşaretçisine dokunulan deprem; bilgi kartında gösterilir. */
    val selected: Earthquake? = null,
    /** "x dk önce" metinleri için şimdiki zaman; dakikada bir güncellenir. */
    val nowMillis: Long = 0L,
    /** Konumum; haritada elmas işaretle gösterilir. */
    val homeLocation: HomeLocation? = null,
    /** Toplanma alanı katmanı açık mı (15); varsayılan kapalı. */
    val showAssemblyAreas: Boolean = false,
    /** Tüm toplanma alanları (uygulamayla gelen + önbellek); katman kapalıyken boş. */
    val assemblyAreas: List<AssemblyArea> = emptyList(),
)
