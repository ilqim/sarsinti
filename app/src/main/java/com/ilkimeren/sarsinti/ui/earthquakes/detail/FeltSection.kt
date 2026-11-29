package com.ilkimeren.sarsinti.ui.earthquakes.detail

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.data.model.DistrictFelt
import com.ilkimeren.sarsinti.data.model.FeltEligibility
import com.ilkimeren.sarsinti.data.model.FeltReport
import com.ilkimeren.sarsinti.data.model.FeltSummary
import com.ilkimeren.sarsinti.ui.circle.statusColors
import com.ilkimeren.sarsinti.ui.components.formatOneDecimal
import com.ilkimeren.sarsinti.ui.help.EmergencyCallButton
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

/** Hissedilme bölümünün kullanıcı eylemleri. */
data class FeltActions(
    val onOpenRatingSheet: () -> Unit = {},
    val onDismissRatingSheet: () -> Unit = {},
    val onSubmitFelt: (intensity: Int) -> Unit = {},
    val onSubmitNotFelt: () -> Unit = {},
    /** Yeni "Yardım lazım" basışı: Yardım ekranı açılır ve istek gönderilir. */
    val onRequestHelp: () -> Unit = {},
    /** Açık yardım isteğinin "Yardım ekranı" düğmesi: istek yeniden gönderilmez (12.5). */
    val onOpenHelpScreen: () -> Unit = {},
    val onCallEmergency: () -> Unit = {},
    /** "Artık güvendeyim" (12d). */
    val onResolveHelp: () -> Unit = {},
    val onGenerateDemo: () -> Unit = {},
    val onClearDemo: () -> Unit = {},
)

/** 1–5 puanın açıklaması (bağlam 3.7). */
@StringRes
fun intensityLabelRes(intensity: Int): Int = when (intensity) {
    1 -> R.string.felt_intensity_1
    2 -> R.string.felt_intensity_2
    3 -> R.string.felt_intensity_3
    4 -> R.string.felt_intensity_4
    else -> R.string.felt_intensity_5
}

/**
 * Detay sayfasındaki "Hissettiniz mi?" kartı (11, 12c): üç yanıt (Güvendeyim / Yardım lazım /
 * Hissetmedim), yanıtım, 112, özet ve ilçe listesi.
 */
@Composable
fun FeltSection(state: FeltUiState, actions: FeltActions, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.detail_felt_title), style = MaterialTheme.typography.titleMedium)
            MyAnswer(state, actions)
            state.message?.let { FeltMessageText(it) }
            HorizontalDivider()
            Summary(state)
            if (state.demoMode) DemoControls(state.summary?.includesDemo == true, actions)
        }
    }
}

@Composable
private fun MyAnswer(state: FeltUiState, actions: FeltActions) {
    val myReport = state.myReport
    // "Değiştir": yanıt düğmeleri yeniden gösterilir.
    var editing by rememberSaveable { mutableStateOf(false) }
    when {
        state.eligibility != FeltEligibility.ELIGIBLE -> {
            // Pencere kapandıysa önceki yanıt yine gösterilir.
            if (myReport != null) Text(myAnswerText(myReport), style = MaterialTheme.typography.bodyMedium)
            Muted(
                when (state.eligibility) {
                    FeltEligibility.NO_HOME -> R.string.felt_not_eligible_no_home
                    FeltEligibility.TOO_OLD -> R.string.felt_not_eligible_too_old
                    else -> R.string.felt_not_eligible_too_far
                },
            )
        }

        state.isSubmitting -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(
                stringResource(R.string.felt_sending),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 12.dp),
            )
        }

        // Açık yardım isteği: "Değiştir" yok; 112 ve Yardım ekranı öne, "Artık güvendeyim" küçük ve onaylı.
        state.myCircleStatus == CircleStatus.HELP -> OpenHelpAnswer(actions)

        !editing && state.myCircleStatus == CircleStatus.RESOLVED ->
            AnswerRow(text = stringResource(R.string.felt_my_answer_resolved), onChange = { editing = true })

        !editing && myReport != null -> AnswerRow(text = myAnswerText(myReport), onChange = { editing = true })

        else -> {
            Text(stringResource(R.string.felt_question), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.felt_question_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ResponseButtons(
                actions = actions.copy(
                    onOpenRatingSheet = { editing = false; actions.onOpenRatingSheet() },
                    onRequestHelp = { editing = false; actions.onRequestHelp() },
                    onSubmitNotFelt = { editing = false; actions.onSubmitNotFelt() },
                ),
            )
        }
    }
}

@Composable
private fun AnswerRow(text: String, onChange: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AnswerCheck()
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onChange) { Text(stringResource(R.string.action_change)) }
    }
}

/** 17f (Animasyonlar): yanıt kaydedilince yeşil onay işareti hafif bir sıçramayla belirir. */
@Composable
private fun AnswerCheck() {
    val safe = statusColors(CircleStatus.SAFE)
    val scale = remember { Animatable(0f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 400f)) }
    Box(
        modifier = Modifier
            .size(28.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .background(safe.container, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = safe.content, modifier = Modifier.size(18.dp))
    }
}

