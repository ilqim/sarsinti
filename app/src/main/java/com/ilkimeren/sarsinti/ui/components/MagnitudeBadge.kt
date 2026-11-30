package com.ilkimeren.sarsinti.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import java.util.Locale

/**
 * Renk kodlu büyüklük rozeti (bağlam 3.3). Liste kartlarında; ileride detay ekranı ve bildirim
 * önizlemelerinde de kullanılır.
 *
 * @param type Büyüklük türü (ML, Mw…); boşsa gösterilmez.
 */
@Composable
fun MagnitudeBadge(
    magnitude: Double,
    type: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    val colors = SarsintiTheme.magnitudeColors.forMagnitude(magnitude)
    val magnitudeText = formatMagnitude(magnitude)
    val description = stringResource(R.string.earthquake_magnitude_description, magnitudeText)
    Surface(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { contentDescription = description },
        color = colors.container,
        contentColor = colors.content,
        // 17: köşe yarıçapı boyuta göre (56 dp → ~16 dp), kart köşeleriyle uyumlu.
        shape = RoundedCornerShape(size * 0.28f),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = magnitudeText,
                // Kutu sabit boyutlu; büyük yazı tipinde taşmasın diye yazı en çok 1,15 kat büyür (17g).
                style = MaterialTheme.typography.titleLarge.withMaxFontScale(1.15f),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            if (type.isNotBlank()) {
                Text(text = type, style = MaterialTheme.typography.labelSmall.withMaxFontScale(1.15f), maxLines = 1)
            }
        }
    }
}

/** Büyüklük her yerde noktalı ve tek ondalıkla yazılır: `4.6`. */
fun formatMagnitude(magnitude: Double): String = String.format(Locale.ROOT, "%.1f", magnitude)

@Preview(showBackground = true)
@Composable
private fun MagnitudeBadgePreview() {
    SarsintiTheme {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(1.5, 3.4, 4.6, 6.1).forEach { MagnitudeBadge(magnitude = it, type = "ML") }
        }
    }
}
