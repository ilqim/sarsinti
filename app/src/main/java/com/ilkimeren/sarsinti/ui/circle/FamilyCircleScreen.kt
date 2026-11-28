package com.ilkimeren.sarsinti.ui.circle

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.PlaceholderScreen

@Composable
fun FamilyCircleScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        titleRes = R.string.screen_family_circle,
        plannedSession = "12",
        modifier = modifier,
        onBack = onBack,
    )
}
