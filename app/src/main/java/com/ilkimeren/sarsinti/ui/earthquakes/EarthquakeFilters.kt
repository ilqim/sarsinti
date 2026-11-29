package com.ilkimeren.sarsinti.ui.earthquakes

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.DISTANCE_FILTER_OPTIONS_KM
import com.ilkimeren.sarsinti.data.model.EarthquakeFilter
import com.ilkimeren.sarsinti.data.model.MagnitudeFilter
import com.ilkimeren.sarsinti.data.model.TimeRange
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy
import com.ilkimeren.sarsinti.ui.components.formatMagnitude
import com.ilkimeren.sarsinti.ui.theme.MagnitudeColorPair
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.ProvinceSearch

/** Filtre panelinden ViewModel'e giden kullanıcı eylemleri. */
data class FilterActions(
    val onTimeRangeChange: (TimeRange) -> Unit,
    val onMagnitudeChange: (MagnitudeFilter) -> Unit,
    val onProvinceChange: (String?) -> Unit,
    val onMaxDistanceChange: (Int?) -> Unit,
    val onReset: () -> Unit,
) {
    companion object {
        val None = FilterActions({}, {}, {}, {}, {})
    }
}

/**
 * Üst çubuğun sağındaki "Filtreler" düğmesi: filtreleri değiştirmenin tek yolu.
 * Varsayılandan farklı filtre varsa sayısı rozetle gösterilir.
 */
@Composable
fun FiltersButton(
    activeCount: Int,
    onClick: () -> Unit,
) {
    // 17: açık mavi hap düğme (tasarım "D").
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.padding(end = 8.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_tune),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.IconSize),
        )
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Text(stringResource(R.string.filter_sheet_title))
        if (activeCount > 0) {
            Spacer(Modifier.size(6.dp))
            Badge(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { Text(activeCount.toString()) }
        }
    }
}

/**
 * Seçili filtreler, soldan sağa kutular halinde. Yalnızca bilgi verir: dokunulamaz, filtreler
 * yalnızca "Filtreler" panelinden değişir. Kutular nötr renktedir; yalnızca büyüklük kutusu
 * seçilen alt sınırın renk koduyla boyanır (M2+ yeşil, M3+ sarı, M4+ turuncu, M5+ kırmızı).
 * Satıra sığmazsa alt satıra geçer. Uzaklık kutusu yalnızca uzaklık sınırı seçiliyken görünür.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppliedFilters(
    filter: EarthquakeFilter,
    modifier: Modifier = Modifier,
) {
    val magnitudeColors = SarsintiTheme.magnitudeColors.forMagnitude(filter.magnitude.minMagnitude)
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FilterLabel(text = stringResource(filter.timeRange.titleRes))
        FilterLabel(
            text = stringResource(R.string.filter_label_magnitude, formatMagnitude(filter.magnitude.minMagnitude)),
            colors = magnitudeColors,
        )
        FilterLabel(text = filter.province ?: stringResource(R.string.filter_province_all))
        filter.maxDistanceKm?.let { km ->
            FilterLabel(text = stringResource(R.string.distance_km_within, km))
        }
    }
}

/** [colors] verilmezse nötr kutu. */
@Composable
private fun FilterLabel(text: String, colors: MagnitudeColorPair? = null) {
    // 17: hap biçimli; nötr kutular kart renginde (tasarım "D").
    Surface(
        shape = CircleShape,
        color = colors?.container ?: MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = colors?.content ?: MaterialTheme.colorScheme.onSurface,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/** Alttan açılan filtre paneli. Seçimler anında uygulanır; "Tamam" yalnızca paneli kapatır. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSheet(
    filter: EarthquakeFilter,
    provinces: List<String>,
    hasHomeLocation: Boolean,
    actions: FilterActions,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        FilterSheetContent(
            filter = filter,
            provinces = provinces,
            hasHomeLocation = hasHomeLocation,
            actions = actions,
            onDone = onDismiss,
        )
    }
}

@Composable
private fun FilterSheetContent(
    filter: EarthquakeFilter,
    provinces: List<String>,
    hasHomeLocation: Boolean,
    actions: FilterActions,
    onDone: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 16.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.filter_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = actions.onReset, enabled = !filter.isDefault) {
                Text(stringResource(R.string.filter_reset))
            }
        }

        FilterSection(titleRes = R.string.filter_section_time) {
            ChoiceChips(
                options = TimeRange.entries,
                selected = filter.timeRange,
                label = { stringResource(it.chipLabelRes) },
                onSelect = actions.onTimeRangeChange,
            )
        }

        FilterSection(titleRes = R.string.filter_section_magnitude) {
            ChoiceChips(
                options = MagnitudeFilter.entries,
                selected = filter.magnitude,
                label = { stringResource(it.labelRes) },
                onSelect = actions.onMagnitudeChange,
            )
            Text(
                text = stringResource(R.string.filter_min_magnitude_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        FilterSection(titleRes = R.string.filter_section_province) {
            ProvinceField(
                selected = filter.province,
                provinces = provinces,
                onSelect = actions.onProvinceChange,
            )
        }

        FilterSection(titleRes = R.string.filter_section_distance) {
            if (hasHomeLocation) {
                ChoiceChips(
                    options = listOf<Int?>(null) + DISTANCE_FILTER_OPTIONS_KM,
                    selected = filter.maxDistanceKm,
                    label = { km ->
                        if (km == null) {
                            stringResource(R.string.filter_distance_any)
                        } else {
                            stringResource(R.string.distance_km_option, km)
                        }
                    },
                    onSelect = actions.onMaxDistanceChange,
                )
            } else {
                Text(
                    text = stringResource(R.string.filter_distance_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.filter_done))
        }
    }
}

@Composable
private fun FilterSection(
    @StringRes titleRes: Int,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = stringResource(titleRes), style = MaterialTheme.typography.titleSmall)
        content()
    }
}

/** Tek seçimli çip grubu; sığmayan çipler alt satıra geçer (yana kaydırma yok). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceChips(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val isSelected = option == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

/**
 * İl seçimi: panelde yalnızca seçili il tek satırda görünür; dokununca aramalı il listesi ayrı
 * bir pencerede açılır (panel kaydırılırken liste yanlışlıkla kaydırılmasın diye, 06).
 */
@Composable
private fun ProvinceField(
    selected: String?,
    provinces: List<String>,
    onSelect: (String?) -> Unit,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    OutlinedCard(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = selected ?: stringResource(R.string.filter_province_all),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Icon(painter = painterResource(R.drawable.ic_chevron_right), contentDescription = null)
        }
    }
    if (showDialog) {
        ProvinceFilterDialog(
            selected = selected,
            provinces = provinces,
            onSelect = { province ->
                showDialog = false
                onSelect(province)
            },
            onDismiss = { showDialog = false },
        )
    }
}

/**
 * Önbellekte deprem bulunan iller, Türkçe alfabe sırasıyla. Üstteki kutuya yazarak aranır
 * ("mu" → Muğla, Muş); seçim uygulanır ve pencere kapanır.
 */
@Composable
private fun ProvinceFilterDialog(
    selected: String?,
    provinces: List<String>,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(provinces, query) { ProvinceSearch.filter(provinces, query) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, tonalElevation = 6.dp) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.picker_province_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.filter_province_search)) },
                    leadingIcon = { Icon(painter = painterResource(R.drawable.ic_search), contentDescription = null) },
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .padding(top = 8.dp),
                ) {
                    if (query.isBlank()) {
                        item(key = "all") {
                            ProvinceRow(
                                text = stringResource(R.string.filter_province_all),
                                isSelected = selected == null,
                                onClick = { onSelect(null) },
                            )
                        }
                    }
                    items(matches, key = { it }) { province ->
                        ProvinceRow(
                            text = province,
                            isSelected = province == selected,
                            onClick = { onSelect(province) },
                        )
                    }
                    if (matches.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                text = stringResource(R.string.filter_province_no_match, EarthquakeSyncPolicy.RETENTION_DAYS),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.padding(top = 8.dp)) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    }
}

