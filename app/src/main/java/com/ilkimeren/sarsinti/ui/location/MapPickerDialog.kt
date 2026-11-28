package com.ilkimeren.sarsinti.ui.location

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.map.EarthquakeMap
import com.ilkimeren.sarsinti.ui.map.MapCamera

/**
 * Haritadan konum seçimi: harita kaydırılır, ortadaki işaretin altındaki nokta seçilir.
 * Seçilen merkezin il/ilçesi sonra Geocoder ile bulunur.
 */
@Composable
fun MapPickerDialog(
    initialCamera: MapCamera,
    onSelect: (latitude: Double, longitude: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    // Haritanın anlık merkezi yalnızca bu pencerenin görünüm durumu.
    var camera by remember { mutableStateOf(initialCamera) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                EarthquakeMap(
                    earthquakes = emptyList(),
                    selectedEventId = null,
                    initialCamera = initialCamera,
                    onCameraChanged = { camera = it },
                    modifier = Modifier.fillMaxSize(),
                )
                // Ortadaki işaret
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(22.dp)
                        .border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(7.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(12.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                ) {
                    Text(
                        text = stringResource(R.string.map_picker_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    ) {
                        Text(
                            text = stringResource(R.string.map_attribution),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                        ) { Text(stringResource(R.string.action_cancel)) }
                        Button(
                            onClick = { onSelect(camera.latitude, camera.longitude) },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(R.string.map_picker_select)) }
                    }
                }
            }
        }
    }
}
