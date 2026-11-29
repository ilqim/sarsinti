package com.ilkimeren.sarsinti.ui.assembly

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.AssemblyArea
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.LocationSource
import com.ilkimeren.sarsinti.data.model.NearbyAssemblyArea
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.components.formatDistanceKm
import com.ilkimeren.sarsinti.ui.location.rememberLocationSettingsRequest
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.AssemblyAreaPolicy

/** Ekrandaki işlemler; önizlemede boş bırakılır. */
data class AssemblyActions(
    val onSourceChange: (AssemblySource) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onRequestPermission: () -> Unit = {},
    val onTurnOnLocation: () -> Unit = {},
    val onSetHome: () -> Unit = {},
    val onDirections: (NearbyAssemblyArea, String) -> Unit = { _, _ -> },
    val onEDevlet: () -> Unit = {},
)

/**
 * Toplanma Alanları (15). Kullanıcı genellikle tedirgin ya da acele içindedir: en yakın alan en
 * üstte, adı ve uzaklığı büyük, "Yol tarifi" tek dokunuşta. Veri OpenStreetMap'ten geldiği için
 * eksik olabilir; e-Devlet'teki resmî sorgu her durumda bir dokunuş uzaktadır.
 */
@Composable
fun AssemblyAreasScreen(
    onBack: () -> Unit,
    onSetHome: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AssemblyAreasViewModel = viewModel(factory = AssemblyAreasViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.retry() }
    val requestLocationOn = rememberLocationSettingsRequest(onReady = viewModel::retry, onDeclined = {})
    AssemblyAreasContent(
        uiState = uiState,
        onBack = onBack,
        actions = AssemblyActions(
            onSourceChange = viewModel::setSource,
            onRetry = viewModel::retry,
            onRequestPermission = { permissionLauncher.launch(LOCATION_PERMISSIONS) },
            onTurnOnLocation = requestLocationOn,
            onSetHome = onSetHome,
            onDirections = { nearby, label ->
                context.openAssemblyDirections(nearby.area.latitude, nearby.area.longitude, label)
            },
            onEDevlet = { context.openEDevletAssembly() },
        ),
        modifier = modifier,
    )
}

