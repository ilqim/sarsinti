package com.ilkimeren.sarsinti.ui.map

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.TimeRange
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy
import com.ilkimeren.sarsinti.ui.components.MagnitudeBadge
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.components.formatMagnitude
import com.ilkimeren.sarsinti.ui.components.formatOneDecimal
import com.ilkimeren.sarsinti.ui.components.relativeTimeText
import com.ilkimeren.sarsinti.ui.earthquakes.chipLabelRes
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.TurkeyTime

@Composable
fun MapScreen(
    onOpenEarthquake: (eventId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewSwitcher: @Composable () -> Unit = {},
    viewModel: MapViewModel = viewModel(factory = MapViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Ekran her öne geldiğinde veri eskiyse yenilenir (07: takılı kalan "internet yok" mesajı).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshIfStale() }
    MapContent(
        uiState = uiState,
        initialCamera = viewModel.camera,
        onCameraChanged = viewModel::onCameraChanged,
        onTimeRangeChange = viewModel::setTimeRange,
        onSelectEarthquake = viewModel::selectEarthquake,
        onOpenEarthquake = onOpenEarthquake,
        onAssemblyToggle = viewModel::setAssemblyAreasVisible,
        modifier = modifier,
        viewSwitcher = viewSwitcher,
    )
}

@Composable
fun MapContent(
    uiState: MapUiState,
    initialCamera: MapCamera,
    onCameraChanged: (MapCamera) -> Unit,
    onTimeRangeChange: (TimeRange) -> Unit,
    onSelectEarthquake: (eventId: String?) -> Unit,
    onOpenEarthquake: (eventId: String) -> Unit,
    modifier: Modifier = Modifier,
    onAssemblyToggle: (Boolean) -> Unit = {},
    /** "Liste | Harita" seçimi (12.5); başlığın hemen altında, haritanın üstünde. */
    viewSwitcher: @Composable () -> Unit = {},
) {
    // Bilgi kartı açıkken geri tuşu önce kartı kapatır.
    BackHandler(enabled = uiState.selected != null) { onSelectEarthquake(null) }

    Scaffold(
        modifier = modifier,
        // 12.5: harita Depremler sekmesinin içinde; başlık sekmeyle aynı.
        topBar = { SarsintiTopBar(titleRes = R.string.nav_earthquakes) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            viewSwitcher()
            // osmdroid'in MapView'ı kendi sınırlarının dışına da çizer; kırpılmazsa üstteki
            // "Liste | Harita" satırını örter (12.5 cihaz denemesi).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds(),
            ) {
                EarthquakeMap(
                    earthquakes = uiState.earthquakes,
                    selectedEventId = uiState.selected?.eventId,
                    initialCamera = initialCamera,
                    onCameraChanged = onCameraChanged,
                    onEarthquakeTap = { earthquake -> onSelectEarthquake(earthquake?.eventId) },
                    homeLocation = uiState.homeLocation,
                    assemblyAreas = uiState.assemblyAreas,
                    modifier = Modifier.fillMaxSize(),
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TimeRangeSelector(selected = uiState.timeRange, onSelect = onTimeRangeChange)
                    MapLabel(
                        text = stringResource(
                            R.string.map_count,
                            uiState.earthquakes.size,
                            formatMagnitude(EarthquakeSyncPolicy.MIN_MAGNITUDE),
                        ),
                    )
                    AssemblyToggle(checked = uiState.showAssemblyAreas, onToggle = onAssemblyToggle)
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.selected?.let { earthquake ->
                        EarthquakeInfoCard(
                            earthquake = earthquake,
                            nowMillis = uiState.nowMillis,
                            onClose = { onSelectEarthquake(null) },
                            onOpen = { onOpenEarthquake(earthquake.eventId) },
                        )
                    }
                    // OSM atfı zorunludur ve her zaman görünür kalır.
                    MapLabel(
                        text = stringResource(R.string.map_attribution),
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }
        }
    }
}

/** 24 saat / 7 gün: tek parça seçim çubuğu, seçim anında uygulanır. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeRangeSelector(
    selected: TimeRange,
    onSelect: (TimeRange) -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.padding(4.dp)) {
            val options = TimeRange.entries
            options.forEachIndexed { index, range ->
                SegmentedButton(
                    selected = range == selected,
                    onClick = { onSelect(range) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    label = { Text(stringResource(range.chipLabelRes)) },
                )
            }
        }
    }
}

/** Toplanma alanı katmanı düğmesi; renkli kare aynı zamanda haritadaki işaretin açıklamasıdır. */
@Composable
private fun AssemblyToggle(checked: Boolean, onToggle: (Boolean) -> Unit) {
    FilterChip(
        selected = checked,
        onClick = { onToggle(!checked) },
        label = { Text(stringResource(R.string.map_assembly_toggle)) },
        leadingIcon = {
            Box(
                Modifier
                    .size(12.dp)
                    .background(AssemblyAreaColor, RoundedCornerShape(2.dp)),
            )
        },
        colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = FilterChipDefaults.filterChipElevation(elevation = 2.dp),
    )
}

/** Haritanın üstünde okunaklı küçük yazı (deprem sayısı, OSM atfı). */
@Composable
private fun MapLabel(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/** İşaretçiye dokununca alttan görünen kart. */
@Composable
private fun EarthquakeInfoCard(
    earthquake: Earthquake,
    nowMillis: Long,
    onClose: () -> Unit,
    onOpen: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp)) {
            Row(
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
                            TurkeyTime.formatDateTimeShort(earthquake.timeMillis),
                            relativeTimeText(eventMillis = earthquake.timeMillis, nowMillis = nowMillis),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.earthquake_depth, formatOneDecimal(earthquake.depthKm)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) }
                Button(onClick = onOpen) { Text(stringResource(R.string.map_open_detail)) }
            }
        }
    }
}

// ---------- Önizlemeler ----------

private const val PREVIEW_NOW = 1_795_864_980_000L // 28.11.2026 14:23 (Türkiye saati)

@Preview(name = "Harita · kart açık", showBackground = true)
@Composable
private fun MapContentPreview() {
    val milas = Earthquake(
        "735641", PREVIEW_NOW - 5 * 3_600_000, 37.13, 27.87, 7.36, 4.6, "Mw", "Milas (Muğla)", "Muğla", "Milas",
    )
    SarsintiTheme {
        MapContent(
            uiState = MapUiState(earthquakes = listOf(milas), selected = milas, nowMillis = PREVIEW_NOW),
            initialCamera = MapCamera.TURKEY,
            onCameraChanged = {},
            onTimeRangeChange = {},
            onSelectEarthquake = {},
            onOpenEarthquake = {},
        )
    }
}
