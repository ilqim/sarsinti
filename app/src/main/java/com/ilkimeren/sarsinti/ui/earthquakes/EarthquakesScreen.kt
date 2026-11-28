package com.ilkimeren.sarsinti.ui.earthquakes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy
import com.ilkimeren.sarsinti.ui.components.MagnitudeBadge
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.components.formatMagnitude
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.RelativeTime
import com.ilkimeren.sarsinti.util.TurkeyTime
import java.util.Locale

@Composable
fun EarthquakesScreen(
    modifier: Modifier = Modifier,
    viewModel: EarthquakesViewModel = viewModel(factory = EarthquakesViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    EarthquakesContent(
        uiState = uiState,
        onRefresh = viewModel::refresh,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EarthquakesContent(
    uiState: EarthquakesUiState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = R.string.nav_earthquakes) },
    ) { innerPadding ->
        PullToRefreshBox(
            // İlk yüklemede ortadaki gösterge yeterli; çekme göstergesi ikinci kez dönmesin.
            isRefreshing = uiState.isRefreshing && !uiState.isInitialLoading,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isInitialLoading -> LoadingState()

                uiState.earthquakes.isEmpty() && uiState.refreshError != null -> MessageState(
                    title = stringResource(R.string.earthquakes_error_title),
                    message = stringResource(uiState.refreshError.messageRes),
                    onRetry = onRefresh,
                )

                uiState.earthquakes.isEmpty() -> MessageState(
                    title = stringResource(R.string.earthquakes_empty_title),
                    message = stringResource(
                        R.string.earthquakes_empty_message,
                        EarthquakeSyncPolicy.RETENTION_DAYS,
                        formatMagnitude(EarthquakeSyncPolicy.MIN_MAGNITUDE),
                    ),
                )

                else -> EarthquakeList(uiState)
            }
        }
    }
}

@Composable
private fun EarthquakeList(uiState: EarthquakesUiState) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "status") {
            StatusHeader(
                lastUpdatedMillis = uiState.lastUpdatedMillis,
                refreshError = uiState.refreshError,
            )
        }
        items(items = uiState.earthquakes, key = { it.eventId }) { earthquake ->
            EarthquakeCard(earthquake = earthquake, nowMillis = uiState.nowMillis)
        }
    }
}

/** Listenin üstü: kapsam, "Son güncelleme" ve (varsa) yenileme hatası. */
@Composable
private fun StatusHeader(
    lastUpdatedMillis: Long?,
    refreshError: RefreshError?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(
                    R.string.earthquakes_scope,
                    EarthquakeSyncPolicy.RETENTION_DAYS,
                    formatMagnitude(EarthquakeSyncPolicy.MIN_MAGNITUDE),
                ),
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

@Composable
private fun EarthquakeCard(
    earthquake: Earthquake,
    nowMillis: Long,
    modifier: Modifier = Modifier,
) {
    // Dokununca detay sayfası Oturum 03'te açılacak.
    Card(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.earthquake_time_with_relative,
                        TurkeyTime.formatDateTime(earthquake.timeMillis),
                        relativeTimeText(eventMillis = earthquake.timeMillis, nowMillis = nowMillis),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.earthquake_depth, formatDepth(earthquake.depthKm)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LoadingState() {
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
    }
}

/** Boş ve hata durumları. Kaydırılabilir olması, aşağı çekerek yenilemenin burada da çalışması için. */
@Composable
private fun MessageState(
    title: String,
    message: String,
    onRetry: (() -> Unit)? = null,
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
        if (onRetry != null) {
            Button(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }
    }
}

@Composable
private fun relativeTimeText(eventMillis: Long, nowMillis: Long): String =
    when (val relative = RelativeTime.between(eventMillis, nowMillis)) {
        RelativeTime.JustNow -> stringResource(R.string.relative_just_now)
        is RelativeTime.Minutes -> stringResource(R.string.relative_minutes, relative.value)
        is RelativeTime.Hours -> stringResource(R.string.relative_hours, relative.value)
        is RelativeTime.Days -> stringResource(R.string.relative_days, relative.value)
    }

private val RefreshError.messageRes: Int
    get() = when (this) {
        RefreshError.NETWORK -> R.string.error_network
        RefreshError.SERVER -> R.string.error_afad_response
    }

/** Derinlik Türkçe ondalık virgülüyle: `6,7`. */
private fun formatDepth(depthKm: Double): String =
    String.format(Locale.forLanguageTag("tr"), "%.1f", depthKm)

// ---------- Önizlemeler ----------

private const val PREVIEW_NOW = 1_795_864_980_000L // 28.11.2026 14:23 (Türkiye saati)

private val previewEarthquakes = listOf(
    Earthquake("1", PREVIEW_NOW - 3 * 60_000, 36.96, 28.24, 6.7, 1.5, "ML", "Marmaris (Muğla)", "Muğla", "Marmaris"),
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
                isCacheLoaded = true,
                lastUpdatedMillis = PREVIEW_NOW - 60_000,
                nowMillis = PREVIEW_NOW,
            ),
            onRefresh = {},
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
                isCacheLoaded = true,
                lastUpdatedMillis = PREVIEW_NOW - 3 * 3_600_000,
                refreshError = RefreshError.NETWORK,
                nowMillis = PREVIEW_NOW,
            ),
            onRefresh = {},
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
        )
    }
}

@Preview(name = "Yükleniyor", showBackground = true)
@Composable
private fun EarthquakesLoadingPreview() {
    SarsintiTheme {
        EarthquakesContent(uiState = EarthquakesUiState(), onRefresh = {})
    }
}
