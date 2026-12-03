package com.ilkimeren.sarsinti.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.BuildConfig
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.LocationSource
import com.ilkimeren.sarsinti.data.model.ThemeMode
import com.ilkimeren.sarsinti.data.model.UserSettings
import com.ilkimeren.sarsinti.data.repository.AccountState
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.components.rememberNotificationPermission
import com.ilkimeren.sarsinti.ui.kit.householdSummary
import com.ilkimeren.sarsinti.ui.location.homeLocationTitle
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

/** Ayarlar ana sayfasından açılan yerler (17d). */
data class SettingsNavigation(
    val onOpenHomeLocation: () -> Unit = {},
    val onOpenHousehold: () -> Unit = {},
    val onOpenNotifications: () -> Unit = {},
    val onOpenAccount: () -> Unit = {},
    val onOpenAbout: () -> Unit = {},
    val onOpenDeveloperTools: () -> Unit = {},
)

/**
 * Ayarlar ana sayfası (17d, kullanıcı isteği: Samsung Ayarlar gibi): gruplanmış satırlar, her satırda
 * şu anki değer. Konumum, Bildirimler, Hane bilgilerim, Hesap ve gizlilik, Hakkında ve Geliştirici
 * araçları ayrı sayfalarda; görünen ad ve tema pencerede; sunum modu satırdaki anahtarla.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    navigation: SettingsNavigation,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val notificationPermission = rememberNotificationPermission()
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = R.string.screen_settings, onBack = onBack, iconRes = R.drawable.ic_settings) },
    ) { innerPadding ->
        SettingsContent(
            settings = uiState.settings,
            account = uiState.account,
            notificationsAllowed = notificationPermission.isGranted,
            navigation = navigation,
            onEditDisplayName = viewModel::editDisplayName,
            onOpenThemeDialog = { showThemeDialog = true },
            onDemoModeChange = viewModel::setDemoMode,
            showDeveloperTools = BuildConfig.DEBUG,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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

    if (showThemeDialog) {
        ThemeDialog(
            selected = uiState.settings.themeMode,
            onSelect = {
                viewModel.setThemeMode(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false },
        )
    }
}

@Composable
fun SettingsContent(
    settings: UserSettings,
    account: AccountState,
    notificationsAllowed: Boolean,
    navigation: SettingsNavigation,
    onEditDisplayName: () -> Unit,
    onOpenThemeDialog: () -> Unit,
    onDemoModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    showDeveloperTools: Boolean = false,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Kişisel
        SettingsGroup {
            SettingsRow(
                icon = R.drawable.ic_place,
                title = stringResource(R.string.settings_section_location),
                summary = settings.homeLocation?.let { homeLocationTitle(it) } ?: stringResource(R.string.location_not_set),
                summaryIsWarning = settings.homeLocation == null,
                onClick = navigation.onOpenHomeLocation,
            )
            SettingsGroupDivider()
            SettingsRow(
                icon = R.drawable.ic_person,
                title = stringResource(R.string.settings_section_display_name),
                summary = settings.displayName ?: stringResource(R.string.display_name_not_set),
                onClick = onEditDisplayName,
            )
            SettingsGroupDivider()
            SettingsRow(
                icon = R.drawable.ic_home,
                title = stringResource(R.string.settings_section_household),
                summary = settings.household?.let { householdSummary(it) } ?: stringResource(R.string.household_not_set),
                onClick = navigation.onOpenHousehold,
            )
        }

        // Uygulama
        SettingsGroup {
            SettingsRow(
                icon = R.drawable.ic_bell,
                title = stringResource(R.string.settings_section_notifications),
                summary = if (notificationsAllowed) {
                    notificationSummary(settings)
                } else {
                    stringResource(R.string.settings_notifications_permission_off)
                },
                summaryIsWarning = !notificationsAllowed,
                onClick = navigation.onOpenNotifications,
            )
            SettingsGroupDivider()
            SettingsRow(
                icon = R.drawable.ic_theme,
                title = stringResource(R.string.settings_section_theme),
                summary = stringResource(settings.themeMode.labelRes),
                onClick = onOpenThemeDialog,
            )
            // v1.0.1: Sunum modu (demo hissedilme verisi) yalnızca debug derlemesinde, geliştirici araçları gibi.
            if (BuildConfig.DEBUG) {
                SettingsGroupDivider()
                SettingsRow(
                    icon = R.drawable.ic_presentation,
                    title = stringResource(R.string.settings_section_demo),
                    summary = stringResource(R.string.settings_demo_summary),
                    onClick = { onDemoModeChange(!settings.demoMode) },
                    trailing = { Switch(checked = settings.demoMode, onCheckedChange = onDemoModeChange) },
                )
            }
        }

        // Hesap ve bilgiler
        SettingsGroup {
            SettingsRow(
                icon = R.drawable.ic_shield,
                title = stringResource(R.string.settings_section_privacy),
                summary = stringResource(account.labelRes),
                summaryIsWarning = account is AccountState.Unavailable,
                onClick = navigation.onOpenAccount,
            )
            SettingsGroupDivider()
            SettingsRow(
                icon = R.drawable.ic_info,
                title = stringResource(R.string.settings_section_about),
                summary = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
                onClick = navigation.onOpenAbout,
            )
        }

        if (showDeveloperTools) {
            SettingsGroup {
                SettingsRow(
                    icon = R.drawable.ic_code,
                    title = stringResource(R.string.dev_section_title),
                    summary = stringResource(R.string.settings_dev_summary),
                    onClick = navigation.onOpenDeveloperTools,
                )
            }
        }
    }
}

/** "100 km içinde M4 ve üzeri · 2 il". */
@Composable
internal fun notificationSummary(settings: UserSettings): String {
    val rule = settings.notificationRule
    val base = stringResource(R.string.settings_notifications_summary, rule.maxDistanceKm, rule.minMagnitude.toInt())
    val count = settings.followedProvinces.size
    return if (count > 0) stringResource(R.string.settings_notifications_summary_followed, base, count) else base
}

/** Tema seçimi (Sistem / Açık / Koyu); seçim anında uygulanır. */
@Composable
private fun ThemeDialog(selected: ThemeMode, onSelect: (ThemeMode) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_section_theme)) },
        text = {
            Column(Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = mode == selected, role = Role.RadioButton, onClick = { onSelect(mode) }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = mode == selected, onClick = null)
                        Text(
                            stringResource(mode.labelRes),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

@get:StringRes
internal val ThemeMode.labelRes: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

@get:StringRes
internal val AccountState.labelRes: Int
    get() = when (this) {
        AccountState.Connecting -> R.string.account_connecting
        is AccountState.SignedIn -> R.string.account_signed_in
        AccountState.Unavailable -> R.string.account_unavailable
    }

@Preview(showBackground = true, heightDp = 900)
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
            notificationsAllowed = true,
            navigation = SettingsNavigation(),
            onEditDisplayName = {},
            onOpenThemeDialog = {},
            onDemoModeChange = {},
            showDeveloperTools = true,
        )
    }
}
