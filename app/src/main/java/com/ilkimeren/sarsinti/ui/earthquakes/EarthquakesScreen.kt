package com.ilkimeren.sarsinti.ui.earthquakes

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.AnimatedVisibility
import com.ilkimeren.sarsinti.ui.components.pressScale
import com.ilkimeren.sarsinti.ui.components.rememberStaggerOnce
import com.ilkimeren.sarsinti.ui.components.staggeredEntrance
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.EarthquakeFilter
import com.ilkimeren.sarsinti.data.model.MagnitudeFilter
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy
import com.ilkimeren.sarsinti.ui.components.MagnitudeBadge
import com.ilkimeren.sarsinti.ui.components.formatDistanceKm
import com.ilkimeren.sarsinti.ui.components.formatMagnitude
import com.ilkimeren.sarsinti.ui.components.formatOneDecimal
import com.ilkimeren.sarsinti.ui.components.relativeTimeText
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.Distance
import com.ilkimeren.sarsinti.util.TurkeyTime

@Composable
fun EarthquakesScreen(
    onEarthquakeClick: (eventId: String) -> Unit,
    modifier: Modifier = Modifier,
    showFilters: Boolean = false,
    onShowFiltersChange: (Boolean) -> Unit = {},
    viewModel: EarthquakesViewModel = viewModel(factory = EarthquakesViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Ekran her öne geldiğinde veri eskiyse yenilenir (07: takılı kalan "internet yok" mesajı).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshIfStale() }
    EarthquakesContent(
        uiState = uiState,
        onRefresh = { viewModel.refresh(restart = true) },
        onEarthquakeClick = onEarthquakeClick,
        filterActions = FilterActions(
            onTimeRangeChange = viewModel::setTimeRange,
            onMagnitudeChange = viewModel::setMagnitudeFilter,
            onProvinceChange = viewModel::setProvince,
            onMaxDistanceChange = viewModel::setMaxDistance,
            onReset = viewModel::resetFilters,
        ),
        modifier = modifier,
        showFilters = showFilters,
        onShowFiltersChange = onShowFiltersChange,
    )
}

