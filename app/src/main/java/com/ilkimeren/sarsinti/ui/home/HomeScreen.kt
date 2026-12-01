package com.ilkimeren.sarsinti.ui.home

import com.ilkimeren.sarsinti.ui.components.withMaxFontScale
import com.ilkimeren.sarsinti.ui.components.SarsintiProgressBar
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.remember
import com.ilkimeren.sarsinti.ui.components.PulsingEmergencyButton
import com.ilkimeren.sarsinti.ui.components.pressScale
import com.ilkimeren.sarsinti.ui.components.rememberCountUp
import com.ilkimeren.sarsinti.ui.components.rememberEntranceValue
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.CircleBoard
import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.KitProgress
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.data.repository.KitStatus
import com.ilkimeren.sarsinti.ui.circle.statusColors
import com.ilkimeren.sarsinti.ui.components.MagnitudeBadge
import com.ilkimeren.sarsinti.ui.components.dialEmergency
import com.ilkimeren.sarsinti.ui.components.formatDistanceKm
import com.ilkimeren.sarsinti.ui.components.formatMagnitude
import com.ilkimeren.sarsinti.ui.components.relativeTimeText
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.AlertReason
import com.ilkimeren.sarsinti.util.DaySummary
import com.ilkimeren.sarsinti.util.EarthquakeAlert
import com.ilkimeren.sarsinti.util.HomeSummaryCalculator
import com.ilkimeren.sarsinti.util.TurkeyTime

/** Ana Sayfa üzerinden açılan yerler. */
data class HomeActions(
    val onOpenEarthquake: (eventId: String) -> Unit = {},
    val onOpenEarthquakes: () -> Unit = {},
    val onOpenMap: () -> Unit = {},
    val onOpenStatistics: () -> Unit = {},
    val onCallEmergency: () -> Unit = {},
    val onOpenKit: () -> Unit = {},
    val onOpenCircle: () -> Unit = {},
    val onOpenAssemblyAreas: () -> Unit = {},
    val onOpenHomeLocation: () -> Unit = {},
    /** 18: çembersiz yardım isteğinin Yardım ekranı (göndermeden). */
    val onOpenHelp: (eventId: String) -> Unit = {},
)

/**
 * Ana Sayfa (17, tasarım "D"): başlık + konum, kişisel durum kartı, Türkiye'de son deprem, son 24 saat
 * ve çevrenizde, hızlı erişim (Harita · İstatistik · 112), Aile Çemberi + toplanma alanı, Afet Çantası
 * (Temel / Önerilen). Açık yardım isteği varsa kırmızı Aile Çemberi kartı en üstte.
 */
@Composable
fun HomeScreen(
    onOpenEarthquake: (eventId: String) -> Unit,
    onOpenEarthquakes: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenKit: () -> Unit,
    onOpenCircle: () -> Unit,
    onOpenAssemblyAreas: () -> Unit,
    onOpenHomeLocation: () -> Unit,
    onOpenHelp: (eventId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshIfStale() }
    HomeContent(
        uiState = uiState,
        actions = HomeActions(
            onOpenEarthquake = onOpenEarthquake,
            onOpenEarthquakes = onOpenEarthquakes,
            onOpenMap = onOpenMap,
            onOpenStatistics = onOpenStatistics,
            onCallEmergency = { context.dialEmergency() },
            onOpenKit = onOpenKit,
            onOpenCircle = onOpenCircle,
            onOpenAssemblyAreas = onOpenAssemblyAreas,
            onOpenHomeLocation = onOpenHomeLocation,
            onOpenHelp = onOpenHelp,
        ),
        modifier = modifier,
    )
}

