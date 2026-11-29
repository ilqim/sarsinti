package com.ilkimeren.sarsinti.ui.kit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.HouseholdInfo
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HouseholdUiState(
    val isLoaded: Boolean = false,
    val household: HouseholdInfo? = null,
)

class HouseholdViewModel(private val settingsRepository: SettingsRepository) : ViewModel() {

    val uiState: StateFlow<HouseholdUiState> = settingsRepository.settings
        .map { HouseholdUiState(isLoaded = true, household = it.household) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HouseholdUiState())

    fun save(household: HouseholdInfo, onSaved: () -> Unit) {
        viewModelScope.launch {
            settingsRepository.setHousehold(household)
            onSaved()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { HouseholdViewModel(sarsintiApplication().container.settingsRepository) }
        }
    }
}

/** Ayarlar → Hane bilgilerim (08). Kaydedince geri döner; çanta listesi kendiliğinden güncellenir. */
@Composable
fun HouseholdScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HouseholdViewModel = viewModel(factory = HouseholdViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = R.string.screen_household, onBack = onBack, iconRes = R.drawable.ic_group) },
    ) { innerPadding ->
        if (!uiState.isLoaded) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
        } else {
            HouseholdForm(
                initial = uiState.household ?: HouseholdInfo(),
                saveLabelRes = R.string.action_save,
                onSave = { viewModel.save(it, onBack) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            )
        }
    }
}