@Composable
private fun ProvinceRow(text: String, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (isSelected) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@get:StringRes
val TimeRange.chipLabelRes: Int
    get() = when (this) {
        TimeRange.LAST_24_HOURS -> R.string.time_range_24h
        TimeRange.LAST_7_DAYS -> R.string.time_range_7d
    }

/** Liste başlığındaki "Son 7 gün" gibi metin. */
@get:StringRes
val TimeRange.titleRes: Int
    get() = when (this) {
        TimeRange.LAST_24_HOURS -> R.string.time_range_24h_title
        TimeRange.LAST_7_DAYS -> R.string.time_range_7d_title
    }

@get:StringRes
val MagnitudeFilter.labelRes: Int
    get() = when (this) {
        MagnitudeFilter.ALL -> R.string.magnitude_filter_all
        MagnitudeFilter.M3_PLUS -> R.string.magnitude_filter_m3
        MagnitudeFilter.M4_PLUS -> R.string.magnitude_filter_m4
        MagnitudeFilter.M5_PLUS -> R.string.magnitude_filter_m5
    }

// ---------- Önizlemeler ----------

@Preview(name = "Seçili filtreler", showBackground = true)
@Composable
private fun AppliedFiltersPreview() {
    SarsintiTheme {
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppliedFilters(filter = EarthquakeFilter())
            AppliedFilters(filter = EarthquakeFilter(TimeRange.LAST_24_HOURS, MagnitudeFilter.M3_PLUS, "Muğla", 100))
            FiltersButton(activeCount = 3, onClick = {})
        }
    }
}

@Preview(name = "Filtre paneli", showBackground = true)
@Composable
private fun FilterSheetContentPreview() {
    SarsintiTheme {
        FilterSheetContent(
            filter = EarthquakeFilter(timeRange = TimeRange.LAST_24_HOURS, magnitude = MagnitudeFilter.M3_PLUS),
            provinces = listOf("Balıkesir", "Bitlis", "Çanakkale", "Malatya", "Muğla"),
            hasHomeLocation = true,
            actions = FilterActions.None,
            onDone = {},
        )
    }
}
