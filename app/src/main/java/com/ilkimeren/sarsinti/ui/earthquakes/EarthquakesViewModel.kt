package com.ilkimeren.sarsinti.ui.earthquakes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.EarthquakeFilter
import com.ilkimeren.sarsinti.data.model.MagnitudeFilter
import com.ilkimeren.sarsinti.data.model.TimeRange
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class EarthquakesViewModel(
    private val repository: EarthquakeRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private data class RefreshStatus(
        val isRefreshing: Boolean = false,
        val error: RefreshError? = null,
    )

    private data class CacheInfo(
        val provinces: List<String>,
        val count: Int,
        val lastUpdatedMillis: Long?,
    )

    private val refreshStatus = MutableStateFlow(RefreshStatus())

    /** Seçili filtreler; ekran döndürülünce korunur, uygulama yeniden açılınca varsayılana döner. */
    private val filter = MutableStateFlow(EarthquakeFilter())

    /**
     * Dakikada bir şimdiki zaman: "x dk önce" metinleri güncel kalır ve "son 24 saat" gibi
     * aralıklar ekran açıkken de kayar.
     */
    private val nowMillis: StateFlow<Long> = flow {
        while (true) {
            emit(clock())
            delay(TICK_INTERVAL_MILLIS)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), clock())

    /** Filtreleme Room sorgusuyla yapılır; filtre veya zaman değişince sorgu yenilenir. */
    private val filteredEarthquakes = combine(filter, nowMillis) { selected, now -> selected.toQuery(now) }
        .distinctUntilChanged()
        .flatMapLatest { query -> repository.observeEarthquakes(query) }

    private val cacheInfo = combine(
        repository.provinces,
        repository.cachedCount,
        repository.lastUpdatedMillis,
    ) { provinces, count, lastUpdated -> CacheInfo(provinces, count, lastUpdated) }

    val uiState: StateFlow<EarthquakesUiState> = combine(
        filteredEarthquakes,
        filter,
        cacheInfo,
        refreshStatus,
        nowMillis,
    ) { earthquakes, selectedFilter, cache, status, now ->
        EarthquakesUiState(
            earthquakes = earthquakes,
            filter = selectedFilter,
            provinces = cache.provinces,
            hasCachedData = cache.count > 0,
            isCacheLoaded = true,
            isRefreshing = status.isRefreshing,
            lastUpdatedMillis = cache.lastUpdatedMillis,
            refreshError = status.error,
            nowMillis = now,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EarthquakesUiState(isRefreshing = true, nowMillis = clock()),
    )

    /** Süren yenileme; aynı anda ikinci bir istek atılmaz. */
    private var refreshJob: Job? = null

    init {
        // Ekran ilk açıldığında güncel veri istenir; önbellekteki veri bu sırada gösterilir.
        refresh()
    }

    fun setTimeRange(timeRange: TimeRange) = filter.update { it.copy(timeRange = timeRange) }

    fun setMagnitudeFilter(magnitude: MagnitudeFilter) = filter.update { it.copy(magnitude = magnitude) }

    /** `null`: tüm iller. */
    fun setProvince(province: String?) = filter.update { it.copy(province = province) }

    fun resetFilters() {
        filter.value = EarthquakeFilter()
    }

    /** Pull-to-refresh ve "Tekrar dene" butonu. */
    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            refreshStatus.update { it.copy(isRefreshing = true) }
            val error = try {
                repository.refresh()
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                RefreshError.NETWORK
            } catch (e: Exception) {
                RefreshError.SERVER
            }
            refreshStatus.value = RefreshStatus(isRefreshing = false, error = error)
        }
    }

    companion object {
        private const val TICK_INTERVAL_MILLIS = 60_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                EarthquakesViewModel(sarsintiApplication().container.earthquakeRepository)
            }
        }
    }
}
