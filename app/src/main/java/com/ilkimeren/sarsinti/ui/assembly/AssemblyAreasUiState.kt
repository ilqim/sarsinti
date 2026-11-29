package com.ilkimeren.sarsinti.ui.assembly

import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.NearbyAssemblyArea

/** Arama merkezi: kayıtlı Konumum ya da cihazın o anki konumu (15). */
enum class AssemblySource { HOME, CURRENT }

sealed interface AssemblyListState {
    data object Loading : AssemblyListState

    /** Konumum belirlenmemiş. */
    data object NoHome : AssemblyListState

    /** Şu anki konum için izin yok. */
    data object NeedsPermission : AssemblyListState

    /** Cihazın konum servisi kapalı. */
    data object LocationOff : AssemblyListState

    /** Konum alınamadı (zaman aşımı vb.). */
    data object LocationUnavailable : AssemblyListState

    /** @property expanded 3 km'de alan yoktu, 10 km'dekiler gösteriliyor. */
    data class Found(
        val areas: List<NearbyAssemblyArea>,
        val radiusMeters: Int,
        val expanded: Boolean,
    ) : AssemblyListState

    /** Cihazdaki veride bu yarıçapta alan yok. */
    data class Empty(val radiusMeters: Int) : AssemblyListState
}

data class AssemblyAreasUiState(
    val source: AssemblySource = AssemblySource.HOME,
    val homeLocation: HomeLocation? = null,
    val list: AssemblyListState = AssemblyListState.Loading,
    /** Liste gösterilirken Overpass'tan arka planda tazeleniyor (15b). */
    val updating: Boolean = false,
)
