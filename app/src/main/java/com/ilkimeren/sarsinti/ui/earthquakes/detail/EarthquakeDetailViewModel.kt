package com.ilkimeren.sarsinti.ui.earthquakes.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import com.ilkimeren.sarsinti.util.Distance
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Tek bir depremin detayı. Veri yalnızca önbellekten okunur; liste yenilendikçe (ör. AFAD
 * büyüklüğü revize ettiğinde) detay da kendiliğinden güncellenir.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EarthquakeDetailViewModel(
    eventId: String,
    repository: EarthquakeRepository,
    settingsRepository: SettingsRepository,
    clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val minuteTicker = flow {
        while (true) {
            emit(clock())
            delay(TICK_INTERVAL_MILLIS)
        }
    }

    private val content = repository.observeEarthquake(eventId)
        .distinctUntilChanged()
        .flatMapLatest { earthquake ->
            if (earthquake == null) {
                flowOf(EarthquakeDetailUiState(isLoading = false))
            } else {
                repository.observeNearby(earthquake, NEARBY_RADIUS_KM, NEARBY_WINDOW_MILLIS).map { nearby ->
                    EarthquakeDetailUiState(isLoading = false, earthquake = earthquake, nearby = nearby)
                }
            }
        }

    private val homeLocation = settingsRepository.settings.map { it.homeLocation }.distinctUntilChanged()

    val uiState: StateFlow<EarthquakeDetailUiState> = combine(content, minuteTicker, homeLocation) { state, now, home ->
        val earthquake = state.earthquake
        state.copy(
            nowMillis = now,
            distanceFromHomeKm = if (home != null && earthquake != null) {
                Distance.km(home.latitude, home.longitude, earthquake.latitude, earthquake.longitude)
            } else {
                null
            },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EarthquakeDetailUiState(nowMillis = clock()),
    )

    companion object {
        private const val TICK_INTERVAL_MILLIS = 60_000L
        private const val EVENT_ID_KEY = "eventId"

        /** "Aynı bölgedeki diğer depremler": merkez üssüne bu kadar km içindekiler (plan 03). */
        const val NEARBY_RADIUS_KM: Double = 50.0

        /** … ve deprem zamanından bu kadar gün önce/sonra olanlar. */
        const val NEARBY_WINDOW_DAYS: Int = 7
        private const val NEARBY_WINDOW_MILLIS: Long = NEARBY_WINDOW_DAYS * 24L * 60 * 60 * 1000

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                // Hem `EarthquakeDetailRoute` hem `MapEarthquakeDetailRoute` `eventId` taşır;
                // tür güvenli rota parametreleri SavedStateHandle'a alan adıyla yazılır.
                val eventId = checkNotNull(createSavedStateHandle().get<String>(EVENT_ID_KEY)) {
                    "Detay rotasında eventId yok"
                }
                val container = sarsintiApplication().container
                EarthquakeDetailViewModel(
                    eventId = eventId,
                    repository = container.earthquakeRepository,
                    settingsRepository = container.settingsRepository,
                )
            }
        }
    }
}
