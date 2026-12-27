package com.example

import androidx.compose.ui.unit.dp
import com.example.ui.navigation.ZpwDestination
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.windowClassForWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponsiveNavigationTest {

    @Test
    fun `all eight primary destinations resolve uniquely from routes`() {
        val expectedRoutes = mapOf(
            "home" to ZpwDestination.Home,
            "movies" to ZpwDestination.Movies,
            "series" to ZpwDestination.Series,
            "shorts" to ZpwDestination.Shorts,
            "documentaries" to ZpwDestination.Documentaries,
            "my_list" to ZpwDestination.MyList,
            "search" to ZpwDestination.Search,
            "profile" to ZpwDestination.Profile
        )

        assertEquals(expectedRoutes.size, ZpwDestination.allCoreDestinations.size)
        expectedRoutes.forEach { (route, destination) ->
            assertEquals(destination, ZpwDestination.fromRoute(route))
            assertTrue(ZpwDestination.allCoreDestinations.contains(destination))
        }
        assertEquals(ZpwDestination.Home, ZpwDestination.fromRoute(null))
        assertEquals(ZpwDestination.Home, ZpwDestination.fromRoute("details/hero_featured_01"))
        assertEquals(ZpwDestination.Profile, ZpwDestination.fromRoute(ZpwDestination.ROUTE_AUTH))
    }

    @Test
    fun `desktop top bar covers all eight core destinations across nav links and utility actions`() {
        val desktopCombined = ZpwDestination.desktopHorizontalDestinations +
            ZpwDestination.Search +
            ZpwDestination.Profile

        assertEquals(
            ZpwDestination.allCoreDestinations.toSet(),
            desktopCombined.toSet()
        )
    }

    @Test
    fun `mobile bottom bar maps category and search subroutes cleanly to explore tab`() {
        assertEquals(ZpwDestination.Home, ZpwDestination.bottomBarSelectionFor(ZpwDestination.Home))
        assertEquals(ZpwDestination.Shorts, ZpwDestination.bottomBarSelectionFor(ZpwDestination.Shorts))
        assertEquals(ZpwDestination.MyList, ZpwDestination.bottomBarSelectionFor(ZpwDestination.MyList))
        assertEquals(ZpwDestination.Profile, ZpwDestination.bottomBarSelectionFor(ZpwDestination.Profile))

        assertEquals(ZpwDestination.Explore, ZpwDestination.bottomBarSelectionFor(ZpwDestination.Explore))
        assertEquals(ZpwDestination.Explore, ZpwDestination.bottomBarSelectionFor(ZpwDestination.Movies))
        assertEquals(ZpwDestination.Explore, ZpwDestination.bottomBarSelectionFor(ZpwDestination.Series))
        assertEquals(ZpwDestination.Explore, ZpwDestination.bottomBarSelectionFor(ZpwDestination.Documentaries))
        assertEquals(ZpwDestination.Explore, ZpwDestination.bottomBarSelectionFor(ZpwDestination.Search))
    }

    @Test
    fun `responsive window class thresholds match mobile tablet and desktop boundaries`() {
        assertEquals(ZpwWindowClass.Compact, windowClassForWidth(360.dp))
        assertEquals(ZpwWindowClass.Compact, windowClassForWidth(599.dp))
        assertEquals(ZpwWindowClass.Medium, windowClassForWidth(600.dp))
        assertEquals(ZpwWindowClass.Medium, windowClassForWidth(839.dp))
        assertEquals(ZpwWindowClass.Expanded, windowClassForWidth(840.dp))
        assertEquals(ZpwWindowClass.Expanded, windowClassForWidth(1280.dp))
    }
}
