package com.ilkimeren.sarsinti.ui.location

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.LocationSource
import com.ilkimeren.sarsinti.data.model.Province
import com.ilkimeren.sarsinti.ui.components.ProvincePickerDialog
import com.ilkimeren.sarsinti.ui.components.formatCoordinates
import com.ilkimeren.sarsinti.ui.map.MapCamera
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

/** Konumum bölümü: kendi ViewModel'ini alır; ilk açılışta ve Ayarlar'da aynısı kullanılır. */
@Composable
fun HomeLocationSection(
    modifier: Modifier = Modifier,
    viewModel: HomeLocationViewModel = viewModel(factory = HomeLocationViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // İzin ve "Konum açılsın mı?" sorusu ekran katmanının işi; ikisi de tamamsa ViewModel konumu alır.
    val requestLocationService = rememberLocationSettingsRequest(
        onReady = viewModel::locateWithGps,
        onDeclined = viewModel::onLocationServiceDeclined,
    )
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        if (results.values.any { it }) requestLocationService() else viewModel.onPermissionDenied()
    }
    HomeLocationContent(
        uiState = uiState,
        onUseGps = {
            val granted = LOCATION_PERMISSIONS.any {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
            if (granted) requestLocationService() else permissionLauncher.launch(LOCATION_PERMISSIONS)
        },
        onSelectFromList = viewModel::selectFromList,
        onSelectFromMap = viewModel::selectFromMap,
        modifier = modifier,
    )
}

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

@Composable
fun HomeLocationContent(
    uiState: HomeLocationUiState,
    onUseGps: () -> Unit,
    onSelectFromList: (Province, String?) -> Unit,
    onSelectFromMap: (Double, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showList by rememberSaveable { mutableStateOf(false) }
    var showMap by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CurrentLocationCard(uiState.current)
        Button(
            onClick = onUseGps,
            enabled = !uiState.isWorking,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (uiState.isWorking) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.location_working), modifier = Modifier.padding(start = 8.dp))
            } else {
                Text(stringResource(R.string.location_use_gps))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { showList = true },
                enabled = !uiState.isWorking && uiState.provinces.isNotEmpty(),
                modifier = Modifier.weight(1f),
            ) { Text(stringResource(R.string.location_from_list)) }
            OutlinedButton(
                onClick = { showMap = true },
                enabled = !uiState.isWorking,
                modifier = Modifier.weight(1f),
            ) { Text(stringResource(R.string.location_from_map)) }
        }
        uiState.message?.let { message ->
            Text(
                text = stringResource(message.textRes),
                style = MaterialTheme.typography.bodyMedium,
                color = if (message == LocationMessage.SAVED) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }
        Text(
            text = stringResource(R.string.location_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showList) {
        ProvincePickerDialog(
            provinces = uiState.provinces,
            withDistricts = true,
            onSelect = { province, district ->
                showList = false
                onSelectFromList(province, district)
            },
            onDismiss = { showList = false },
        )
    }
    if (showMap) {
        MapPickerDialog(
            initialCamera = uiState.current?.let { MapCamera(it.latitude, it.longitude, zoom = 10.0) }
                ?: MapCamera.TURKEY,
            onSelect = { latitude, longitude ->
                showMap = false
                onSelectFromMap(latitude, longitude)
            },
            onDismiss = { showMap = false },
        )
    }
}

@Composable
private fun CurrentLocationCard(current: HomeLocation?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.location_current_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = current?.let { homeLocationTitle(it) } ?: stringResource(R.string.location_not_set),
                style = MaterialTheme.typography.titleMedium,
            )
            if (current != null) {
                Text(
                    text = stringResource(current.source.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** "Çankaya, Ankara", yalnızca il ya da koordinat. */
@Composable
fun homeLocationTitle(location: HomeLocation): String = when {
    location.district != null && location.province != null ->
        stringResource(R.string.location_district_province, location.district, location.province)
    location.province != null -> location.province
    else -> stringResource(
        R.string.location_coordinates,
        formatCoordinates(location.latitude, location.longitude),
    )
}

@get:StringRes
private val LocationSource.descriptionRes: Int
    get() = when (this) {
        LocationSource.GPS -> R.string.location_source_gps
        LocationSource.LIST -> R.string.location_source_list
        LocationSource.MAP -> R.string.location_source_map
    }

@get:StringRes
private val LocationMessage.textRes: Int
    get() = when (this) {
        LocationMessage.SAVED -> R.string.location_saved
        LocationMessage.NO_PERMISSION -> R.string.location_no_permission
        LocationMessage.LOCATION_OFF -> R.string.location_off
        LocationMessage.UNAVAILABLE -> R.string.location_unavailable
    }

@Preview(showBackground = true)
@Composable
private fun HomeLocationContentPreview() {
    SarsintiTheme {
        HomeLocationContent(
            uiState = HomeLocationUiState(
                current = HomeLocation(39.9, 32.85, "Ankara", "Çankaya", LocationSource.LIST),
                message = LocationMessage.SAVED,
            ),
            onUseGps = {},
            onSelectFromList = { _, _ -> },
            onSelectFromMap = { _, _ -> },
            modifier = Modifier.padding(16.dp),
        )
    }
}
