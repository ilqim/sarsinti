package com.ilkimeren.sarsinti.ui.more

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.ui.components.SarsintiTopBar
import com.ilkimeren.sarsinti.ui.navigation.AssemblyAreasRoute
import com.ilkimeren.sarsinti.ui.navigation.SettingsRoute
import com.ilkimeren.sarsinti.ui.navigation.StatisticsRoute
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme

private data class MoreItem(
    val route: Any,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    @DrawableRes val iconRes: Int,
)

private val moreItems = listOf(
    MoreItem(StatisticsRoute(), R.string.screen_statistics, R.string.more_statistics_desc, R.drawable.ic_chart),
    MoreItem(AssemblyAreasRoute(), R.string.screen_assembly_areas, R.string.more_assembly_areas_desc, R.drawable.ic_flag),
    MoreItem(SettingsRoute, R.string.screen_settings, R.string.more_settings_desc, R.drawable.ic_settings),
)

/** "Daha Fazla" sekmesi: alt navigasyona sığmayan ekranlara geçiş listesi. */
@Composable
fun MoreScreen(
    onNavigate: (route: Any) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { SarsintiTopBar(titleRes = R.string.nav_more, iconRes = R.drawable.ic_more) },
    ) { innerPadding ->
        // 17 (tasarım "D"): tek kartta, simgeli satırlar.
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Card(Modifier.fillMaxWidth()) {
                moreItems.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ListItem(
                        headlineContent = { Text(stringResource(item.titleRes), fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text(stringResource(item.descriptionRes)) },
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painterResource(item.iconRes),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                        trailingContent = {
                            Icon(
                                painterResource(R.drawable.ic_chevron_right),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { onNavigate(item.route) },
                    )
                }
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
