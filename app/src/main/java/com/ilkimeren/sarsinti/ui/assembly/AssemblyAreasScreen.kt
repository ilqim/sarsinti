package com.ilkimeren.sarsinti.ui.assembly

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.PlaceholderScreen

@Composable
fun AssemblyAreasScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderScreen(
        titleRes = R.string.screen_assembly_areas,
        plannedSession = "15",
        modifier = modifier,
        onBack = onBack,
    )
}
