package com.ilkimeren.sarsinti.ui.circle

import com.ilkimeren.sarsinti.ui.components.Heartbeat
import com.ilkimeren.sarsinti.ui.components.PulsingEmergencyButton
import com.ilkimeren.sarsinti.ui.components.AdaptiveButtonPair
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ilkimeren.sarsinti.ui.components.rememberPermissionRequest
import com.ilkimeren.sarsinti.ui.components.LOCATION_PERMISSIONS
import androidx.compose.ui.text.style.TextAlign
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.ExpandChevron
import com.ilkimeren.sarsinti.data.model.BoardRow
import com.ilkimeren.sarsinti.data.model.Circle
import com.ilkimeren.sarsinti.data.model.CircleBoard
import com.ilkimeren.sarsinti.data.model.CircleMember
import com.ilkimeren.sarsinti.data.model.CircleResponseEntry
import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.data.model.Coordinates
import com.ilkimeren.sarsinti.data.model.OpenHelp
import com.ilkimeren.sarsinti.data.model.QuakeBlock
import com.ilkimeren.sarsinti.data.model.RespondableQuake
import com.ilkimeren.sarsinti.data.repository.CircleState
import com.ilkimeren.sarsinti.data.repository.QuakeResponse
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.components.dialEmergency
import com.ilkimeren.sarsinti.ui.components.relativeTimeText
import com.ilkimeren.sarsinti.ui.earthquakes.detail.FeltActions
import com.ilkimeren.sarsinti.ui.earthquakes.detail.FeltRatingSheet
import com.ilkimeren.sarsinti.ui.help.EmergencyCallButton
import com.ilkimeren.sarsinti.ui.earthquakes.detail.ResponseButtons
import com.ilkimeren.sarsinti.ui.earthquakes.detail.intensityLabelRes
import com.ilkimeren.sarsinti.ui.theme.MagnitudeColorPair
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import com.ilkimeren.sarsinti.util.CircleBoardBuilder
import com.ilkimeren.sarsinti.util.CircleMaps
import com.ilkimeren.sarsinti.util.InviteCode

/** Ekranın kullanıcı eylemleri. */
data class CircleActions(
    val onOpenDialog: (CircleDialog) -> Unit = {},
    val onCloseDialog: () -> Unit = {},
    val onCreate: (circleName: String, displayName: String?) -> Unit = { _, _ -> },
    val onJoin: (code: String, displayName: String?) -> Unit = { _, _ -> },
    /** Bir depreme yanıt (12d): puan paneli, hissetmedim, artık güvendeyim. */
    val onOpenRating: (eventId: String) -> Unit = {},
    val onDismissRating: () -> Unit = {},
    val onRespond: (eventId: String, QuakeResponse) -> Unit = { _, _ -> },
    /** Yeni "Yardım lazım": Yardım ekranı açılır ve istek gönderilir. */
    val onRequestHelp: (eventId: String) -> Unit = {},
    /** Açık yardım isteğimin "Yardım ekranı" düğmesi: göndermeden açar (12.5). */
    val onOpenHelpScreen: (eventId: String) -> Unit = {},
    val onCallEmergency: () -> Unit = {},
    val onRequestLocationPermission: () -> Unit = {},
    val onShareCode: (String) -> Unit = {},
    val onShowOnMap: (Coordinates, String?) -> Unit = { _, _ -> },
    val onLeave: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onRemove: (uid: String) -> Unit = {},
) {
    /** Bir deprem için ortak yanıt düğmelerinin eylemleri. */
    fun feltFor(eventId: String) = FeltActions(
        onOpenRatingSheet = { onOpenRating(eventId) },
        onSubmitNotFelt = { onRespond(eventId, QuakeResponse.NotFelt) },
        onRequestHelp = { onRequestHelp(eventId) },
        onOpenHelpScreen = { onOpenHelpScreen(eventId) },
        onCallEmergency = onCallEmergency,
        onResolveHelp = { onRespond(eventId, QuakeResponse.Resolved) },
    )
}

