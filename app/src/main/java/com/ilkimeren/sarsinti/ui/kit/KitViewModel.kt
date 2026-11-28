package com.ilkimeren.sarsinti.ui.kit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.data.kit.KitTemplate
import com.ilkimeren.sarsinti.data.model.HouseholdInfo
import com.ilkimeren.sarsinti.data.model.KitChecklist
import com.ilkimeren.sarsinti.data.model.KitItem
import com.ilkimeren.sarsinti.data.model.KitSection
import com.ilkimeren.sarsinti.data.repository.KitRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import com.ilkimeren.sarsinti.util.KitChecklistBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class KitUiState(
    val isLoaded: Boolean = false,
    /** `null`: hane bilgileri henüz girilmedi; ekran önce formu gösterir. */
    val household: HouseholdInfo? = null,
    val checklist: KitChecklist? = null,
)

class KitViewModel(
    private val kitRepository: KitRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<KitUiState> = combine(
        settingsRepository.settings.map { it.household }.distinctUntilChanged(),
        kitRepository.checkedIds,
        kitRepository.customItems,
    ) { household, checked, custom ->
        KitUiState(
            isLoaded = true,
            household = household,
            checklist = household?.let { KitChecklistBuilder.build(KitTemplate.entries, it, checked, custom) },
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KitUiState())

    fun toggle(item: KitItem) {
        viewModelScope.launch {
            val checked = !item.isChecked
            when {
                item.templateId != null -> kitRepository.setChecked(item.templateId, checked)
                item.customId != null -> kitRepository.setCustomChecked(item.customId, checked)
            }
        }
    }

    fun saveHousehold(household: HouseholdInfo) {
        viewModelScope.launch { settingsRepository.setHousehold(household) }
    }

    fun addCustomItem(section: KitSection, name: String) {
        viewModelScope.launch { kitRepository.addCustomItem(section, name) }
    }

    fun deleteCustomItem(id: Long) {
        viewModelScope.launch { kitRepository.deleteCustomItem(id) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                KitViewModel(container.kitRepository, container.settingsRepository)
            }
        }
    }
}
