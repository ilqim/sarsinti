package com.ilkimeren.sarsinti.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.PlaceholderScreen

@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        titleRes = R.string.nav_map,
        plannedSession = "04",
        modifier = modifier,
    )
}