@Composable
fun FamilyCircleScreen(
    /** Yardım ekranı; `send`: yeni "Yardım lazım" basışında `true` (12.5). */
    onOpenHelp: (eventId: String, send: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FamilyCircleViewModel = viewModel(factory = FamilyCircleViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Yanıtla birlikte konum gidebilsin diye izin bu ekrandan istenebilir (12c). Yanıt verirken
    // izin sorulmaz: deprem anında kişiyi bekletmemek için konum yalnızca izin varsa eklenir.
    var locationGranted by remember { mutableStateOf(hasLocationPermission(context)) }
    val requestPermission = rememberPermissionRequest(LOCATION_PERMISSIONS) { locationGranted = it }
    // 17g: telefonun ayarlarından dönünce izin yeniden okunur.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { locationGranted = hasLocationPermission(context) }

    val shareText = stringResource(R.string.circle_share_text)
    val shareTitle = stringResource(R.string.circle_share_code)

    FamilyCircleContent(
        uiState = uiState,
        hasLocationPermission = locationGranted,
        onMessageShown = viewModel::dismissMessage,
        actions = CircleActions(
            onOpenDialog = viewModel::openDialog,
            onCloseDialog = viewModel::closeDialog,
            onCreate = viewModel::create,
            onJoin = viewModel::join,
            onOpenRating = viewModel::openRatingSheet,
            onDismissRating = viewModel::dismissRatingSheet,
            onRespond = viewModel::respond,
            onRequestHelp = { eventId -> onOpenHelp(eventId, true) },
            onOpenHelpScreen = { eventId -> onOpenHelp(eventId, false) },
            onCallEmergency = { context.dialEmergency() },
            onRequestLocationPermission = requestPermission,
            onShareCode = { code ->
                val send = Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, String.format(shareText, code))
                context.startSafely(Intent.createChooser(send, shareTitle))
            },
            onShowOnMap = { location, label -> context.openMap(location, label) },
            onLeave = viewModel::leave,
            onDelete = viewModel::deleteCircle,
            onRemove = viewModel::removeMember,
        ),
        modifier = modifier,
    )
}

@Composable
fun FamilyCircleContent(
    uiState: FamilyCircleUiState,
    actions: CircleActions,
    modifier: Modifier = Modifier,
    hasLocationPermission: Boolean = true,
    onMessageShown: () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val messageText = uiState.message?.let { stringResource(it.textRes) }
    LaunchedEffect(uiState.message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            onMessageShown()
        }
    }

    Scaffold(
        modifier = modifier,
        // 12.5: alt çubukta kendi sekmesi; sekmenin ilk ekranı olduğu için geri oku yok.
        topBar = { SarsintiTopBar(titleRes = R.string.screen_family_circle, iconRes = R.drawable.ic_group) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        val circle = uiState.circle
        val board = uiState.board
        when {
            circle is CircleState.Loading -> Column(
                contentModifier,
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { CircularProgressIndicator() }

            circle is CircleState.Error -> Column(contentModifier.padding(24.dp), verticalArrangement = Arrangement.Center) {
                Text(
                    stringResource(R.string.circle_error),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            circle is CircleState.InCircle && board != null ->
                InCircle(circle, board, uiState, hasLocationPermission, actions, contentModifier)

            else -> NoCircle(uiState.isBusy, actions, contentModifier)
        }
    }

    CircleDialogs(uiState, actions)
    uiState.ratingEventId?.let { eventId ->
        FeltRatingSheet(
            initialIntensity = null,
            onSubmit = { actions.onRespond(eventId, QuakeResponse.FeltSafe(it)) },
            onDismiss = actions.onDismissRating,
        )
    }
}

@Composable
private fun NoCircle(isBusy: Boolean, actions: CircleActions, modifier: Modifier) {
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.circle_intro_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.circle_intro_text), style = MaterialTheme.typography.bodyMedium)
        Button(
            onClick = { actions.onOpenDialog(CircleDialog.Create) },
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.circle_create)) }
        OutlinedButton(
            onClick = { actions.onOpenDialog(CircleDialog.Join) },
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.circle_join)) }
        if (isBusy) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
        PrivacyNote()
    }
}