@Composable
fun HomeContent(
    uiState: HomeUiState,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { HomeHeader(uiState.locationLabel, actions.onOpenHomeLocation) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val board = uiState.circleBoard
            val localHelp = uiState.localHelp
            when {
                board != null && uiState.hasOpenHelp -> OpenHelpCard(board, actions)
                // 18: çembersiz istek: aynı kırmızı kart ve 112, ama çembere iletildi denmez.
                localHelp != null -> LocalHelpCard(onClick = { actions.onOpenHelp(localHelp.eventId) }, onCall = actions.onCallEmergency)
            }
            val quakes = uiState.earthquakes
            if (quakes.isLoaded) {
                quakes.status?.let { StatusCard(it, quakes.nowMillis, actions) }
                LatestEarthquakeCard(quakes, actions)
                DayStats(quakes)
            }
            QuickActions(actions)
            if (uiState.isLoaded) {
                // 18: toplanma alanı satırı kalktı (hızlı erişimde); kart yalnızca Aile Çemberi.
                if (uiState.circleKnown) CircleCard(uiState.circleBoard, actions.onOpenCircle)
                KitCard(uiState.kit, actions.onOpenKit)
            }
        }
    }
}

/** Başlık (17): sismograf işareti + "Sarsıntı"; sağda konum hapı (dokununca Konumum). */
@Composable
private fun HomeHeader(locationLabel: String?, onOpenHomeLocation: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_seismograph),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp),
        )
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall.withMaxFontScale(),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = 8.dp, end = 12.dp),
        )
        // Konum hapı kalan yeri alır; sığmazsa adı "…" ile kısalır (17g, büyük yazı).
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { LocationChip(locationLabel, onOpenHomeLocation) }
    }
}

