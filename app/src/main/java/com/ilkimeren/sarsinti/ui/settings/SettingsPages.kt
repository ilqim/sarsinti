package com.ilkimeren.sarsinti.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.BuildConfig
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.repository.AccountState
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar

/** Ayarlar → Hesap ve gizlilik (17d): anonim hesabın durumu, "Tekrar dene", aydınlatma metni. */
@Composable
fun AccountSettingsScreen(
    onBack: () -> Unit,
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsSubPage(R.string.settings_section_privacy, R.drawable.ic_shield, onBack, modifier) {
        SettingsCard(stringResource(R.string.settings_account_title)) {
            AccountStatus(account = uiState.account, onRetry = viewModel::retryAccount)
        }
        SettingsCard(stringResource(R.string.screen_privacy)) {
            SettingsNote(stringResource(R.string.location_privacy_note))
            OutlinedButton(onClick = onOpenPrivacy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.privacy_open))
            }
        }
    }
}

/** Ayarlar → Hakkında (17d): ne olduğu, sürüm, veri kaynakları ve lisanslar. */
@Composable
fun AboutScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    SettingsSubPage(R.string.settings_section_about, R.drawable.ic_info, onBack, modifier) {
        SettingsCard(stringResource(R.string.app_name)) {
            Text(stringResource(R.string.settings_about_text), style = MaterialTheme.typography.bodyMedium)
            SettingsNote(stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME))
        }
        SettingsCard(stringResource(R.string.settings_sources_title)) {
            SettingsNote(stringResource(R.string.settings_sources_text))
        }
    }
}

/** Geliştirici araçları (07, 17d: ayrı sayfa); yalnızca debug derlemesinde Ayarlar'da görünür. */
@Composable
fun DeveloperToolsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val testLabel = stringResource(R.string.dev_test_earthquake_label)
    val tools = DeveloperTools(
        message = uiState.developerMessage,
        onSendTestAlert = { viewModel.sendTestAlert(testLabel) },
        onRunCheckNow = viewModel::runCheckNow,
        onDeleteTestData = viewModel::deleteTestData,
        onRunKitReminders = viewModel::runKitRemindersNow,
        account = uiState.account,
    )
    SettingsSubPage(R.string.dev_section_title, R.drawable.ic_code, onBack, modifier) {
        SettingsCard { DeveloperToolsContent(tools) }
    }
}

/** Ayarlar alt sayfalarının ortak iskeleti: başlıklı üst çubuk ve kaydırılan kartlar. */
@Composable
private fun SettingsSubPage(
    titleRes: Int,
    iconRes: Int,
    onBack: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = titleRes, onBack = onBack, iconRes = iconRes) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { content() }
    }
}

/** Firebase hesabının durumu (10); bağlanılamazsa "Tekrar dene". */
@Composable
private fun AccountStatus(account: AccountState, onRetry: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(
                when (account) {
                    AccountState.Connecting -> R.string.account_connecting
                    is AccountState.SignedIn -> R.string.account_signed_in
                    AccountState.Unavailable -> R.string.account_unavailable
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = if (account is AccountState.Unavailable) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f),
        )
        if (account is AccountState.Unavailable) {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }
    }
    Text(
        stringResource(R.string.account_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Geliştirici araçları; yalnızca debug derlemesinde gösterilir (07: bildirim denemesi). */
data class DeveloperTools(
    val message: DeveloperMessage?,
    val onSendTestAlert: () -> Unit,
    val onRunCheckNow: () -> Unit,
    val onDeleteTestData: () -> Unit,
    val onRunKitReminders: () -> Unit,
    /** 10: Firebase kimliği ve FCM token durumu. */
    val account: AccountState,
)

@Composable
private fun DeveloperToolsContent(tools: DeveloperTools) {
    Text(
        stringResource(R.string.dev_section_desc),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedButton(onClick = tools.onSendTestAlert, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.dev_send_test_alert))
    }
    OutlinedButton(onClick = tools.onRunCheckNow, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.dev_run_check_now))
    }
    OutlinedButton(onClick = tools.onDeleteTestData, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.dev_delete_test_data))
    }
    OutlinedButton(onClick = tools.onRunKitReminders, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.dev_run_kit_reminders))
    }
    val account = tools.account
    Text(
        text = if (account is AccountState.SignedIn) {
            stringResource(
                R.string.dev_firebase_status,
                account.uid,
                stringResource(if (account.hasFcmToken) R.string.dev_fcm_token_yes else R.string.dev_fcm_token_no),
            )
        } else {
            stringResource(R.string.dev_firebase_not_signed_in)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    tools.message?.let { message ->
        Text(
            text = when (message) {
                is DeveloperMessage.TestAlertSent -> if (message.notificationCount > 0) {
                    stringResource(R.string.dev_test_alert_sent)
                } else {
                    stringResource(R.string.dev_test_alert_not_shown)
                }
                DeveloperMessage.NeedsHomeLocation -> stringResource(R.string.dev_needs_home_location)
                DeveloperMessage.CheckStarted -> stringResource(R.string.dev_check_started)
                DeveloperMessage.TestDataDeleted -> stringResource(R.string.dev_test_data_deleted)
                DeveloperMessage.KitCheckStarted -> stringResource(R.string.dev_kit_check_started)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

