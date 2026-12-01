package com.ilkimeren.sarsinti.ui.help

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.ui.circle.statusColors
import com.ilkimeren.sarsinti.ui.components.LOCATION_PERMISSIONS
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.components.rememberPermissionRequest
import com.ilkimeren.sarsinti.ui.location.rememberLocationSettingsRequest
import com.ilkimeren.sarsinti.ui.components.dialEmergency
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

/**
 * Yardım ekranı (12d, kullanıcı kararı). Panikteki kişi için: en üstte büyük "112'yi ara",
 * altında isteğin durumu, düdük, AFAD'ın enkaz altı önerileri; en altta küçük "Artık güvendeyim".
 */
@Composable
fun HelpScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HelpViewModel = viewModel(factory = HelpViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val whistle = remember { WhistlePlayer(context) }
    var whistlePlaying by remember { mutableStateOf(false) }
    // Ekrandan çıkınca düdük durur.
    DisposableEffect(Unit) { onDispose { whistle.stop() } }
    LaunchedEffect(uiState.resolved) { if (uiState.resolved) onBack() }

    // 18: yardım isteğindeki konum o anki konumdur. İzin yoksa izin, konum kapalıysa "Konum açılsın
    // mı?" penceresi bir kez kendiliğinden açılır; açılınca konum alınıp çembere eklenir.
    val requestPermission = rememberPermissionRequest(LOCATION_PERMISSIONS) { viewModel.retryLocation() }
    val requestLocationOn = rememberLocationSettingsRequest(onReady = viewModel::retryLocation, onDeclined = {})
    val fixLocation: () -> Unit = {
        when (uiState.locationProblem) {
            LocationProblem.NO_PERMISSION -> requestPermission()
            LocationProblem.SERVICE_OFF -> requestLocationOn()
            else -> viewModel.retryLocation()
        }
    }
    LaunchedEffect(uiState.autoPromptPending) {
        if (uiState.autoPromptPending) {
            viewModel.onAutoPromptShown()
            fixLocation()
        }
    }
    // Telefon ayarlarından izin verilip ya da konum açılıp dönülünce.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val problem = uiState.locationProblem
        if (problem == LocationProblem.NO_PERMISSION || problem == LocationProblem.SERVICE_OFF) viewModel.retryLocation()
    }

    HelpContent(
        uiState = uiState,
        whistlePlaying = whistlePlaying,
        onBack = onBack,
        onCall = { context.dialEmergency() },
        onToggleWhistle = {
            if (whistle.isPlaying) whistle.stop() else whistle.start()
            whistlePlaying = whistle.isPlaying
        },
        onRetry = viewModel::retry,
        onFixLocation = fixLocation,
        onAskResolve = viewModel::askResolve,
        onConfirmResolve = {
            whistle.stop()
            whistlePlaying = false
            viewModel.resolve()
        },
        onCancelResolve = viewModel::cancelResolve,
        modifier = modifier,
    )
}

