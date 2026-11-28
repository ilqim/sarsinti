package com.ilkimeren.sarsinti.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.ThemeMode
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Uygulamanın kök durumu: ayarlar okundu mu, ilk açılış tamamlandı mı, tema. */
data class AppUiState(
    val isLoaded: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

class AppViewModel(settingsRepository: SettingsRepository) : ViewModel() {

    val uiState: StateFlow<AppUiState> = settingsRepository.settings
        .map { AppUiState(isLoaded = true, onboardingCompleted = it.onboardingCompleted, themeMode = it.themeMode) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppUiState())

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { AppViewModel(sarsintiApplication().container.settingsRepository) }
        }
    }
}
