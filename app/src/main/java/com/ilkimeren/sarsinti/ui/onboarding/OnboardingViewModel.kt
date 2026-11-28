package com.ilkimeren.sarsinti.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val notificationRule: NotificationRule = NotificationRule(),
    val hasHomeLocation: Boolean = false,
)

/** İlk açılış akışı. Konumum adımı kendi ViewModel'ini (`HomeLocationViewModel`) kullanır. */
class OnboardingViewModel(private val settingsRepository: SettingsRepository) : ViewModel() {

    val uiState: StateFlow<OnboardingUiState> = settingsRepository.settings
        .map { OnboardingUiState(notificationRule = it.notificationRule, hasHomeLocation = it.homeLocation != null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnboardingUiState())

    fun setNotificationRule(rule: NotificationRule) {
        viewModelScope.launch { settingsRepository.setNotificationRule(rule) }
    }

    /** "Başla": akış bir daha gösterilmez; kök ekran uygulamaya geçer. */
    fun complete() {
        viewModelScope.launch { settingsRepository.completeOnboarding() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { OnboardingViewModel(sarsintiApplication().container.settingsRepository) }
        }
    }
}
