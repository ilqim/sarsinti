package com.ilkimeren.sarsinti.ui.map

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.width
import com.ilkimeren.sarsinti.ui.components.SlidingIndicator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.ilkimeren.sarsinti.ui.components.OsmAttribution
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
) {
    // Bilgi kartı açıkken geri tuşu önce kartı kapatır.
    BackHandler(enabled = uiState.selected != null) { onSelectEarthquake(null) }

    // osmdroid'in MapView'ı kendi sınırlarının dışına da çizer; kırpılmazsa üstteki
    // "Liste | Harita" satırını örter (12.5 cihaz denemesi).
    Box(
        modifier = modifier
            .fillMaxSize()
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

        // 17b (kullanıcı isteği): zaman seçici ve deprem sayısı haritanın orta üstünde.
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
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
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 17f (Animasyonlar): kart alttan kayarak gelir ve kayarak kapanır; başka bir işarete
            // geçilince yalnızca içerik değişir.
            AnimatedContent(
                targetState = uiState.selected,
                contentKey = { it?.eventId },
                transitionSpec = {
                    val transform = if (initialState != null && targetState != null) {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    } else {
                        (slideInVertically(tween(260)) { height -> height } + fadeIn(tween(260)))
                            .togetherWith(slideOutVertically(tween(200)) { height -> height } + fadeOut(tween(200)))
                    }
                    transform.using(SizeTransform(clip = false))
                },
                label = "mapInfoCard",
            ) { earthquake ->
                if (earthquake != null) {
                    EarthquakeInfoCard(
                        earthquake = earthquake,
                        nowMillis = uiState.nowMillis,
                        onClose = { onSelectEarthquake(null) },
                        onOpen = { onOpenEarthquake(earthquake.eventId) },
                    )
                }
            }
            // 17b: küçük toplanma alanı tik kutusu sol altta; OSM atfı sağ altta, her zaman görünür
            // (dokununca lisans sayfası).
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    AssemblyToggle(checked = uiState.showAssemblyAreas, onToggle = onAssemblyToggle)
                }
                OsmAttribution()
            }
        }
    }
}

/**
 * 24 saat / 7 gün (17, tasarım "D"): beyaz hap içinde, seçili olan koyu mavi.
 * 17f: koyu mavi gösterge seçilene kayarak geçer.
 */
@Composable
private fun TimeRangeSelector(
    selected: TimeRange,
    onSelect: (TimeRange) -> Unit,
) {
    // Büyük yazı tipinde "24 saat" sığsın diye genişlik yazı ölçeğiyle büyür (17g).
    val segmentWidth = 84.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.8f)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 3.dp,
    ) {
        Box(Modifier.padding(3.dp)) {
            Box(Modifier.matchParentSize()) {
                SlidingIndicator(
                    index = TimeRange.entries.indexOf(selected),
                    segmentWidth = segmentWidth,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(9.dp),
                )
            }
            Row(Modifier.selectableGroup()) {
                TimeRange.entries.forEach { range ->
                    val isSelected = range == selected
                    val content by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "timeRangeText",
                    )
                    Box(
                        modifier = Modifier
                            .width(segmentWidth)
                            .heightIn(min = 36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(range) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(range.chipLabelRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = content,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Toplanma alanı katmanı (17, 17b kullanıcı isteği): küçük "Toplanma alanları" tik kutusu; işaretliyse
 * gösterilir. Yazının yanındaki camgöbeği kare haritadaki işaretin açıklamasıdır.
 */
@Composable
private fun AssemblyToggle(checked: Boolean, onToggle: (Boolean) -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.95f),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onToggle)
                .heightIn(min = 36.dp)
                .padding(start = 2.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                modifier = Modifier
                    .scale(0.8f)
                    .padding(horizontal = 4.dp),
            )
            Box(
                Modifier
                    .size(8.dp)
                    .background(AssemblyAreaColor, RoundedCornerShape(2.dp)),
            )
            Text(
                stringResource(R.string.map_assembly_toggle),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 5.dp),
            )
        }
    }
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
