package com.ilkimeren.sarsinti.ui.assembly

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.Coordinates
import com.ilkimeren.sarsinti.data.repository.AssemblyAreaRepository
import com.ilkimeren.sarsinti.data.repository.LocationRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import com.ilkimeren.sarsinti.util.AssemblyAreaPolicy
import com.ilkimeren.sarsinti.util.AssemblySearch
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Toplanma Alanları (15): varsayılan arama merkezi Konumum; istenirse cihazın o anki konumu.
 * Liste cihazdaki veriden hemen gösterilir, sonra Overpass'tan arka planda tazelenir (15b).
 * O anki konum yalnızca bu ekranda ve tek seferlik alınır; yalnızca Overpass sorgusunda kullanılır,
 * Firebase'e yazılmaz.
 */
class AssemblyAreasViewModel(
    private val assemblyRepository: AssemblyAreaRepository,
    private val locationRepository: LocationRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssemblyAreasUiState())
    val uiState: StateFlow<AssemblyAreasUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.map { it.homeLocation }.distinctUntilChanged().collect { home ->
                _uiState.update { it.copy(homeLocation = home) }
                if (_uiState.value.source == AssemblySource.HOME) search()
            }
        }
    }

    fun setSource(source: AssemblySource) {
        if (source == _uiState.value.source) return
        _uiState.update { it.copy(source = source) }
        search()
    }

    /** Tekrar dene / izin verildi / konum açıldı. */
    fun retry() = search()

    private fun search() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(list = AssemblyListState.Loading, updating = false) }
            val center = when (val result = searchCenter()) {
                is SearchCenter.At -> result.coordinates
                is SearchCenter.Unavailable -> {
                    _uiState.update { it.copy(list = result.reason) }
                    return@launch
                }
            }
            _uiState.update { it.copy(list = find(center), updating = true) }
            // Arka planda tazele; yeni veri geldiyse listeyi yeniden kur. Hata olursa liste kalır.
            val updated = assemblyRepository.refreshAround(center.latitude, center.longitude)
            _uiState.update {
                if (updated) it.copy(list = find(center), updating = false) else it.copy(updating = false)
            }
        }
    }

    private sealed interface SearchCenter {
        data class At(val coordinates: Coordinates) : SearchCenter
        data class Unavailable(val reason: AssemblyListState) : SearchCenter
    }

    private suspend fun searchCenter(): SearchCenter {
        val state = _uiState.value
        val coordinates = when (state.source) {
            AssemblySource.HOME -> state.homeLocation?.let { Coordinates(it.latitude, it.longitude) }
                ?: return SearchCenter.Unavailable(AssemblyListState.NoHome)
            AssemblySource.CURRENT -> when {
                !locationRepository.hasLocationPermission() ->
                    return SearchCenter.Unavailable(AssemblyListState.NeedsPermission)
                !locationRepository.isLocationEnabled() ->
                    return SearchCenter.Unavailable(AssemblyListState.LocationOff)
                else -> locationRepository.currentCoordinates()
                    ?: return SearchCenter.Unavailable(AssemblyListState.LocationUnavailable)
            }
        }
        return SearchCenter.At(coordinates)
    }

    private suspend fun find(center: Coordinates): AssemblyListState =
        assemblyRepository.nearest(center.latitude, center.longitude).toListState()

    private fun AssemblySearch.toListState(): AssemblyListState =
        if (areas.isEmpty()) {
            AssemblyListState.Empty(radiusMeters)
        } else {
            AssemblyListState.Found(
                areas = areas,
                radiusMeters = radiusMeters,
                expanded = radiusMeters > AssemblyAreaPolicy.SEARCH_RADII_METERS.first(),
            )
        }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                AssemblyAreasViewModel(
                    container.assemblyAreaRepository,
                    container.locationRepository,
                    container.settingsRepository,
                )
            }
        }
    }
}
