package com.ilkimeren.sarsinti.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ilkimeren.sarsinti.R

/** OSM'nin telif ve lisans (ODbL) sayfası. */
const val OSM_COPYRIGHT_URL = "https://www.openstreetmap.org/copyright"

/**
 * "© OpenStreetMap" atfı (17, kullanıcı kararı): kısa biçim, dokununca OSM'nin lisans sayfası açılır.
 * OSM'nin atıf kuralları kısa biçimi, lisans sayfasına bağlantı verilmesi koşuluyla kabul ediyor.
 * Harita, detaydaki küçük harita, harita seçici ve toplanma alanları ekranı ortak kullanır.
 */
@Composable
fun OsmAttribution(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Surface(
        onClick = { runCatching { uriHandler.openUri(OSM_COPYRIGHT_URL) } },
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
        contentColor = MaterialTheme.colorScheme.primary,
    ) {
        Text(
            text = stringResource(R.string.map_attribution),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
