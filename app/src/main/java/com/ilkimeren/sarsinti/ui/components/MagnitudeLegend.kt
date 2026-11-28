package com.ilkimeren.sarsinti.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.MagnitudeLevel

/** Büyüklük renk kodunun açıklaması. Harita ve liste ekranlarında da kullanılacak. */
@Composable
fun MagnitudeLegend(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.magnitude_legend_title),
            style = MaterialTheme.typography.titleSmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MagnitudeLevel.entries.forEach { level ->
                MagnitudeChip(level = level)
            }
        }
    }
}

@Composable
private fun MagnitudeChip(level: MagnitudeLevel) {
    val colors = SarsintiTheme.magnitudeColors.forLevel(level)
    Surface(
        color = colors.container,
        contentColor = colors.content,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = stringResource(level.labelRes),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@get:StringRes
private val MagnitudeLevel.labelRes: Int
    get() = when (this) {
        MagnitudeLevel.MINOR -> R.string.magnitude_minor
        MagnitudeLevel.LIGHT -> R.string.magnitude_light
        MagnitudeLevel.MODERATE -> R.string.magnitude_moderate
        MagnitudeLevel.STRONG -> R.string.magnitude_strong
    }

@Preview(name = "Açık", showBackground = true)
@Composable
private fun MagnitudeLegendLightPreview() {
    SarsintiTheme(darkTheme = false) {
        Surface { MagnitudeLegend(Modifier.padding(16.dp)) }
    }
}

@Preview(name = "Koyu", showBackground = true)
@Composable
private fun MagnitudeLegendDarkPreview() {
    SarsintiTheme(darkTheme = true) {
        Surface { MagnitudeLegend(Modifier.padding(16.dp)) }
    }
}
