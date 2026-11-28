package com.ilkimeren.sarsinti.ui.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.EarthquakeQuery
import com.ilkimeren.sarsinti.data.model.StatisticsPeriod
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import com.ilkimeren.sarsinti.util.StatisticsCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** İstatistikler önbellekteki veriden (son 8 gün, M2+) cihazda hesaplanır; ağa çıkılmaz. */
@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModel(
    private val repository: EarthquakeRepository,
    settingsRepository: SettingsRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val period = MutableStateFlow(StatisticsPeriod.LAST_7_DAYS)

    /** Gece yarısı geçince günler kaysın diye dakikada bir şimdiki zaman. */
    private val nowMillis: StateFlow<Long> = flow {
        while (true) {
            emit(clock())
            delay(TICK_INTERVAL_MILLIS)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), clock())

    private val earthquakes = combine(period, nowMillis) { selected, now ->
        EarthquakeQuery(
            sinceMillis = StatisticsCalculator.periodStartMillis(now, selected),
            minMagnitude = EarthquakeSyncPolicy.MIN_MAGNITUDE,
            province = null,
        )
    }
        .distinctUntilChanged()
        .flatMapLatest { query -> repository.observeEarthquakes(query) }

    private val homeLocation = settingsRepository.settings.map { it.homeLocation }.distinctUntilChanged()

    val uiState: StateFlow<StatisticsUiState> = combine(
        period,
        earthquakes,
        nowMillis,
        homeLocation,
    ) { selected, list, now, home ->
        StatisticsUiState(
            period = selected,
            statistics = StatisticsCalculator.calculate(list, now, selected, home = home),
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatisticsUiState(),
        )

    fun setPeriod(selected: StatisticsPeriod) {
        period.value = selected
    }

    companion object {
        private const val TICK_INTERVAL_MILLIS = 60_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                StatisticsViewModel(container.earthquakeRepository, container.settingsRepository)
            }
        }
    }
}
