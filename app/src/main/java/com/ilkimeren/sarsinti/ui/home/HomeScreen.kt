package com.ilkimeren.sarsinti.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.kit.KitTemplate
import com.ilkimeren.sarsinti.data.model.ExpiryStatus
import com.ilkimeren.sarsinti.data.model.KitProgress
import com.ilkimeren.sarsinti.data.repository.KitRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.components.MagnitudeLegend
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.kit.expiryColors
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.KitChecklistBuilder
import com.ilkimeren.sarsinti.util.TurkeyTime
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Ana Sayfa'daki çanta kartının durumu (09). `null` alanlar: hane bilgileri girilmedi. */
data class HomeUiState(
    val isLoaded: Boolean = false,
    val kitEssential: KitProgress? = null,
    val kitExpiredCount: Int = 0,
    val kitExpiringSoonCount: Int = 0,
)

class HomeViewModel(
    kitRepository: KitRepository,
    settingsRepository: SettingsRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        settingsRepository.settings,
        kitRepository.itemStates,
        kitRepository.customItems,
    ) { settings, states, custom ->
        val household = settings.household ?: return@combine HomeUiState(isLoaded = true)
        val checklist = KitChecklistBuilder.build(
            KitTemplate.entries,
            household,
            states,
            custom,
            TurkeyTime.todayEpochDay(clock()),
        )
        HomeUiState(
            isLoaded = true,
            kitEssential = checklist.essential,
            kitExpiredCount = checklist.expiredCount,
            kitExpiringSoonCount = checklist.expiringSoonCount,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                HomeViewModel(container.kitRepository, container.settingsRepository)
            }
        }
    }
}

/**
 * Ana Sayfa. İlk gerçek içerik (09): Afet Çantam kartı. Son deprem, 24 saat özeti ve Aile Çemberi
 * kartları sonraki oturumlarda (16) eklenecek.
 */
@Composable
fun HomeScreen(
    onOpenKit: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(uiState = uiState, onOpenKit = onOpenKit, modifier = modifier)
}

@Composable
fun HomeContent(uiState: HomeUiState, onOpenKit: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = R.string.app_name) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (uiState.isLoaded) KitCard(uiState, onOpenKit)
            MagnitudeLegend()
        }
    }
}

/**
 * Afet Çantam kartı. Tarihi geçen malzeme varsa kart kırmızı, yaklaşan varsa turuncu zeminli olur
 * ve uyarı kalın yazılır (09b, kullanıcı kararı); ilerleme çubuğu yerinde kalır.
 */
@Composable
private fun KitCard(uiState: HomeUiState, onClick: () -> Unit) {
    val essential = uiState.kitEssential
    val warningStatus = when {
        uiState.kitExpiredCount > 0 -> ExpiryStatus.EXPIRED
        uiState.kitExpiringSoonCount > 0 -> ExpiryStatus.SOON
        else -> ExpiryStatus.OK
    }
    val warningColors = expiryColors(warningStatus)
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = if (warningColors != null) {
            CardDefaults.cardColors(containerColor = warningColors.container, contentColor = warningColors.content)
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.nav_kit),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
            }
            if (essential == null) {
                Text(
                    stringResource(R.string.home_kit_not_started),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LinearProgressIndicator(
                    progress = { essential.fraction },
                    color = warningColors?.content ?: MaterialTheme.colorScheme.primary,
                    trackColor = warningColors?.content?.copy(alpha = 0.25f) ?: MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Text(
                    text = if (essential.isComplete) {
                        stringResource(R.string.kit_status_essential_complete)
                    } else {
                        stringResource(R.string.home_kit_essential_progress, essential.done, essential.total)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        warningColors != null -> LocalContentColor.current
                        essential.isComplete -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
                if (uiState.kitExpiredCount > 0) {
                    Text(
                        stringResource(R.string.kit_banner_expired, uiState.kitExpiredCount),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (uiState.kitExpiringSoonCount > 0) {
                    Text(
                        stringResource(R.string.kit_banner_soon, uiState.kitExpiringSoonCount),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (uiState.kitExpiredCount > 0) FontWeight.Normal else FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomePreview() {
    SarsintiTheme {
        HomeContent(
            uiState = HomeUiState(isLoaded = true, kitEssential = KitProgress(18, 24), kitExpiredCount = 1, kitExpiringSoonCount = 2),
            onOpenKit = {},
        )
    }
}