@Composable
fun AssemblyAreasContent(
    uiState: AssemblyAreasUiState,
    onBack: () -> Unit,
    actions: AssemblyActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = R.string.screen_assembly_areas, onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            SourceSelector(uiState, actions.onSourceChange)
            // Overpass'tan tazelenirken ince bir çizgi; liste beklemez (15b).
            if (uiState.updating) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Spacer(Modifier.height(4.dp))
            }
            when (val list = uiState.list) {
                is AssemblyListState.Found -> FoundList(list, actions)
                else -> MessageState(list, actions)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceSelector(uiState: AssemblyAreasUiState, onChange: (AssemblySource) -> Unit) {
    Column(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val options = AssemblySource.entries
            options.forEachIndexed { index, source ->
                SegmentedButton(
                    selected = source == uiState.source,
                    onClick = { onChange(source) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    label = {
                        Text(
                            stringResource(
                                when (source) {
                                    AssemblySource.HOME -> R.string.assembly_source_home
                                    AssemblySource.CURRENT -> R.string.assembly_source_current
                                },
                            ),
                        )
                    },
                )
            }
        }
        val origin = when (uiState.source) {
            AssemblySource.HOME -> uiState.homeLocation?.placeLabel()?.let {
                stringResource(R.string.assembly_origin_home, it)
            }
            AssemblySource.CURRENT -> stringResource(R.string.assembly_origin_current)
        }
        if (origin != null) {
            Text(origin, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FoundList(list: AssemblyListState.Found, actions: AssemblyActions) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "summary") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val radiusKm = list.radiusMeters / 1000
                if (list.expanded) {
                    Text(
                        stringResource(
                            R.string.assembly_found_expanded,
                            AssemblyAreaPolicy.SEARCH_RADII_METERS.first() / 1000,
                            radiusKm,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    stringResource(R.string.assembly_found_count, radiusKm, list.areas.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(list.areas, key = { it.area.osmKey }) { nearby ->
            AreaRow(nearby, actions)
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        }
        item(key = "note") { SourceNote(actions.onEDevlet) }
    }
}

@Composable
private fun AreaRow(nearby: NearbyAssemblyArea, actions: AssemblyActions) {
    val label = nearby.area.name ?: stringResource(R.string.assembly_unnamed)
    val directionsDesc = stringResource(R.string.assembly_directions_desc, label)
    ListItem(
        modifier = Modifier.clickable { actions.onDirections(nearby, label) },
        headlineContent = {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = if (nearby.area.name == null) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        },
        supportingContent = { Text(distanceText(nearby.distanceKm), style = MaterialTheme.typography.bodyLarge) },
        trailingContent = {
            FilledTonalButton(
                onClick = { actions.onDirections(nearby, label) },
                modifier = Modifier.semantics { contentDescription = directionsDesc },
            ) {
                Text(stringResource(R.string.assembly_directions))
            }
        },
    )
}

/** Yükleniyor, boş, hata, izin ve konum durumları: kısa açıklama + tek ana düğme. */
@Composable
private fun MessageState(list: AssemblyListState, actions: AssemblyActions) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (list) {
            AssemblyListState.Loading -> {
                CircularProgressIndicator()
                Message(stringResource(R.string.assembly_loading))
            }
            AssemblyListState.NoHome -> {
                Message(stringResource(R.string.assembly_no_home))
                Button(onClick = actions.onSetHome) { Text(stringResource(R.string.assembly_set_home)) }
                OutlinedButton(onClick = { actions.onSourceChange(AssemblySource.CURRENT) }) {
                    Text(stringResource(R.string.assembly_use_current))
                }
            }
            AssemblyListState.NeedsPermission -> {
                Message(stringResource(R.string.assembly_permission))
                Button(onClick = actions.onRequestPermission) {
                    Text(stringResource(R.string.assembly_permission_action))
                }
            }
            AssemblyListState.LocationOff -> {
                Message(stringResource(R.string.assembly_location_off))
                Button(onClick = actions.onTurnOnLocation) {
                    Text(stringResource(R.string.assembly_location_on_action))
                }
            }
            AssemblyListState.LocationUnavailable -> {
                Message(stringResource(R.string.assembly_location_unavailable))
                Button(onClick = actions.onRetry) { Text(stringResource(R.string.action_retry)) }
            }
            is AssemblyListState.Empty -> {
                Message(stringResource(R.string.assembly_empty, list.radiusMeters / 1000))
                Button(onClick = actions.onEDevlet) { Text(stringResource(R.string.assembly_edevlet)) }
            }
            is AssemblyListState.Found -> Unit
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun SourceNote(onEDevlet: () -> Unit) {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.assembly_source_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onEDevlet, contentPadding = PaddingValues(0.dp)) {
            Text(stringResource(R.string.assembly_edevlet))
        }
        Text(
            stringResource(R.string.map_attribution),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun distanceText(distanceKm: Double): String = if (distanceKm < 1.0) {
    stringResource(R.string.assembly_distance_m, AssemblyAreaPolicy.roundedMeters(distanceKm))
} else {
    stringResource(R.string.assembly_distance_km, formatDistanceKm(distanceKm))
}

/** "Çankaya, Ankara"; il/ilçe bilinmiyorsa `null`. */
fun HomeLocation.placeLabel(): String? = listOfNotNull(district, province).joinToString(", ").ifEmpty { null }

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

@Preview(showBackground = true)
@Composable
private fun AssemblyAreasPreview() {
    val areas = listOf(
        NearbyAssemblyArea(AssemblyArea("way/1", "Kuğulu Park", 39.90, 32.86), 0.42),
        NearbyAssemblyArea(AssemblyArea("node/2", null, 39.91, 32.85), 1.3),
        NearbyAssemblyArea(AssemblyArea("node/3", "Atatürk Lisesi Bahçesi", 39.92, 32.84), 2.6),
    )
    SarsintiTheme {
        AssemblyAreasContent(
            uiState = AssemblyAreasUiState(
                homeLocation = HomeLocation(39.9, 32.85, "Ankara", "Çankaya", LocationSource.LIST),
                list = AssemblyListState.Found(areas, 3_000, expanded = false),
            ),
            onBack = {},
            actions = AssemblyActions(),
        )
    }
}