/**
 * Deprem listesinin gövdesi (17f): üst çubuk, "Liste | Harita" ve "Filtreler" düğmesi
 * [EarthquakesTabScreen]'de; liste ile harita arasında yalnızca bu gövde kayar.
 * Filtre panelinin açıklığı üst ekranda tutulur ([showFilters]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EarthquakesContent(
    uiState: EarthquakesUiState,
    onRefresh: () -> Unit,
    onEarthquakeClick: (eventId: String) -> Unit,
    filterActions: FilterActions,
    modifier: Modifier = Modifier,
    showFilters: Boolean = false,
    onShowFiltersChange: (Boolean) -> Unit = {},
) {
    val showList = uiState.showsList

    Column(modifier = modifier.fillMaxSize()) {
        if (showList) {
            AppliedFilters(filter = uiState.appliedFilter, modifier = Modifier.padding(bottom = 4.dp))
        }
        PullToRefreshBox(
            // İlk yüklemede ortadaki gösterge yeterli; çekme göstergesi ikinci kez dönmesin.
            isRefreshing = uiState.isRefreshing && !uiState.isInitialLoading,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                uiState.isInitialLoading -> LoadingState(onRetry = onRefresh)

                !uiState.hasCachedData && uiState.refreshError != null -> MessageState(
                    title = stringResource(R.string.earthquakes_error_title),
                    message = stringResource(uiState.refreshError.messageRes),
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = onRefresh,
                )

                !uiState.hasCachedData -> MessageState(
                    title = stringResource(R.string.earthquakes_empty_title),
                    message = stringResource(
                        R.string.earthquakes_empty_message,
                        EarthquakeSyncPolicy.RETENTION_DAYS,
                        formatMagnitude(EarthquakeSyncPolicy.MIN_MAGNITUDE),
                    ),
                )

                else -> EarthquakeList(
                    uiState = uiState,
                    onEarthquakeClick = onEarthquakeClick,
                    onOpenFilters = { onShowFiltersChange(true) },
                )
            }
        }
    }

    if (showFilters) {
        FilterSheet(
            filter = uiState.filter,
            provinces = uiState.provinces,
            hasHomeLocation = uiState.homeLocation != null,
            actions = filterActions,
            onDismiss = { onShowFiltersChange(false) },
        )
    }
}

@Composable
private fun EarthquakeList(
    uiState: EarthquakesUiState,
    onEarthquakeClick: (eventId: String) -> Unit,
    onOpenFilters: () -> Unit,
) {
    // 17f (Animasyonlar): liste ilk açılışta satır satır belirir (detaydan dönünce tekrar etmez).
    val stagger = rememberStaggerOnce()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "status") {
            StatusHeader(
                count = uiState.earthquakes.size,
                lastUpdatedMillis = uiState.lastUpdatedMillis,
                refreshError = uiState.refreshError.takeIf { uiState.showRefreshError },
                // 17i: veri yeni olduğu için kırmızı uyarı gösterilmese de internet yoksa sakin bir not.
                isOffline = uiState.refreshError == RefreshError.NETWORK && !uiState.showRefreshError,
            )
        }
        if (uiState.earthquakes.isEmpty()) {
            item(key = "no_match") {
                NoMatchState(onOpenFilters = onOpenFilters)
            }
        }
        itemsIndexed(items = uiState.earthquakes, key = { _, it -> it.eventId }) { index, earthquake ->
            EarthquakeCard(
                modifier = Modifier.staggeredEntrance(index, stagger),
                earthquake = earthquake,
                nowMillis = uiState.nowMillis,
                distanceKm = uiState.homeLocation?.let { home ->
                    Distance.km(home.latitude, home.longitude, earthquake.latitude, earthquake.longitude)
                },
                onClick = { onEarthquakeClick(earthquake.eventId) },
            )
        }
    }
}

/** Listenin üstü: deprem sayısı, "Son güncelleme" ve (varsa) yenileme hatası. Kapsamı üstteki kutular gösterir. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusHeader(
    count: Int,
    lastUpdatedMillis: Long?,
    refreshError: RefreshError?,
    isOffline: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isOffline) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    text = stringResource(R.string.earthquakes_offline_note),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (refreshError != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        text = stringResource(refreshError.messageRes),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.earthquakes_showing_cached),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        // 17g: sığmazsa "Son güncelleme" alt satıra geçer (büyük yazıda üst üste binmesin).
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                modifier = Modifier.padding(end = 8.dp),
                text = stringResource(R.string.earthquakes_count, count),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (lastUpdatedMillis != null) {
                    stringResource(R.string.earthquakes_last_updated, TurkeyTime.formatDateTimeShort(lastUpdatedMillis))
                } else {
                    stringResource(R.string.earthquakes_never_updated)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Önbellekte veri var ama seçili filtrelere uyan deprem yok. */
@Composable
private fun NoMatchState(onOpenFilters: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.earthquakes_no_match_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.earthquakes_no_match_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        // Filtreler yalnızca panelden değişir; bu düğme paneli açar.
        OutlinedButton(onClick = onOpenFilters) { Text(stringResource(R.string.filter_change)) }
    }
}

