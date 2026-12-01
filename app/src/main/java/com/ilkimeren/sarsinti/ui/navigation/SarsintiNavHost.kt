package com.ilkimeren.sarsinti.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.toRoute
import com.ilkimeren.sarsinti.ui.assembly.AssemblyAreasScreen
import com.ilkimeren.sarsinti.ui.circle.FamilyCircleScreen
import com.ilkimeren.sarsinti.ui.earthquakes.earthquakesSelections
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
import com.ilkimeren.sarsinti.ui.openFromHome
import com.ilkimeren.sarsinti.ui.returnFromHomeShortcut
import com.ilkimeren.sarsinti.ui.settings.AboutScreen
import com.ilkimeren.sarsinti.ui.settings.AccountSettingsScreen
import com.ilkimeren.sarsinti.ui.settings.DeveloperToolsScreen
import com.ilkimeren.sarsinti.ui.settings.NotificationSettingsScreen
import com.ilkimeren.sarsinti.ui.settings.PrivacyScreen
import com.ilkimeren.sarsinti.ui.settings.SettingsNavigation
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
        // 17f (Animasyonlar): alt ekranlar yana kayarak açılır/kapanır; sekmeler arası geçiş solarak.
        enterTransition = {
            if (targetState.isTabStart()) fadeIn(tween(TAB_FADE_MILLIS)) else slideIntoContainer(SlideDirection.Start, tween(SLIDE_MILLIS))
        },
        exitTransition = {
            if (targetState.isTabStart()) {
                fadeOut(tween(TAB_FADE_MILLIS))
            } else {
                slideOutOfContainer(SlideDirection.Start, tween(SLIDE_MILLIS)) { width -> width / 4 } + fadeOut(tween(SLIDE_MILLIS))
            }
        },
        popEnterTransition = {
            if (initialState.isTabStart() && targetState.isTabStart()) {
                fadeIn(tween(TAB_FADE_MILLIS))
            } else {
                slideIntoContainer(SlideDirection.End, tween(SLIDE_MILLIS)) { width -> width / 4 } + fadeIn(tween(SLIDE_MILLIS))
            }
        },
        popExitTransition = {
            if (initialState.isTabStart() && targetState.isTabStart()) {
                fadeOut(tween(TAB_FADE_MILLIS))
            } else {
                slideOutOfContainer(SlideDirection.End, tween(SLIDE_MILLIS))
            }
        },
    ) {
        composable<HomeRoute> {
            val selections = earthquakesSelections()
            HomeScreen(
                // 17: Ana Sayfa'dan açılan ekranlarda geri tuşu Ana Sayfa'ya döner (fromHome).
                onOpenEarthquake = { eventId -> navController.openEarthquakeDetail(eventId, fromHome = true) },
                onOpenEarthquakes = { navController.openEarthquakesView(EarthquakesView.LIST, selections) },
                onOpenMap = { navController.openEarthquakesView(EarthquakesView.MAP, selections) },
                onOpenStatistics = { navController.openFromHome(TopLevelDestination.MORE, StatisticsRoute(fromHome = true)) },
                // Alt çubuktaki sekmeye geçişle aynı davranış.
                onOpenKit = { navController.navigateToTab(TopLevelDestination.KIT) },
                onOpenCircle = { navController.navigateToTab(TopLevelDestination.CIRCLE) },
                // Daha Fazla sekmesinde açılır (sekme düğmeleri normal çalışsın), geri Ana Sayfa'ya döner.
                onOpenAssemblyAreas = { navController.openFromHome(TopLevelDestination.MORE, AssemblyAreasRoute(fromHome = true)) },
                onOpenHomeLocation = { navController.openFromHome(TopLevelDestination.MORE, HomeLocationRoute(fromHome = true)) },
                onOpenHelp = { eventId -> openHelp(eventId, false) },
            )
        }
        composable<KitRoute> { KitScreen() }
        // Sekmenin ilk ekranı: geri oku yok (12.5).
        composable<FamilyCircleRoute> { FamilyCircleScreen(onOpenHelp = openHelp) }
        composable<HelpRoute> { HelpScreen(onBack = navigateUp) }

        navigation<EarthquakesGraph>(startDestination = EarthquakesRoute) {
            composable<EarthquakesRoute> {
                // 17f: "Liste | Harita" seçimi uygulama genelindeki seçimlerde (sekme değişince korunur).
                val selections = earthquakesSelections()
                val view by selections.view.collectAsStateWithLifecycle()
                EarthquakesTabScreen(
                    view = view,
                    onViewChange = { selections.view.value = it },
                    onEarthquakeClick = openEarthquake,
                )
            }
            composable<EarthquakeDetailRoute> { entry ->
                val back = homeAwareBack(navController, entry.toRoute<EarthquakeDetailRoute>().fromHome)
                EarthquakeDetailScreen(onBack = back, onEarthquakeClick = openEarthquake, onOpenHelp = openHelp)
            }
        }

        navigation<MoreGraph>(startDestination = MoreRoute) {
            composable<MoreRoute> {
                MoreScreen(onNavigate = { route -> navController.navigate(route) })
            }
            composable<StatisticsRoute> { entry ->
                StatisticsScreen(onBack = homeAwareBack(navController, entry.toRoute<StatisticsRoute>().fromHome))
            }
            composable<AssemblyAreasRoute> { entry ->
                AssemblyAreasScreen(
                    onBack = homeAwareBack(navController, entry.toRoute<AssemblyAreasRoute>().fromHome),
                    onSetHome = { navController.navigate(HomeLocationRoute()) },
                )
            }
            composable<SettingsRoute> {
                SettingsScreen(
                    onBack = navigateUp,
                    navigation = SettingsNavigation(
                        onOpenHomeLocation = { navController.navigate(HomeLocationRoute()) },
                        onOpenHousehold = { navController.navigate(HouseholdRoute) },
                        onOpenNotifications = { navController.navigate(NotificationSettingsRoute) },
                        onOpenAccount = { navController.navigate(AccountSettingsRoute) },
                        onOpenAbout = { navController.navigate(AboutRoute) },
                        onOpenDeveloperTools = { navController.navigate(DeveloperToolsRoute) },
                    ),
                )
            }
            composable<NotificationSettingsRoute> { NotificationSettingsScreen(onBack = navigateUp) }
            composable<AccountSettingsRoute> {
                AccountSettingsScreen(onBack = navigateUp, onOpenPrivacy = { navController.navigate(PrivacyRoute) })
            }
            composable<AboutRoute> { AboutScreen(onBack = navigateUp) }
            // Satır yalnızca debug derlemesinde görünür (SettingsContent).
            composable<DeveloperToolsRoute> { DeveloperToolsScreen(onBack = navigateUp) }
            composable<HomeLocationRoute> { entry ->
                HomeLocationScreen(onBack = homeAwareBack(navController, entry.toRoute<HomeLocationRoute>().fromHome))
            }
            composable<HouseholdRoute> { HouseholdScreen(onBack = navigateUp) }
            composable<PrivacyRoute> { PrivacyScreen(onBack = navigateUp) }
        }
    }
}

/**
 * Geri davranışı (17, kullanıcı isteği): ekran Ana Sayfa'dan açıldıysa ([fromHome]) hem sol üstteki ok
 * hem sistem geri tuşu Ana Sayfa'ya döner; değilse bir önceki ekrana (ör. Ayarlar'dan açılan
 * Konumum → Ayarlar).
 */
@Composable
private fun homeAwareBack(navController: NavHostController, fromHome: Boolean): () -> Unit {
    val back: () -> Unit = if (fromHome) {
        { navController.returnFromHomeShortcut() }
    } else {
        { navController.navigateUp() }
    }
    BackHandler(enabled = fromHome) { back() }
    return back
}

private const val SLIDE_MILLIS = 300
private const val TAB_FADE_MILLIS = 200

/** Sekmelerin ilk ekranlarından biri mi (aralarındaki geçiş kaymaz, solar)? */
private fun NavBackStackEntry.isTabStart(): Boolean =
    TopLevelDestination.entries.any { destination.hasRoute(it.startRoute::class) }
