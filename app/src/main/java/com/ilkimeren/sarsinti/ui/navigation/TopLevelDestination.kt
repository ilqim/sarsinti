package com.ilkimeren.sarsinti.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.ilkimeren.sarsinti.R

/** Alt navigasyon çubuğundaki sekmeler. Sıra, çubuktaki sırayla aynıdır. */
enum class TopLevelDestination(
    val route: Any,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
) {
    HOME(HomeRoute, R.string.nav_home, R.drawable.ic_home),
    EARTHQUAKES(EarthquakesRoute, R.string.nav_earthquakes, R.drawable.ic_earthquakes),
    MAP(MapRoute, R.string.nav_map, R.drawable.ic_map),
    KIT(KitRoute, R.string.nav_kit, R.drawable.ic_kit),
    MORE(MoreGraph, R.string.nav_more, R.drawable.ic_more),
}