@Composable
private fun LocationChip(locationLabel: String?, onOpenHomeLocation: () -> Unit) {
    Surface(
        onClick = onOpenHomeLocation,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(painterResource(R.drawable.ic_place), contentDescription = null, modifier = Modifier.size(16.dp))
            Text(
                locationLabel ?: stringResource(R.string.home_location_unset),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Kişisel durum kartı (17): koyu mavi; yakında deprem varsa onu, yoksa "olmadı" der. */
@Composable
private fun StatusCard(status: PersonalStatus, nowMillis: Long, actions: HomeActions) {
    val match = status.match
    val interaction = remember { MutableInteractionSource() }
    Card(
        interactionSource = interaction,
        onClick = {
            when {
                !status.hasRule -> actions.onOpenHomeLocation()
                match != null -> actions.onOpenEarthquake(match.earthquake.eventId)
                else -> actions.onOpenEarthquakes()
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (match != null) {
                MagnitudeBadge(magnitude = match.earthquake.magnitude, type = match.earthquake.magnitudeType, size = 52.dp)
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(
                            when {
                                !status.hasRule -> R.drawable.ic_place
                                !status.hasData -> R.drawable.ic_seismograph
                                else -> R.drawable.ic_check
                            },
                        ),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                when {
                    !status.hasRule -> {
                        Text(stringResource(R.string.home_status_no_home), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.home_status_no_home_action), style = MaterialTheme.typography.bodySmall)
                    }
                    !status.hasData -> {
                        Text(stringResource(R.string.home_status_no_data), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.home_status_no_data_detail), style = MaterialTheme.typography.bodySmall)
                    }
                    match == null -> {
                        Text(stringResource(R.string.home_status_quiet), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(scopeText(status), style = MaterialTheme.typography.bodySmall)
                    }
                    else -> {
                        Text(scopeText(status), style = MaterialTheme.typography.labelMedium)
                        Text(match.earthquake.location, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(matchDetail(match, nowMillis), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun scopeText(status: PersonalStatus): String {
    val magnitude = status.rule.minMagnitude.toInt()
    return when {
        !status.hasHome -> stringResource(R.string.home_status_scope_followed_only, magnitude)
        status.followedProvinceCount > 0 ->
            stringResource(R.string.home_status_scope_followed, status.rule.maxDistanceKm, magnitude, status.followedProvinceCount)
        else -> stringResource(R.string.home_status_scope, status.rule.maxDistanceKm, magnitude)
    }
}

@Composable
private fun matchDetail(match: EarthquakeAlert, nowMillis: Long): String {
    val time = relativeTimeText(match.earthquake.timeMillis, nowMillis)
    val distance = match.distanceKm
    return when {
        match.reason == AlertReason.FOLLOWED_PROVINCE -> stringResource(R.string.home_status_match_followed, time)
        distance != null -> stringResource(R.string.home_status_match_distance, time, formatDistanceKm(distance))
        else -> time
    }
}

/** Türkiye'de son deprem (16, 17): rozet, yer, ne zaman, uzaklık; dokununca detay. */
@Composable
private fun LatestEarthquakeCard(quakes: HomeEarthquakes, actions: HomeActions) {
    val latest = quakes.latest
    val interaction = remember { MutableInteractionSource() }
    Card(
        onClick = { if (latest != null) actions.onOpenEarthquake(latest.eventId) else actions.onOpenEarthquakes() },
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (latest != null) MagnitudeBadge(magnitude = latest.magnitude, type = latest.magnitudeType)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Label(stringResource(R.string.home_latest_title))
                if (latest == null) {
                    Muted(stringResource(R.string.home_latest_empty))
                } else {
                    Text(latest.location, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    val parts = buildList {
                        add(relativeTimeText(latest.timeMillis, quakes.nowMillis))
                        add(TurkeyTime.formatClock(latest.timeMillis, quakes.nowMillis))
                        quakes.latestDistanceKm?.let { add(stringResource(R.string.home_km, formatDistanceKm(it))) }
                    }
                    Muted(parts.joinToString(" · "))
                }
                Muted(
                    quakes.lastUpdatedMillis?.let {
                        stringResource(R.string.earthquakes_last_updated, TurkeyTime.formatDateTimeShort(it))
                    } ?: stringResource(R.string.earthquakes_never_updated),
                    small = true,
                )
            }
            Chevron()
        }
    }
}

/** "Son 24 saat" ve "Çevrenizde" yan yana iki sayı kartı (17). */
@Composable
private fun DayStats(quakes: HomeEarthquakes) {
    val summary = quakes.lastDay ?: return
    // 17f eşit yükseklik kuralı: yan yana kartlar en uzunu kadar; kısa olanın yazısı üstte kalır.
    Row(
        modifier = Modifier.height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val strongest = summary.strongest
        StatCard(
            label = stringResource(R.string.home_last_day_title),
            value = rememberCountUp(summary.count).toString(),
            detail = if (strongest == null) {
                stringResource(R.string.home_last_day_none_short)
            } else {
                stringResource(R.string.home_last_day_strongest_short, formatMagnitude(strongest.magnitude))
            },
        )
        val near = summary.nearHomeCount
        StatCard(
            label = stringResource(R.string.home_near_title),
            value = near?.let { rememberCountUp(it).toString() } ?: "–",
            detail = if (near == null) {
                stringResource(R.string.home_near_no_home)
            } else {
                stringResource(R.string.home_near_detail, HomeSummaryCalculator.NEAR_HOME_RADIUS_KM.toInt())
            },
        )
    }
}

@Composable
private fun RowScope.StatCard(label: String, value: String, detail: String) {
    Card(
        Modifier
            .weight(1f)
            .fillMaxHeight(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Label(label)
            Text(value, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Muted(detail, small = true)
        }
    }
}

/**
 * Hızlı erişim (17): simge üstte, yazı altta. 18 (kullanıcı kararı): 112 yerine Toplanma Alanları;
 * 112 yalnızca açık yardım isteği varken kırmızı kartta.
 */
@Composable
private fun QuickActions(actions: HomeActions) {
    // 18: "Toplanma alanı" iki satıra geçebilir; üç kutu da en uzunu kadar (eşit yükseklik kuralı).
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickTile(R.drawable.ic_map, R.string.home_quick_map, actions.onOpenMap)
        QuickTile(R.drawable.ic_chart, R.string.home_quick_statistics, actions.onOpenStatistics)
        QuickTile(R.drawable.ic_flag, R.string.home_quick_assembly, actions.onOpenAssemblyAreas)
    }
}

@Composable
private fun RowScope.QuickTile(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    onClick: () -> Unit,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .pressScale(interaction),
        shape = RoundedCornerShape(18.dp),
        color = container,
        contentColor = content,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp))
            Text(
                stringResource(label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Açık yardım isteği (12d): kırmızı, en üstte; dokununca Aile Çemberi. 18 (kullanıcı kararı): solda
 * kalp gibi atan beyaz 112 düğmesi (`PulsingEmergencyButton`) (yalnızca çevirici; Aile Çemberi widget'ıyla aynı); hem yardım
 * isteyende hem diğer üyelerde.
 */
@Composable
private fun OpenHelpCard(board: CircleBoard, actions: HomeActions) {
    val unnamed = stringResource(R.string.circle_member_unnamed)
    // Kendi isteğim "Yardım isteyen: <kendi adım>" diye değil, kendime göre yazılır.
    val others = board.openHelps.filterNot { it.isMe }
    HelpAlertCard(
        label = stringResource(R.string.screen_family_circle),
        title = if (others.isEmpty()) {
            stringResource(R.string.home_circle_help_me)
        } else {
            stringResource(R.string.home_circle_help, others.joinToString(", ") { it.member.displayName ?: unnamed })
        },
        hint = if (others.isEmpty()) stringResource(R.string.home_circle_help_me_hint) else null,
        onClick = actions.onOpenCircle,
        onCall = actions.onCallEmergency,
    )
}

/**
 * 18 (kullanıcı kararı): Aile Çemberi'nde değilken verilen "Yardım lazım". Aynı kırmızı kart ve 112;
 * çembere iletildiği yazılmaz. Dokununca Yardım ekranı (düdük, öneriler, "Artık güvendeyim").
 */
@Composable
private fun LocalHelpCard(onClick: () -> Unit, onCall: () -> Unit) {
    HelpAlertCard(
        label = stringResource(R.string.home_local_help_label),
        title = stringResource(R.string.home_circle_help_me),
        hint = stringResource(R.string.home_local_help_hint),
        onClick = onClick,
        onCall = onCall,
    )
}

@Composable
private fun HelpAlertCard(label: String, title: String, hint: String?, onClick: () -> Unit, onCall: () -> Unit) {
    val colors = statusColors(CircleStatus.HELP)
    val interaction = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction),
        colors = CardDefaults.cardColors(containerColor = colors.container, contentColor = colors.content),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            PulsingEmergencyButton(
                container = colors.content,
                content = colors.container,
                onClick = onCall,
                modifier = Modifier.padding(end = 16.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelLarge)
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (hint != null) Text(hint, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
        }
    }
}

/** Aile Çemberi kartı (17; 18'de toplanma alanı satırı çıktı). */
@Composable
private fun CircleCard(board: CircleBoard?, onOpenCircle: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        CircleRow(board, onOpenCircle)
    }
}

@Composable
private fun CircleRow(board: CircleBoard?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val names = board?.latest?.rows?.map { it.member.displayName }.orEmpty()
        if (names.isEmpty()) {
            RowIcon(R.drawable.ic_group, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        } else {
            Avatars(names.take(3))
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.screen_family_circle), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            val latest = board?.latest
            Muted(
                when {
                    board == null -> stringResource(R.string.home_circle_none_short)
                    latest != null -> stringResource(
                        R.string.home_circle_latest,
                        latest.eventLabel ?: stringResource(R.string.circle_quake_unknown),
                        latest.respondedCount,
                        latest.rows.size,
                    )
                    else -> stringResource(R.string.home_circle_no_response, board.memberCount)
                },
                small = true,
            )
        }
        Chevron()
    }
}

/** Üst üste binen baş harfli yuvarlaklar. */
@Composable
private fun Avatars(names: List<String?>) {
    val card = MaterialTheme.colorScheme.surfaceContainerHighest
    Box {
        names.forEachIndexed { index, name ->
            Box(
                modifier = Modifier
                    .offset(x = (index * 22).dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .border(2.dp, card, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    initials(name),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        // Kutunun genişliği son yuvarlağı da kapsasın.
        Box(Modifier.size(width = (32 + (names.size - 1) * 22).dp, height = 32.dp))
    }
}

private fun initials(name: String?): String =
    name?.trim()?.split(Regex("\\s+"))?.take(2)?.mapNotNull { it.firstOrNull()?.uppercaseChar() }?.joinToString("")
        ?.ifEmpty { null } ?: "?"

/**
 * Afet Çantası (17): diğer satırlardan dolgun ayrı kart; Temel ve Önerilen yan yana iki çubuk,
 * tarihi geçen / yaklaşan malzeme uyarısı.
 */
@Composable
private fun KitCard(kit: KitStatus?, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Card(onClick = onClick, interactionSource = interaction, modifier = Modifier.fillMaxWidth().pressScale(interaction)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                RowIcon(
                    R.drawable.ic_kit,
                    if (dark) KitIconContainerDark else KitIconContainer,
                    if (dark) KitIconContentDark else KitIconContent,
                    size = 38.dp,
                )
                Text(
                    stringResource(R.string.nav_kit),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Chevron()
            }
            if (kit == null) {
                Muted(stringResource(R.string.home_kit_not_started))
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    KitBar(R.string.kit_priority_essential, kit.essential, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    KitBar(R.string.kit_priority_recommended, kit.recommended, MaterialTheme.colorScheme.outline, Modifier.weight(1f))
                }
                when {
                    kit.expiredCount > 0 -> Text(
                        stringResource(R.string.kit_banner_expired, kit.expiredCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    kit.expiringSoonCount > 0 -> Text(
                        stringResource(R.string.kit_banner_soon, kit.expiringSoonCount),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun KitBar(@StringRes label: Int, progress: KitProgress, color: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Muted("${progress.done} / ${progress.total}", small = true)
        }
        val fraction = rememberEntranceValue(progress.fraction)
        SarsintiProgressBar(fraction = fraction, color = color, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun RowIcon(@DrawableRes icon: Int, container: Color, content: Color, size: androidx.compose.ui.unit.Dp = 34.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Chevron() {
    Icon(
        painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.outline,
    )
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Muted(text: String, small: Boolean = false) {
    Text(
        text,
        style = if (small) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// Çanta simgesinin sıcak zemini (tasarım "D"); turuncu büyüklük renginden ayrı, soluk bir ton.
private val KitIconContainer = Color(0xFFFBEBD7)
private val KitIconContent = Color(0xFF9A5A0B)
private val KitIconContainerDark = Color(0xFF3A2A12)
private val KitIconContentDark = Color(0xFFF0B566)

@Preview(showBackground = true, heightDp = 1100)
@Composable
private fun HomePreview() {
    val now = 1_764_432_000_000L
    val quake = Earthquake(
        eventId = "1", timeMillis = now - 18 * 60_000, latitude = 39.6, longitude = 32.9, depthKm = 7.0,
        magnitude = 2.3, magnitudeType = "ML", location = "Çay (Afyonkarahisar)", province = "Afyonkarahisar", district = "Çay",
    )
    SarsintiTheme {
        HomeContent(
            uiState = HomeUiState(
                isLoaded = true,
                locationLabel = "Çankaya, Ankara",
                earthquakes = HomeEarthquakes(
                    isLoaded = true,
                    status = PersonalStatus(NotificationRule(), hasHome = true, followedProvinceCount = 0, match = null),
                    latest = quake,
                    latestDistanceKm = 214.0,
                    lastDay = DaySummary(count = 21, strongest = quake.copy(magnitude = 4.3), nearHomeCount = 10),
                    lastUpdatedMillis = now - 60_000,
                    nowMillis = now,
                ),
                kit = KitStatus(KitProgress(18, 24), KitProgress(5, 11), expiredCount = 1, expiringSoonCount = 0),
                circleKnown = true,
            ),
            actions = HomeActions(),
        )
    }
}
