package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.theme.LocalZpwMotion
import com.example.ui.theme.ZpwTheme

@Composable
fun ZpwPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val colors = ZpwTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.primaryText
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryText
            )
        }
    }
}

@Composable
fun ZpwFilterChipRow(
    options: List<String>,
    selectedOption: String,
    onSelect: (String) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(options) { option ->
            val selected = option == selectedOption
            val chipScale by animateFloatAsState(
                targetValue = if (selected && motion.isMotionActive) 1.04f else 1f,
                animationSpec = motion.bouncySpring(),
                label = "filter_chip_scale_$option"
            )
            FilterChip(
                selected = selected,
                onClick = { onSelect(option) },
                label = {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .graphicsLayer {
                        scaleX = chipScale
                        scaleY = chipScale
                    }
                    .testTag("${testTagPrefix}_${option.lowercase().replace(" ", "_")}"),
                shape = RoundedCornerShape(20.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = colors.secondarySurface,
                    labelColor = colors.secondaryText,
                    selectedContainerColor = colors.primaryText,
                    selectedLabelColor = colors.primaryBackground
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = colors.hairlineBorder,
                    selectedBorderColor = colors.emeraldGlow
                )
            )
        }
    }
}

@Composable
fun ZpwPosterGrid(
    slots: List<PlaceholderSlotSpec>,
    columns: Int,
    aspectRatio: Float = 2f / 3f,
    showSubtitle: Boolean = true,
    onSlotClick: (PlaceholderSlotSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeColumns = columns.coerceAtLeast(1)
    val rows = slots.chunked(safeColumns)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        rows.forEachIndexed { rowIdx, rowSlots ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowSlots.forEachIndexed { colIdx, slot ->
                    ZpwStaggeredEntrance(
                        index = rowIdx * safeColumns + colIdx,
                        modifier = Modifier.weight(1f)
                    ) {
                        ZpwPosterCard(
                            slot = slot,
                            posterAspectRatio = aspectRatio,
                            showSubtitle = showSubtitle,
                            onClick = { onSlotClick(slot) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                repeat(safeColumns - rowSlots.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
