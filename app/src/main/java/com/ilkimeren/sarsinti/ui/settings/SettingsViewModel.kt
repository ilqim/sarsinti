package com.ilkimeren.sarsinti.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.data.model.Province
import com.ilkimeren.sarsinti.data.model.ThemeMode
import com.ilkimeren.sarsinti.data.model.UserSettings
import com.ilkimeren.sarsinti.data.repository.LocationRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val provinces: List<Province> = emptyList(),
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    locationRepository: LocationRepository,
) : ViewModel() {

    private val provinces = MutableStateFlow<List<Province>>(emptyList())

    val uiState: StateFlow<SettingsUiState> = combine(settingsRepository.settings, provinces) { settings, list ->
        SettingsUiState(settings = settings, provinces = list)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    init {
        viewModelScope.launch { provinces.value = locationRepository.provinces() }
    }

    fun setNotificationRule(rule: NotificationRule) {
        viewModelScope.launch { settingsRepository.setNotificationRule(rule) }
    }

    fun addFollowedProvince(name: String) = updateFollowed { it + name }

    fun removeFollowedProvince(name: String) = updateFollowed { it - name }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    private fun updateFollowed(change: (Set<String>) -> Set<String>) {
        viewModelScope.launch {
            settingsRepository.setFollowedProvinces(change(uiState.value.settings.followedProvinces))
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                SettingsViewModel(container.settingsRepository, container.locationRepository)
            }
        }
    }
}
