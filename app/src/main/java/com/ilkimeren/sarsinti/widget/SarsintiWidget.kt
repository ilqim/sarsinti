package com.ilkimeren.sarsinti.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.ilkimeren.sarsinti.MainActivity
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.SarsintiApplication
import com.ilkimeren.sarsinti.ui.components.formatDistanceKm
import com.ilkimeren.sarsinti.ui.components.formatMagnitude
import com.ilkimeren.sarsinti.ui.theme.DarkMagnitudeColors
import com.ilkimeren.sarsinti.ui.theme.LightMagnitudeColors
import com.ilkimeren.sarsinti.util.AlertReason
import com.ilkimeren.sarsinti.util.DaySummary
import com.ilkimeren.sarsinti.util.EarthquakeAlert
import com.ilkimeren.sarsinti.util.TurkeyTime
import kotlinx.coroutines.flow.first

/**
 * Ana ekran widget'ı (16, 16b, 17: tasarım "D"; Jetpack Glance). **Bildirim kuralına uyan** son
 * deprem (büyüklük + Konumum'a uzaklık ya da takip edilen il; son 7 gün): renk kodlu büyüklük, yer,
 * saat, uzaklık; yoksa "Çevrenizde deprem olmadı". İki satır ve üzeri yükseklikte altında açık gri
 * çizgilerle üçe bölünmüş satır: Türkiye'de son 24 saat · en büyük · çevrenizde. Renkler uygulamanın
 * (beyaz kart, koyu mavi vurgu; koyu temada koyu gri). Veri yalnızca cihazdaki önbellekten okunur.
 */
class SarsintiWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SMALL, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val source = (context.applicationContext as SarsintiApplication).container.widgetDataSource
        val initial = source.data.first()
        provideContent {
            val data by source.data.collectAsState(initial)
            WidgetContent(data)
        }
    }

    companion object {
        private val SMALL = DpSize(180.dp, 60.dp)
        private val TALL = DpSize(180.dp, TALL_MIN_HEIGHT_VALUE.dp)
    }
}

/** Widget'ı sisteme tanıtan alıcı (manifest'te; ayrıntılar `res/xml/sarsinti_widget_info.xml`). */
class SarsintiWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SarsintiWidget()
}

/**
 * [SarsintiWidget.TALL] yüksekliği: bundan yüksekse üç hücreli satır da gösterilir. Üst bölüm
 * (yarısı) ve hücreler (diğer yarısı) rahat sığsın diye.
 */
private const val TALL_MIN_HEIGHT_VALUE = 140
private val TALL_MIN_HEIGHT = TALL_MIN_HEIGHT_VALUE.dp

/*
 * 17g (kullanıcı isteği, cihaz denemesi): iki satır ve üzeri yükseklikte widget tam ortadan ikiye
 * bölünür: üst yarı deprem, alt yarı üç hücre (ana ekran ızgarasındaki satır çizgisiyle hizalı).
 */

/** Uygulamanın tasarım renkleri (açık / koyu); widget sistem temasını değil bunları kullanır. */
internal object WidgetColors {
    val card = day(0xFFFFFFFF, 0xFF1A2028)
    val text = day(0xFF1B2430, 0xFFE6EBF1)
    val muted = day(0xFF5A6573, 0xFF9AA6B4)
    val divider = day(0xFFE3E8EE, 0xFF262E38)
    val accent = day(0xFF1F4E79, 0xFF9CC3EA)
    val accentSoft = day(0xFFE0E9F2, 0xFF1F3347)

    private fun day(light: Long, dark: Long) = ColorProvider(day = Color(light), night = Color(dark))
}

@Composable
private fun WidgetContent(data: WidgetData) {
    val context = LocalContext.current
    val tall = LocalSize.current.height >= TALL_MIN_HEIGHT
    val match = data.match
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(WidgetColors.card)
            .cornerRadius(20.dp)
            .clickable(if (match != null) openEarthquake(context, match.earthquake.eventId) else openApp(context)),
        verticalAlignment = if (tall) Alignment.Top else Alignment.CenterVertically,
    ) {
        val headlineModifier = if (tall) GlanceModifier.defaultWeight() else GlanceModifier
        Row(
            modifier = headlineModifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                !data.hasRule -> Headline(
                    iconBox = { IconCircle(R.drawable.ic_place) },
                    title = context.getString(R.string.widget_no_rule_title),
                    detail = context.getString(R.string.widget_no_rule_text),
                )
                match == null -> Headline(
                    iconBox = { IconCircle(R.drawable.ic_check) },
                    title = context.getString(R.string.widget_quiet_title),
                    detail = scopeText(context, data),
                )
                else -> Headline(
                    iconBox = { MagnitudeBox(match.earthquake.magnitude) },
                    title = match.earthquake.location,
                    detail = matchDetail(context, match),
                )
            }
        }
        if (tall) {
            Box(GlanceModifier.fillMaxWidth().height(1.dp).background(WidgetColors.divider)) {}
            DayCells(context, data.lastDay, GlanceModifier.defaultWeight())
        }
    }
}