/**
 * Çember panosu (12d, kullanıcı kararı): depreme göre. Sıra: açık yardım istekleri, son deprem
 * (herkesin o depreme yanıtı), önceki depremler (kapalı), konum izni, çemberden çıkış.
 */
@Composable
private fun InCircle(
    state: CircleState.InCircle,
    board: CircleBoard,
    uiState: FamilyCircleUiState,
    hasLocationPermission: Boolean,
    actions: CircleActions,
    modifier: Modifier,
) {
    var showEarlier by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(board.openHelps, key = { "help-${it.response.eventId}-${it.member.uid}" }) { help ->
            OpenHelpCard(help, uiState.nowMillis, actions)
        }
        item(key = "latest") {
            val latest = board.latest
            if (latest == null) {
                NoQuakeCard()
            } else {
                QuakeBlockCard(latest, isLatest = true, uiState, actions)
            }
        }
        if (board.earlier.isNotEmpty()) {
            item(key = "earlier_title") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showEarlier = !showEarlier }
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        stringResource(R.string.circle_earlier_title, board.earlier.size),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    ExpandChevron(showEarlier)
                }
            }
            if (showEarlier) {
                items(board.earlier, key = { "block-${it.eventId}" }) { block ->
                    Box(Modifier.animateItem()) { QuakeBlockCard(block, isLatest = false, uiState, actions) }
                }
            }
        }
        if (!hasLocationPermission) item(key = "location") { LocationPermissionCard(actions) }
        item(key = "header") { CircleHeader(state.circle, board.memberCount, actions) }
        if (state.isOwner) {
            item(key = "members") { OwnerMembersCard(state, actions) }
        }
        item(key = "leave") {
            OutlinedButton(
                onClick = {
                    actions.onOpenDialog(if (state.isOwner) CircleDialog.ConfirmDelete else CircleDialog.ConfirmLeave)
                },
                enabled = !uiState.isBusy,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(if (state.isOwner) R.string.circle_delete else R.string.circle_leave)) }
        }
        item(key = "privacy") { PrivacyNote() }
    }
}

/**
 * Açık yardım isteği: kırmızı, en üstte. Benimse 112 ve "Artık güvendeyim". 18 (kullanıcı kararı):
 * başkasının isteğinde solda kalp gibi atan 112 (Ana Sayfa'dakiyle aynı).
 */
