package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.ui.components.HeroShowcaseBanner
import com.example.ui.components.ZpwBrandFooter
import com.example.ui.components.ZpwHorizontalCarousel
import com.example.ui.components.ZpwStaggeredEntrance
import com.example.ui.navigation.ZpwDestination
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.state.StepOnePlaceholderCatalog
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.horizontalContentPadding

@Composable
fun HomeScreen(
    windowClass: ZpwWindowClass,
    firestoreMovies: List<com.example.data.firebase.FirestoreMovieDoc> = emptyList(),
    watchProgressMap: Map<String, com.example.data.firebase.WatchProgressDoc> = emptyMap(),
    onNavigate: (ZpwDestination) -> Unit,
    onOpenDetails: (PlaceholderSlotSpec) -> Unit,
    onPlayFeatured: (PlaceholderSlotSpec) -> Unit,
    modifier: Modifier = Modifier,
    onCarouselScroll: () -> Unit = {}
) {
    val colors = ZpwTheme.colors
    val isCompact = windowClass == ZpwWindowClass.Compact
    val hPadding = horizontalContentPadding(windowClass)

    val dynamicMovieSlots = androidx.compose.runtime.remember(firestoreMovies) {
        firestoreMovies.map {
            with(com.example.ui.state.ZpwMainViewModel.Companion) { it.toSlotSpec() }
        }
    }
    val heroSlot = androidx.compose.runtime.remember(firestoreMovies) {
        firestoreMovies.firstOrNull { it.featured }?.let {
            with(com.example.ui.state.ZpwMainViewModel.Companion) { it.toSlotSpec() }
        } ?: StepOnePlaceholderCatalog.heroFeaturedSlot
    }

    val carousels = androidx.compose.runtime.remember(dynamicMovieSlots, watchProgressMap) {
        val baseCatalog = dynamicMovieSlots + StepOnePlaceholderCatalog.allCatalogSlots
        val liveContinue = watchProgressMap.values
            .filter { !it.isCompleted && it.progressRatio > 0.01 }
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            .mapNotNull { prog ->
                val slot = baseCatalog.firstOrNull { it.id == prog.contentId } ?: return@mapNotNull null
                val minsLeft = ((prog.durationSeconds - prog.positionSeconds).coerceAtLeast(0.0) / 60.0).toInt()
                slot.copy(
                    watchProgress = prog.progressRatio.toFloat().coerceIn(0.02f, 0.99f),
                    continueSubtitle = if (minsLeft > 0) "${minsLeft}m left · Resume" else "Resume"
                )
            }

        val updatedBase = StepOnePlaceholderCatalog.homeCarousels.map { section ->
            if (section.isContinueWatching && liveContinue.isNotEmpty()) {
                val merged = (liveContinue + section.items.filter { item -> liveContinue.none { it.id == item.id } })
                section.copy(items = merged)
            } else {
                section
            }
        }

        if (dynamicMovieSlots.isEmpty()) {
            updatedBase
        } else {
            listOf(
                com.example.ui.state.HomeCarouselSection(
                    id = "admin_premieres",
                    title = "Admin Premieres · Authorised HLS",
                    items = dynamicMovieSlots
                )
            ) + updatedBase
        }
    }

    val quickCategories = listOf(
        ZpwDestination.Movies,
        ZpwDestination.Series,
        ZpwDestination.Documentaries,
        ZpwDestination.Shorts
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = if (isCompact) 108.dp else 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "home_hero") {
            HeroShowcaseBanner(
                featuredSlot = heroSlot,
                isCompact = isCompact,
                onPlayClick = { onPlayFeatured(heroSlot) },
                onMoreInfoClick = { onOpenDetails(heroSlot) }
            )
        }

        item(key = "home_quick_categories") {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = hPadding),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(quickCategories, key = { it.route }) { dest ->
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onNavigate(dest) }
                            .testTag("home_chip_${dest.route}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.secondarySurface,
                            border = BorderStroke(1.dp, colors.hairlineBorder)
                        ) {
                            Text(
                                text = stringResource(dest.labelRes),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primaryText.copy(alpha = 0.88f),
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        items(
            items = carousels,
            key = { section -> section.id }
        ) { section ->
            val sectionIdx = carousels.indexOfFirst { it.id == section.id }
            ZpwStaggeredEntrance(index = sectionIdx.coerceAtLeast(0)) {
                ZpwHorizontalCarousel(
                    section = section,
                    windowClass = windowClass,
                    horizontalPadding = hPadding,
                    onItemClick = onOpenDetails,
                    onSwipeScroll = onCarouselScroll
                )
            }
        }

        item(key = "home_brand_footer") {
            ZpwBrandFooter()
        }

        item(key = "home_bottom_spacer") {
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