/** Açık yardım isteğim (detay ve çember ekranı ortak, 12d). */
@Composable
fun OpenHelpAnswer(actions: FeltActions) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.felt_my_answer_help),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error,
        )
        EmergencyCallButton(onClick = actions.onCallEmergency, compact = true)
        Row {
            TextButton(onClick = actions.onOpenHelpScreen) { Text(stringResource(R.string.help_open_screen)) }
            TextButton(onClick = { confirm = true }) { Text(stringResource(R.string.help_resolve)) }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            text = { Text(stringResource(R.string.help_resolve_confirm)) },
            confirmButton = {
                TextButton(onClick = { confirm = false; actions.onResolveHelp() }) { Text(stringResource(R.string.help_resolve)) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** Üç yanıt: Güvendeyim (puan paneli), Yardım lazım, Hissetmedim. Çember ekranı da kullanır. */
@Composable
fun ResponseButtons(actions: FeltActions, enabled: Boolean = true) {
    val safe = statusColors(CircleStatus.SAFE)
    val help = statusColors(CircleStatus.HELP)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 17f eşit yükseklik: iki düğme aynı boyda, yazıları ortalı.
        Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = actions.onOpenRatingSheet,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(containerColor = safe.container, contentColor = safe.content),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) { Text(stringResource(R.string.felt_action_safe_long), textAlign = TextAlign.Center) }
            Button(
                onClick = actions.onRequestHelp,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(containerColor = help.container, contentColor = help.content),
                modifier = Modifier.weight(1f).fillMaxHeight(),
            ) { Text(stringResource(R.string.felt_action_help_long), textAlign = TextAlign.Center) }
        }
        OutlinedButton(onClick = actions.onSubmitNotFelt, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.felt_action_not_felt))
        }
    }
}

@Composable
private fun myAnswerText(report: FeltReport): String {
    val intensity = report.intensity
    return if (report.felt && intensity != null) {
        stringResource(R.string.felt_my_answer_safe, intensity, stringResource(intensityLabelRes(intensity)))
    } else {
        stringResource(R.string.felt_my_answer_not_felt)
    }
}

@Composable
private fun FeltMessageText(message: FeltMessage) {
    val (res, isError) = when (message) {
        FeltMessage.SENT -> R.string.felt_message_sent to false
        FeltMessage.SENT_WITH_CIRCLE -> R.string.felt_message_sent_circle to false
        FeltMessage.QUEUED -> R.string.felt_message_queued to false
        FeltMessage.NO_HOME -> R.string.felt_not_eligible_no_home to true
        FeltMessage.FAILED -> R.string.felt_message_failed to true
        FeltMessage.DEMO_FAILED -> R.string.felt_demo_failed to true
    }
    Text(
        stringResource(res),
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun Summary(state: FeltUiState) {
    val summary = state.summary
    when {
        state.isLoading -> Muted(R.string.felt_summary_loading)
        state.isError || summary == null -> Muted(R.string.felt_summary_error)
        summary.total == 0 -> Muted(R.string.felt_summary_empty)
        else -> SummaryContent(summary)
    }
}

@Composable
private fun SummaryContent(summary: FeltSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (summary.includesDemo) {
            AssistChip(onClick = {}, enabled = false, label = { Text(stringResource(R.string.felt_demo_label)) })
        }
        Text(
            stringResource(R.string.felt_summary_counts, summary.total, summary.feltCount, summary.notFeltPercent),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (summary.mostFelt.isNotEmpty()) {
            Text(
                stringResource(R.string.felt_summary_most_felt, summary.mostFelt.joinToString(", ") { it.district }),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (summary.districts.isNotEmpty()) {
            Text(
                stringResource(R.string.felt_summary_districts_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            summary.districts.forEach { DistrictRow(it) }
        }
    }
}

@Composable
private fun DistrictRow(item: DistrictFelt) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = listOfNotNull(item.district, item.province).joinToString(", "),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            stringResource(R.string.felt_district_value, formatOneDecimal(item.averageIntensity), item.count),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DemoControls(hasDemo: Boolean, actions: FeltActions) {
    if (hasDemo) {
        OutlinedButton(onClick = actions.onClearDemo, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.felt_demo_clear))
        }
    } else {
        OutlinedButton(onClick = actions.onGenerateDemo, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.felt_demo_generate))
        }
    }
}

@Composable
private fun Muted(@StringRes res: Int) {
    Text(
        stringResource(res),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** 1–5 puan paneli; bildirimdeki [Hissettim] ya da detaydaki düğme açar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeltRatingSheet(
    initialIntensity: Int?,
    onSubmit: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by rememberSaveable { mutableIntStateOf(initialIntensity ?: 0) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
        ) {
            Text(stringResource(R.string.felt_sheet_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.felt_sheet_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            Column(Modifier.selectableGroup()) {
                (FeltReport.MIN_INTENSITY..FeltReport.MAX_INTENSITY).forEach { intensity ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = selected == intensity,
                                onClick = { selected = intensity },
                                role = Role.RadioButton,
                            )
                            .padding(vertical = 6.dp),
                    ) {
                        RadioButton(selected = selected == intensity, onClick = null)
                        Text(
                            stringResource(R.string.felt_intensity_option, intensity, stringResource(intensityLabelRes(intensity))),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(onClick = { onSubmit(selected) }, enabled = selected != 0) {
                    Text(stringResource(R.string.felt_sheet_submit))
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FeltSectionPreview() {
    SarsintiTheme {
        FeltSection(
            state = FeltUiState(
                isLoading = false,
                summary = FeltSummary(
                    total = 40,
                    feltCount = 32,
                    notFeltCount = 8,
                    districts = listOf(
                        DistrictFelt("Ankara", "Gölbaşı", 3.8, 12),
                        DistrictFelt("Ankara", "Çankaya", 3.1, 10),
                        DistrictFelt("Ankara", "Polatlı", 1.5, 2),
                    ),
                    mostFelt = listOf(
                        DistrictFelt("Ankara", "Gölbaşı", 3.8, 12),
                        DistrictFelt("Ankara", "Çankaya", 3.1, 10),
                    ),
                    includesDemo = true,
                ),
                myReport = FeltReport("me", true, 3, "Ankara", "Çankaya"),
                demoMode = true,
            ),
            actions = FeltActions(),
            modifier = Modifier.padding(16.dp),
        )
    }
}
