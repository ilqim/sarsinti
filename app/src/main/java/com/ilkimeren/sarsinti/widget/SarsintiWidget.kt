package com.ilkimeren.sarsinti.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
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
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.height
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
import com.ilkimeren.sarsinti.util.EarthquakeAlert
import com.ilkimeren.sarsinti.util.TurkeyTime
import kotlinx.coroutines.flow.first

/**
 * Ana ekran widget'ı (16, 16b kullanıcı kararı, Jetpack Glance): **bildirim kuralına uyan** son
 * deprem (büyüklük + Konumum'a uzaklık ya da takip edilen il; son 7 gün). Üstte kural, altında
 * renk kodlu büyüklük, yer, saat ve uzaklık. İki satır ve üzeri yükseklikte Türkiye'nin son 24 saat
 * özeti de görünür. Depreme dokununca detay açılır. Veri yalnızca cihazdaki önbellekten okunur.
 */
class SarsintiWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SMALL, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val source = (context.applicationContext as SarsintiApplication).container.widgetDataSource
        val initial = source.data.first()
        provideContent {
            val data by source.data.collectAsState(initial)
            GlanceTheme { WidgetContent(data) }
        }
    }

    companion object {
        private val SMALL = DpSize(180.dp, 60.dp)
        private val TALL = DpSize(180.dp, 110.dp)
    }
}

/** Widget'ı sisteme tanıtan alıcı (manifest'te; ayrıntılar `res/xml/sarsinti_widget_info.xml`). */
class SarsintiWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SarsintiWidget()
}

/** [SarsintiWidget.TALL] yüksekliği: bundan yüksekse son 24 saat özeti de gösterilir. */
private val TALL_MIN_HEIGHT = 110.dp

@Composable
private fun WidgetContent(data: WidgetData) {
    val context = LocalContext.current
    val tall = LocalSize.current.height >= TALL_MIN_HEIGHT
    val match = data.match
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clickable(if (match != null) openEarthquake(context, match.earthquake.eventId) else openApp(context)),
        verticalAlignment = if (tall) Alignment.Top else Alignment.CenterVertically,
    ) {
        Text(
            headerText(context, data),
            style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
        Spacer(GlanceModifier.height(6.dp))
        when {
            !data.hasRule -> Muted(context.getString(R.string.widget_no_rule), maxLines = 2)
            match == null -> Muted(context.getString(R.string.widget_no_match), maxLines = 2)
            else -> MatchRow(match)
        }
        if (tall) {
            Spacer(GlanceModifier.height(10.dp))
            val strongest = data.lastDay.strongest
            Muted(
                if (strongest == null) {
                    context.getString(R.string.widget_last_day_none)
                } else {
                    context.getString(
                        R.string.widget_last_day,
                        data.lastDay.count,
                        formatMagnitude(strongest.magnitude),
                        strongest.location,
                    )
                },
                maxLines = 2,
            )
        }
    }
}

/** "Sizin için · 100 km içinde M4+" (takip edilen il varsa "· 2 il"); Konumum yoksa yalnızca iller. */
private fun headerText(context: Context, data: WidgetData): String {
    val magnitude = data.rule.minMagnitude.toInt().toString()
    return when {
        !data.hasHome && data.followedProvinceCount > 0 ->
            context.getString(R.string.widget_header_followed_only, magnitude)
        data.followedProvinceCount > 0 ->
            context.getString(R.string.widget_header_rule_followed, data.rule.maxDistanceKm, magnitude, data.followedProvinceCount)
        else -> context.getString(R.string.widget_header_rule, data.rule.maxDistanceKm, magnitude)
    }
}

@Composable
private fun MatchRow(match: EarthquakeAlert) {
    val context = LocalContext.current
    val earthquake = match.earthquake
    Row(verticalAlignment = Alignment.CenterVertically) {
        MagnitudeBox(earthquake.magnitude)
        Spacer(GlanceModifier.width(10.dp))
        Column {
            Text(
                earthquake.location,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
            )
            val time = TurkeyTime.formatClock(earthquake.timeMillis, System.currentTimeMillis())
            val where = when {
                match.reason == AlertReason.FOLLOWED_PROVINCE -> context.getString(R.string.widget_followed)
                match.distanceKm != null -> context.getString(R.string.widget_distance, formatDistanceKm(match.distanceKm))
                else -> null
            }
            Text(
                if (where != null) "$time · $where" else time,
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Muted(text: String, maxLines: Int) {
    Text(
        text,
        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
        maxLines = maxLines,
    )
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
            .cornerRadius(10.dp),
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
