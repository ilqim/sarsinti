package com.ilkimeren.sarsinti.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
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
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.ilkimeren.sarsinti.MainActivity
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.SarsintiApplication
import com.ilkimeren.sarsinti.data.model.CircleBoard
import com.ilkimeren.sarsinti.ui.components.EMERGENCY_NUMBER
import com.ilkimeren.sarsinti.util.TurkeyTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * Aile Çemberi widget'ı (17g, kullanıcı seçimi "4"): solda çember simgesi, yanında durum (son deprem,
 * yanıt veren sayısı, üyelerin baş harfleri). Çemberde biri (ya da siz) yardım istiyorsa kart kırmızı
 * olur ve simgenin yerine tek dokunuşla "112" çıkar (yalnızca çevirici açılır; kullanıcı kararı: 112
 * yalnızca yardım isteği varken). Karta dokununca Aile Çemberi sekmesi açılır. Varsayılan 4×1.
 */
class CircleWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val source = (context.applicationContext as SarsintiApplication).container.circleWidgetDataSource
        // Firestore önbelleği genellikle hemen yanıt verir; gelmezse "dokununuz" gösterilir.
        val initial = withTimeoutOrNull(5_000) { source.data.first { it != CircleWidgetData.Unknown } }
            ?: CircleWidgetData.Unknown
        provideContent {
            val data by source.data.collectAsState(initial)
            CircleWidgetContent(data)
        }
    }
}

/** Widget'ı sisteme tanıtan alıcı (manifest'te; ayrıntılar `res/xml/circle_widget_info.xml`). */
class CircleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CircleWidget()
}

private object HelpColors {
    val card = ColorProvider(day = Color(0xFFC62828), night = Color(0xFF8E1F1F))
    val onCard = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFFFFFFFF))
    val emergency = ColorProvider(day = Color(0xFFC62828), night = Color(0xFF8E1F1F))
}

@Composable
private fun CircleWidgetContent(data: CircleWidgetData) {
    val context = LocalContext.current
    val board = (data as? CircleWidgetData.InCircle)?.board
    val help = board?.openHelps?.firstOrNull()
    val alarm = help != null
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(if (alarm) HelpColors.card else WidgetColors.card)
            .cornerRadius(20.dp)
            .clickable(openCircle(context))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (alarm) EmergencyButton(context) else IconCircle(R.drawable.ic_group)
        Spacer(GlanceModifier.width(12.dp))
        val textColor = if (alarm) HelpColors.onCard else WidgetColors.text
        val mutedColor = if (alarm) HelpColors.onCard else WidgetColors.muted
        val (title, detail) = texts(context, data, board)
        Column(GlanceModifier.defaultWeight()) {
            Text(
                title,
                style = TextStyle(color = textColor, fontSize = 15.sp, fontWeight = if (alarm) FontWeight.Bold else FontWeight.Medium),
                maxLines = 1,
            )
            Text(detail, style = TextStyle(color = mutedColor, fontSize = 12.sp), maxLines = 1)
        }
        if (board != null && !alarm) Initials(board)
    }
}

private fun texts(context: Context, data: CircleWidgetData, board: CircleBoard?): Pair<String, String> {
    val circleTitle = context.getString(R.string.screen_family_circle)
    val help = board?.openHelps?.firstOrNull()
    return when {
        help != null -> {
            val name = help.member.displayName ?: context.getString(R.string.circle_member_unnamed)
            val title = if (help.isMe) context.getString(R.string.circle_help_me) else context.getString(R.string.circle_help_other, name)
            val label = help.response.eventLabel ?: context.getString(R.string.circle_quake_unknown)
            val time = TurkeyTime.formatClock(help.response.updatedAtMillis ?: help.response.eventTimeMillis, System.currentTimeMillis())
            title to context.getString(R.string.earthquake_time_with_relative, label, time)
        }
        board != null -> {
            val latest = board.latest
            circleTitle to if (latest != null) {
                context.getString(
                    R.string.home_circle_latest,
                    latest.eventLabel ?: context.getString(R.string.circle_quake_unknown),
                    latest.respondedCount,
                    board.memberCount,
                )
            } else {
                context.getString(R.string.home_circle_no_response, board.memberCount)
            }
        }
        data == CircleWidgetData.NoCircle -> circleTitle to context.getString(R.string.home_circle_none_short)
        else -> circleTitle to context.getString(R.string.widget_circle_unknown)
    }
}

/** Kırmızı kart üzerinde beyaz "112" düğmesi. Dokununca çeviriciye 112 yazılır. */
@Composable
private fun EmergencyButton(context: Context) {
    val background = HelpColors.onCard
    val content = HelpColors.emergency
    Row(
        modifier = GlanceModifier
            .fillMaxHeight()
            .padding(vertical = 10.dp)
            .clickable(dialEmergency(context)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier
                .background(background)
                .cornerRadius(14.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_call),
                contentDescription = context.getString(R.string.felt_call_112),
                modifier = GlanceModifier.size(18.dp),
                colorFilter = ColorFilter.tint(content),
            )
            Spacer(GlanceModifier.width(6.dp))
            Text(EMERGENCY_NUMBER, style = TextStyle(color = content, fontSize = 16.sp, fontWeight = FontWeight.Bold))
        }
    }
}

/**
 * Üyelerin baş harfleri (en çok 3), Ana Sayfa kartındaki gibi üst üste binerek: Glance'te eksi boşluk
 * olmadığı için her yuvarlak bir öncekinden 20 dp sağda, kart renginde ince bir halkayla çizilir.
 */
@Composable
private fun Initials(board: CircleBoard) {
    val names = (board.latest?.rows?.map { it.member } ?: emptyList()).take(3)
    if (names.isEmpty()) return
    Spacer(GlanceModifier.width(8.dp))
    Box(contentAlignment = Alignment.CenterStart) {
        names.forEachIndexed { index, member ->
            Box(modifier = GlanceModifier.padding(start = (index * 20).dp)) {
                Box(
                    modifier = GlanceModifier.size(32.dp).background(WidgetColors.card).cornerRadius(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = GlanceModifier.size(28.dp).background(WidgetColors.accentSoft).cornerRadius(14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            member.displayName?.trim()?.take(1)?.uppercase(TURKISH)?.ifEmpty { null } ?: "?",
                            style = TextStyle(color = WidgetColors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}

private fun openCircle(context: Context): Action =
    actionStartActivity(
        Intent(context, MainActivity::class.java)
            .setAction(ACTION_CIRCLE)
            .putExtra(MainActivity.EXTRA_OPEN_CIRCLE, true),
    )

private fun dialEmergency(context: Context): Action =
    actionStartActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$EMERGENCY_NUMBER")))

private val TURKISH: Locale = Locale.forLanguageTag("tr")

private const val ACTION_CIRCLE = "com.ilkimeren.sarsinti.widget.CIRCLE"