@Composable
private fun Headline(iconBox: @Composable () -> Unit, title: String, detail: String) {
    iconBox()
    Spacer(GlanceModifier.width(12.dp))
    Column {
        Text(
            title,
            style = TextStyle(color = WidgetColors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
        Text(detail, style = TextStyle(color = WidgetColors.muted, fontSize = 12.sp), maxLines = 1)
    }
}

/** "Son 7 gün · 100 km, M4+" (takip edilen il varsa "· 2 il"; Konumum yoksa yalnızca iller). */
private fun scopeText(context: Context, data: WidgetData): String {
    val magnitude = data.rule.minMagnitude.toInt()
    return when {
        !data.hasHome -> context.getString(R.string.widget_quiet_scope_followed_only, magnitude)
        data.followedProvinceCount > 0 ->
            context.getString(R.string.widget_quiet_scope_followed, data.rule.maxDistanceKm, magnitude, data.followedProvinceCount)
        else -> context.getString(R.string.widget_quiet_scope, data.rule.maxDistanceKm, magnitude)
    }
}

private fun matchDetail(context: Context, match: EarthquakeAlert): String {
    val time = TurkeyTime.formatClock(match.earthquake.timeMillis, System.currentTimeMillis())
    val distance = match.distanceKm
    return when {
        match.reason == AlertReason.FOLLOWED_PROVINCE -> context.getString(R.string.widget_match_followed, time)
        distance != null -> context.getString(R.string.widget_match_distance, time, formatDistanceKm(distance))
        else -> time
    }
}

/** Türkiye'de son 24 saat · en büyük · çevrenizde (açık gri çizgilerle ayrılmış üç hücre). */
@Composable
private fun DayCells(context: Context, day: DaySummary, modifier: GlanceModifier) {
    Row(modifier = modifier.fillMaxWidth()) {
        Cell(day.count.toString(), context.getString(R.string.widget_cell_count), GlanceModifier.defaultWeight())
        CellDivider()
        Cell(
            day.strongest?.let { "M" + formatMagnitude(it.magnitude) } ?: "–",
            context.getString(R.string.widget_cell_strongest),
            GlanceModifier.defaultWeight(),
        )
        CellDivider()
        Cell(day.nearHomeCount?.toString() ?: "–", context.getString(R.string.widget_cell_near), GlanceModifier.defaultWeight())
    }
}

@Composable
private fun Cell(value: String, label: String, modifier: GlanceModifier) {
    Column(
        modifier = modifier.fillMaxHeight().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(value, style = TextStyle(color = WidgetColors.text, fontSize = 18.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        Text(label, style = TextStyle(color = WidgetColors.muted, fontSize = 11.sp), maxLines = 1)
    }
}

@Composable
private fun CellDivider() {
    Box(GlanceModifier.width(1.dp).fillMaxHeight().background(WidgetColors.divider)) {}
}

@Composable
internal fun IconCircle(icon: Int) {
    Box(
        modifier = GlanceModifier.size(46.dp).background(WidgetColors.accentSoft).cornerRadius(23.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = null,
            modifier = GlanceModifier.size(22.dp),
            colorFilter = ColorFilter.tint(WidgetColors.accent),
        )
    }
}

/** Renk kodlu büyüklük kutusu (uygulamadaki rozetle aynı renkler; koyu temada koyu tema renkleri). */
@Composable
private fun MagnitudeBox(magnitude: Double) {
    val light = LightMagnitudeColors.forMagnitude(magnitude)
    val dark = DarkMagnitudeColors.forMagnitude(magnitude)
    Box(
        modifier = GlanceModifier
            .size(46.dp)
            .background(ColorProvider(day = light.container, night = dark.container))
            .cornerRadius(13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            formatMagnitude(magnitude),
            style = TextStyle(
                color = ColorProvider(day = light.content, night = dark.content),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

// Aynı etkinliğe giden iki bağlantı birbirine karışmasın diye her birinin kendi `action`'ı var.
private fun openApp(context: Context): Action =
    actionStartActivity(Intent(context, MainActivity::class.java).setAction(ACTION_OPEN))

private fun openEarthquake(context: Context, eventId: String): Action =
    actionStartActivity(
        Intent(context, MainActivity::class.java)
            .setAction(ACTION_EARTHQUAKE)
            .putExtra(MainActivity.EXTRA_EVENT_ID, eventId),
    )

private const val ACTION_OPEN = "com.ilkimeren.sarsinti.widget.OPEN"
private const val ACTION_EARTHQUAKE = "com.ilkimeren.sarsinti.widget.EARTHQUAKE"
