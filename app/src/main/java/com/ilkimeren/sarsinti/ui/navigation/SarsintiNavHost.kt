package com.ilkimeren.sarsinti.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.ilkimeren.sarsinti.ui.assembly.AssemblyAreasScreen
import com.ilkimeren.sarsinti.ui.circle.FamilyCircleScreen
import com.ilkimeren.sarsinti.ui.earthquakes.EarthquakesScreen
import com.ilkimeren.sarsinti.ui.home.HomeScreen
import com.ilkimeren.sarsinti.ui.kit.KitScreen
import com.ilkimeren.sarsinti.ui.map.MapScreen
import com.ilkimeren.sarsinti.ui.more.MoreScreen
import com.ilkimeren.sarsinti.ui.settings.SettingsScreen
import com.ilkimeren.sarsinti.ui.statistics.StatisticsScreen

@Composable
fun SarsintiNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val navigateUp: () -> Unit = { navController.navigateUp() }

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = modifier,
    ) {
        composable<HomeRoute> { HomeScreen() }
        composable<EarthquakesRoute> { EarthquakesScreen() }
        composable<MapRoute> { MapScreen() }
        composable<KitRoute> { KitScreen() }

        navigation<MoreGraph>(startDestination = MoreRoute) {
            composable<MoreRoute> {
                MoreScreen(onNavigate = { route -> navController.navigate(route) })
            }
            composable<StatisticsRoute> { StatisticsScreen(onBack = navigateUp) }
            composable<FamilyCircleRoute> { FamilyCircleScreen(onBack = navigateUp) }
            composable<AssemblyAreasRoute> { AssemblyAreasScreen(onBack = navigateUp) }
            composable<SettingsRoute> { SettingsScreen(onBack = navigateUp) }
        }
    }
}
