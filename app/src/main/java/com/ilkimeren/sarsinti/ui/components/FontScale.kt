package com.ilkimeren.sarsinti.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.isSpecified

/*
 * Büyük yazı tipi (17g, cihaz denemesi): telefonun yazı boyutu en büyüğe alınınca tek kelimelik
 * başlıklar ("Sarsıntı", "Depremler") harf harf bölünüyor, sabit boyutlu kutulardaki yazılar
 * taşıyordu. Zaten iri olan başlıklar ve küçük kutulardaki yazılar en çok [max] kat büyür; gövde
 * metinleri telefonun ayarına tam uyar.
 */

/** Yazının büyüme oranını en çok [max] ile sınırlar (yazı boyutu ayarı bundan küçükse değişmez). */
@Composable
fun TextStyle.withMaxFontScale(max: Float = 1.3f): TextStyle {
    val scale = LocalDensity.current.fontScale
    if (scale <= max) return this
    val factor = max / scale
    return copy(
        fontSize = if (fontSize.isSpecified) fontSize * factor else fontSize,
        lineHeight = if (lineHeight.isSpecified) lineHeight * factor else lineHeight,
    )
}

/** Telefonun yazı boyutu belirgin biçimde büyütülmüş mü? (Yan yana düğmeler alt alta dizilir.) */
@Composable
fun isLargeFontScale(): Boolean = LocalDensity.current.fontScale > 1.3f

/** Sabit genişlikli yerlerin (etiket sütunu vb.) yazı boyutuyla birlikte büyüyebilmesi için çarpan. */
@Composable
fun fontScaleFactor(max: Float = 2f): Float = LocalDensity.current.fontScale.coerceIn(1f, max)

/**
 * Yan yana iki eşit düğme (17f eşit yükseklik kuralı): ikisi en uzunu kadar yüksek. Büyük yazı
 * tipinde ("Artık güvendeyim" sözcük ortasından bölünmesin diye) alt alta, tam genişlikte dizilir (17g).
 */
@Composable
fun AdaptiveButtonPair(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
) {
    if (isLargeFontScale()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            first(Modifier.weight(1f).fillMaxHeight())
            second(Modifier.weight(1f).fillMaxHeight())
        }
    }
}
