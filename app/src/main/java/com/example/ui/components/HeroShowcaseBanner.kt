package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.theme.LocalZpwMotion
import com.example.ui.theme.ZpwTheme

@Composable
fun HeroShowcaseBanner(
    featuredSlot: PlaceholderSlotSpec,
    isCompact: Boolean,
    onPlayClick: () -> Unit,
    onMoreInfoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val bannerHeight = if (isCompact) 348.dp else 396.dp

    val ambientScale: Float
    val ambientPanX: Float
    if (motion.isMotionActive) {
        val transition = rememberInfiniteTransition(label = "hero_ambient_motion")
        val scale by transition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "hero_scale"
        )
        val pan by transition.animateFloat(
            initialValue = -10f,
            targetValue = 10f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "hero_pan_x"
        )
        ambientScale = scale
        ambientPanX = pan
    } else {
        ambientScale = 1.0f
        ambientPanX = 0f
    }

    var playBurstKey by remember { mutableIntStateOf(0) }

    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (playPressed && motion.isMotionActive) 0.95f else 1f,
        animationSpec = motion.bouncySpring(),
        label = "hero_play_press"
    )

    val infoInteraction = remember { MutableInteractionSource() }
    val infoPressed by infoInteraction.collectIsPressedAsState()
    val infoScale by animateFloatAsState(
        targetValue = if (infoPressed && motion.isMotionActive) 0.96f else 1f,
        animationSpec = motion.floatSpring(),
        label = "hero_info_press"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(bannerHeight)
    ) {
        Crossfade(
            targetState = featuredSlot.landscapeArtworkRes,
            animationSpec = tween(durationMillis = if (motion.isMotionActive) 360 else 0),
            label = "hero_artwork_crossfade"
        ) { artworkId ->
            Image(
                painter = painterResource(id = artworkId),
                contentDescription = stringResource(R.string.cd_hero_artwork),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bannerHeight)
                    .graphicsLayer {
                        scaleX = ambientScale
                        scaleY = ambientScale
                        translationX = ambientPanX
                    },
                contentScale = ContentScale.Crop
            )
        }

        // Top subtle scrim for compact header legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.primaryBackground.copy(alpha = 0.85f),
                            colors.primaryBackground.copy(alpha = 0.35f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Seamless bottom fade directly into primary #080808 canvas
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            colors.primaryBackground.copy(alpha = 0.58f),
                            colors.primaryBackground.copy(alpha = 0.92f),
                            colors.primaryBackground
                        )
                    )
                )
        )

        // Ambient emerald & gold floating cinema particles over the hero blend
        ZpwCinemaParticleField(
            intensity = 0.78f,
            modifier = Modifier.matchParentSize()
        )

        ZpwEmeraldShockwaveOverlay(
            triggerKey = playBurstKey,
            modifier = Modifier.matchParentSize()
        )

        Column(
            modifier = Modifier
                .align(if (isCompact) Alignment.BottomCenter else Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = if (isCompact) 18.dp else 36.dp, vertical = 14.dp),
            horizontalAlignment = if (isCompact) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ZpwStaggeredEntrance(index = 0, verticalOffsetPx = 16f) {
                Text(
                    text = featuredSlot.slotTitle,
                    style = (if (isCompact) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium)
                        .copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText,
                    textAlign = if (isCompact) TextAlign.Center else TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            ZpwStaggeredEntrance(index = 1, verticalOffsetPx = 14f) {
                Text(
                    text = "${featuredSlot.releaseYear}  •  ${featuredSlot.genre}  •  ${featuredSlot.ageRating}  •  ${featuredSlot.formatLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primaryText.copy(alpha = 0.86f),
                    textAlign = if (isCompact) TextAlign.Center else TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            ZpwStaggeredEntrance(index = 2, verticalOffsetPx = 12f) {
                Text(
                    text = featuredSlot.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                    textAlign = if (isCompact) TextAlign.Center else TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 520.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier,
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        playBurstKey += 1
                        onPlayClick()
                    },
                    interactionSource = playInteraction,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = playScale
                            scaleY = playScale
                        }
                        .then(if (isCompact) Modifier.weight(1f) else Modifier.widthIn(min = 144.dp))
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .zpwSpecularSweep(durationMs = 2400, highlightAlpha = 0.30f)
                        .testTag("hero_play_button"),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryText,
                        contentColor = colors.primaryBackground
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_play),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onMoreInfoClick,
                    interactionSource = infoInteraction,
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = infoScale
                            scaleY = infoScale
                        }
                        .then(if (isCompact) Modifier.weight(1f) else Modifier.widthIn(min = 156.dp))
                        .heightIn(min = 48.dp)
                        .testTag("hero_more_info_button"),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.elevatedSurface.copy(alpha = 0.94f),
                        contentColor = colors.primaryText
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_more_info),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
