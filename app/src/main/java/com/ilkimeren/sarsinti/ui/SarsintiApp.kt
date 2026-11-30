package com.ilkimeren.sarsinti.ui

import com.ilkimeren.sarsinti.ui.components.withMaxFontScale
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ilkimeren.sarsinti.ui.earthquakes.EarthquakesSelections
import com.ilkimeren.sarsinti.ui.earthquakes.earthquakesSelections
import com.ilkimeren.sarsinti.ui.earthquakes.EarthquakesView
import com.ilkimeren.sarsinti.ui.navigation.EarthquakeDetailRoute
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
            DeepLink.Circle -> navController.navigateToTab(TopLevelDestination.CIRCLE)
        }
        onDeepLinkOpened()
    }

    val selections = earthquakesSelections()
    Scaffold(
        // Üst kenar boşluklarını her ekranın kendi üst çubuğu yönetir.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            SarsintiBottomBar(
                currentDestination = currentDestination,
                onTabSelected = { tab ->
                    if (currentDestination.isInTab(tab)) {
                        navController.popToTabStart(tab, selections)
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
                // 17e (kullanıcı isteği): "Aile Çemberi" ve "Afet Çantası" kesilmesin; gerekirse iki satır,
                // ortalı (simgenin altında).
                label = {
                    Text(
                        stringResource(tab.labelRes),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        // 17g: alt çubuk dar; büyük yazı tipinde "Aile Çemberi" kesilmesin diye en çok 1,15 kat.
                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.sp).withMaxFontScale(1.15f),
                    )
                },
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
private fun NavHostController.popToTabStart(tab: TopLevelDestination, selections: EarthquakesSelections) {
    popBackStack(route = tab.startRoute, inclusive = false)
    if (tab == TopLevelDestination.EARTHQUAKES) selections.view.value = EarthquakesView.LIST
}

/** Depremler sekmesine geçip deprem detayını açar (bildirim, widget, Ana Sayfa). */
internal fun NavHostController.openEarthquakeDetail(eventId: String, openFelt: Boolean = false, fromHome: Boolean = false) {
    navigateToTab(TopLevelDestination.EARTHQUAKES)
    navigate(EarthquakeDetailRoute(eventId, openFelt, fromHome))
}

/**
 * Ana Sayfa'dan başka bir sekmedeki ekranı açar (17): ekran o sekmede açılır (sekme seçili görünür),
 * ama geri tuşu ve sol üstteki ok Ana Sayfa'ya döndürür ([returnFromHomeShortcut]).
 */
internal fun NavHostController.openFromHome(tab: TopLevelDestination, route: Any) {
    navigateToTab(tab)
    navigate(route)
}

/** Ana Sayfa'dan açılan ekrandan dönüş: ekran kapanır ve Ana Sayfa sekmesine geçilir. */
internal fun NavHostController.returnFromHomeShortcut() {
    popBackStack()
    navigateToTab(TopLevelDestination.HOME)
}

/** Depremler sekmesinin ilk ekranını istenen görünümle (Liste / Harita) açar (16: Ana Sayfa kısayolları). */
internal fun NavHostController.openEarthquakesView(view: EarthquakesView, selections: EarthquakesSelections) {
    selections.view.value = view
    navigateToTab(TopLevelDestination.EARTHQUAKES)
}

/**
 * Sekmeler arası geçiş (17f, seçenek B): her sekme ilk ekranından ve en üstten açılır; alt ekranlar ve
 * kaydırma konumu hatırlanmaz. Kullanıcının seçimleri (filtreler, Liste/Harita, harita süresi)
 * [EarthquakesSelections]'ta durduğu için korunur. Geri tuşu Ana Sayfa'ya döner.
 */
internal fun NavHostController.navigateToTab(tab: TopLevelDestination) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id)
        launchSingleTop = true
    }
}