@Composable
fun HelpContent(
    uiState: HelpUiState,
    whistlePlaying: Boolean,
    onBack: () -> Unit,
    onCall: () -> Unit,
    onToggleWhistle: () -> Unit,
    onRetry: () -> Unit,
    onAskResolve: () -> Unit,
    onConfirmResolve: () -> Unit,
    onCancelResolve: () -> Unit,
    onFixLocation: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = R.string.help_title, onBack = onBack, iconRes = R.drawable.ic_call) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. En önemli eylem: büyük, en üstte, gölgeli ve simgeli (bilgi kutusu değil, düğme olduğu belli olsun).
            EmergencyCallButton(onClick = onCall)

            // 2. İsteğin durumu (çemberde değilse gösterilmez: yalnızca 112).
            if (uiState.showsCircleStatus) StatusCard(uiState, onRetry, onFixLocation)

            // 3. Düdük.
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onToggleWhistle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                    ) {
                        Text(
                            stringResource(if (whistlePlaying) R.string.help_whistle_stop else R.string.help_whistle_start),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Text(
                        stringResource(R.string.help_whistle_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 4. AFAD'ın enkaz altı önerileri.
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.help_tips_title), style = MaterialTheme.typography.titleMedium)
                    TIPS.forEach { Tip(it) }
                    Text(
                        stringResource(R.string.help_tips_source),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 5. Geri alma: küçük ve ayrık, onaylı.
            if (uiState.showsResolve) {
                TextButton(
                    onClick = onAskResolve,
                    enabled = !uiState.isResolving,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text(stringResource(R.string.help_resolve)) }
            }
        }
    }

    if (uiState.showResolveConfirm) {
        AlertDialog(
            onDismissRequest = onCancelResolve,
            text = { Text(stringResource(if (uiState.phase == HelpPhase.NOT_IN_CIRCLE) R.string.help_resolve_confirm_local else R.string.help_resolve_confirm)) },
            confirmButton = { TextButton(onClick = onConfirmResolve) { Text(stringResource(R.string.help_resolve)) } },
            dismissButton = { TextButton(onClick = onCancelResolve) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/**
 * 112 düğmesi: telefon simgesi, iri yazı, gölge. [compact] değilse alt satırda "dokununuz" (Yardım
 * ekranı); [inverted] kırmızı kartın içinde beyaz zemin, kırmızı yazı.
 */
@Composable
fun EmergencyCallButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    inverted: Boolean = false,
) {
    val help = statusColors(CircleStatus.HELP)
    // Kırmızı kartın içinde ters renk (beyaz zemin, kırmızı yazı) kullanılır.
    val container = if (inverted) help.content else help.container
    val content = if (inverted) help.container else help.content
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp, pressedElevation = 2.dp),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) 64.dp else 112.dp),
    ) {
        Icon(
            painterResource(R.drawable.ic_call),
            contentDescription = null,
            modifier = Modifier.size(if (compact) 28.dp else 40.dp),
        )
        Column(Modifier.padding(start = 16.dp)) {
            Text(
                stringResource(R.string.felt_call_112),
                style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            if (!compact) {
                Text(stringResource(R.string.help_call_subtitle), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun StatusCard(uiState: HelpUiState, onRetry: () -> Unit, onFixLocation: () -> Unit) {
    val isProblem = uiState.phase == HelpPhase.FAILED || uiState.phase == HelpPhase.QUEUED
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (isProblem) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (uiState.phase == HelpPhase.SENDING) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                }
                Text(
                    stringResource(
                        when (uiState.phase) {
                            HelpPhase.SENDING -> R.string.help_status_sending
                            HelpPhase.SENT -> R.string.help_status_sent
                            HelpPhase.QUEUED -> R.string.help_status_queued
                            else -> R.string.help_status_failed
                        },
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = if (uiState.phase == HelpPhase.SENDING) 12.dp else 0.dp),
                )
            }
            val locationShared = uiState.locationShared
            val delivered = uiState.phase == HelpPhase.SENT || uiState.phase == HelpPhase.QUEUED
            if (delivered && (uiState.isLocating || locationShared != null)) {
                Text(
                    stringResource(
                        when {
                            uiState.isLocating -> R.string.help_location_adding
                            locationShared == true -> R.string.help_location_shared
                            uiState.locationProblem == LocationProblem.NO_PERMISSION -> R.string.help_location_no_permission
                            uiState.locationProblem == LocationProblem.SERVICE_OFF -> R.string.help_location_off
                            else -> R.string.help_location_not_shared
                        },
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                )
                val problem = uiState.locationProblem
                if (!uiState.isLocating && problem != null) {
                    OutlinedButton(onClick = onFixLocation) {
                        Text(
                            stringResource(
                                when (problem) {
                                    LocationProblem.NO_PERMISSION -> R.string.assembly_permission_action
                                    LocationProblem.SERVICE_OFF -> R.string.assembly_location_on_action
                                    LocationProblem.UNAVAILABLE -> R.string.action_retry
                                },
                            ),
                        )
                    }
                }
            }
            if (uiState.phase == HelpPhase.FAILED) {
                OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
            }
        }
    }
}

@Composable
private fun Tip(@StringRes res: Int) {
    Row {
        Text("•  ", style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(res), style = MaterialTheme.typography.bodyLarge)
    }
}

private val TIPS = listOf(
    R.string.help_tip_dust,
    R.string.help_tip_shout,
    R.string.help_tip_energy,
    R.string.help_tip_signal,
)

@Preview(showBackground = true, heightDp = 1100)
@Composable
private fun HelpPreview() {
    SarsintiTheme {
        HelpContent(
            uiState = HelpUiState(phase = HelpPhase.SENT, locationShared = true),
            whistlePlaying = false,
            onBack = {},
            onCall = {},
            onToggleWhistle = {},
            onRetry = {},
            onAskResolve = {},
            onConfirmResolve = {},
            onCancelResolve = {},
        )
    }
}
