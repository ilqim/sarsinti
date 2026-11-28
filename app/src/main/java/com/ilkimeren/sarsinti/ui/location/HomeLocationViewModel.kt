package com.ilkimeren.sarsinti.ui.location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.Province
import com.ilkimeren.sarsinti.data.repository.GpsResult
import com.ilkimeren.sarsinti.data.repository.LocationRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Konumum belirlenirken kullanıcıya gösterilecek sonuç. */
enum class LocationMessage { SAVED, NO_PERMISSION, LOCATION_OFF, UNAVAILABLE }

data class HomeLocationUiState(
    val current: HomeLocation? = null,
    val provinces: List<Province> = emptyList(),
    val isWorking: Boolean = false,
    val message: LocationMessage? = null,
)

/** Konumum'u belirleme (ilk açılış ve Ayarlar → Konumum ortak). */
class HomeLocationViewModel(
    private val settingsRepository: SettingsRepository,
    private val locationRepository: LocationRepository,
) : ViewModel() {

    private data class Status(val isWorking: Boolean = false, val message: LocationMessage? = null)

    private val status = MutableStateFlow(Status())

    val uiState: StateFlow<HomeLocationUiState> = combine(
        settingsRepository.settings,
        flow { emit(locationRepository.provinces()) },
        status,
    ) { settings, provinces, current ->
        HomeLocationUiState(
            current = settings.homeLocation,
            provinces = provinces,
            isWorking = current.isWorking,
            message = current.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeLocationUiState())

    /** İzin verildikten sonra çağrılır. */
    fun locateWithGps() = launchWork {
        when (val result = locationRepository.locateWithGps()) {
            is GpsResult.Success -> save(result.location)
            GpsResult.NoPermission -> LocationMessage.NO_PERMISSION
            GpsResult.LocationOff -> LocationMessage.LOCATION_OFF
            GpsResult.Unavailable -> LocationMessage.UNAVAILABLE
        }
    }

    fun onPermissionDenied() {
        status.value = Status(message = LocationMessage.NO_PERMISSION)
    }

    /** "Konum açılsın mı?" sorusuna hayır denildi. */
    fun onLocationServiceDeclined() {
        status.value = Status(message = LocationMessage.LOCATION_OFF)
    }

    fun selectFromList(province: Province, district: String?) = launchWork {
        save(locationRepository.fromList(province, district))
    }

    fun selectFromMap(latitude: Double, longitude: Double) = launchWork {
        save(locationRepository.fromMap(latitude, longitude))
    }

    private suspend fun save(location: HomeLocation): LocationMessage {
        settingsRepository.setHomeLocation(location)
        return LocationMessage.SAVED
    }

    /** İşlem sürerken ikinci bir istek başlatılmaz; sonuç mesaj olarak gösterilir. */
    private fun launchWork(block: suspend () -> LocationMessage) {
        if (status.value.isWorking) return
        viewModelScope.launch {
            status.value = Status(isWorking = true)
            status.value = Status(message = block())
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                HomeLocationViewModel(container.settingsRepository, container.locationRepository)
            }
        }
    }
}
