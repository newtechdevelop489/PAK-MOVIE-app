package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalZpwMotion
import com.example.ui.theme.ZpwTheme

@Composable
fun rememberShimmerBrush(): Brush {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    if (!motion.isMotionActive) {
        return Brush.linearGradient(
            colors = listOf(
                colors.elevatedSurface,
                colors.elevatedSurface
            )
        )
    }
    val transition = rememberInfiniteTransition(label = "zpw_shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )
    return Brush.linearGradient(
        colors = listOf(
            colors.elevatedSurface,
            colors.hairlineBorder.copy(alpha = 0.75f),
            colors.elevatedSurface
        ),
        start = Offset(progress - 300f, 0f),
        end = Offset(progress, 260f)
    )
}

@Composable
fun ZpwBufferingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val angle = if (motion.isMotionActive) {
        val transition = rememberInfiniteTransition(label = "zpw_spinner")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "spinner_rotation"
        )
        value
    } else {
        45f
    }

    Canvas(modifier = modifier.size(size)) {
        val strokeWidth = 3.dp.toPx()
        drawCircle(
            color = colors.primaryText.copy(alpha = 0.16f),
            style = Stroke(width = strokeWidth)
        )
        drawArc(
            brush = Brush.sweepGradient(
                colors = listOf(
                    Color.Transparent,
                    colors.emerald,
                    colors.primaryText
                )
            ),
            startAngle = angle,
            sweepAngle = 250f,
            useCenter = false,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun ZpwStartupLoadingOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
    onSkip: (() -> Unit)? = null
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current

    val pulseScale = if (visible && motion.isMotionActive) {
        val transition = rememberInfiniteTransition(label = "startup_pulse")
        val value by transition.animateFloat(
            initialValue = 0.985f,
            targetValue = 1.028f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = motion.scaledDuration(1050).coerceAtLeast(300)),
                repeatMode = RepeatMode.Reverse
            ),
            label = "startup_logo_scale"
        )
        value
    } else {
        1f
    }

    val auraProgress = if (visible && motion.isRichVfxActive) {
        val transition = rememberInfiniteTransition(label = "startup_aura_ring")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "aura_ring_progress"
        )
        value
    } else {
        0.5f
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = motion.fadeTween(140)),
        exit = fadeOut(animationSpec = motion.fadeTween(280)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.primaryBackground)
                .navigationBarsPadding()
                .testTag("zpw_startup_loading_overlay")
        ) {
            ZpwPakistaniGeometricLattice(alpha = 0.085f, animateSlowly = visible)
            ZpwCinemaParticleField(intensity = 1.15f)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.5f, size.height * 0.46f)
                val baseRadius = 74.dp.toPx()
                val ring1Radius = baseRadius + auraProgress * 125.dp.toPx()
                val ring2Phase = (auraProgress + 0.5f) % 1f
                val ring2Radius = baseRadius + ring2Phase * 125.dp.toPx()

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.emerald.copy(alpha = 0.24f),
                            colors.emerald.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = 190.dp.toPx()
                    ),
                    radius = 190.dp.toPx(),
                    center = center
                )
                if (motion.isRichVfxActive) {
                    drawCircle(
                        color = colors.emeraldGlow.copy(alpha = (1f - auraProgress) * 0.42f),
                        radius = ring1Radius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = colors.gold.copy(alpha = (1f - ring2Phase) * 0.28f),
                        radius = ring2Radius,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }

            if (onSkip != null) {
                Surface(
                    onClick = onSkip,
                    shape = RoundedCornerShape(24.dp),
                    color = colors.secondarySurface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, colors.hairlineBorder.copy(alpha = 0.9f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 42.dp, end = 20.dp)
                        .testTag("zpw_startup_skip_btn")
                ) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Skip Intro",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primaryText
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.25.dp, colors.emeraldGlow.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .size(116.dp)
                        .zpwSpecularSweep(enabled = visible, durationMs = 1900, highlightAlpha = 0.28f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_brand_crest),
                        contentDescription = stringResource(R.string.cd_brand_logo),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                ZpwWordmark(fontSize = 24.sp, compact = false)

                Text(
                    text = stringResource(R.string.brand_tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    letterSpacing = 0.4.sp
                )

                Spacer(modifier = Modifier.height(6.dp))
                ZpwBufferingIndicator(size = 30.dp)
            }

            // Subtle creator credit on Splash Screen
            Text(
                text = stringResource(R.string.brand_creator_credit),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = colors.secondaryText.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 28.dp)
                    .testTag("splash_creator_credit")
            )
        }
    }
}

@Composable
fun ZpwContentCardSkeleton(
    cardWidth: Dp,
    posterAspectRatio: Float,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val shimmer = rememberShimmerBrush()

    Surface(
        modifier = modifier.width(cardWidth),
        shape = MaterialTheme.shapes.medium,
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, colors.hairlineBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(posterAspectRatio)
                    .background(shimmer)
            )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.52f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(shimmer)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(shimmer)
                )
            }
        }
    }
}

@Composable
fun ZpwCarouselSkeletonRow(
    cardWidth: Dp,
    posterAspectRatio: Float,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        userScrollEnabled = false
    ) {
        items(4) {
            ZpwContentCardSkeleton(
                cardWidth = cardWidth,
                posterAspectRatio = posterAspectRatio
            )
        }
    }
}
