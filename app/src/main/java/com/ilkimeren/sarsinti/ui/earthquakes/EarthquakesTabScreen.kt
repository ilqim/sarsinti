package com.ilkimeren.sarsinti.ui.earthquakes

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clipToBounds
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.ui.components.PillSegmentedRow
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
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
 * Depremler sekmesinin ilk ekranı (12.5; 17f yeniden düzenlendi): üst çubuk ve "Liste | Harita"
 * sabit kalır, altındaki gövde (liste ya da harita) yana kayarak değişir (Animasyonlar tasarımı).
 * "Filtreler" düğmesi yalnızca listede görünür. Liste ve harita kendi ViewModel'leriyle çalışır.
 */
@Composable
fun EarthquakesTabScreen(
    view: EarthquakesView,
    onViewChange: (EarthquakesView) -> Unit,
    onEarthquakeClick: (eventId: String) -> Unit,
    modifier: Modifier = Modifier,
    listViewModel: EarthquakesViewModel = viewModel(factory = EarthquakesViewModel.Factory),
) {
    val listState by listViewModel.uiState.collectAsStateWithLifecycle()
    // Filtre panelinin açık olması yalnızca görünüm durumu; ekran döndürülünce de açık kalır.
    var showFilters by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            SarsintiTopBar(
                titleRes = R.string.nav_earthquakes,
                iconRes = R.drawable.ic_seismograph,
                actions = {
                    AnimatedVisibility(
                        visible = view == EarthquakesView.LIST && listState.showsList,
                        enter = fadeIn() + scaleIn(initialScale = 0.9f),
                        exit = fadeOut() + scaleOut(targetScale = 0.9f),
                    ) {
                        FiltersButton(
                            activeCount = listState.appliedFilter.activeCount,
                            onClick = { showFilters = true },
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            EarthquakesViewSwitcher(selected = view, onSelect = onViewChange)
            AnimatedContent(
                targetState = view,
                transitionSpec = {
                    // Harita sağda: Liste → Harita sola kayar, Harita → Liste sağa.
                    val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (slideInHorizontally(tween(SLIDE_MILLIS)) { width -> direction * width } + fadeIn(tween(SLIDE_MILLIS)))
                        .togetherWith(
                            slideOutHorizontally(tween(SLIDE_MILLIS)) { width -> -direction * width } +
                                fadeOut(tween(SLIDE_MILLIS)),
                        )
                },
                label = "earthquakesView",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds(),
            ) { target ->
                when (target) {
                    EarthquakesView.LIST -> EarthquakesScreen(
                        onEarthquakeClick = onEarthquakeClick,
                        showFilters = showFilters,
                        onShowFiltersChange = { showFilters = it },
                        viewModel = listViewModel,
                    )
                    EarthquakesView.MAP -> MapScreen(onOpenEarthquake = onEarthquakeClick)
                }
            }
        }
    }
}

private const val SLIDE_MILLIS = 300

/**
 * "Liste | Harita" (17, tasarım "D"): gri bir yuva içinde, seçili olan beyaz (koyu temada kart rengi)
 * ve koyu mavi yazılı. 17f: seçim göstergesi kayarak geçer.
 */
@Composable
fun EarthquakesViewSwitcher(
    selected: EarthquakesView,
    onSelect: (EarthquakesView) -> Unit,
    modifier: Modifier = Modifier,
) {
    PillSegmentedRow(
        options = EarthquakesView.entries,
        selected = selected,
        label = { stringResource(it.labelRes) },
        onSelect = onSelect,
        role = Role.Tab,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Preview(showBackground = true)
@Composable
private fun EarthquakesViewSwitcherPreview() {
    SarsintiTheme {
        EarthquakesViewSwitcher(selected = EarthquakesView.MAP, onSelect = {})
    }
}
