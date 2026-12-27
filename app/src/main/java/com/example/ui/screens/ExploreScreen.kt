package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ZpwBrandFooter
import com.example.ui.components.ZpwPageHeader
import com.example.ui.components.ZpwPosterGrid
import com.example.ui.navigation.ZpwDestination
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.state.StepOnePlaceholderCatalog
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.adaptivePosterColumns
import com.example.ui.util.horizontalContentPadding

@Composable
fun ExploreScreen(
    windowClass: ZpwWindowClass,
    onNavigate: (ZpwDestination) -> Unit,
    onOpenDetails: (PlaceholderSlotSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val hPadding = horizontalContentPadding(windowClass)
    val isCompact = windowClass == ZpwWindowClass.Compact

    val exploreDestinations = listOf(
        ZpwDestination.Movies,
        ZpwDestination.Series,
        ZpwDestination.Documentaries,
        ZpwDestination.Shorts,
        ZpwDestination.Search
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPadding, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1200.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            ZpwPageHeader(title = stringResource(R.string.explore_title))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.explore_categories_heading),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )

                val cols = if (isCompact) 2 else 3
                val rows = exploreDestinations.chunked(cols)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { dest ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("explore_tile_${dest.route}")
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onNavigate(dest) },
                                    shape = RoundedCornerShape(6.dp),
                                    color = colors.secondarySurface,
                                    border = BorderStroke(1.dp, colors.hairlineBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = dest.selectedIcon,
                                                contentDescription = stringResource(dest.labelRes),
                                                tint = colors.primaryText,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.primaryText
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = colors.secondaryText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            repeat(cols - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.explore_discover_heading),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                ZpwPosterGrid(
                    slots = StepOnePlaceholderCatalog.allSearchablePlaceholders.take(9),
                    columns = adaptivePosterColumns(windowClass),
                    showSubtitle = true,
                    onSlotClick = onOpenDetails
                )
            }

            ZpwBrandFooter()

            Spacer(modifier = Modifier.height(if (isCompact) 88.dp else 16.dp))
        }
    }
}
