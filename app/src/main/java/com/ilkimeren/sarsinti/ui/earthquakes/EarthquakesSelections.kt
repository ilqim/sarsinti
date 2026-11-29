package com.ilkimeren.sarsinti.ui.earthquakes

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.ilkimeren.sarsinti.SarsintiApplication
import com.ilkimeren.sarsinti.data.model.EarthquakeFilter
import com.ilkimeren.sarsinti.data.model.TimeRange
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Depremler sekmesindeki seçimler (17f, kullanıcı kararı "B"): sekmeler arası geçişte ekranlar ve
 * kaydırma konumu hatırlanmaz (her sekme ilk ekranından, en üstten açılır), ama bu seçimler uygulama
 * açık kaldıkça korunur. Uygulama yeniden açılınca varsayılana döner (bellekte tutulur).
 */
class EarthquakesSelections {
    /** Liste filtreleri (03, 06). */
    val filter = MutableStateFlow(EarthquakeFilter())

    /** "Liste | Harita" (12.5). */
    val view = MutableStateFlow(EarthquakesView.LIST)

    /** Haritadaki "24 saat / 7 gün" (04). */
    val mapTimeRange = MutableStateFlow(TimeRange.LAST_7_DAYS)

    /** Haritadaki toplanma alanları katmanı (15). */
    val showAssemblyAreas = MutableStateFlow(false)
}

/** Composable içinden uygulama genelindeki seçimlere erişim. */
@Composable
fun earthquakesSelections(): EarthquakesSelections =
    (LocalContext.current.applicationContext as SarsintiApplication).container.earthquakesSelections
