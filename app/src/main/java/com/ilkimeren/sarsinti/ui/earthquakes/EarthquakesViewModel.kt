package com.ilkimeren.sarsinti.ui.earthquakes

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.EarthquakeFilter
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.MagnitudeFilter
import com.ilkimeren.sarsinti.data.model.TimeRange
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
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
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class EarthquakesViewModel(
    private val repository: EarthquakeRepository,
    settingsRepository: SettingsRepository,
    selections: EarthquakesSelections,
    isOnline: Flow<Boolean>,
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
        val homeLocation: HomeLocation?,
    )

    private val refreshStatus = MutableStateFlow(RefreshStatus())

    /**
     * Seçili filtreler; uygulama genelindeki seçimlerde tutulur (17f): sekmeler arası geçişte korunur,
     * uygulama yeniden açılınca varsayılana döner.
     */
    private val filter = selections.filter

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

    private val homeLocation = settingsRepository.settings.map { it.homeLocation }.distinctUntilChanged()

    /** Filtreleme Room sorgusuyla yapılır; filtre, zaman veya Konumum değişince sorgu yenilenir. */
    private val filteredEarthquakes = combine(filter, nowMillis, homeLocation) { selected, now, home ->
        selected.toQuery(now, home)
    }
        .distinctUntilChanged()
        .flatMapLatest { query -> repository.observeEarthquakes(query) }

    private val cacheInfo = combine(
        repository.provinces,
        repository.cachedCount,
        repository.lastUpdatedMillis,
        homeLocation,
    ) { provinces, count, lastUpdated, home -> CacheInfo(provinces, count, lastUpdated, home) }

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
            showRefreshError = status.error != null &&
                EarthquakeSyncPolicy.shouldShowRefreshError(cache.lastUpdatedMillis, now),
            nowMillis = now,
            homeLocation = cache.homeLocation,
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
        // 17i: bağlantı geri gelince, son deneme başarısızsa ya da takılı kaldıysa yeniden denenir.
        viewModelScope.launch {
            isOnline.drop(1).filter { it }.collect {
                val status = refreshStatus.value
                if (status.error != null || status.isRefreshing) refresh(restart = true)
            }
        }
    }

    fun setTimeRange(timeRange: TimeRange) = filter.update { it.copy(timeRange = timeRange) }

    fun setMagnitudeFilter(magnitude: MagnitudeFilter) = filter.update { it.copy(magnitude = magnitude) }

    /** `null`: tüm iller. */
    fun setProvince(province: String?) = filter.update { it.copy(province = province) }

    /** `null`: uzaklık sınırı yok. */
    fun setMaxDistance(km: Int?) = filter.update { it.copy(maxDistanceKm = km) }

    fun resetFilters() {
        filter.value = EarthquakeFilter()
    }

    /**
     * Ekran öne geldiğinde çağrılır: son yenileme [STALE_AFTER_MILLIS]'ten eskiyse (ya da son
     * deneme başarısızsa) yeniler. Telefon uykudan çıktıktan sonra eski hata mesajı takılı kalmaz.
     */
    fun refreshIfStale() {
        val state = uiState.value
        val last = state.lastUpdatedMillis
        if (state.refreshError != null || last == null || clock() - last >= STALE_AFTER_MILLIS) refresh()
    }

    /**
     * Pull-to-refresh ve "Tekrar dene" butonu.
     *
     * 17i: kullanıcı ya da geri gelen bağlantı yeniden denemek isterse ([restart]) süren (belki takılı
     * kalmış) istek iptal edilip yenisi başlatılır; aksi halde süren istek beklenir.
     */
    fun refresh(restart: Boolean = false) {
        if (refreshJob?.isActive == true) {
            if (!restart) return
            refreshJob?.cancel()
        }
        refreshJob = viewModelScope.launch {
            refreshStatus.update { it.copy(isRefreshing = true) }
            val startedAt = clock()
            Log.d(TAG, "Yenileme başladı (restart=$restart)")
            val error = try {
                repository.refresh()
                Log.d(TAG, "Yenileme bitti: ${clock() - startedAt} ms")
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Log.w(TAG, "AFAD'a ulaşılamadı", e)
                RefreshError.NETWORK
            } catch (e: Exception) {
                Log.w(TAG, "AFAD yanıtı işlenemedi", e)
                RefreshError.SERVER
            }
            refreshStatus.value = RefreshStatus(isRefreshing = false, error = error)
        }
    }

    companion object {
        private const val TAG = "EarthquakesViewModel"
        private const val TICK_INTERVAL_MILLIS = 60_000L
        private const val STALE_AFTER_MILLIS = 2 * 60_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                EarthquakesViewModel(
                    container.earthquakeRepository,
                    container.settingsRepository,
                    container.earthquakesSelections,
                    container.networkMonitor.isOnline,
                )
            }
        }
    }
}
