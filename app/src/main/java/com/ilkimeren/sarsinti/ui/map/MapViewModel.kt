package com.ilkimeren.sarsinti.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.EarthquakeFilter
import com.ilkimeren.sarsinti.data.model.TimeRange
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModel(
    private val repository: EarthquakeRepository,
    settingsRepository: SettingsRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val timeRange = MutableStateFlow(TimeRange.LAST_7_DAYS)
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

    val uiState: StateFlow<MapUiState> = combine(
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
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MapUiState(nowMillis = clock()),
    )

    /**
     * Haritanın son konumu. Detaya gidip dönünce harita yeniden oluşturulduğu için burada saklanır.
     * Ekranı yeniden çizdirmesi gerekmediğinden [uiState]'in parçası değildir.
     */
    var camera: MapCamera = MapCamera.TURKEY
        private set

    init {
        // Harita listeden önce açılmış olabilir; önbellek sessizce güncellenir. Hata olursa
        // önbellekteki veri gösterilmeye devam eder ("Son güncelleme" ve hata mesajı listede).
        viewModelScope.launch {
            try {
                repository.refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Sessizce yok sayılır.
            }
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

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                MapViewModel(container.earthquakeRepository, container.settingsRepository)
            }
        }
    }
}
