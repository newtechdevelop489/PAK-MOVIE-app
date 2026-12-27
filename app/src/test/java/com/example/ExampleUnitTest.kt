package com.example

import androidx.compose.ui.unit.dp
import com.example.ui.navigation.ZpwDestination
import com.example.ui.state.StepOnePlaceholderCatalog
import com.example.ui.state.ZpwUserPreferences
import com.example.ui.theme.ZpwMotionSettings
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.adaptiveGridColumns
import com.example.ui.util.adaptivePosterColumns
import com.example.ui.util.windowClassForWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `responsive breakpoints map mobile tablet and desktop accurately`() {
        assertEquals(ZpwWindowClass.Compact, windowClassForWidth(375.dp))
        assertEquals(ZpwWindowClass.Compact, windowClassForWidth(412.dp))
        assertEquals(ZpwWindowClass.Medium, windowClassForWidth(720.dp))
        assertEquals(ZpwWindowClass.Expanded, windowClassForWidth(1024.dp))
        assertEquals(ZpwWindowClass.Expanded, windowClassForWidth(1440.dp))

        assertEquals(2, adaptiveGridColumns(ZpwWindowClass.Compact))
        assertEquals(3, adaptiveGridColumns(ZpwWindowClass.Medium))
        assertEquals(5, adaptiveGridColumns(ZpwWindowClass.Expanded))

        assertEquals(3, adaptivePosterColumns(ZpwWindowClass.Compact))
        assertEquals(4, adaptivePosterColumns(ZpwWindowClass.Medium))
        assertEquals(5, adaptivePosterColumns(ZpwWindowClass.Expanded))
    }

    @Test
    fun `homepage contains refined eight streaming carousels and landscape continue watching`() {
        val expectedTitles = listOf(
            "Continue Watching",
            "Trending Now",
            "Popular Movies",
            "Popular Series",
            "Recently Added",
            "Pakistani Entertainment",
            "Documentaries",
            "Recommended for You"
        )
        val actualTitles = StepOnePlaceholderCatalog.homeCarousels.map { it.title }
        assertEquals(expectedTitles, actualTitles)

        assertTrue(StepOnePlaceholderCatalog.homeCarousels.first().isContinueWatching)
        StepOnePlaceholderCatalog.homeCarousels.drop(1).forEach { section ->
            assertFalse("${section.title} should use portrait posters", section.isContinueWatching)
        }

        StepOnePlaceholderCatalog.homeCarousels.forEach { section ->
            assertTrue("Carousel ${section.title} must not be empty", section.items.isNotEmpty())
            section.items.forEach { item ->
                assertEquals(item.id, StepOnePlaceholderCatalog.findById(item.id).id)
            }
        }
    }

    @Test
    fun `mobile bottom navigation items match app spec`() {
        assertEquals(
            listOf(
                ZpwDestination.Home,
                ZpwDestination.Explore,
                ZpwDestination.Shorts,
                ZpwDestination.MyList,
                ZpwDestination.Profile
            ),
            ZpwDestination.mobileBottomBarDestinations
        )
        assertEquals(ZpwDestination.Profile, ZpwDestination.fromRoute(ZpwDestination.ROUTE_AUTH))
    }

    @Test
    fun `motion and user preferences honor reduced motion and disabled animations`() {
        val defaultPrefs = ZpwUserPreferences()
        assertTrue(defaultPrefs.soundEnabled)
        assertTrue(defaultPrefs.animationsEnabled)
        assertFalse(defaultPrefs.reducedMotion)
        assertTrue(defaultPrefs.hapticsEnabled)

        assertTrue(ZpwMotionSettings(animationsEnabled = true, reducedMotion = false).isMotionActive)
        assertFalse(ZpwMotionSettings(animationsEnabled = false, reducedMotion = false).isMotionActive)
        assertFalse(ZpwMotionSettings(animationsEnabled = true, reducedMotion = true).isMotionActive)
    }
}
