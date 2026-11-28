package com.ilkimeren.sarsinti.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.PlaceholderScreen

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        titleRes = R.string.screen_settings,
        plannedSession = "06",
        modifier = modifier,
        onBack = onBack,
    )
}
