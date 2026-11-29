package com.ilkimeren.sarsinti.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.CircleBoard
import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.ExpiryStatus
import com.ilkimeren.sarsinti.data.model.KitProgress
import com.ilkimeren.sarsinti.data.model.NearbyAssemblyArea
import com.ilkimeren.sarsinti.data.repository.EarthquakeSyncPolicy
import com.ilkimeren.sarsinti.data.repository.KitStatus
import com.ilkimeren.sarsinti.ui.assembly.distanceText
import com.ilkimeren.sarsinti.ui.assembly.openAssemblyDirections
import com.ilkimeren.sarsinti.ui.circle.statusColors
import com.ilkimeren.sarsinti.ui.components.MagnitudeBadge
import com.ilkimeren.sarsinti.ui.components.MagnitudeLegend
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.components.dialEmergency
import com.ilkimeren.sarsinti.ui.components.formatDistanceKm
import com.ilkimeren.sarsinti.ui.components.formatMagnitude
import com.ilkimeren.sarsinti.ui.components.relativeTimeText
import com.ilkimeren.sarsinti.ui.kit.expiryColors
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.DaySummary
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
    val onAssemblyDirections: (NearbyAssemblyArea, String) -> Unit = { _, _ -> },
)

/**
 * Ana Sayfa (16'da son hali): son deprem, son 24 saat, hızlı erişim, Aile Çemberi, en yakın
 * toplanma alanı, Afet Çantam. Açık yardım isteği varsa Aile Çemberi kartı en üstte.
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
            onAssemblyDirections = { nearby, label ->
                context.openAssemblyDirections(nearby.area.latitude, nearby.area.longitude, label)
            },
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
        topBar = { SarsintiTopBar(titleRes = R.string.app_name) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val showCircle = uiState.circleKnown
            if (showCircle && uiState.hasOpenHelp) CircleCard(uiState.circleBoard, actions.onOpenCircle)
            val quakes = uiState.earthquakes
            if (quakes.isLoaded) {
                LatestEarthquakeCard(quakes, actions)
                LastDayCard(quakes, actions.onOpenStatistics)
            }
            QuickActions(actions)
            if (showCircle && !uiState.hasOpenHelp) CircleCard(uiState.circleBoard, actions.onOpenCircle)
            if (uiState.isLoaded) AssemblyCard(uiState.nearestAssembly, actions.onOpenAssemblyAreas, actions.onAssemblyDirections)
            if (uiState.isLoaded) KitCard(uiState.kit, actions.onOpenKit)
            MagnitudeLegend()
        }
    }
}

/** Kart başlığı ve sağda ok (kart dokunulabilir). */
@Composable
private fun CardTitle(@StringRes titleRes: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(titleRes),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
    }
}

