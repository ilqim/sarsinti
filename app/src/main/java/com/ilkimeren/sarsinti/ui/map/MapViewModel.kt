package com.ilkimeren.sarsinti.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.AssemblyArea
import com.ilkimeren.sarsinti.data.model.EarthquakeFilter
import com.ilkimeren.sarsinti.data.model.TimeRange
import com.ilkimeren.sarsinti.data.repository.AssemblyAreaRepository
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.earthquakes.EarthquakesSelections
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModel(
    private val repository: EarthquakeRepository,
    settingsRepository: SettingsRepository,
    private val assemblyRepository: AssemblyAreaRepository,
    private val selections: EarthquakesSelections,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    // 17f: zaman aralığı, katman ve harita konumu sekmeler arası geçişte korunur.
    private val timeRange = selections.mapTimeRange
    private val selectedEventId = MutableStateFlow<String?>(null)

    private val nowMillis: StateFlow<Long> = flow {
        while (true) {
            emit(clock())
            delay(TICK_INTERVAL_MILLIS)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), clock())

    /** Liste ekranıyla aynı önbellek sorgusu; haritada yalnızca zaman aralığı seçilir (tüm büyüklükler, tüm iller). */
    private val earthquakes = combine(timeRange, nowMillis) { range, now ->
        EarthquakeFilter(timeRange = range).toQuery(now)
    }
        .distinctUntilChanged()
        .flatMapLatest { query -> repository.observeEarthquakes(query) }

    private val homeLocation = settingsRepository.settings.map { it.homeLocation }.distinctUntilChanged()

    private val showAssemblyAreas = selections.showAssemblyAreas
    private val assemblyAreas = showAssemblyAreas.flatMapLatest { visible ->
        if (visible) assemblyRepository.allAreas else flowOf(emptyList<AssemblyArea>())
    }

    private val earthquakeState = combine(
        timeRange,
        earthquakes,
        selectedEventId,
        nowMillis,
        homeLocation,
    ) { range, list, selectedId, now, home ->
        MapUiState(
            timeRange = range,
            earthquakes = list,
            // Zaman aralığı daralınca seçili deprem dışarıda kalırsa kart kapanır.
            selected = selectedId?.let { id -> list.firstOrNull { it.eventId == id } },
            nowMillis = now,
            homeLocation = home,
        )
    }

    val uiState: StateFlow<MapUiState> = combine(
        earthquakeState,
        showAssemblyAreas,
        assemblyAreas,
    ) { state, visible, areas ->
        state.copy(showAssemblyAreas = visible, assemblyAreas = areas)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MapUiState(nowMillis = clock()),
    )

    /**
     * Haritanın son konumu. Detaya gidip dönünce harita yeniden oluşturulduğu için burada saklanır.
     * Ekranı yeniden çizdirmesi gerekmediğinden [uiState]'in parçası değildir.
     */
    /** Harita konumu yalnızca bu ekran açıkken korunur (17f, seçenek B: konum hatırlanmaz). */
    var camera: MapCamera = MapCamera.TURKEY
        private set

    /**
     * Ekran her öne geldiğinde çağrılır (ilk açılış dahil): son yenileme [STALE_AFTER_MILLIS]'ten
     * eskiyse önbellek sessizce güncellenir. Hata olursa önbellekteki veri gösterilmeye devam eder
     * ("Son güncelleme" ve hata mesajı listede).
     */
    fun refreshIfStale() {
        viewModelScope.launch {
            val last = repository.lastUpdatedMillis.first()
            if (last != null && clock() - last < STALE_AFTER_MILLIS) return@launch
            try {
                repository.refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Sessizce yok sayılır.
            }
        }
    }

    /**
     * Toplanma alanı katmanı (15). Uygulamayla gelen alanlar hemen çizilir; açılınca Konumum çevresi
     * arka planda Overpass'tan tazelenir (7 günde bir; hata olursa sessizce geçilir).
     */
    fun setAssemblyAreasVisible(visible: Boolean) {
        showAssemblyAreas.value = visible
        if (!visible) return
        viewModelScope.launch {
            val home = homeLocation.first() ?: return@launch
            assemblyRepository.refreshAround(home.latitude, home.longitude)
        }
    }

    fun setTimeRange(range: TimeRange) {
        timeRange.value = range
    }

    /** `null`: bilgi kartını kapat. */
    fun selectEarthquake(eventId: String?) {
        selectedEventId.value = eventId
    }

    fun onCameraChanged(camera: MapCamera) {
        this.camera = camera
    }

    companion object {
        private const val TICK_INTERVAL_MILLIS = 60_000L
        private const val STALE_AFTER_MILLIS = 2 * 60_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                MapViewModel(
                    container.earthquakeRepository,
                    container.settingsRepository,
                    container.assemblyAreaRepository,
                    container.earthquakesSelections,
                )
            }
        }
    }
}
