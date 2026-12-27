package com.example.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

enum class ZpwDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    @param:StringRes val compactLabelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    Home(
        route = "home",
        labelRes = R.string.nav_home,
        compactLabelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    Explore(
        route = "explore",
        labelRes = R.string.nav_explore,
        compactLabelRes = R.string.nav_explore,
        selectedIcon = Icons.Rounded.Explore,
        unselectedIcon = Icons.Outlined.Explore
    ),
    Movies(
        route = "movies",
        labelRes = R.string.nav_movies,
        compactLabelRes = R.string.nav_movies,
        selectedIcon = Icons.Rounded.Movie,
        unselectedIcon = Icons.Outlined.Movie
    ),
    Series(
        route = "series",
        labelRes = R.string.nav_series,
        compactLabelRes = R.string.nav_series,
        selectedIcon = Icons.Rounded.LiveTv,
        unselectedIcon = Icons.Outlined.LiveTv
    ),
    Shorts(
        route = "shorts",
        labelRes = R.string.nav_shorts,
        compactLabelRes = R.string.nav_shorts,
        selectedIcon = Icons.Rounded.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary
    ),
    Documentaries(
        route = "documentaries",
        labelRes = R.string.nav_documentaries,
        compactLabelRes = R.string.nav_docs_short,
        selectedIcon = Icons.Rounded.Public,
        unselectedIcon = Icons.Outlined.Public
    ),
    MyList(
        route = "my_list",
        labelRes = R.string.nav_my_list,
        compactLabelRes = R.string.nav_my_list,
        selectedIcon = Icons.Rounded.Bookmark,
        unselectedIcon = Icons.Outlined.BookmarkBorder
    ),
    Search(
        route = "search",
        labelRes = R.string.nav_search,
        compactLabelRes = R.string.nav_search,
        selectedIcon = Icons.Rounded.Search,
        unselectedIcon = Icons.Outlined.Search
    ),
    Profile(
        route = "profile",
        labelRes = R.string.nav_profile,
        compactLabelRes = R.string.nav_profile,
        selectedIcon = Icons.Rounded.Person,
        unselectedIcon = Icons.Outlined.Person
    );

    companion object {
        const val ROUTE_DETAILS = "details/{itemId}"
        const val ROUTE_AUTH = "auth"
        const val ROUTE_ADMIN = "admin"
        const val ROUTE_AI_CONTROL = "ai_control"
        const val ROUTE_PERFORMANCE = "performance"
        const val ROUTE_COMMUNITY = "community"
        const val ROUTE_MESSAGES = "messages"
        const val ROUTE_NOTIFICATIONS = "notifications"
        const val ROUTE_ECOSYSTEM_HUB = "ecosystem_hub"

        fun detailsRoute(itemId: String): String = "details/$itemId"

        val allCoreDestinations: List<ZpwDestination> =
            listOf(Home, Movies, Series, Shorts, Documentaries, MyList, Search, Profile)

        val mobileBottomBarDestinations: List<ZpwDestination> =
            listOf(Home, Explore, Shorts, MyList, Profile)

        val desktopHorizontalDestinations: List<ZpwDestination> =
            listOf(Home, Movies, Series, Shorts, Documentaries, MyList)

        val tabletRailDestinations: List<ZpwDestination> =
            listOf(Home, Explore, Movies, Series, Shorts, Documentaries, MyList)

        fun bottomBarSelectionFor(destination: ZpwDestination): ZpwDestination = when (destination) {
            Home, Shorts, MyList, Profile -> destination
            Explore, Movies, Series, Documentaries, Search -> Explore
        }

        fun fromRoute(route: String?): ZpwDestination = when {
            route == null -> Home
            route.startsWith("details/") -> Home
            route == ROUTE_AUTH || route == ROUTE_ADMIN || route == ROUTE_AI_CONTROL ||
                route == ROUTE_PERFORMANCE || route == ROUTE_COMMUNITY ||
                route == ROUTE_MESSAGES || route == ROUTE_NOTIFICATIONS ||
                route == ROUTE_ECOSYSTEM_HUB -> Profile
            else -> entries.firstOrNull { it.route == route } ?: Home
        }
    }
}
