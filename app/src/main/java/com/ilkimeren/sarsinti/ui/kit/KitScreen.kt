package com.ilkimeren.sarsinti.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.PlaceholderScreen

@Composable
fun KitScreen(
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        titleRes = R.string.nav_kit,
        plannedSession = "08",
        modifier = modifier,
    )
}
