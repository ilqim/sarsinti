package com.ilkimeren.sarsinti.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.util.RelativeTime
import java.util.Locale

// Liste ve detay ekranlarının ortak biçimlendiricileri.

private val TURKISH: Locale = Locale.forLanguageTag("tr")

/** Derinlik ve mesafe gibi değerler Türkçe ondalık virgülüyle: `6,7`. */
fun formatOneDecimal(value: Double): String = String.format(TURKISH, "%.1f", value)

/** Uzaklık: 10 km altı bir ondalıkla (`6,4`), üstü tam sayı (`128`). */
fun formatDistanceKm(km: Double): String =
    if (km < 10) formatOneDecimal(km) else String.format(TURKISH, "%d", Math.round(km))

/** Koordinat noktalı ve dört ondalıkla (~10 m): `36.9643, 28.2360`. */
fun formatCoordinates(latitude: Double, longitude: Double): String =
    String.format(Locale.ROOT, "%.4f, %.4f", latitude, longitude)

/** "x dk önce" metni. */
@Composable
fun relativeTimeText(eventMillis: Long, nowMillis: Long): String =
    when (val relative = RelativeTime.between(eventMillis, nowMillis)) {
        RelativeTime.JustNow -> stringResource(R.string.relative_just_now)
        is RelativeTime.Minutes -> stringResource(R.string.relative_minutes, relative.value)
        is RelativeTime.Hours -> stringResource(R.string.relative_hours, relative.value)
        is RelativeTime.Days -> stringResource(R.string.relative_days, relative.value)
    }
