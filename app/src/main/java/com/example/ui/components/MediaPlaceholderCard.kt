package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.theme.LocalZpwMotion
import com.example.ui.theme.ZpwTheme

@Composable
fun ZpwPosterCard(
    slot: PlaceholderSlotSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp? = null,
    posterAspectRatio: Float = 2f / 3f,
    showSubtitle: Boolean = false
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()

    val targetScale = when {
        !motion.isMotionActive -> 1f
        isPressed -> 0.965f
        isHovered -> 1.035f
        else -> 1f
    }
    val interactiveScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = motion.floatSpring(),
        label = "poster_interactive_scale"
    )
    val interactiveElevation by animateDpAsState(
        targetValue = if ((isHovered || isPressed) && motion.isMotionActive) 12.dp else 2.dp,
        animationSpec = motion.dpSpring(),
        label = "poster_interactive_elevation"
    )
    val focusBorderColor by animateColorAsState(
        targetValue = if (isHovered || isPressed) colors.emeraldGlow.copy(alpha = 0.85f) else Color.Transparent,
        animationSpec = motion.standardSpring(),
        label = "poster_focus_border"
    )

    val widthModifier = if (cardWidth != null) {
        modifier.width(cardWidth)
    } else {
        modifier.fillMaxWidth()
    }

    Column(
        modifier = widthModifier
            .graphicsLayer {
                scaleX = interactiveScale
                scaleY = interactiveScale
            }
            .testTag("poster_card_${slot.id}")
            .clip(RoundedCornerShape(6.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = colors.emeraldGlow.copy(alpha = 0.28f)),
                onClick = onClick
            ),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(posterAspectRatio)
                .shadow(
                    elevation = interactiveElevation,
                    shape = RoundedCornerShape(6.dp),
                    ambientColor = colors.emerald.copy(alpha = 0.25f),
                    spotColor = Color.Black
                )
                .clip(RoundedCornerShape(6.dp))
                .border(BorderStroke(1.25.dp, focusBorderColor), RoundedCornerShape(6.dp))
                .background(colors.secondarySurface)
        ) {
            Image(
                painter = painterResource(id = slot.artworkRes),
                contentDescription = slot.slotTitle,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = slot.slotTitle,
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showSubtitle) {
                Text(
                    text = "${slot.releaseYear} · ${slot.genre}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
fun ZpwContinueWatchingCard(
    slot: PlaceholderSlotSpec,
    onClick: () -> Unit,
    cardWidth: Dp,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()

    val targetScale = when {
        !motion.isMotionActive -> 1f
        isPressed -> 0.97f
        isHovered -> 1.025f
        else -> 1f
    }
    val interactiveScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = motion.floatSpring(),
        label = "cw_scale"
    )

    val playRingScale by animateFloatAsState(
        targetValue = when {
            !motion.isMotionActive -> 1f
            isPressed -> 1.14f
            isHovered -> 1.08f
            else -> 1f
        },
        animationSpec = motion.bouncySpring(),
        label = "cw_play_ring_scale"
    )
    val cwBorderColor by animateColorAsState(
        targetValue = if (isHovered || isPressed) colors.emeraldGlow.copy(alpha = 0.85f) else Color.Transparent,
        animationSpec = motion.standardSpring(),
        label = "cw_border_glow"
    )

    Column(
        modifier = modifier
            .width(cardWidth)
            .graphicsLayer {
                scaleX = interactiveScale
                scaleY = interactiveScale
            }
            .testTag("continue_card_${slot.id}")
            .clip(RoundedCornerShape(6.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = colors.emeraldGlow.copy(alpha = 0.28f)),
                onClick = onClick
            ),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Strict 16:9 landscape thumbnail
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .shadow(
                    elevation = if ((isHovered || isPressed) && motion.isMotionActive) 10.dp else 4.dp,
                    shape = RoundedCornerShape(6.dp),
                    ambientColor = colors.emerald.copy(alpha = 0.22f),
                    spotColor = Color.Black
                )
                .clip(RoundedCornerShape(6.dp))
                .border(BorderStroke(1.25.dp, cwBorderColor), RoundedCornerShape(6.dp))
                .background(colors.secondarySurface)
        ) {
            Image(
                painter = painterResource(id = slot.landscapeArtworkRes),
                contentDescription = slot.slotTitle,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            // Subtle dark vignette for centered play ring legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.14f),
                                Color.Black.copy(alpha = 0.24f),
                                Color.Black.copy(alpha = 0.65f)
                            )
                        )
                    )
            )

            // Centered play ring icon with spring bounce on press/hover
            Surface(
                modifier = Modifier
                    .size(42.dp)
                    .align(Alignment.Center)
                    .graphicsLayer {
                        scaleX = playRingScale
                        scaleY = playRingScale
                    },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.48f),
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (isHovered || isPressed) colors.emeraldGlow else colors.primaryText.copy(alpha = 0.88f)
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = if (isHovered || isPressed) colors.emeraldGlow else colors.primaryText,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Thin emerald playback progress indicator with subtle specular sweep
            val progress = (slot.watchProgress ?: 0.45f).coerceIn(0.06f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .align(Alignment.BottomCenter)
                    .background(colors.primaryText.copy(alpha = 0.25f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(colors.emerald, colors.emeraldGlow)
                            )
                        )
                        .zpwSpecularSweep(durationMs = 2600, highlightAlpha = 0.42f)
                )
            }
        }

        // Clean full-width title + remaining time underneath (prevents awkward clipping)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = slot.slotTitle,
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = slot.continueSubtitle ?: slot.durationLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