@Composable
private fun EarthquakeCard(
    earthquake: Earthquake,
    nowMillis: Long,
    distanceKm: Double?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MagnitudeBadge(magnitude = earthquake.magnitude, type = earthquake.magnitudeType)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = earthquake.location.ifBlank { stringResource(R.string.earthquake_unknown_location) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.earthquake_time_with_relative,
                        // 17: bugünse yalnızca saat, değilse gün ve saat (tasarım "D").
                        TurkeyTime.formatClock(earthquake.timeMillis, nowMillis),
                        relativeTimeText(eventMillis = earthquake.timeMillis, nowMillis = nowMillis),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val depth = stringResource(R.string.earthquake_depth, formatOneDecimal(earthquake.depthKm))
                Text(
                    text = if (distanceKm == null) {
                        depth
                    } else {
                        stringResource(R.string.earthquake_depth_and_distance, depth, formatDistanceKm(distanceKm))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LoadingState(onRetry: () -> Unit) {
    // 17i: yükleme uzarsa "Tekrar dene" çıkar (süren istek iptal edilip yeniden başlatılır).
    var showRetry by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SLOW_LOADING_MILLIS)
        showRetry = true
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(
            text = stringResource(R.string.earthquakes_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AnimatedVisibility(visible = showRetry) {
            OutlinedButton(onClick = onRetry) {
                Text(stringResource(R.string.action_retry))
            }
        }
    }
}

/** Bu süreden uzun süren ilk yüklemede "Tekrar dene" gösterilir (17i). */
private const val SLOW_LOADING_MILLIS = 8_000L

/** Boş ve hata durumları. Kaydırılabilir olması, aşağı çekerek yenilemenin burada da çalışması için. */
@Composable
private fun MessageState(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

private val RefreshError.messageRes: Int
    get() = when (this) {
        RefreshError.NETWORK -> R.string.error_network
        RefreshError.SERVER -> R.string.error_afad_response
    }

// ---------- Önizlemeler ----------

private const val PREVIEW_NOW = 1_795_864_980_000L // 28.11.2026 14:23 (Türkiye saati)

private val previewEarthquakes = listOf(
    Earthquake("1", PREVIEW_NOW - 3 * 60_000, 36.96, 28.24, 6.7, 2.1, "ML", "Marmaris (Muğla)", "Muğla", "Marmaris"),
    Earthquake(
        "2", PREVIEW_NOW - 75 * 60_000, 38.78, 42.78, 6.98, 3.4, "ML",
        "Van Gölü - [01.71 km] Adilcevaz (Bitlis)", "Bitlis", "Adilcevaz",
    ),
    Earthquake("3", PREVIEW_NOW - 5 * 3_600_000, 40.02, 28.71, 5.04, 4.6, "Mw", "Mustafakemalpaşa (Bursa)", "Bursa", null),
    Earthquake("4", PREVIEW_NOW - 2 * 86_400_000, 37.13, 27.87, 7.36, 5.2, "Mw", "Milas (Muğla)", "Muğla", "Milas"),
)

@Preview(name = "Liste", showBackground = true)
@Composable
private fun EarthquakesListPreview() {
    SarsintiTheme {
        EarthquakesContent(
            uiState = EarthquakesUiState(
                earthquakes = previewEarthquakes,
                hasCachedData = true,
                isCacheLoaded = true,
                lastUpdatedMillis = PREVIEW_NOW - 60_000,
                nowMillis = PREVIEW_NOW,
            ),
            onRefresh = {},
            onEarthquakeClick = {},
            filterActions = FilterActions.None,
        )
    }
}

@Preview(name = "Liste · çevrimdışı · koyu", showBackground = true)
@Composable
private fun EarthquakesOfflinePreview() {
    SarsintiTheme(darkTheme = true) {
        EarthquakesContent(
            uiState = EarthquakesUiState(
                earthquakes = previewEarthquakes,
                hasCachedData = true,
                isCacheLoaded = true,
                lastUpdatedMillis = PREVIEW_NOW - 3 * 3_600_000,
                refreshError = RefreshError.NETWORK,
                nowMillis = PREVIEW_NOW,
            ),
            onRefresh = {},
            onEarthquakeClick = {},
            filterActions = FilterActions.None,
        )
    }
}

@Preview(name = "Filtreye uyan yok", showBackground = true)
@Composable
private fun EarthquakesNoMatchPreview() {
    SarsintiTheme {
        EarthquakesContent(
            uiState = EarthquakesUiState(
                filter = EarthquakeFilter(magnitude = MagnitudeFilter.M5_PLUS, province = "Bitlis"),
                hasCachedData = true,
                isCacheLoaded = true,
                lastUpdatedMillis = PREVIEW_NOW - 60_000,
                nowMillis = PREVIEW_NOW,
            ),
            onRefresh = {},
            onEarthquakeClick = {},
            filterActions = FilterActions.None,
        )
    }
}

@Preview(name = "Hata", showBackground = true)
@Composable
private fun EarthquakesErrorPreview() {
    SarsintiTheme {
        EarthquakesContent(
            uiState = EarthquakesUiState(isCacheLoaded = true, refreshError = RefreshError.NETWORK),
            onRefresh = {},
            onEarthquakeClick = {},
            filterActions = FilterActions.None,
        )
    }
}

@Preview(name = "Yükleniyor", showBackground = true)
@Composable
private fun EarthquakesLoadingPreview() {
    SarsintiTheme {
        EarthquakesContent(
            uiState = EarthquakesUiState(),
            onRefresh = {},
            onEarthquakeClick = {},
            filterActions = FilterActions.None,
        )
    }
}
