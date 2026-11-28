package com.ilkimeren.sarsinti.ui.statistics

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.CountBucket
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.EarthquakeStatistics
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.LocationSource
import com.ilkimeren.sarsinti.data.model.NearbyEarthquake
import com.ilkimeren.sarsinti.data.model.RegionSummary
import com.ilkimeren.sarsinti.data.model.StatisticsPeriod
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.components.formatDistanceKm
import com.ilkimeren.sarsinti.ui.components.formatMagnitude
import com.ilkimeren.sarsinti.ui.components.formatOneDecimal
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.MagnitudeLevel
import com.ilkimeren.sarsinti.util.StatisticsCalculator
import com.ilkimeren.sarsinti.util.TurkeyTime

@Composable
fun StatisticsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StatisticsViewModel = viewModel(factory = StatisticsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    StatisticsContent(
        uiState = uiState,
        onBack = onBack,
        onPeriodChange = viewModel::setPeriod,
        modifier = modifier,
    )
}

@Composable
fun StatisticsContent(
    uiState: StatisticsUiState,
    onBack: () -> Unit,
    onPeriodChange: (StatisticsPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = R.string.screen_statistics, onBack = onBack) },
    ) { innerPadding ->
        val stats = uiState.statistics
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "period") { PeriodSelector(uiState.period, onPeriodChange) }
            when {
                stats == null -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                stats.total == 0 -> item(key = "empty") {
                    Text(
                        text = stringResource(R.string.stats_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                }

                else -> {
                    item(key = "summary") { SummaryRow(stats, uiState.period) }
                    stats.region?.let { region ->
                        item(key = "region") { RegionCard(region) }
                    }
                    item(key = "chart") {
                        ChartCard(if (uiState.period.isHourly) R.string.stats_hourly_title else R.string.stats_daily_title) {
                            CountBarChart(stats.buckets, uiState.period)
                        }
                    }
                    item(key = "magnitudes") {
                        ChartCard(R.string.stats_magnitude_title) { MagnitudeBars(stats) }
                    }
                    item(key = "provinces") {
                        ChartCard(R.string.stats_provinces_title) { ProvinceBars(stats) }
                    }
                }
            }
            item(key = "note") {
                Text(
                    text = stringResource(
                        R.string.stats_note,
                        formatMagnitude(EarthquakeSyncPolicy.MIN_MAGNITUDE),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodSelector(
    selected: StatisticsPeriod,
    onSelect: (StatisticsPeriod) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        val options = StatisticsPeriod.entries
        options.forEachIndexed { index, period ->
            SegmentedButton(
                selected = period == selected,
                onClick = { onSelect(period) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = { Text(stringResource(period.labelRes)) },
            )
        }
    }
}

@Composable
private fun SummaryRow(stats: EarthquakeStatistics, period: StatisticsPeriod) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SummaryCard(
            label = stringResource(R.string.stats_total),
            value = stats.total.toString(),
            modifier = Modifier.weight(1f),
        )
        SummaryCard(
            label = stringResource(if (period.isHourly) R.string.stats_hourly_average else R.string.stats_daily_average),
            value = formatOneDecimal(stats.averagePerBucket),
            modifier = Modifier.weight(1f),
        )
        val strongest = stats.strongest
        SummaryCard(
            label = stringResource(R.string.stats_strongest),
            value = strongest?.let { "M" + formatMagnitude(it.magnitude) } ?: "–",
            detail = strongest?.let { it.province ?: it.location },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SummaryCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    Card(modifier = modifier) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge)
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Konumum çevresi: yarıçap içindeki sayı, en büyük ve en yakın deprem. */
@Composable
private fun RegionCard(region: RegionSummary) {
    ChartCard(R.string.stats_region_title) {
        Text(
            text = stringResource(R.string.stats_region_count, region.radiusKm, region.count),
            style = MaterialTheme.typography.bodyLarge,
        )
        region.strongest?.let { RegionRow(R.string.stats_region_strongest, it) }
        region.closest?.let { RegionRow(R.string.stats_region_closest, it) }
    }
}

@Composable
private fun RegionRow(@StringRes labelRes: Int, item: NearbyEarthquake) {
    val earthquake = item.earthquake
    Text(
        text = stringResource(
            labelRes,
            formatMagnitude(earthquake.magnitude),
            formatDistanceKm(item.distanceKm),
            earthquake.district ?: earthquake.province ?: earthquake.location,
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ChartCard(@StringRes titleRes: Int, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/**
 * Saatlik (24 saat) ya da günlük (7 gün) deprem sayısı çubuk grafiği. Bir çubuğa dokununca
 * o saatin/günün sayısı üstte yazar (varsayılan: en son çubuk).
 */
@Composable
private fun CountBarChart(buckets: List<CountBucket>, period: StatisticsPeriod) {
    var selectedIndex by remember(buckets.size) { mutableStateOf(buckets.lastIndex) }
    val shownIndex = selectedIndex.coerceIn(0, buckets.lastIndex)
    val max = (buckets.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    val barColor = MaterialTheme.colorScheme.primary
    val spacing = if (period.isHourly) 2.dp else 8.dp
    val labelStep = if (period.isHourly) HOURLY_LABEL_STEP else 1

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = bucketDescription(buckets[shownIndex], period), style = MaterialTheme.typography.bodyMedium)
        Text(
            text = stringResource(
                if (period.isHourly) R.string.stats_max_per_hour else R.string.stats_max_per_day,
                max,
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.Bottom,
        ) {
            buckets.forEachIndexed { index, bucket ->
                val description = bucketDescription(bucket, period)
                // Tüm sütun dokunulabilir; kısa çubuklar da seçilebilsin.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { selectedIndex = index }
                        .semantics { contentDescription = description },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight((bucket.count.toFloat() / max).coerceAtLeast(MIN_BAR_FRACTION))
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(if (index == shownIndex) barColor else barColor.copy(alpha = 0.45f)),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            buckets.forEachIndexed { index, bucket ->
                val showLabel = (buckets.lastIndex - index) % labelStep == 0
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (showLabel) {
                        Text(
                            text = if (period.isHourly) {
                                TurkeyTime.formatHour(bucket.start)
                            } else {
                                TurkeyTime.formatDayMonth(bucket.start.toLocalDate())
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.wrapContentWidth(unbounded = true),
                        )
                    }
                }
            }
        }
    }
}

/** "28 Kas: 17 deprem" ya da "28 Kas 14:00: 3 deprem". */
@Composable
private fun bucketDescription(bucket: CountBucket, period: StatisticsPeriod): String {
    val dayMonth = TurkeyTime.formatDayMonth(bucket.start.toLocalDate())
    val label = if (period.isHourly) "$dayMonth ${TurkeyTime.formatHour(bucket.start)}" else dayMonth
    return stringResource(R.string.stats_day_value, label, bucket.count)
}

@Composable
private fun MagnitudeBars(stats: EarthquakeStatistics) {
    val max = (stats.magnitudes.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    val colors = SarsintiTheme.magnitudeColors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.magnitudes.forEach { bucket ->
            HorizontalBar(
                label = stringResource(bucket.level.statsLabelRes),
                count = bucket.count,
                max = max,
                color = colors.forLevel(bucket.level).container,
            )
        }
    }
}

@Composable
private fun ProvinceBars(stats: EarthquakeStatistics) {
    if (stats.topProvinces.isEmpty()) {
        Text(
            text = stringResource(R.string.stats_provinces_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val max = stats.topProvinces.first().count.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.topProvinces.forEach { item ->
            HorizontalBar(
                label = item.province,
                count = item.count,
                max = max,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun HorizontalBar(label: String, count: Int, max: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(104.dp),
        )
        Box(
            Modifier
                .weight(1f)
                .height(18.dp),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((count.toFloat() / max).coerceAtLeast(if (count > 0) MIN_BAR_FRACTION else 0f))
                    .clip(RoundedCornerShape(4.dp))
                    .background(color),
            )
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(36.dp),
        )
    }
}

@get:StringRes
private val StatisticsPeriod.labelRes: Int
    get() = when (this) {
        StatisticsPeriod.LAST_24_HOURS -> R.string.time_range_24h_title
        StatisticsPeriod.LAST_7_DAYS -> R.string.time_range_7d_title
    }

@get:StringRes
private val MagnitudeLevel.statsLabelRes: Int
    get() = when (this) {
        MagnitudeLevel.MINOR -> R.string.stats_magnitude_minor
        MagnitudeLevel.LIGHT -> R.string.stats_magnitude_light
        MagnitudeLevel.MODERATE -> R.string.stats_magnitude_moderate
        MagnitudeLevel.STRONG -> R.string.stats_magnitude_strong
    }

private const val MIN_BAR_FRACTION = 0.02f
private const val HOURLY_LABEL_STEP = 6

// ---------- Önizleme ----------

@Preview(name = "İstatistikler", showBackground = true, heightDp = 1400)
@Composable
private fun StatisticsPreview() {
    val now = 1_795_864_980_000L
    val sample = listOf(2.1, 2.4, 2.6, 2.2, 3.1, 3.4, 2.9, 4.1, 2.3, 5.2, 2.0, 3.0).mapIndexed { i, mag ->
        Earthquake(
            i.toString(), now - i * 9 * 3_600_000L, 37.0, 28.0, 7.0, mag, "ML", "",
            listOf("Muğla", "Bitlis", "Malatya", "Balıkesir")[i % 4], null,
        )
    }
    SarsintiTheme {
        StatisticsContent(
            uiState = StatisticsUiState(
                statistics = StatisticsCalculator.calculate(
                    sample,
                    now,
                    StatisticsPeriod.LAST_7_DAYS,
                    home = HomeLocation(37.2, 28.3, "Muğla", null, LocationSource.LIST),
                ),
            ),
            onBack = {},
            onPeriodChange = {},
        )
    }
}
