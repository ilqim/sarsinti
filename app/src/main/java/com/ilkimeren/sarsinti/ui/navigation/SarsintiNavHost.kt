package com.ilkimeren.sarsinti.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.ilkimeren.sarsinti.ui.assembly.AssemblyAreasScreen
import com.ilkimeren.sarsinti.ui.circle.FamilyCircleScreen
import com.ilkimeren.sarsinti.ui.earthquakes.EARTHQUAKES_VIEW_KEY
import com.ilkimeren.sarsinti.ui.earthquakes.EarthquakesTabScreen
import com.ilkimeren.sarsinti.ui.earthquakes.EarthquakesView
import com.ilkimeren.sarsinti.ui.earthquakes.detail.EarthquakeDetailScreen
import com.ilkimeren.sarsinti.ui.home.HomeScreen
import com.ilkimeren.sarsinti.ui.kit.HouseholdScreen
import com.ilkimeren.sarsinti.ui.kit.KitScreen
import com.ilkimeren.sarsinti.ui.location.HomeLocationScreen
import com.ilkimeren.sarsinti.ui.more.MoreScreen
import com.ilkimeren.sarsinti.ui.help.HelpScreen
import com.ilkimeren.sarsinti.ui.navigateToTab
import com.ilkimeren.sarsinti.ui.openEarthquakeDetail
import com.ilkimeren.sarsinti.ui.openEarthquakesView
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
    // 12d: "Yardım lazım" her yerden aynı Yardım ekranını açar. 12.5: yalnızca yeni basış gönderir
    // (send = true); açık isteğin "Yardım ekranı" düğmesi göndermeden açar.
    val openHelp: (String, Boolean) -> Unit = { eventId, send -> navController.navigate(HelpRoute(eventId, send)) }

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = modifier,
    ) {
        composable<HomeRoute> {
            HomeScreen(
                onOpenEarthquake = { eventId -> navController.openEarthquakeDetail(eventId) },
                onOpenEarthquakes = { navController.openEarthquakesView(EarthquakesView.LIST) },
                onOpenMap = { navController.openEarthquakesView(EarthquakesView.MAP) },
                onOpenStatistics = {
                    navController.navigateToTab(TopLevelDestination.MORE)
                    navController.navigate(StatisticsRoute)
                },
                // Alt çubuktaki sekmeye geçişle aynı davranış.
                onOpenKit = { navController.navigateToTab(TopLevelDestination.KIT) },
                onOpenCircle = { navController.navigateToTab(TopLevelDestination.CIRCLE) },
                // Daha Fazla sekmesine geçilip orada açılır (sekme düğmeleri normal çalışsın).
                onOpenAssemblyAreas = {
                    navController.navigateToTab(TopLevelDestination.MORE)
                    navController.navigate(AssemblyAreasRoute)
                },
            )
        }
        composable<KitRoute> { KitScreen() }
        // Sekmenin ilk ekranı: geri oku yok (12.5).
        composable<FamilyCircleRoute> { FamilyCircleScreen(onOpenHelp = openHelp) }
        composable<HelpRoute> { HelpScreen(onBack = navigateUp) }

        navigation<EarthquakesGraph>(startDestination = EarthquakesRoute) {
            composable<EarthquakesRoute> { entry ->
                val view by entry.savedStateHandle
                    .getStateFlow(EARTHQUAKES_VIEW_KEY, EarthquakesView.LIST)
                    .collectAsStateWithLifecycle()
                EarthquakesTabScreen(
                    view = view,
                    onViewChange = { entry.savedStateHandle[EARTHQUAKES_VIEW_KEY] = it },
                    onEarthquakeClick = openEarthquake,
                )
            }
            composable<EarthquakeDetailRoute> {
                EarthquakeDetailScreen(onBack = navigateUp, onEarthquakeClick = openEarthquake, onOpenHelp = openHelp)
            }
        }

        navigation<MoreGraph>(startDestination = MoreRoute) {
            composable<MoreRoute> {
                MoreScreen(onNavigate = { route -> navController.navigate(route) })
            }
            composable<StatisticsRoute> { StatisticsScreen(onBack = navigateUp) }
            composable<AssemblyAreasRoute> {
                AssemblyAreasScreen(
                    onBack = navigateUp,
                    onSetHome = { navController.navigate(HomeLocationRoute) },
                )
            }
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
