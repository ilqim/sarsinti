package com.ilkimeren.sarsinti.ui.earthquakes.detail

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.FeltEligibility
import com.ilkimeren.sarsinti.data.model.NearbyEarthquake
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy
import com.ilkimeren.sarsinti.ui.components.MagnitudeBadge
import com.ilkimeren.sarsinti.ui.components.OsmAttribution
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.components.dialEmergency
import com.ilkimeren.sarsinti.ui.components.formatCoordinates
import com.ilkimeren.sarsinti.ui.components.formatDistanceKm
import com.ilkimeren.sarsinti.ui.components.formatMagnitude
import com.ilkimeren.sarsinti.ui.components.formatOneDecimal
import com.ilkimeren.sarsinti.ui.components.relativeTimeText
import com.ilkimeren.sarsinti.ui.map.EarthquakeMap
import com.ilkimeren.sarsinti.ui.map.MapCamera
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.TurkeyTime

@Composable
fun EarthquakeDetailScreen(
    onBack: () -> Unit,
    onEarthquakeClick: (eventId: String) -> Unit,
    /** Yardım ekranı; `send`: yeni "Yardım lazım" basışında `true` (12.5). */
    onOpenHelp: (eventId: String, send: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EarthquakeDetailViewModel = viewModel(factory = EarthquakeDetailViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    EarthquakeDetailContent(
        uiState = uiState,
        onBack = onBack,
        onEarthquakeClick = onEarthquakeClick,
        feltActions = FeltActions(
            onOpenRatingSheet = viewModel::openRatingSheet,
            onDismissRatingSheet = viewModel::dismissRatingSheet,
            onSubmitFelt = viewModel::submitFelt,
            onSubmitNotFelt = viewModel::submitNotFelt,
            onRequestHelp = { uiState.earthquake?.let { onOpenHelp(it.eventId, true) } },
            onOpenHelpScreen = { uiState.earthquake?.let { onOpenHelp(it.eventId, false) } },
            onResolveHelp = viewModel::resolveHelp,
            onCallEmergency = { context.dialEmergency() },
            onGenerateDemo = viewModel::generateDemo,
            onClearDemo = viewModel::clearDemo,
        ),
        modifier = modifier,
    )
}

@Composable
fun EarthquakeDetailContent(
    uiState: EarthquakeDetailUiState,
    onBack: () -> Unit,
    onEarthquakeClick: (eventId: String) -> Unit,
    modifier: Modifier = Modifier,
    feltActions: FeltActions = FeltActions(),
) {
    val felt = uiState.felt
    if (felt.showRatingSheet && felt.eligibility == FeltEligibility.ELIGIBLE && uiState.earthquake != null) {
        FeltRatingSheet(
            initialIntensity = felt.myReport?.intensity,
            onSubmit = feltActions.onSubmitFelt,
            onDismiss = feltActions.onDismissRatingSheet,
        )
    }
    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = R.string.screen_earthquake_detail, onBack = onBack, iconRes = R.drawable.ic_seismograph) },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        val earthquake = uiState.earthquake
        when {
            uiState.isLoading -> Column(
                modifier = contentModifier,
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { CircularProgressIndicator() }

            earthquake == null -> NotFound(contentModifier)

            else -> DetailBody(
                earthquake = earthquake,
                nearby = uiState.nearby,
                nowMillis = uiState.nowMillis,
                distanceFromHomeKm = uiState.distanceFromHomeKm,
                felt = felt,
                feltActions = feltActions,
                onEarthquakeClick = onEarthquakeClick,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun DetailBody(
    earthquake: Earthquake,
    nearby: List<NearbyEarthquake>,
    nowMillis: Long,
    distanceFromHomeKm: Double?,
    felt: FeltUiState,
    feltActions: FeltActions,
    onEarthquakeClick: (eventId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 17 (tasarım "D"): özet kartı (rozet, yer, zaman, küçük harita, üç hücre), hissedilme, ayrıntılar.
        item(key = "summary") { SummaryCard(earthquake, nowMillis, distanceFromHomeKm) }
        item(key = "felt") { FeltSection(state = felt, actions = feltActions) }
        item(key = "info") { InfoCard(earthquake) }
        item(key = "nearby_title") { NearbyTitle() }
        if (nearby.isEmpty()) {
            item(key = "nearby_empty") {
                Text(
                    text = stringResource(R.string.detail_nearby_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(items = nearby, key = { it.earthquake.eventId }) { item ->
            NearbyCard(item = item, nowMillis = nowMillis, onClick = { onEarthquakeClick(item.earthquake.eventId) })
        }
    }
}

/** Özet (17): rozet + yer + zaman, küçük harita, altta üç hücre (derinlik · uzaklık · il/ilçe). */
@Composable
private fun SummaryCard(earthquake: Earthquake, nowMillis: Long, distanceFromHomeKm: Double?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MagnitudeBadge(magnitude = earthquake.magnitude, type = earthquake.magnitudeType, size = 64.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = earthquake.location.ifBlank { stringResource(R.string.earthquake_unknown_location) },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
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
            }
        }
        LocationMap(earthquake)
        Row(Modifier.height(IntrinsicSize.Min)) {
            SummaryCell(
                value = stringResource(R.string.detail_depth_value, formatOneDecimal(earthquake.depthKm)),
                label = stringResource(R.string.detail_cell_depth),
            )
            CellDivider()
            SummaryCell(
                value = distanceFromHomeKm?.let { stringResource(R.string.detail_depth_value, formatDistanceKm(it)) } ?: "–",
                label = stringResource(R.string.detail_cell_distance),
            )
            CellDivider()
            SummaryCell(
                value = earthquake.district ?: earthquake.province ?: "–",
                label = if (earthquake.district != null) earthquake.province.orEmpty() else stringResource(R.string.detail_cell_province),
            )
        }
        if (distanceFromHomeKm == null) {
            Text(
                text = stringResource(R.string.detail_distance_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun RowScope.SummaryCell(value: String, label: String) {
    Column(
        modifier = Modifier
            .weight(1f)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun CellDivider() {
    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** Ayrıntılar: büyüklük türü, tam saat, merkez üssü, AFAD kimliği. */
@Composable
private fun InfoCard(earthquake: Earthquake) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 4.dp)) {
            InfoRow(
                labelRes = R.string.detail_magnitude,
                value = if (earthquake.magnitudeType.isBlank()) {
                    formatMagnitude(earthquake.magnitude)
                } else {
                    stringResource(
                        R.string.detail_magnitude_value,
                        formatMagnitude(earthquake.magnitude),
                        earthquake.magnitudeType,
                    )
                },
            )
            InfoDivider()
            InfoRow(R.string.detail_time, TurkeyTime.formatDateTime(earthquake.timeMillis))
            InfoDivider()
            InfoRow(R.string.detail_coordinates, formatCoordinates(earthquake.latitude, earthquake.longitude))
            InfoDivider()
            InfoRow(R.string.detail_event_id, earthquake.eventId)
        }
    }
}

@Composable
private fun InfoRow(
    @StringRes labelRes: Int,
    value: String,
    isValueMuted: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isValueMuted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun InfoDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
}

/**
 * Merkez üssünü gösteren küçük, sabit harita (17: özet kartının içinde). Kaydırılamaz: sayfa kaydırılırken parmağın haritaya
 * takılmaması için üstüne dokunmaları yutan şeffaf bir katman konur.
 */
@Composable
private fun LocationMap(earthquake: Earthquake) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp),
    ) {
        EarthquakeMap(
            earthquakes = listOf(earthquake),
            selectedEventId = earthquake.eventId,
            initialCamera = MapCamera(earthquake.latitude, earthquake.longitude, zoom = LOCATION_MAP_ZOOM),
            interactive = false,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(Unit) {},
        )
        OsmAttribution(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp),
        )
    }
}

/** İl düzeyinde bir bakış: merkez üssü ve çevresindeki ilçeler görünür. */
private const val LOCATION_MAP_ZOOM = 8.0

@Composable
private fun NearbyTitle() {
    Column(
        modifier = Modifier.padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(text = stringResource(R.string.detail_nearby_title), style = MaterialTheme.typography.titleMedium)
        Text(
            text = stringResource(
                R.string.detail_nearby_scope,
                EarthquakeDetailViewModel.NEARBY_RADIUS_KM.toInt(),
                EarthquakeDetailViewModel.NEARBY_WINDOW_DAYS,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NearbyCard(
    item: NearbyEarthquake,
    nowMillis: Long,
    onClick: () -> Unit,
) {
    val earthquake = item.earthquake
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MagnitudeBadge(magnitude = earthquake.magnitude, type = earthquake.magnitudeType, size = 48.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = earthquake.location.ifBlank { stringResource(R.string.earthquake_unknown_location) },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.earthquake_time_with_relative,
                        TurkeyTime.formatDateTimeShort(earthquake.timeMillis),
                        relativeTimeText(eventMillis = earthquake.timeMillis, nowMillis = nowMillis),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.detail_nearby_distance, formatOneDecimal(item.distanceKm)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NotFound(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.detail_not_found_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.detail_not_found_message, EarthquakeSyncPolicy.RETENTION_DAYS),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

// ---------- Önizlemeler ----------

private const val PREVIEW_NOW = 1_795_864_980_000L // 28.11.2026 14:23 (Türkiye saati)

private val previewEarthquake = Earthquake(
    "735641", PREVIEW_NOW - 5 * 3_600_000, 37.13, 27.87, 7.36, 4.6, "Mw", "Milas (Muğla)", "Muğla", "Milas",
)

private val previewNearby = listOf(
    NearbyEarthquake(
        Earthquake("735650", PREVIEW_NOW - 4 * 3_600_000, 37.20, 27.80, 8.1, 2.4, "ML", "Milas (Muğla)", "Muğla", "Milas"),
        distanceKm = 9.8,
    ),
    NearbyEarthquake(
        Earthquake("735512", PREVIEW_NOW - 3 * 86_400_000, 37.01, 28.10, 6.2, 3.1, "ML", "Yatağan (Muğla)", "Muğla", "Yatağan"),
        distanceKm = 23.6,
    ),
)

@Preview(name = "Detay", showBackground = true, heightDp = 1100)
@Composable
private fun EarthquakeDetailPreview() {
    SarsintiTheme {
        EarthquakeDetailContent(
            uiState = EarthquakeDetailUiState(
                isLoading = false,
                earthquake = previewEarthquake,
                nearby = previewNearby,
                nowMillis = PREVIEW_NOW,
            ),
            onBack = {},
            onEarthquakeClick = {},
        )
    }
}

@Preview(name = "Detay · koyu · yakında deprem yok", showBackground = true, heightDp = 1000)
@Composable
private fun EarthquakeDetailDarkPreview() {
    SarsintiTheme(darkTheme = true) {
        EarthquakeDetailContent(
            uiState = EarthquakeDetailUiState(isLoading = false, earthquake = previewEarthquake, nowMillis = PREVIEW_NOW),
            onBack = {},
            onEarthquakeClick = {},
        )
    }
}

@Preview(name = "Bulunamadı", showBackground = true)
@Composable
private fun EarthquakeDetailNotFoundPreview() {
    SarsintiTheme {
        EarthquakeDetailContent(
            uiState = EarthquakeDetailUiState(isLoading = false),
            onBack = {},
            onEarthquakeClick = {},
        )
    }
}
