package com.ilkimeren.sarsinti.ui.onboarding

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.ui.components.NotificationPermissionState
import com.ilkimeren.sarsinti.ui.components.rememberNotificationPermission
import com.ilkimeren.sarsinti.ui.location.HomeLocationSection
import com.ilkimeren.sarsinti.ui.settings.NotificationRuleEditor
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

private const val STEP_COUNT = 3

/** İlk açılış (bağlam 3.1): tanıtım → Konumum → bildirim kuralı ve izni. */
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel = viewModel(factory = OnboardingViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val notificationPermission = rememberNotificationPermission()
    OnboardingContent(
        uiState = uiState,
        notificationPermission = notificationPermission,
        onRuleChange = viewModel::setNotificationRule,
        onFinish = viewModel::complete,
        locationStep = { HomeLocationSection() },
    )
}

@Composable
fun OnboardingContent(
    uiState: OnboardingUiState,
    notificationPermission: NotificationPermissionState,
    onRuleChange: (NotificationRule) -> Unit,
    onFinish: () -> Unit,
    locationStep: @Composable () -> Unit,
) {
    // Hangi adımda olunduğu yalnızca görünüm durumu.
    var step by rememberSaveable { mutableIntStateOf(0) }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (step) {
                    0 -> WelcomeStep()
                    1 -> {
                        StepHeader(R.string.onboarding_location_title, R.string.onboarding_location_text)
                        locationStep()
                    }
                    else -> NotificationStep(uiState.notificationRule, notificationPermission, onRuleChange)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (step > 0) {
                        TextButton(onClick = { step-- }) { Text(stringResource(R.string.action_back)) }
                    }
                }
                StepDots(current = step)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (step < STEP_COUNT - 1) {
                        val skip = step == 1 && !uiState.hasHomeLocation
                        Button(onClick = { step++ }) {
                            Text(stringResource(if (skip) R.string.onboarding_skip else R.string.onboarding_next))
                        }
                    } else {
                        Button(onClick = onFinish) { Text(stringResource(R.string.onboarding_start)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.size(24.dp))
        Text(stringResource(R.string.onboarding_welcome_title), style = MaterialTheme.typography.headlineMedium)
        Text(
            stringResource(R.string.onboarding_welcome_text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        listOf(
            R.string.onboarding_feature_track,
            R.string.onboarding_feature_alerts,
            R.string.onboarding_feature_circle,
            R.string.onboarding_feature_kit,
        ).forEach { feature ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier
                        .padding(top = 8.dp)
                        .size(8.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
                Text(stringResource(feature), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Card {
            Text(
                text = stringResource(R.string.onboarding_not_early_warning),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Composable
private fun NotificationStep(
    rule: NotificationRule,
    permission: NotificationPermissionState,
    onRuleChange: (NotificationRule) -> Unit,
) {
    StepHeader(R.string.onboarding_notifications_title, R.string.onboarding_notifications_text)
    NotificationRuleEditor(rule = rule, onRuleChange = onRuleChange)
    if (permission.isGranted) {
        Text(
            text = stringResource(R.string.notification_permission_granted),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    } else {
        OutlinedButton(onClick = permission.request, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.notification_permission_request))
        }
        Text(
            text = stringResource(R.string.notification_permission_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StepHeader(@StringRes titleRes: Int, @StringRes textRes: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Spacer(Modifier.size(8.dp))
        Text(stringResource(titleRes), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(textRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StepDots(current: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(STEP_COUNT) { index ->
            Box(
                Modifier
                    .size(8.dp)
                    .background(
                        if (index == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape,
                    ),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingWelcomePreview() {
    SarsintiTheme {
        OnboardingContent(
            uiState = OnboardingUiState(),
            notificationPermission = NotificationPermissionState(isGranted = false, request = {}),
            onRuleChange = {},
            onFinish = {},
            locationStep = {},
        )
    }
}
