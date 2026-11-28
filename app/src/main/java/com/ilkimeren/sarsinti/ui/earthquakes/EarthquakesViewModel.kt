package com.ilkimeren.sarsinti.ui.earthquakes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.repository.EarthquakeRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

class EarthquakesViewModel(
    private val repository: EarthquakeRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private data class RefreshStatus(
        val isRefreshing: Boolean = false,
        val error: RefreshError? = null,
    )

    private val refreshStatus = MutableStateFlow(RefreshStatus())

    /** "x dk önce" metinleri ekran açıkken de güncel kalsın diye dakikada bir şimdiki zaman. */
    private val minuteTicker = flow {
        while (true) {
            emit(clock())
            delay(TICK_INTERVAL_MILLIS)
        }
    }

    val uiState: StateFlow<EarthquakesUiState> = combine(
        repository.earthquakes,
        repository.lastUpdatedMillis,
        refreshStatus,
        minuteTicker,
    ) { earthquakes, lastUpdated, status, now ->
        EarthquakesUiState(
            earthquakes = earthquakes,
            isCacheLoaded = true,
            isRefreshing = status.isRefreshing,
            lastUpdatedMillis = lastUpdated,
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
