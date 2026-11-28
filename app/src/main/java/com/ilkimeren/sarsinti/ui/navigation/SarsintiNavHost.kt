package com.ilkimeren.sarsinti.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.ilkimeren.sarsinti.ui.assembly.AssemblyAreasScreen
import com.ilkimeren.sarsinti.ui.circle.FamilyCircleScreen
import com.ilkimeren.sarsinti.ui.earthquakes.EarthquakesScreen
import com.ilkimeren.sarsinti.ui.earthquakes.detail.EarthquakeDetailScreen
import com.ilkimeren.sarsinti.ui.home.HomeScreen
import com.ilkimeren.sarsinti.ui.kit.HouseholdScreen
import com.ilkimeren.sarsinti.ui.kit.KitScreen
import com.ilkimeren.sarsinti.ui.location.HomeLocationScreen
import com.ilkimeren.sarsinti.ui.map.MapScreen
import com.ilkimeren.sarsinti.ui.more.MoreScreen
import com.ilkimeren.sarsinti.ui.settings.PrivacyScreen
import com.ilkimeren.sarsinti.ui.settings.SettingsScreen
import com.ilkimeren.sarsinti.ui.statistics.StatisticsScreen

@Composable
fun SarsintiNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val navigateUp: () -> Unit = { navController.navigateUp() }
    val openEarthquake: (String) -> Unit = { eventId -> navController.navigate(EarthquakeDetailRoute(eventId)) }
    val openEarthquakeFromMap: (String) -> Unit = { eventId ->
        navController.navigate(MapEarthquakeDetailRoute(eventId))
    }

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = modifier,
    ) {
        composable<HomeRoute> {
            HomeScreen(
                onOpenKit = {
                    // Alt çubuktaki sekmeye geçişle aynı davranış.
                    navController.navigate(KitRoute) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        }
        composable<KitRoute> { KitScreen() }

        navigation<EarthquakesGraph>(startDestination = EarthquakesRoute) {
            composable<EarthquakesRoute> { EarthquakesScreen(onEarthquakeClick = openEarthquake) }
            composable<EarthquakeDetailRoute> {
                EarthquakeDetailScreen(onBack = navigateUp, onEarthquakeClick = openEarthquake)
            }
        }

        navigation<MapGraph>(startDestination = MapRoute) {
            composable<MapRoute> { MapScreen(onOpenEarthquake = openEarthquakeFromMap) }
            composable<MapEarthquakeDetailRoute> {
                EarthquakeDetailScreen(onBack = navigateUp, onEarthquakeClick = openEarthquakeFromMap)
            }
        }

        navigation<MoreGraph>(startDestination = MoreRoute) {
            composable<MoreRoute> {
                MoreScreen(onNavigate = { route -> navController.navigate(route) })
            }
            composable<StatisticsRoute> { StatisticsScreen(onBack = navigateUp) }
            composable<FamilyCircleRoute> { FamilyCircleScreen(onBack = navigateUp) }
            composable<AssemblyAreasRoute> { AssemblyAreasScreen(onBack = navigateUp) }
            composable<SettingsRoute> {
                SettingsScreen(
                    onBack = navigateUp,
                    onOpenHomeLocation = { navController.navigate(HomeLocationRoute) },
                    onOpenHousehold = { navController.navigate(HouseholdRoute) },
                    onOpenPrivacy = { navController.navigate(PrivacyRoute) },
                )
            }
            composable<HomeLocationRoute> { HomeLocationScreen(onBack = navigateUp) }
            composable<HouseholdRoute> { HouseholdScreen(onBack = navigateUp) }
            composable<PrivacyRoute> { PrivacyScreen(onBack = navigateUp) }
        }
    }
}
