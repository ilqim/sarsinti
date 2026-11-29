package com.ilkimeren.sarsinti.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.ilkimeren.sarsinti.R

/**
 * Alt navigasyon çubuğundaki sekmeler. Sıra, çubuktaki sırayla aynıdır.
 * [startRoute]: sekmenin ilk ekranı (seçili sekmeye tekrar dokununca buraya dönülür).
 */
enum class TopLevelDestination(
    val route: Any,
    val startRoute: Any,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
) {
    HOME(HomeRoute, HomeRoute, R.string.nav_home, R.drawable.ic_home),
    EARTHQUAKES(EarthquakesGraph, EarthquakesRoute, R.string.nav_earthquakes, R.drawable.ic_earthquakes),
    CIRCLE(FamilyCircleRoute, FamilyCircleRoute, R.string.nav_circle, R.drawable.ic_group),
    KIT(KitRoute, KitRoute, R.string.nav_kit, R.drawable.ic_kit),
    MORE(MoreGraph, MoreRoute, R.string.nav_more, R.drawable.ic_more),
}
