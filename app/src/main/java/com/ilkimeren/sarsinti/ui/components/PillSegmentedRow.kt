package com.ilkimeren.sarsinti.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Tek seçimli bölümlü seçici (17, tasarım "D"): gri yuva, eşit genişlikte seçenekler.
 * [strongSelection] `false` iken seçili olan kart renginde ve koyu mavi yazılı (görünüm seçimi:
 * "Liste / Harita", "Konumum / Şu anki konumum"); `true` iken koyu mavi zeminli ve beyaz yazılı
 * (ayar değeri: "M4+", "100 km").
 *
 * 17f (Animasyonlar): seçim göstergesi yeni seçeneğe kayarak geçer, yazı rengi yumuşakça değişir.
 */
@Composable
fun <T> PillSegmentedRow(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    strongSelection: Boolean = false,
    role: Role = Role.RadioButton,
) {
    val indicatorColor =
        if (strongSelection) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    val selectedContent =
        if (strongSelection) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp)
            .selectableGroup(),
    ) {
        val segmentWidth = maxWidth / options.size.coerceAtLeast(1)
        Box(Modifier.matchParentSize()) {
            SlidingIndicator(
                index = options.indexOf(selected),
                segmentWidth = segmentWidth,
                color = indicatorColor,
                shape = RoundedCornerShape(10.dp),
            )
        }
        Row {
            options.forEach { option ->
                val isSelected = option == selected
                val content by animateColorAsState(
                    if (isSelected) selectedContent else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "segmentText",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .selectable(selected = isSelected, role = role, onClick = { onSelect(option) })
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label(option),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/**
 * Bölümlü seçicilerin kayan seçim göstergesi (17f). Üst kutunun yüksekliğini doldurur;
 * [index] < 0 ise (seçim yok) gösterilmez.
 */
@Composable
fun SlidingIndicator(
    index: Int,
    segmentWidth: Dp,
    color: Color,
    shape: RoundedCornerShape,
) {
    if (index < 0) return
    val offset by animateDpAsState(
        targetValue = segmentWidth * index,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "segmentIndicator",
    )
    Box(
        Modifier
            .offset { IntOffset(offset.roundToPx(), 0) }
            .width(segmentWidth)
            .fillMaxHeight()
            .clip(shape)
            .background(color),
    )
}
