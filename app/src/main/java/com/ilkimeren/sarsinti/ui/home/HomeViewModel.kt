package com.ilkimeren.sarsinti.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.EarthquakeQuery
import com.ilkimeren.sarsinti.data.model.UserSettings
import com.ilkimeren.sarsinti.data.repository.AssemblyAreaRepository
import com.ilkimeren.sarsinti.data.repository.CircleRepository
import com.ilkimeren.sarsinti.data.repository.CircleState
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.data.repository.KitStatusProvider
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import com.ilkimeren.sarsinti.util.AssemblyAreaPolicy
import com.ilkimeren.sarsinti.util.CircleBoardBuilder
import com.ilkimeren.sarsinti.util.HomeSummaryCalculator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val earthquakeRepository: EarthquakeRepository,
    kitStatusProvider: KitStatusProvider,
    settingsRepository: SettingsRepository,
    circleRepository: CircleRepository,
    assemblyRepository: AssemblyAreaRepository,
    isOnline: Flow<Boolean>,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val homeLocation = settingsRepository.settings.map { it.homeLocation }.distinctUntilChanged()

    /** Kişisel durum için gereken ayarlar (kural, Konumum, takip edilen iller). */
    private val ruleSettings = settingsRepository.settings
        .map { UserSettings(homeLocation = it.homeLocation, notificationRule = it.notificationRule, followedProvinces = it.followedProvinces) }
        .distinctUntilChanged()

    /** "x dk önce" ve "son 24 saat" dakikada bir güncellenir. */
    private val ticker = flow {
        while (true) {
            emit(clock())
            delay(TICK_MILLIS)
        }
    }

    private val earthquakes = combine(
        earthquakeRepository.observeEarthquakes(EarthquakeQuery.ALL_CACHED),
        ruleSettings,
        earthquakeRepository.lastUpdatedMillis,
        ticker,
    ) { list, settings, lastUpdated, now ->
        val home = settings.homeLocation
        val latest = HomeSummaryCalculator.latest(list)
        // 17i: hiç veri alınmadıysa sayılar (0) ve "deprem olmadı" yanıltıcı olur.
        val hasData = lastUpdated != null || list.isNotEmpty()
        HomeEarthquakes(
            isLoaded = true,
            status = PersonalStatus(
                rule = settings.notificationRule,
                hasHome = home != null,
                followedProvinceCount = settings.followedProvinces.size,
                match = HomeSummaryCalculator.latestMatching(list, settings, now),
                hasData = hasData,
            ),
            latest = latest,
            latestDistanceKm = latest?.let { HomeSummaryCalculator.distanceKm(home, it) },
            lastDay = if (hasData) HomeSummaryCalculator.lastDay(list, home, now) else null,
            lastUpdatedMillis = lastUpdated,
            nowMillis = now,
        )
    }

    /** İnternete çıkmadan: cihazdaki alanlardan Konumum'a en yakını (3 km, yoksa 10 km). */
    private val nearestAssembly = combine(homeLocation, assemblyRepository.allAreas) { home, areas ->
        home ?: return@combine null
        AssemblyAreaPolicy.search(areas, home.latitude, home.longitude).areas.firstOrNull()
    }

    private val circle = circleRepository.observe().map { circle ->
        val known = circle is CircleState.NoCircle || circle is CircleState.InCircle
        val board = (circle as? CircleState.InCircle)?.let {
            CircleBoardBuilder.build(it.circle, it.members, it.responses, emptyList(), it.myUid, clock())
        }
        known to board
    }

    val uiState: StateFlow<HomeUiState> = combine(
        earthquakes,
        kitStatusProvider.status,
        circle,
        nearestAssembly,
        homeLocation,
    ) { quakes, kit, (circleKnown, board), nearest, home ->
        HomeUiState(
            isLoaded = true,
            locationLabel = home?.let { listOfNotNull(it.district, it.province).joinToString(", ").ifEmpty { null } },
            earthquakes = quakes,
            kit = kit,
            circleKnown = circleKnown,
            circleBoard = board,
            nearestAssembly = nearest,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    private var refreshJob: Job? = null

    init {
        // 17i: Ana Sayfa açıkken bağlantı geri gelince veri eskiyse (ya da hiç yoksa) sessizce yenilenir.
        viewModelScope.launch {
            isOnline.drop(1).filter { it }.collect { refreshIfStale(restart = true) }
        }
    }

    /**
     * Ana Sayfa öne geldiğinde: veri [STALE_AFTER_MILLIS]'ten eskiyse sessizce yenilenir (uygulama
     * açılınca son deprem güncel olsun). Hata gösterilmez; kartta "Son güncelleme" yazar.
     */
    fun refreshIfStale(restart: Boolean = false) {
        val last = uiState.value.earthquakes.lastUpdatedMillis
        if (last != null && clock() - last < STALE_AFTER_MILLIS) return
        if (refreshJob?.isActive == true) {
            // 17i: bağlantı geri gelince süren (belki takılı kalmış) istek iptal edilip yeniden başlatılır.
            if (!restart) return
            refreshJob?.cancel()
        }
        refreshJob = viewModelScope.launch {
            try {
                earthquakeRepository.refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Ana Sayfa yenilemesi başarısız", e)
            }
        }
    }

    companion object {
        private const val TAG = "HomeViewModel"
        private const val TICK_MILLIS = 60_000L
        private const val STALE_AFTER_MILLIS = 2 * 60_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                HomeViewModel(
                    container.earthquakeRepository,
                    container.kitStatusProvider,
                    container.settingsRepository,
                    container.circleRepository,
                    container.assemblyAreaRepository,
                    container.networkMonitor.isOnline,
                )
            }
        }
    }
}
