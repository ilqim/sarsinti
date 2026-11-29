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
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.platform.LocalContext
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
import com.ilkimeren.sarsinti.data.model.CircleBoard
import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.data.model.ExpiryStatus
import com.ilkimeren.sarsinti.data.model.KitProgress
import com.ilkimeren.sarsinti.data.model.NearbyAssemblyArea
import com.ilkimeren.sarsinti.data.repository.AssemblyAreaRepository
import com.ilkimeren.sarsinti.data.repository.CircleRepository
import com.ilkimeren.sarsinti.data.repository.CircleState
import com.ilkimeren.sarsinti.data.repository.KitRepository
import com.ilkimeren.sarsinti.data.repository.SettingsRepository
import com.ilkimeren.sarsinti.ui.assembly.distanceText
import com.ilkimeren.sarsinti.ui.assembly.openAssemblyDirections
import com.ilkimeren.sarsinti.ui.circle.statusColors
import com.ilkimeren.sarsinti.ui.components.MagnitudeLegend
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.kit.expiryColors
import com.ilkimeren.sarsinti.ui.sarsintiApplication
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.AssemblyAreaPolicy
import com.ilkimeren.sarsinti.util.CircleBoardBuilder
import com.ilkimeren.sarsinti.util.KitChecklistBuilder
import com.ilkimeren.sarsinti.util.TurkeyTime
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Ana Sayfa'daki çanta kartının durumu (09). `null` alanlar: hane bilgileri girilmedi. */
data class HomeUiState(
    val isLoaded: Boolean = false,
    val kitEssential: KitProgress? = null,
    val kitExpiredCount: Int = 0,
    val kitExpiringSoonCount: Int = 0,
    /** Aile Çemberi kartı (12): `false` iken (yükleniyor / sunucuya ulaşılamadı) kart gösterilmez. */
    val circleKnown: Boolean = false,
    /** Deprem panosu (12d); çemberde değilse `null`. */
    val circleBoard: CircleBoard? = null,
    /** Konumum'a en yakın toplanma alanı (15), cihazdaki veriden; 10 km içinde yoksa `null`. */
    val nearestAssembly: NearbyAssemblyArea? = null,
)

class HomeViewModel(
    kitRepository: KitRepository,
    settingsRepository: SettingsRepository,
    circleRepository: CircleRepository,
    assemblyRepository: AssemblyAreaRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    /** İnternete çıkmadan: cihazdaki alanlardan Konumum'a en yakını (3 km, yoksa 10 km). */
    private val nearestAssembly = combine(
        settingsRepository.settings.map { it.homeLocation }.distinctUntilChanged(),
        assemblyRepository.allAreas,
    ) { home, areas ->
        home ?: return@combine null
        AssemblyAreaPolicy.search(areas, home.latitude, home.longitude).areas.firstOrNull()
    }

    private val baseState: StateFlow<HomeUiState> = combine(
        settingsRepository.settings,
        kitRepository.itemStates,
        kitRepository.customItems,
        circleRepository.observe(),
    ) { settings, states, custom, circle ->
        val circleKnown = circle is CircleState.NoCircle || circle is CircleState.InCircle
        val circleBoard = (circle as? CircleState.InCircle)?.let {
            CircleBoardBuilder.build(it.circle, it.members, it.responses, emptyList(), it.myUid, clock())
        }
        val household = settings.household
            ?: return@combine HomeUiState(isLoaded = true, circleKnown = circleKnown, circleBoard = circleBoard)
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
            circleKnown = circleKnown,
            circleBoard = circleBoard,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    val uiState: StateFlow<HomeUiState> = combine(baseState, nearestAssembly) { state, nearest ->
        state.copy(nearestAssembly = nearest)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = sarsintiApplication().container
                HomeViewModel(
                    container.kitRepository,
                    container.settingsRepository,
                    container.circleRepository,
                    container.assemblyAreaRepository,
                )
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
    onOpenCircle: () -> Unit,
    onOpenAssemblyAreas: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    HomeContent(
        uiState = uiState,
        onOpenKit = onOpenKit,
        onOpenCircle = onOpenCircle,
        onOpenAssemblyAreas = onOpenAssemblyAreas,
        onAssemblyDirections = { nearby, label ->
            context.openAssemblyDirections(nearby.area.latitude, nearby.area.longitude, label)
        },
        modifier = modifier,
    )
}

@Composable
fun HomeContent(
    uiState: HomeUiState,
    onOpenKit: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenCircle: () -> Unit = {},
    onOpenAssemblyAreas: () -> Unit = {},
    onAssemblyDirections: (NearbyAssemblyArea, String) -> Unit = { _, _ -> },
) {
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
            if (uiState.circleKnown) CircleCard(uiState.circleBoard, onOpenCircle)
            if (uiState.isLoaded) AssemblyCard(uiState.nearestAssembly, onOpenAssemblyAreas, onAssemblyDirections)
            if (uiState.isLoaded) KitCard(uiState, onOpenKit)
            MagnitudeLegend()
        }
    }
}

/**
 * En yakın toplanma alanı kısayolu (15): önbellekte varsa adı, uzaklığı ve tek dokunuşla yol tarifi;
 * yoksa ekrana yönlendiren kısa bir davet. Karta dokunmak listeyi açar.
 */
@Composable
private fun AssemblyCard(
    nearest: NearbyAssemblyArea?,
    onOpen: () -> Unit,
    onDirections: (NearbyAssemblyArea, String) -> Unit,
) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (nearest != null) R.string.home_assembly_title else R.string.screen_assembly_areas),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
            }
            if (nearest == null) {
                Text(
                    stringResource(R.string.home_assembly_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val label = nearest.area.name ?: stringResource(R.string.assembly_unnamed)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            stringResource(R.string.home_assembly_distance, distanceText(nearest.distanceKm)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(onClick = { onDirections(nearest, label) }) {
                        Text(stringResource(R.string.assembly_directions))
                    }
                }
            }
        }
    }
}

/**
 * Aile Çemberi kartı (12d): açık yardım isteği varsa kırmızı ve adlar; yoksa son depreme kaç kişinin
 * yanıt verdiği; son 24 saatte deprem yoksa üye sayısı.
 */
@Composable
private fun CircleCard(board: CircleBoard?, onClick: () -> Unit) {
    val helpColors = if (board != null && board.openHelps.isNotEmpty()) statusColors(CircleStatus.HELP) else null
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = if (helpColors != null) {
            CardDefaults.cardColors(containerColor = helpColors.container, contentColor = helpColors.content)
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.screen_family_circle),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
            }
            when {
                board == null -> Text(
                    stringResource(R.string.home_circle_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> {
                    if (board.openHelps.isNotEmpty()) {
                        val unnamed = stringResource(R.string.circle_member_unnamed)
                        Text(
                            stringResource(
                                R.string.home_circle_help,
                                board.openHelps.joinToString(", ") { it.member.displayName ?: unnamed },
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    val latest = board.latest
                    Text(
                        if (latest != null) {
                            stringResource(
                                R.string.home_circle_latest,
                                latest.eventLabel ?: stringResource(R.string.circle_quake_unknown),
                                latest.respondedCount,
                                latest.rows.size,
                            )
                        } else {
                            stringResource(R.string.home_circle_no_response, board.memberCount)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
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
