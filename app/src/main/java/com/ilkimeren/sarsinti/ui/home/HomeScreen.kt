package com.ilkimeren.sarsinti.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.MagnitudeLegend
import com.ilkimeren.sarsinti.ui.components.PlaceholderScreen

/**
 * Ana Sayfa. İlk gerçek içerik Oturum 09'da (çanta yüzdesi), son hali Oturum 16'da gelir.
 * Şimdilik tema kontrolü için büyüklük renklerini gösteriyor.
 */
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        titleRes = R.string.app_name,
        plannedSession = "16",
        modifier = modifier,
    ) {
        MagnitudeLegend()
    }
}
