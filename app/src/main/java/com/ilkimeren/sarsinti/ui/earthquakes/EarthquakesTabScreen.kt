package com.ilkimeren.sarsinti.ui.earthquakes

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.map.MapScreen
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

/** Depremler sekmesinin iki görünümü (12.5). */
enum class EarthquakesView(@StringRes val labelRes: Int) {
    LIST(R.string.earthquakes_view_list),
    MAP(R.string.earthquakes_view_map),
}

/**
 * Seçili görünüm, Depremler sekmesinin ilk ekranının `SavedStateHandle`'ında bu anahtarla tutulur:
 * sekme değişince ve detaydan dönünce korunur; seçili sekmeye tekrar dokununca Liste'ye döner
 * (`SarsintiApp`).
 */
const val EARTHQUAKES_VIEW_KEY = "earthquakesView"

/**
 * Depremler sekmesinin ilk ekranı (12.5, kullanıcı onayı): başlığın altında "Liste | Harita".
 * Liste ve harita kendi ekranları ve ViewModel'leriyle aynen kalır; ikisi de aynı detay rotasını
 * açar. Seçim yalnızca görünüm durumudur (ViewModel gerekmez).
 */
@Composable
fun EarthquakesTabScreen(
    view: EarthquakesView,
    onViewChange: (EarthquakesView) -> Unit,
    onEarthquakeClick: (eventId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val switcher: @Composable () -> Unit = { EarthquakesViewSwitcher(selected = view, onSelect = onViewChange) }
    when (view) {
        EarthquakesView.LIST -> EarthquakesScreen(
            onEarthquakeClick = onEarthquakeClick,
            modifier = modifier,
            viewSwitcher = switcher,
        )
        EarthquakesView.MAP -> MapScreen(
            onOpenEarthquake = onEarthquakeClick,
            modifier = modifier,
            viewSwitcher = switcher,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EarthquakesViewSwitcher(
    selected: EarthquakesView,
    onSelect: (EarthquakesView) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        val options = EarthquakesView.entries
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = { Text(stringResource(option.labelRes)) },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EarthquakesViewSwitcherPreview() {
    SarsintiTheme {
        EarthquakesViewSwitcher(selected = EarthquakesView.MAP, onSelect = {})
    }
}
