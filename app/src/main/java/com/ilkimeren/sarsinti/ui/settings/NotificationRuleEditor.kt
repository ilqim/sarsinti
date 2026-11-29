package com.ilkimeren.sarsinti.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.ui.components.PillSegmentedRow
import com.ilkimeren.sarsinti.ui.components.formatMagnitude
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

/**
 * Bildirim kuralı: en küçük büyüklük ve Konumum'a en çok uzaklık. Seçenekler ekran genişliğine
 * sığan bölümlü düğmelerle gösterilir (kaydırma gerekmez). İlk açılış ve Ayarlar ortak.
 */
@Composable
fun NotificationRuleEditor(
    rule: NotificationRule,
    onRuleChange: (NotificationRule) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.rule_magnitude_label), style = MaterialTheme.typography.titleSmall)
        SegmentedChoice(
            options = NotificationRule.MAGNITUDE_OPTIONS,
            selected = rule.minMagnitude,
            label = { stringResource(R.string.rule_magnitude_option, it.toInt()) },
            onSelect = { onRuleChange(rule.copy(minMagnitude = it)) },
        )
        Text(stringResource(R.string.rule_distance_label), style = MaterialTheme.typography.titleSmall)
        SegmentedChoice(
            options = NotificationRule.DISTANCE_OPTIONS_KM,
            selected = rule.maxDistanceKm,
            label = { stringResource(R.string.distance_km_option, it) },
            onSelect = { onRuleChange(rule.copy(maxDistanceKm = it)) },
        )
        Text(
            text = stringResource(
                R.string.rule_summary,
                rule.maxDistanceKm,
                formatMagnitude(rule.minMagnitude),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun <T> SegmentedChoice(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    // 17: ayar değeri olduğu için seçili bölüm koyu mavi (tasarım "D").
    PillSegmentedRow(options = options, selected = selected, label = label, onSelect = onSelect, strongSelection = true)
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun NotificationRuleEditorPreview() {
    SarsintiTheme {
        NotificationRuleEditor(rule = NotificationRule(), onRuleChange = {})
    }
}
