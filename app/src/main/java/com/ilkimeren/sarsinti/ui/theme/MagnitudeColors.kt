package com.ilkimeren.sarsinti.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.ilkimeren.sarsinti.util.MagnitudeLevel

/** Bir büyüklük seviyesinin dolgu rengi ve üzerindeki yazı rengi. */
@Immutable
data class MagnitudeColorPair(
    val container: Color,
    val content: Color,
)

/** Büyüklük renk kodu: liste rozetleri, harita işaretçileri, widget ve bildirimlerde ortak kullanılır. */
@Immutable
data class MagnitudeColors(
    val minor: MagnitudeColorPair,
    val light: MagnitudeColorPair,
    val moderate: MagnitudeColorPair,
    val strong: MagnitudeColorPair,
) {
    fun forLevel(level: MagnitudeLevel): MagnitudeColorPair = when (level) {
        MagnitudeLevel.MINOR -> minor
        MagnitudeLevel.LIGHT -> light
        MagnitudeLevel.MODERATE -> moderate
        MagnitudeLevel.STRONG -> strong
    }

    fun forMagnitude(magnitude: Double): MagnitudeColorPair = forLevel(MagnitudeLevel.from(magnitude))
}

internal val LightMagnitudeColors = MagnitudeColors(
    minor = MagnitudeColorPair(container = Color(0xFF2E7D32), content = Color.White),
    light = MagnitudeColorPair(container = Color(0xFFF9C74F), content = Color(0xFF3A2E00)),
    moderate = MagnitudeColorPair(container = Color(0xFFF57C00), content = Color(0xFF2B1600)),
    strong = MagnitudeColorPair(container = Color(0xFFC62828), content = Color.White),
)

internal val DarkMagnitudeColors = MagnitudeColors(
    minor = MagnitudeColorPair(container = Color(0xFF66BB6A), content = Color(0xFF00210A)),
    light = MagnitudeColorPair(container = Color(0xFFFFD54F), content = Color(0xFF3A2E00)),
    moderate = MagnitudeColorPair(container = Color(0xFFFFA726), content = Color(0xFF2B1600)),
    strong = MagnitudeColorPair(container = Color(0xFFE53935), content = Color.White),
)

internal val LocalMagnitudeColors = staticCompositionLocalOf { LightMagnitudeColors }
