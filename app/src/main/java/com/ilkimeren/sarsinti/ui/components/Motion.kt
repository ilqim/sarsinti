package com.ilkimeren.sarsinti.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ilkimeren.sarsinti.R
import kotlinx.coroutines.delay

/*
 * Ortak hareketler (17f, "Animasyonlar" tasarımı). Hepsi kısa ve sakin; içerik hiçbir zaman
 * animasyonu beklemez (dokunma, okuma hemen mümkün).
 */

/**
 * Açılışta 0'dan [target]'a dolan değer (çubuklar, sayılar). Ekran ilk kez açıldığında dolar; aynı
 * ekrana geri dönülünce (ör. detaydan) yeniden dolmaz, yalnızca değişiklik yumuşakça yansır.
 */
@Composable
fun rememberEntranceValue(target: Float, durationMillis: Int = 800): Float {
    var played by rememberSaveable { mutableStateOf(false) }
    val value = remember { Animatable(if (played) target else 0f) }
    LaunchedEffect(target) {
        value.animateTo(target, tween(if (played) 300 else durationMillis, easing = FastOutSlowInEasing))
        played = true
    }
    return value.value
}

/** [rememberEntranceValue]'nun tam sayı hâli: rakam açılışta sayarak yükselir. */
@Composable
fun rememberCountUp(target: Int, durationMillis: Int = 700): Int =
    Math.round(rememberEntranceValue(target.toFloat(), durationMillis))

/** Açılan bölümlerin oku: açılınca yumuşakça yarım tur döner. */
@Composable
fun ExpandChevron(expanded: Boolean, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, tween(220), label = "chevron")
    Icon(
        painterResource(R.drawable.ic_expand_more),
        contentDescription = null,
        tint = tint,
        modifier = modifier.rotate(rotation),
    )
}

/** Basılı tutulan kart hafifçe küçülür; [source] kartın kendi etkileşim kaynağıdır. */
@Composable
fun Modifier.pressScale(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(120), label = "pressScale")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Liste satırlarının sırayla belirmesi: [index]. satır biraz gecikmeyle aşağıdan kayıp görünür.
 * [enabled] `false` ise (liste daha önce gösterildiyse) satır doğrudan görünür.
 */
@Composable
fun Modifier.staggeredEntrance(index: Int, enabled: Boolean): Modifier {
    if (!enabled || index >= STAGGER_MAX_ITEMS) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * STAGGER_STEP_MILLIS)
        progress.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 16.dp.toPx()
    }
}

/**
 * Bir listenin sırayla belirme animasyonunu ekran başına bir kez oynatmak için: ilk gösterimde
 * `true`, kısa süre sonra (ve geri dönüldüğünde) `false`.
 */
@Composable
fun rememberStaggerOnce(): Boolean {
    var played by rememberSaveable { mutableStateOf(false) }
    var active by remember { mutableStateOf(!played) }
    LaunchedEffect(Unit) {
        delay(STAGGER_MAX_ITEMS * STAGGER_STEP_MILLIS + 400)
        active = false
        played = true
    }
    return active
}

private const val STAGGER_MAX_ITEMS = 10
private const val STAGGER_STEP_MILLIS = 45L

/**
 * 18 (kullanıcı isteği): kalp gibi atan düğme. İçerik iki kez kısa büyüyüp küçülür ("tık-tık"),
 * arkasından [haloColor] renginde bir halka yayılıp söner; [PulsingDot] ile aynı tempo.
 */
@Composable
fun Heartbeat(
    haloColor: Color,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    content: @Composable () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "heartbeat")
    val halo by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(HEARTBEAT_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        label = "heartbeatHalo",
    )
    // Vuruş: 0 → 1 → 0 → 0,75 → 0 ("tık-tık").
    val beat by transition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = HEARTBEAT_MILLIS
                0f at 0
                1f at 120
                0f at 260
                0.75f at 380
                0f at 560
            },
        ),
        label = "heartbeatScale",
    )
    // 18: büyüme oran değil sabit dp: küçük 112 düğmesiyle kartı kaplayan geniş "112'yi ara" düğmesi
    // aynı ölçüde atar, geniş düğmenin halkası kartın dışına taşmaz.
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    val grow = HALO_GROW_DP.dp.toPx() * 2 * halo
                    if (size.width > 0f && size.height > 0f) {
                        scaleX = 1f + grow / size.width
                        scaleY = 1f + grow / size.height
                    }
                    alpha = (1f - halo) * 0.55f
                }
                .background(haloColor, shape),
        )
        Box(
            Modifier.graphicsLayer {
                val grow = BEAT_GROW_DP.dp.toPx() * 2 * beat
                if (size.width > 0f && size.height > 0f) {
                    scaleX = 1f + grow / size.width
                    scaleY = 1f + grow / size.height
                }
            },
        ) { content() }
    }
}

/** Halkanın her kenardan en çok ne kadar yayıldığı ve vuruşta düğmenin ne kadar büyüdüğü (dp). */
private const val HALO_GROW_DP = 12
private const val BEAT_GROW_DP = 3

private const val HEARTBEAT_MILLIS = 1400

/** Açık yardım isteği gibi dikkat isteyen yerlerde nabız gibi atan nokta. */
@Composable
fun PulsingDot(color: Color, modifier: Modifier = Modifier, size: Dp = 10.dp) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "pulseProgress",
    )
    Box(modifier.size(size * 2.4f), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(size)
                .graphicsLayer {
                    val scale = 1f + progress * 1.4f
                    scaleX = scale
                    scaleY = scale
                    alpha = (1f - progress) * 0.6f
                }
                .background(color, CircleShape),
        )
        Box(
            Modifier
                .size(size)
                .background(color, CircleShape),
        )
    }
}
