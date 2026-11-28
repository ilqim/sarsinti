package com.ilkimeren.sarsinti.ui.more

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.navigation.AssemblyAreasRoute
import com.ilkimeren.sarsinti.ui.navigation.FamilyCircleRoute
import com.ilkimeren.sarsinti.ui.navigation.SettingsRoute
import com.ilkimeren.sarsinti.ui.navigation.StatisticsRoute
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

private data class MoreItem(
    val route: Any,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
)

private val moreItems = listOf(
    MoreItem(StatisticsRoute, R.string.screen_statistics, R.string.more_statistics_desc),
    MoreItem(FamilyCircleRoute, R.string.screen_family_circle, R.string.more_family_circle_desc),
    MoreItem(AssemblyAreasRoute, R.string.screen_assembly_areas, R.string.more_assembly_areas_desc),
    MoreItem(SettingsRoute, R.string.screen_settings, R.string.more_settings_desc),
)

/** "Daha Fazla" sekmesi: alt navigasyona sığmayan ekranlara geçiş listesi. */
@Composable
fun MoreScreen(
    onNavigate: (route: Any) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = R.string.nav_more) },
    ) { innerPadding ->
        LazyColumn(contentPadding = innerPadding) {
            items(moreItems, key = { it.titleRes }) { item ->
                ListItem(
                    headlineContent = { Text(stringResource(item.titleRes)) },
                    supportingContent = { Text(stringResource(item.descriptionRes)) },
                    trailingContent = {
                        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
                    },
                    modifier = Modifier.clickable { onNavigate(item.route) },
                )
                HorizontalDivider()
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MoreScreenPreview() {
    SarsintiTheme {
        MoreScreen(onNavigate = {})
    }
}