@Composable
private fun OpenHelpCard(help: OpenHelp, nowMillis: Long, actions: CircleActions) {
    val colors = statusColors(CircleStatus.HELP)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.container, contentColor = colors.content),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!help.isMe) {
                PulsingEmergencyButton(
                    container = colors.content,
                    content = colors.container,
                    onClick = actions.onCallEmergency,
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val name = help.member.displayName ?: stringResource(R.string.circle_member_unnamed)
                Text(
                    if (help.isMe) stringResource(R.string.circle_help_me) else stringResource(R.string.circle_help_other, name),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(eventLine(help.response.eventLabel, help.response.updatedAtMillis, nowMillis), style = MaterialTheme.typography.bodyMedium)
                if (help.isMe) {
                    MyOpenHelpActions(help.response.eventId, colors, actions)
                } else {
                    help.response.location?.let { location ->
                        TextButton(onClick = { actions.onShowOnMap(location, help.member.displayName) }) {
                            Text(stringResource(R.string.circle_show_on_map), color = colors.content)
                        }
                    } ?: Text(stringResource(R.string.circle_no_location), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/**
 * Kırmızı kartın içindeki kendi yardım isteğim: beyaz zeminli belirgin 112, beyaz çerçeveli ikincil
 * düğmeler (kırmızı üstüne kırmızı/mor yazı kullanılmaz), onaylı "Artık güvendeyim".
 */
@Composable
private fun MyOpenHelpActions(eventId: String, colors: MagnitudeColorPair, actions: CircleActions) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        // 18 (kullanıcı isteği): kendi açık isteğimdeki 112 de kalp gibi atar.
        Heartbeat(haloColor = colors.content, shape = MaterialTheme.shapes.large) {
            EmergencyCallButton(onClick = actions.onCallEmergency, compact = true, inverted = true)
        }
        // 17f eşit yükseklik: iki düğme aynı boyda, yazıları ortalı.
        AdaptiveButtonPair(
            first = { modifier ->
                OutlinedButton(
                    onClick = { actions.onOpenHelpScreen(eventId) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.content),
                    border = BorderStroke(1.dp, colors.content),
                    modifier = modifier,
                ) { Text(stringResource(R.string.help_open_screen), textAlign = TextAlign.Center) }
            },
            second = { modifier ->
                OutlinedButton(
                    onClick = { confirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.content),
                    border = BorderStroke(1.dp, colors.content),
                    modifier = modifier,
                ) { Text(stringResource(R.string.help_resolve), textAlign = TextAlign.Center) }
            },
        )
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            text = { Text(stringResource(R.string.help_resolve_confirm)) },
            confirmButton = {
                TextButton(onClick = { confirm = false; actions.onRespond(eventId, QuakeResponse.Resolved) }) {
                    Text(stringResource(R.string.help_resolve))
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun NoQuakeCard() {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.circle_quake_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.circle_quake_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Bir deprem: başlık, yanıt sayısı, benim yanıtım (yoksa ve verebiliyorsam düğmeler; varsa yanıtım
 * ve "Değiştir"), sonra diğer üyelerin bu depreme yanıtı.
 */
@Composable
private fun QuakeBlockCard(block: QuakeBlock, isLatest: Boolean, uiState: FamilyCircleUiState, actions: CircleActions) {
    var editing by rememberSaveable(block.eventId) { mutableStateOf(false) }
    val myResponse = block.myResponse
    val feltActions = actions.feltFor(block.eventId)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isLatest) {
                Text(
                    stringResource(R.string.circle_quake_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                block.eventLabel ?: stringResource(R.string.circle_quake_unknown),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(
                    R.string.circle_quake_meta,
                    relativeTimeText(block.eventTimeMillis, uiState.nowMillis),
                    block.respondedCount,
                    block.rows.size,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Benim yanıtım. Açık yardım isteğim en üstteki kırmızı kartta.
            when {
                myResponse?.status == CircleStatus.HELP -> Text(
                    stringResource(R.string.felt_my_answer_help),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                )

                myResponse != null && !editing -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.circle_my_answer, statusText(myResponse)),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (block.canRespond) {
                        TextButton(onClick = { editing = true }) { Text(stringResource(R.string.action_change)) }
                    }
                }

                block.canRespond -> {
                    Text(
                        stringResource(R.string.felt_question_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ResponseButtons(
                        actions = feltActions.copy(
                            onOpenRatingSheet = { editing = false; feltActions.onOpenRatingSheet() },
                            onRequestHelp = { editing = false; feltActions.onRequestHelp() },
                            onSubmitNotFelt = { editing = false; feltActions.onSubmitNotFelt() },
                        ),
                        enabled = !uiState.isBusy,
                    )
                }

                else -> Text(
                    stringResource(R.string.circle_cannot_respond),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider()
            block.rows.filterNot { it.isMe }.forEach { row -> MemberRow(row, uiState.nowMillis, actions) }
        }
    }
}

/** Bir üyenin bu depreme yanıtı: renkli nokta, ad, yanıt, zaman, haritada göster. */
@Composable
private fun MemberRow(row: BoardRow, nowMillis: Long, actions: CircleActions) {
    val response = row.response
    val name = row.member.displayName ?: stringResource(R.string.circle_member_unnamed)
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .padding(top = 6.dp, end = 12.dp)
                .size(12.dp)
                .background(
                    color = response?.let { statusColors(it.status).container } ?: MaterialTheme.colorScheme.outlineVariant,
                    shape = CircleShape,
                ),
        )
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                response?.let { statusText(it) } ?: stringResource(R.string.circle_status_none),
                style = MaterialTheme.typography.bodyMedium,
                color = if (response == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (response?.status == CircleStatus.HELP) FontWeight.Bold else FontWeight.Normal,
            )
            response?.updatedAtMillis?.let {
                Text(
                    relativeTimeText(it, nowMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        response?.location?.let { location ->
            TextButton(onClick = { actions.onShowOnMap(location, row.member.displayName) }) {
                Text(stringResource(R.string.circle_show_on_map))
            }
        }
    }
}

/** Kurucu için üye listesi ve çıkarma (çember panosu depreme göre olduğundan ayrı). */
@Composable
private fun OwnerMembersCard(state: CircleState.InCircle, actions: CircleActions) {
    val names = state.members.associate { it.uid to it.displayName }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.circle_members_title), style = MaterialTheme.typography.titleMedium)
            state.circle.memberUids.forEach { uid ->
                val name = names[uid] ?: stringResource(R.string.circle_member_unnamed)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (uid == state.myUid) "$name (${stringResource(R.string.circle_member_me)})" else name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    if (uid != state.myUid) {
                        TextButton(onClick = { actions.onOpenDialog(CircleDialog.ConfirmRemove(uid, names[uid])) }) {
                            Text(stringResource(R.string.circle_remove), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationPermissionCard(actions: CircleActions) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.circle_location_permission), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = actions.onRequestLocationPermission) {
                Text(stringResource(R.string.circle_location_permission_action))
            }
        }
    }
}

@Composable
private fun statusText(response: CircleResponseEntry): String {
    val intensity = response.intensity
    return if (response.status == CircleStatus.SAFE && intensity != null) {
        stringResource(R.string.circle_status_safe_detail, intensity, stringResource(intensityLabelRes(intensity)))
    } else {
        stringResource(response.status.labelRes)
    }
}

@Composable
private fun eventLine(label: String?, atMillis: Long?, nowMillis: Long): String = listOfNotNull(
    label,
    atMillis?.let { relativeTimeText(it, nowMillis) },
).joinToString(" · ")

@Composable
private fun CircleHeader(circle: Circle, memberCount: Int, actions: CircleActions) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(circle.name, style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.circle_member_count, memberCount, Circle.MAX_MEMBERS),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.circle_invite_code),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        circle.inviteCode.chunked(3).joinToString(" "),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                OutlinedButton(onClick = { actions.onShareCode(circle.inviteCode) }) {
                    Text(stringResource(R.string.circle_share_code))
                }
            }
        }
    }
}

@Composable
private fun PrivacyNote() {
    Text(
        stringResource(R.string.circle_privacy_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun CircleDialogs(uiState: FamilyCircleUiState, actions: CircleActions) {
    val needsName = uiState.displayName == null
    when (val dialog = uiState.dialog) {
        null -> Unit
        CircleDialog.Create -> InputDialog(
            titleRes = R.string.circle_create,
            fieldLabelRes = R.string.circle_name_label,
            keyboardType = KeyboardType.Text,
            needsName = needsName,
            error = uiState.dialogError,
            isBusy = uiState.isBusy,
            confirmRes = R.string.circle_create_confirm,
            onConfirm = actions.onCreate,
            onDismiss = actions.onCloseDialog,
        )
        CircleDialog.Join -> InputDialog(
            titleRes = R.string.circle_join,
            fieldLabelRes = R.string.circle_code_label,
            keyboardType = KeyboardType.NumberPassword,
            needsName = needsName,
            error = uiState.dialogError,
            isBusy = uiState.isBusy,
            confirmRes = R.string.circle_join_confirm,
            onConfirm = actions.onJoin,
            onDismiss = actions.onCloseDialog,
        )
        CircleDialog.ConfirmLeave -> ConfirmDialog(R.string.circle_leave_confirm, R.string.circle_leave, actions.onLeave, actions.onCloseDialog)
        CircleDialog.ConfirmDelete -> ConfirmDialog(R.string.circle_delete_confirm, R.string.circle_delete, actions.onDelete, actions.onCloseDialog)
        is CircleDialog.ConfirmRemove -> ConfirmDialog(
            textRes = R.string.circle_remove_confirm,
            confirmRes = R.string.circle_remove,
            onConfirm = { actions.onRemove(dialog.uid) },
            onDismiss = actions.onCloseDialog,
            formatArg = dialog.name ?: stringResource(R.string.circle_member_unnamed),
        )
    }
}

/** Çember adı ya da davet kodu; görünen ad yoksa onu da sorar. */
@Composable
private fun InputDialog(
    @StringRes titleRes: Int,
    @StringRes fieldLabelRes: Int,
    keyboardType: KeyboardType,
    needsName: Boolean,
    error: CircleDialogError?,
    isBusy: Boolean,
    @StringRes confirmRes: Int,
    onConfirm: (String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    val fieldError = error?.takeIf {
        it == CircleDialogError.CIRCLE_NAME_EMPTY || it == CircleDialogError.CIRCLE_NAME_LONG || it == CircleDialogError.CODE_INVALID
    }
    val nameError = error?.takeIf { it == CircleDialogError.DISPLAY_NAME_SHORT || it == CircleDialogError.DISPLAY_NAME_LONG }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = {
                        value = if (keyboardType == KeyboardType.NumberPassword) {
                            InviteCode.normalize(it).take(InviteCode.LENGTH)
                        } else {
                            it.take(Circle.NAME_MAX_LENGTH)
                        }
                    },
                    label = { Text(stringResource(fieldLabelRes)) },
                    singleLine = true,
                    isError = fieldError != null,
                    supportingText = if (fieldError != null) {
                        { Text(stringResource(fieldError.textRes)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType,
                        capitalization = KeyboardCapitalization.Sentences,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (needsName) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.circle_display_name_label)) },
                        singleLine = true,
                        isError = nameError != null,
                        supportingText = {
                            Text(
                                nameError?.let { stringResource(it.textRes) }
                                    ?: stringResource(R.string.display_name_note),
                            )
                        },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value, if (needsName) name else null) }, enabled = !isBusy) {
                Text(stringResource(confirmRes))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun ConfirmDialog(
    @StringRes textRes: Int,
    @StringRes confirmRes: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    formatArg: String? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(if (formatArg != null) stringResource(textRes, formatArg) else stringResource(textRes)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(confirmRes), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Güvendeyim, artık güvende ve hissetmedim yeşil; yardım lazım kırmızı (büyüklük renk koduyla aynı tonlar). */
@Composable
fun statusColors(status: CircleStatus): MagnitudeColorPair = when (status) {
    CircleStatus.SAFE, CircleStatus.NOT_FELT, CircleStatus.RESOLVED -> SarsintiTheme.magnitudeColors.minor
    CircleStatus.HELP -> SarsintiTheme.magnitudeColors.strong
}

@get:StringRes
val CircleStatus.labelRes: Int
    get() = when (this) {
        CircleStatus.SAFE -> R.string.circle_status_safe
        CircleStatus.HELP -> R.string.circle_status_help
        CircleStatus.NOT_FELT -> R.string.circle_status_not_felt
        CircleStatus.RESOLVED -> R.string.circle_status_resolved
    }

@get:StringRes
private val CircleMessage.textRes: Int
    get() = when (this) {
        CircleMessage.CREATED -> R.string.circle_message_created
        CircleMessage.JOINED -> R.string.circle_message_joined
        CircleMessage.RESPONSE_SENT -> R.string.circle_message_response_sent
        CircleMessage.NO_HOME -> R.string.felt_not_eligible_no_home
        CircleMessage.QUEUED -> R.string.circle_message_queued
        CircleMessage.INVALID_CODE -> R.string.circle_message_invalid_code
        CircleMessage.ALREADY_IN_CIRCLE -> R.string.circle_message_already
        CircleMessage.JOIN_REJECTED -> R.string.circle_message_join_rejected
        CircleMessage.LEFT -> R.string.circle_message_left
        CircleMessage.DELETED -> R.string.circle_message_deleted
        CircleMessage.REMOVED -> R.string.circle_message_removed
        CircleMessage.FAILED -> R.string.circle_message_failed
    }

@get:StringRes
private val CircleDialogError.textRes: Int
    get() = when (this) {
        CircleDialogError.CIRCLE_NAME_EMPTY -> R.string.circle_error_name_empty
        CircleDialogError.CIRCLE_NAME_LONG -> R.string.circle_error_name_long
        CircleDialogError.DISPLAY_NAME_SHORT -> R.string.circle_error_display_name_short
        CircleDialogError.DISPLAY_NAME_LONG -> R.string.circle_error_display_name_long
        CircleDialogError.CODE_INVALID -> R.string.circle_error_code
    }

private fun hasLocationPermission(context: Context): Boolean = LOCATION_PERMISSIONS.any {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

private fun Context.startSafely(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        // Uygun uygulama yok (ör. SMS uygulaması olmayan tablet); sessizce geçilir.
    }
}

/** Harita uygulamasını işaretle açar; yoksa tarayıcıda Google Haritalar. */
private fun Context.openMap(location: Coordinates, label: String?) {
    val lat = location.latitude
    val lon = location.longitude
    val query = Uri.encode("$lat,$lon(${label.orEmpty()})")
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$query")))
    } catch (e: ActivityNotFoundException) {
        startSafely(Intent(Intent.ACTION_VIEW, Uri.parse(CircleMaps.mapsUrl(lat, lon))))
    }
}

private val previewCircle = Circle("c", "Ailem", "me", "482913", listOf("me", "ayse", "mehmet", "zeynep"))

private fun previewState(): FamilyCircleUiState {
    val now = 10_000_000L
    val members = listOf(
        CircleMember("me", "İlkim"),
        CircleMember("ayse", "Ayşe"),
        CircleMember("mehmet", "Mehmet"),
        CircleMember("zeynep", "Zeynep"),
    )
    val label = "M4.6 · Gölbaşı, Ankara"
    val responses = listOf(
        CircleResponseEntry("ayse", "Ayşe", "e1", label, now - 900_000, CircleStatus.HELP, null, Coordinates(39.9, 32.8), now - 600_000),
        CircleResponseEntry("mehmet", "Mehmet", "e1", label, now - 900_000, CircleStatus.SAFE, 3, null, now - 500_000),
        CircleResponseEntry("zeynep", "Zeynep", "e1", label, now - 900_000, CircleStatus.NOT_FELT, null, null, now - 400_000),
    )
    val inCircle = CircleState.InCircle(previewCircle, members, responses, "me")
    return FamilyCircleUiState(
        circle = inCircle,
        displayName = "İlkim",
        nowMillis = now,
        board = CircleBoardBuilder.build(
            previewCircle, members, responses, listOf(RespondableQuake("e1", label, now - 900_000)), "me", now,
        ),
    )
}

@Preview(showBackground = true, heightDp = 1400)
@Composable
private fun FamilyCirclePreview() {
    SarsintiTheme {
        FamilyCircleContent(uiState = previewState(), actions = CircleActions(), hasLocationPermission = false)
    }
}

@Preview(showBackground = true)
@Composable
private fun FamilyCircleEmptyPreview() {
    SarsintiTheme {
        FamilyCircleContent(uiState = FamilyCircleUiState(circle = CircleState.NoCircle("me")), actions = CircleActions())
    }
}
