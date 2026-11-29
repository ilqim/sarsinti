package com.ilkimeren.sarsinti.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ilkimeren.sarsinti.ui.earthquakes.EARTHQUAKES_VIEW_KEY
import com.ilkimeren.sarsinti.ui.earthquakes.EarthquakesView
import com.ilkimeren.sarsinti.ui.navigation.EarthquakeDetailRoute
import com.ilkimeren.sarsinti.ui.navigation.EarthquakesRoute
import com.ilkimeren.sarsinti.ui.navigation.HelpRoute
import com.ilkimeren.sarsinti.ui.navigation.SarsintiNavHost
import com.ilkimeren.sarsinti.ui.navigation.TopLevelDestination

/** Uygulamanın kök composable'ı: alt navigasyon çubuğu + ekranlar. */
@Composable
fun SarsintiApp(
    pendingDeepLink: DeepLink? = null,
    onDeepLinkOpened: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    // Bildirime dokunuldu: deprem detayı ya da Afet Çantam açılır.
    LaunchedEffect(pendingDeepLink) {
        when (val link = pendingDeepLink ?: return@LaunchedEffect) {
            is DeepLink.Earthquake -> navController.openEarthquakeDetail(link.eventId, link.openFelt)
            is DeepLink.Help -> navController.navigate(HelpRoute(link.eventId))
            DeepLink.Kit -> navController.navigateToTab(TopLevelDestination.KIT)
        }
        onDeepLinkOpened()
    }

    Scaffold(
        // Üst kenar boşluklarını her ekranın kendi üst çubuğu yönetir.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            SarsintiBottomBar(
                currentDestination = currentDestination,
                onTabSelected = { tab ->
                    if (currentDestination.isInTab(tab)) {
                        navController.popToTabStart(tab)
                    } else {
                        navController.navigateToTab(tab)
                    }
                },
            )
        },
    ) { innerPadding ->
        SarsintiNavHost(
            navController = navController,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        )
    }
}

@Composable
private fun SarsintiBottomBar(
    currentDestination: NavDestination?,
    onTabSelected: (TopLevelDestination) -> Unit,
) {
    NavigationBar {
        TopLevelDestination.entries.forEach { tab ->
            NavigationBarItem(
                selected = currentDestination.isInTab(tab),
                onClick = { onTabSelected(tab) },
                icon = { Icon(painterResource(tab.iconRes), contentDescription = null) },
                label = { Text(stringResource(tab.labelRes)) },
            )
        }
    }
}

private fun NavDestination?.isInTab(tab: TopLevelDestination): Boolean =
    this?.hierarchy?.any { it.hasRoute(tab.route::class) } == true

/**
 * Seçili sekmeye tekrar dokunuldu: sekmenin ilk ekranına dönülür (ör. Ayarlar açıkken
 * "Daha Fazla"ya dokunmak). Depremler'de ilk ekran Liste'dir: Harita açıksa Liste'ye geçilir (12.5).
 */
private fun NavHostController.popToTabStart(tab: TopLevelDestination) {
    popBackStack(route = tab.startRoute, inclusive = false)
    if (tab == TopLevelDestination.EARTHQUAKES) {
        getBackStackEntry(EarthquakesRoute).savedStateHandle[EARTHQUAKES_VIEW_KEY] = EarthquakesView.LIST
    }
}

/** Depremler sekmesine geçip deprem detayını açar (bildirim, widget, Ana Sayfa). */
internal fun NavHostController.openEarthquakeDetail(eventId: String, openFelt: Boolean = false) {
    navigateToTab(TopLevelDestination.EARTHQUAKES)
    navigate(EarthquakeDetailRoute(eventId, openFelt))
}

/** Depremler sekmesinin ilk ekranını istenen görünümle (Liste / Harita) açar (16: Ana Sayfa kısayolları). */
internal fun NavHostController.openEarthquakesView(view: EarthquakesView) {
    navigateToTab(TopLevelDestination.EARTHQUAKES)
    popBackStack(route = EarthquakesRoute, inclusive = false)
    getBackStackEntry(EarthquakesRoute).savedStateHandle[EARTHQUAKES_VIEW_KEY] = view
}

/** Sekmeler arası geçişte her sekmenin kendi geçmişi korunur (kullanıcı kararı, 06), geri tuşu Ana Sayfa'ya döner. */
internal fun NavHostController.navigateToTab(tab: TopLevelDestination) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
