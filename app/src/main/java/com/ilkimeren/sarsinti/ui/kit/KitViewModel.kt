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
import com.ilkimeren.sarsinti.util.TurkeyTime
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
    /** Çantanın en son kontrol edildiği an (09). */
    val checkedAtMillis: Long? = null,
)

class KitViewModel(
    private val kitRepository: KitRepository,
    private val settingsRepository: SettingsRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private data class KitSettings(val household: HouseholdInfo?, val checkedAtMillis: Long?)

    val uiState: StateFlow<KitUiState> = combine(
        settingsRepository.settings.map { KitSettings(it.household, it.kitCheckedAtMillis) }.distinctUntilChanged(),
        kitRepository.itemStates,
        kitRepository.customItems,
    ) { settings, states, custom ->
        val today = TurkeyTime.todayEpochDay(clock())
        KitUiState(
            isLoaded = true,
            household = settings.household,
            checklist = settings.household?.let { KitChecklistBuilder.build(KitTemplate.entries, it, states, custom, today) },
            checkedAtMillis = settings.checkedAtMillis,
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

    /** `null`: tarihi sil. */
    fun setExpiry(item: KitItem, expiryEpochDay: Long?) {
        viewModelScope.launch {
            when {
                item.templateId != null -> kitRepository.setExpiry(item.templateId, expiryEpochDay)
                item.customId != null -> kitRepository.setCustomExpiry(item.customId, expiryEpochDay)
            }
        }
    }

    /** "Kontrol ettim": 6 aylık hatırlatma bu andan yeniden sayılır. */
    fun markChecked() {
        viewModelScope.launch { settingsRepository.markKitChecked() }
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