/** Son deprem (16): rozet, yer, ne zaman, Konumum'a uzaklık; dokununca detay. */
@Composable
private fun LatestEarthquakeCard(quakes: HomeEarthquakes, actions: HomeActions) {
    val latest = quakes.latest
    Card(
        onClick = { if (latest != null) actions.onOpenEarthquake(latest.eventId) else actions.onOpenEarthquakes() },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CardTitle(R.string.home_latest_title)
            if (latest == null) {
                Muted(stringResource(R.string.home_latest_empty))
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MagnitudeBadge(magnitude = latest.magnitude, type = latest.magnitudeType)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(latest.location, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            stringResource(
                                R.string.home_latest_when,
                                relativeTimeText(latest.timeMillis, quakes.nowMillis),
                                TurkeyTime.formatClock(latest.timeMillis, quakes.nowMillis),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        quakes.latestDistanceKm?.let { km ->
                            Text(
                                stringResource(R.string.home_latest_distance, formatDistanceKm(km)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Muted(
                quakes.lastUpdatedMillis?.let {
                    stringResource(R.string.earthquakes_last_updated, TurkeyTime.formatDateTimeShort(it))
                } ?: stringResource(R.string.earthquakes_never_updated),
                small = true,
            )
        }
    }
}

/** Son 24 saat (16): sayı, en büyük, Konumum çevresi; dokununca İstatistikler. */
@Composable
private fun LastDayCard(quakes: HomeEarthquakes, onOpenStatistics: () -> Unit) {
    val summary = quakes.lastDay ?: return
    val minMagnitude = formatMagnitude(EarthquakeSyncPolicy.MIN_MAGNITUDE)
    Card(onClick = onOpenStatistics, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CardTitle(R.string.home_last_day_title)
            val strongest = summary.strongest
            if (summary.count == 0 || strongest == null) {
                Muted(stringResource(R.string.home_last_day_none, minMagnitude))
            } else {
                Text(
                    stringResource(R.string.home_last_day_count, summary.count, minMagnitude),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    stringResource(R.string.home_last_day_strongest, formatMagnitude(strongest.magnitude), strongest.location),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            summary.nearHomeCount?.let { near ->
                Text(
                    stringResource(
                        R.string.home_last_day_near,
                        HomeSummaryCalculator.NEAR_HOME_RADIUS_KM.toInt(),
                        near,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Hızlı erişim (16): Harita, İstatistikler, 112 (çevirici açılır, arama yapılmaz). */
@Composable
private fun QuickActions(actions: HomeActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = actions.onOpenMap, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.home_quick_map), maxLines = 1)
        }
        OutlinedButton(onClick = actions.onOpenStatistics, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.home_quick_statistics), maxLines = 1)
        }
        val help = statusColors(CircleStatus.HELP)
        FilledTonalButton(
            onClick = actions.onCallEmergency,
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = help.container, contentColor = help.content),
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(R.string.felt_call_112), maxLines = 1)
        }
    }
}

@Composable
private fun Muted(text: String, small: Boolean = false) {
    Text(
        text,
        style = if (small) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * En yakın toplanma alanı kısayolu (15): önbellekte varsa adı, uzaklığı ve tek dokunuşla yol tarifi;
 * yoksa ekrana yönlendiren kısa bir davet. Karta dokunmak listeyi açar.
 */
@Composable
private fun AssemblyCard(
    nearest: NearbyAssemblyArea?,
    onOpen: () -> Unit,
    onDirections: (NearbyAssemblyArea, String) -> Unit,
) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (nearest != null) R.string.home_assembly_title else R.string.screen_assembly_areas),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
            }
            if (nearest == null) {
                Text(
                    stringResource(R.string.home_assembly_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val label = nearest.area.name ?: stringResource(R.string.assembly_unnamed)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            stringResource(R.string.home_assembly_distance, distanceText(nearest.distanceKm)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(onClick = { onDirections(nearest, label) }) {
                        Text(stringResource(R.string.assembly_directions))
                    }
                }
            }
        }
    }
}

/**
 * Aile Çemberi kartı (12d): açık yardım isteği varsa kırmızı ve adlar; yoksa son depreme kaç kişinin
 * yanıt verdiği; son 24 saatte deprem yoksa üye sayısı.
 */
@Composable
private fun CircleCard(board: CircleBoard?, onClick: () -> Unit) {
    val helpColors = if (board != null && board.openHelps.isNotEmpty()) statusColors(CircleStatus.HELP) else null
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = if (helpColors != null) {
            CardDefaults.cardColors(containerColor = helpColors.container, contentColor = helpColors.content)
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.screen_family_circle),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
            }
            when {
                board == null -> Text(
                    stringResource(R.string.home_circle_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> {
                    if (board.openHelps.isNotEmpty()) {
                        val unnamed = stringResource(R.string.circle_member_unnamed)
                        Text(
                            stringResource(
                                R.string.home_circle_help,
                                board.openHelps.joinToString(", ") { it.member.displayName ?: unnamed },
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    val latest = board.latest
                    Text(
                        if (latest != null) {
                            stringResource(
                                R.string.home_circle_latest,
                                latest.eventLabel ?: stringResource(R.string.circle_quake_unknown),
                                latest.respondedCount,
                                latest.rows.size,
                            )
                        } else {
                            stringResource(R.string.home_circle_no_response, board.memberCount)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

/**
 * Afet Çantam kartı. Tarihi geçen malzeme varsa kart kırmızı, yaklaşan varsa turuncu zeminli olur
 * ve uyarı kalın yazılır (09b, kullanıcı kararı); ilerleme çubuğu yerinde kalır.
 */
@Composable
private fun KitCard(kit: KitStatus?, onClick: () -> Unit) {
    val essential = kit?.essential
    val expiredCount = kit?.expiredCount ?: 0
    val expiringSoonCount = kit?.expiringSoonCount ?: 0
    val warningStatus = when {
        expiredCount > 0 -> ExpiryStatus.EXPIRED
        expiringSoonCount > 0 -> ExpiryStatus.SOON
        else -> ExpiryStatus.OK
    }
    val warningColors = expiryColors(warningStatus)
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = if (warningColors != null) {
            CardDefaults.cardColors(containerColor = warningColors.container, contentColor = warningColors.content)
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.nav_kit),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
            }
            if (essential == null) {
                Text(
                    stringResource(R.string.home_kit_not_started),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LinearProgressIndicator(
                    progress = { essential.fraction },
                    color = warningColors?.content ?: MaterialTheme.colorScheme.primary,
                    trackColor = warningColors?.content?.copy(alpha = 0.25f) ?: MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Text(
                    text = if (essential.isComplete) {
                        stringResource(R.string.kit_status_essential_complete)
                    } else {
                        stringResource(R.string.home_kit_essential_progress, essential.done, essential.total)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        warningColors != null -> LocalContentColor.current
                        essential.isComplete -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
                if (expiredCount > 0) {
                    Text(
                        stringResource(R.string.kit_banner_expired, expiredCount),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (expiringSoonCount > 0) {
                    Text(
                        stringResource(R.string.kit_banner_soon, expiringSoonCount),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (expiredCount > 0) FontWeight.Normal else FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun HomePreview() {
    val now = 1_764_432_000_000L
    val quake = Earthquake(
        eventId = "1", timeMillis = now - 18 * 60_000, latitude = 39.6, longitude = 32.9, depthKm = 7.0,
        magnitude = 4.2, magnitudeType = "ML", location = "Gölbaşı (Ankara)", province = "Ankara", district = "Gölbaşı",
    )
    SarsintiTheme {
        HomeContent(
            uiState = HomeUiState(
                isLoaded = true,
                earthquakes = HomeEarthquakes(
                    isLoaded = true,
                    latest = quake,
                    latestDistanceKm = 36.0,
                    lastDay = DaySummary(count = 37, strongest = quake, nearHomeCount = 3),
                    lastUpdatedMillis = now - 60_000,
                    nowMillis = now,
                ),
                kit = KitStatus(KitProgress(18, 24), expiredCount = 1, expiringSoonCount = 2),
            ),
            actions = HomeActions(),
        )
    }
}
