package com.ilkimeren.sarsinti.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.BuildConfig
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.LocationSource
import com.ilkimeren.sarsinti.data.model.NotificationRule
import com.ilkimeren.sarsinti.data.model.ThemeMode
import com.ilkimeren.sarsinti.data.model.UserSettings
import com.ilkimeren.sarsinti.data.repository.AccountState
import com.ilkimeren.sarsinti.ui.components.NotificationPermissionState
import com.ilkimeren.sarsinti.ui.components.ProvincePickerDialog
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.components.rememberNotificationPermission
import com.ilkimeren.sarsinti.ui.kit.householdSummary
import com.ilkimeren.sarsinti.ui.location.homeLocationTitle
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

/** Takip edilebilecek en fazla il sayısı (bildirim kalabalığını sınırlar). */
private const val MAX_FOLLOWED_PROVINCES = 5

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenHomeLocation: () -> Unit,
    onOpenHousehold: () -> Unit,
    onOpenPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val notificationPermission = rememberNotificationPermission()
    var showProvincePicker by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = R.string.screen_settings, onBack = onBack) },
    ) { innerPadding ->
        SettingsContent(
            settings = uiState.settings,
            account = uiState.account,
            notificationPermission = notificationPermission,
            onOpenHomeLocation = onOpenHomeLocation,
            onOpenHousehold = onOpenHousehold,
            onEditDisplayName = viewModel::editDisplayName,
            onRetryAccount = viewModel::retryAccount,
            onOpenPrivacy = onOpenPrivacy,
            onRuleChange = viewModel::setNotificationRule,
            onAddProvince = { showProvincePicker = true },
            onRemoveProvince = viewModel::removeFollowedProvince,
            onThemeChange = viewModel::setThemeMode,
            onDemoModeChange = viewModel::setDemoMode,
            developerTools = if (BuildConfig.DEBUG) {
                val testLabel = stringResource(R.string.dev_test_earthquake_label)
                DeveloperTools(
                    message = uiState.developerMessage,
                    onSendTestAlert = { viewModel.sendTestAlert(testLabel) },
                    onRunCheckNow = viewModel::runCheckNow,
                    onDeleteTestData = viewModel::deleteTestData,
                    onRunKitReminders = viewModel::runKitRemindersNow,
                    account = uiState.account,
                )
            } else {
                null
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        )
    }

    if (showProvincePicker) {
        ProvincePickerDialog(
            provinces = uiState.provinces.filterNot { it.name in uiState.settings.followedProvinces },
            withDistricts = false,
            onSelect = { province, _ ->
                viewModel.addFollowedProvince(province.name)
                showProvincePicker = false
            },
            onDismiss = { showProvincePicker = false },
        )
    }

    uiState.displayNameEditor?.let { editor ->
        DisplayNameDialog(
            initialName = uiState.settings.displayName.orEmpty(),
            error = editor.error,
            onSave = viewModel::saveDisplayName,
            onDismiss = viewModel::cancelDisplayName,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsContent(
    settings: UserSettings,
    account: AccountState,
    notificationPermission: NotificationPermissionState,
    onOpenHomeLocation: () -> Unit,
    onOpenHousehold: () -> Unit,
    onEditDisplayName: () -> Unit,
    onRetryAccount: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onRuleChange: (NotificationRule) -> Unit,
    onAddProvince: () -> Unit,
    onRemoveProvince: (String) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onDemoModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    developerTools: DeveloperTools? = null,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SettingsSection(R.string.settings_section_location) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = settings.homeLocation?.let { homeLocationTitle(it) }
                        ?: stringResource(R.string.location_not_set),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onOpenHomeLocation) { Text(stringResource(R.string.action_change)) }
            }
            Text(
                stringResource(R.string.location_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingsSection(R.string.settings_section_notifications) {
            NotificationRuleEditor(rule = settings.notificationRule, onRuleChange = onRuleChange)
            Text(
                stringResource(R.string.settings_notifications_background_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (notificationPermission.isGranted) {
                Text(
                    stringResource(R.string.notification_permission_granted),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                OutlinedButton(onClick = notificationPermission.request, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.notification_permission_request))
                }
                Text(
                    stringResource(R.string.notification_permission_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SettingsSection(R.string.settings_section_followed) {
            Text(
                stringResource(R.string.settings_followed_desc, MAX_FOLLOWED_PROVINCES),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                settings.followedProvinces.sorted().forEach { name ->
                    InputChip(
                        selected = false,
                        onClick = { onRemoveProvince(name) },
                        label = { Text(stringResource(R.string.settings_followed_remove, name)) },
                    )
                }
                if (settings.followedProvinces.size < MAX_FOLLOWED_PROVINCES) {
                    AssistChip(onClick = onAddProvince, label = { Text(stringResource(R.string.settings_followed_add)) })
                }
            }
        }

        SettingsSection(R.string.settings_section_household) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = settings.household?.let { householdSummary(it) }
                        ?: stringResource(R.string.household_not_set),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onOpenHousehold) { Text(stringResource(R.string.action_change)) }
            }
            Text(
                stringResource(R.string.household_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingsSection(R.string.settings_section_display_name) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = settings.displayName ?: stringResource(R.string.display_name_not_set),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onEditDisplayName) { Text(stringResource(R.string.action_change)) }
            }
            Text(
                stringResource(R.string.display_name_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingsSection(R.string.settings_section_privacy) {
            AccountStatus(account = account, onRetry = onRetryAccount)
            OutlinedButton(onClick = onOpenPrivacy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.privacy_open))
            }
        }

        SettingsSection(R.string.settings_section_theme) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { onThemeChange(mode) },
                        label = { Text(stringResource(mode.labelRes)) },
                    )
                }
            }
        }

        SettingsSection(R.string.settings_section_demo) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.settings_demo_mode),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = settings.demoMode, onCheckedChange = onDemoModeChange)
            }
            Text(
                stringResource(R.string.settings_demo_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        developerTools?.let { tools ->
            SettingsSection(R.string.dev_section_title) { DeveloperToolsContent(tools) }
        }

        SettingsSection(R.string.settings_section_about) {
            Text(stringResource(R.string.settings_about_text), style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider()
            Text(stringResource(R.string.settings_sources_title), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.settings_sources_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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

@Composable
private fun SettingsSection(@StringRes titleRes: Int, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@get:StringRes
private val ThemeMode.labelRes: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

@Preview(showBackground = true, heightDp = 1400)
@Composable
private fun SettingsPreview() {
    SarsintiTheme {
        SettingsContent(
            settings = UserSettings(
                homeLocation = HomeLocation(39.92, 32.85, "Ankara", "Çankaya", LocationSource.LIST),
                followedProvinces = setOf("İzmir", "Hatay"),
                displayName = "İlkim",
            ),
            account = AccountState.SignedIn("uid", hasFcmToken = true),
            notificationPermission = NotificationPermissionState(isGranted = false, request = {}),
            onOpenHomeLocation = {},
            onOpenHousehold = {},
            onEditDisplayName = {},
            onRetryAccount = {},
            onOpenPrivacy = {},
            onRuleChange = {},
            onAddProvince = {},
            onRemoveProvince = {},
            onThemeChange = {},
            onDemoModeChange = {},
        )
    }
}
