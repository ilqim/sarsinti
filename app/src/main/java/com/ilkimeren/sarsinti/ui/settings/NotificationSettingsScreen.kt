package com.ilkimeren.sarsinti.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.ProvincePickerDialog
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.components.rememberNotificationPermission

/** Takip edilebilecek en fazla il sayısı (bildirim kalabalığını sınırlar). */
private const val MAX_FOLLOWED_PROVINCES = 5

/**
 * Ayarlar → Bildirimler (17d): bildirim kuralı (büyüklük + uzaklık), bildirim izni, takip edilen iller.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.settings
    val notificationPermission = rememberNotificationPermission()
    var showProvincePicker by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            SarsintiTopBar(titleRes = R.string.settings_section_notifications, onBack = onBack, iconRes = R.drawable.ic_bell)
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsCard(stringResource(R.string.settings_notifications_rule_title)) {
                NotificationRuleEditor(rule = settings.notificationRule, onRuleChange = viewModel::setNotificationRule)
                SettingsNote(stringResource(R.string.settings_notifications_background_note))
            }

            SettingsCard(stringResource(R.string.settings_notifications_permission_title)) {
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
                    SettingsNote(stringResource(R.string.notification_permission_note))
                }
            }

            SettingsCard(stringResource(R.string.settings_section_followed)) {
                SettingsNote(stringResource(R.string.settings_followed_desc, MAX_FOLLOWED_PROVINCES))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    settings.followedProvinces.sorted().forEach { name ->
                        InputChip(
                            selected = false,
                            onClick = { viewModel.removeFollowedProvince(name) },
                            label = { Text(stringResource(R.string.settings_followed_remove, name)) },
                        )
                    }
                    if (settings.followedProvinces.size < MAX_FOLLOWED_PROVINCES) {
                        AssistChip(
                            onClick = { showProvincePicker = true },
                            label = { Text(stringResource(R.string.settings_followed_add)) },
                        )
                    }
                }
            }
        }
    }

    if (showProvincePicker) {
        ProvincePickerDialog(
            provinces = uiState.provinces.filterNot { it.name in settings.followedProvinces },
            withDistricts = false,
            onSelect = { province, _ ->
                viewModel.addFollowedProvince(province.name)
                showProvincePicker = false
            },
            onDismiss = { showProvincePicker = false },
        )
    }
}
