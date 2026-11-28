package com.ilkimeren.sarsinti.ui.kit

import androidx.compose.runtime.Composable
import com.ilkimeren.sarsinti.data.model.ExpiryStatus
import com.ilkimeren.sarsinti.data.model.KitEntry
import com.ilkimeren.sarsinti.data.model.KitItem
import com.ilkimeren.sarsinti.ui.theme.MagnitudeColorPair
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

/**
 * Son kullanma uyarılarının renkleri (09b): tarihi geçen kırmızı, yaklaşan turuncu. Uygulamadaki
 * kırmızı/turuncu (büyüklük renk kodu) ile aynı tonlar kullanılır; tutarlı ve açık/koyu temada okunaklı.
 */
@Composable
fun expiryColors(status: ExpiryStatus): MagnitudeColorPair? = when (status) {
    ExpiryStatus.EXPIRED -> SarsintiTheme.magnitudeColors.strong
    ExpiryStatus.SOON -> SarsintiTheme.magnitudeColors.moderate
    ExpiryStatus.OK -> null
}

/** Satırlardaki en kötü durum (grup satırı ve sekme işareti için). */
fun worstStatus(items: List<KitItem>): ExpiryStatus = when {
    items.any { it.expiryStatus == ExpiryStatus.EXPIRED } -> ExpiryStatus.EXPIRED
    items.any { it.expiryStatus == ExpiryStatus.SOON } -> ExpiryStatus.SOON
    else -> ExpiryStatus.OK
}

fun KitEntry.allItems(): List<KitItem> = when (this) {
    is KitEntry.Single -> listOf(item)
    is KitEntry.Group -> items
}
