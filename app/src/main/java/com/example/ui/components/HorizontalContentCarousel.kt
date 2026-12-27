package com.example.ui.components

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.state.HomeCarouselSection
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import kotlinx.coroutines.launch

@Composable
fun ZpwHorizontalCarousel(
    section: HomeCarouselSection,
    windowClass: ZpwWindowClass,
    horizontalPadding: Dp,
    onItemClick: (PlaceholderSlotSpec) -> Unit,
    modifier: Modifier = Modifier,
    onSwipeScroll: () -> Unit = {}
) {
    val colors = ZpwTheme.colors
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val isCompact = windowClass == ZpwWindowClass.Compact

    val cardWidth = if (section.isContinueWatching) {
        if (isCompact) 212.dp else 248.dp
    } else {
        when {
            isCompact -> 116.dp
            windowClass == ZpwWindowClass.Medium -> 144.dp
            else -> 164.dp
        }
    }

    val itemSpacing = if (section.isContinueWatching) 12.dp else 10.dp
    val scrollStepPx = with(density) { (cardWidth + itemSpacing).toPx() * 2f }
    val canScrollBack by remember { derivedStateOf { listState.canScrollBackward } }
    val canScrollForward by remember { derivedStateOf { listState.canScrollForward } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = section.title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.primaryText
            )

            if (!isCompact) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            onSwipeScroll()
                            coroutineScope.launch { listState.animateScrollBy(-scrollStepPx) }
                        },
                        enabled = canScrollBack,
                        modifier = Modifier.testTag("carousel_prev_${section.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_carousel_prev),
                            tint = if (canScrollBack) colors.emeraldGlow else colors.mutedText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            onSwipeScroll()
                            coroutineScope.launch { listState.animateScrollBy(scrollStepPx) }
                        },
                        enabled = canScrollForward,
                        modifier = Modifier.testTag("carousel_next_${section.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.cd_carousel_next),
                            tint = if (canScrollForward) colors.emeraldGlow else colors.mutedText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("carousel_row_${section.id}"),
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing)
        ) {
            items(
                items = section.items,
                key = { item -> "${section.id}_${item.id}" }
            ) { item ->
                if (section.isContinueWatching) {
                    ZpwContinueWatchingCard(
                        slot = item,
                        cardWidth = cardWidth,
                        onClick = { onItemClick(item) }
                    )
                } else {
                    ZpwPosterCard(
                        slot = item,
                        cardWidth = cardWidth,
                        posterAspectRatio = 2f / 3f,
                        onClick = { onItemClick(item) }
                    )
                }
            }
        }
    }
}
