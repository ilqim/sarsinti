package com.ilkimeren.sarsinti.ui.earthquakes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.PlaceholderScreen

@Composable
fun EarthquakesScreen(
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        titleRes = R.string.nav_earthquakes,
        plannedSession = "02",
        modifier = modifier,
    )
}
