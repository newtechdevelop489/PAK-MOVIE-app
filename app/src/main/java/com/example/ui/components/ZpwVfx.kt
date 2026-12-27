package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalZpwMotion
import com.example.ui.theme.ZpwTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Immutable
private data class CinemaParticleSeed(
    val xFraction: Float,
    val yOffsetFraction: Float,
    val speedMultiplier: Float,
    val radiusDp: Float,
    val swayAmplitude: Float,
    val phaseRad: Float,
    val isGoldAccent: Boolean,
    val alpha: Float
)

private val DefaultCinemaParticles = List(14) { index ->
    CinemaParticleSeed(
        xFraction = ((index * 37 + 13) % 100) / 100f,
        yOffsetFraction = ((index * 53 + 7) % 100) / 100f,
        speedMultiplier = 0.72f + (index % 5) * 0.14f,
        radiusDp = 1.4f + (index % 4) * 0.85f,
        swayAmplitude = 0.015f + (index % 3) * 0.012f,
        phaseRad = (index * 0.85f),
        isGoldAccent = index % 4 == 0,
        alpha = 0.22f + (index % 4) * 0.11f
    )
}

/**
 * Ambient floating emerald & gold cinema dust motes rendered cleanly on Canvas.
 * Suspends automatically in Reduced, Minimal, Off, or Battery-Saving modes.
 */
@Composable
fun ZpwCinemaParticleField(
    modifier: Modifier = Modifier,
    intensity: Float = 1f
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    if (!motion.isRichVfxActive) return

    val transition = rememberInfiniteTransition(label = "zpw_cinema_particles")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_cycle"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        DefaultCinemaParticles.forEach { seed ->
            val progressY = (seed.yOffsetFraction - phase * seed.speedMultiplier + 2f) % 1f
            val swayX = sin((phase * 2f * PI + seed.phaseRad)).toFloat() * seed.swayAmplitude
            val cx = ((seed.xFraction + swayX).coerceIn(0.02f, 0.98f)) * w
            val cy = progressY * h
            val edgeFade = sin(progressY * PI).toFloat().coerceIn(0f, 1f)
            val tint = if (seed.isGoldAccent) colors.gold else colors.emeraldGlow
            val rPx = seed.radiusDp.dp.toPx()

            drawCircle(
                color = tint.copy(alpha = (seed.alpha * edgeFade * 0.42f * intensity).coerceIn(0f, 1f)),
                radius = rPx * 2.5f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = tint.copy(alpha = (seed.alpha * edgeFade * intensity).coerceIn(0f, 1f)),
                radius = rPx,
                center = Offset(cx, cy)
            )
        }
    }
}

/**
 * Subtle modern Pakistani geometric 8-point star / lattice watermark accent.
 * Pure vector Canvas drawing — lightweight, crisp at any DPI, and non-intrusive.
 */
@Composable
fun ZpwPakistaniGeometricLattice(
    modifier: Modifier = Modifier,
    alpha: Float = 0.08f,
    animateSlowly: Boolean = true
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val rotationDeg = if (animateSlowly && motion.isRichVfxActive) {
        val transition = rememberInfiniteTransition(label = "zpw_lattice_rot")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 48000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "lattice_angle"
        )
        value
    } else {
        0f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.46f
        val outerR = size.minDimension * 0.44f
        val innerR = outerR * 0.72f
        val strokeThin = 1.dp.toPx()
        val lineColor = colors.emeraldGlow.copy(alpha = alpha.coerceIn(0.02f, 0.25f))
        val goldAccent = colors.gold.copy(alpha = (alpha * 0.75f).coerceIn(0.01f, 0.2f))

        rotate(degrees = rotationDeg, pivot = Offset(cx, cy)) {
            // Interlocking rotated squares (Rub el Hizb — classic Pakistani architectural motif)
            for (angle in listOf(0f, 45f)) {
                rotate(degrees = angle, pivot = Offset(cx, cy)) {
                    val path = Path().apply {
                        val half = outerR * 0.68f
                        moveTo(cx - half, cy - half)
                        lineTo(cx + half, cy - half)
                        lineTo(cx + half, cy + half)
                        lineTo(cx - half, cy + half)
                        close()
                    }
                    drawPath(path = path, color = lineColor, style = Stroke(width = strokeThin))
                }
            }
            // Inner concentric geometric ring
            drawCircle(
                color = goldAccent,
                radius = innerR,
                center = Offset(cx, cy),
                style = Stroke(width = strokeThin)
            )
            // Subtle cardinal ticks
            for (i in 0 until 8) {
                val rad = (i * 45.0) * PI / 180.0
                val p1 = Offset(cx + cos(rad).toFloat() * (innerR * 0.88f), cy + sin(rad).toFloat() * (innerR * 0.88f))
                val p2 = Offset(cx + cos(rad).toFloat() * outerR, cy + sin(rad).toFloat() * outerR)
                drawLine(color = lineColor, start = p1, end = p2, strokeWidth = strokeThin)
            }
        }
    }
}

/**
 * Expanding emerald & gold shockwave VFX ring triggered whenever [triggerKey] increments.
 */
@Composable
fun ZpwEmeraldShockwaveOverlay(
    triggerKey: Int,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val progress = remember { Animatable(1f) }

    LaunchedEffect(triggerKey, motion.isMotionActive) {
        if (triggerKey > 0 && motion.isMotionActive) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = motion.scaledDuration(600),
                    easing = FastOutSlowInEasing
                )
            )
        } else {
            progress.snapTo(1f)
        }
    }

    val p = progress.value
    if (p < 0.99f && motion.isMotionActive) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val maxRadius = size.minDimension * 0.56f
            val radius1 = maxRadius * (0.18f + 0.82f * p)
            val radius2 = maxRadius * (0.10f + 0.65f * p)
            val fade = (1f - p).coerceIn(0f, 1f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.emeraldGlow.copy(alpha = 0.24f * fade),
                        Color.Transparent
                    ),
                    radius = radius1.coerceAtLeast(1f)
                ),
                radius = radius1
            )
            drawCircle(
                color = colors.emeraldGlow.copy(alpha = 0.72f * fade),
                radius = radius1,
                style = Stroke(width = (3.dp.toPx() * fade).coerceAtLeast(0.5f))
            )
            drawCircle(
                color = colors.gold.copy(alpha = 0.45f * fade),
                radius = radius2,
                style = Stroke(width = (1.8.dp.toPx() * fade).coerceAtLeast(0.5f))
            )
        }
    }
}

/**
 * Compact sparkle burst ring for Shorts likes and Watchlist favorites.
 */
@Composable
fun ZpwSparkBurstOverlay(
    triggerKey: Int,
    modifier: Modifier = Modifier,
    rayCount: Int = 8
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val progress = remember { Animatable(1f) }

    LaunchedEffect(triggerKey, motion.isMotionActive) {
        if (triggerKey > 0 && motion.isMotionActive) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = motion.scaledDuration(420), easing = FastOutSlowInEasing)
            )
        } else {
            progress.snapTo(1f)
        }
    }

    val p = progress.value
    if (p < 0.99f && motion.isMotionActive) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = size.minDimension * 0.48f
            val fade = (1f - p).coerceIn(0f, 1f)
            for (i in 0 until rayCount) {
                val angle = (i * (360f / rayCount)) * (PI / 180.0)
                val r = maxR * (0.35f + 0.65f * p)
                val dot = Offset(
                    x = cx + cos(angle).toFloat() * r,
                    y = cy + sin(angle).toFloat() * r
                )
                val tint = if (i % 2 == 0) colors.emeraldGlow else colors.gold
                drawCircle(
                    color = tint.copy(alpha = fade * 0.9f),
                    radius = (3.5.dp.toPx() * (1f - 0.5f * p)).coerceAtLeast(1f),
                    center = dot
                )
            }
        }
    }
}

/**
 * Subtle pulsing dot indicator for LIVE streams and active real-time connections.
 */
@Composable
fun ZpwLivePulseDot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 8.dp
) {
    val motion = LocalZpwMotion.current
    val pulse = if (motion.isMotionActive) {
        val transition = rememberInfiniteTransition(label = "zpw_live_pulse")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = motion.scaledDuration(1200).coerceAtLeast(600), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "live_dot_phase"
        )
        value
    } else {
        0f
    }

    Box(modifier = modifier.size(size * 2.1f), contentAlignment = Alignment.Center) {
        if (motion.isMotionActive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = (this.size.minDimension / 2f) * (0.45f + 0.55f * pulse)
                drawCircle(
                    color = color.copy(alpha = (1f - pulse) * 0.55f),
                    radius = r
                )
            }
        }
        Box(
            modifier = Modifier
                .size(size)
                .background(color, CircleShape)
        )
    }
}

/**
 * Animated specular light-beam sweep modifier for focal cinema controls & hero elements.
 * Automatically disabled in Reduced, Minimal, Off, or Battery-Saving modes.
 */
fun Modifier.zpwSpecularSweep(
    enabled: Boolean = true,
    durationMs: Int = 2800,
    highlightAlpha: Float = 0.24f
): Modifier = composed {
    val motion = LocalZpwMotion.current
    if (!enabled || !motion.isRichVfxActive) return@composed this

    val transition = rememberInfiniteTransition(label = "zpw_specular_sweep")
    val sweep by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_progress"
    )

    this.drawWithContent {
        drawContent()
        val bandWidth = size.width * 0.38f
        val startX = size.width * sweep - bandWidth
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = highlightAlpha),
                    Color.Transparent
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + bandWidth, size.height)
            )
        )
    }
}

/**
 * Staggered fade + slide-up + micro-scale entrance wrapper for cards, grids, and headers.
 */
@Composable
fun ZpwStaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    verticalOffsetPx: Float = 26f,
    content: @Composable () -> Unit
) {
    val motion = LocalZpwMotion.current
    val anim = remember { Animatable(if (motion.isMotionActive) 0f else 1f) }

    LaunchedEffect(index, motion.isMotionActive) {
        if (!motion.isMotionActive) {
            anim.snapTo(1f)
        } else {
            val cappedDelayMs = (index.coerceIn(0, 8) * (34f * motion.durationScale)).toLong()
            if (cappedDelayMs > 0L) delay(cappedDelayMs)
            anim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = motion.scaledDuration(320), easing = FastOutSlowInEasing)
            )
        }
    }

    val p = anim.value
    Box(
        modifier = modifier.graphicsLayer {
            alpha = p
            translationY = (1f - p) * verticalOffsetPx
            val s = 0.965f + 0.035f * p
            scaleX = s
            scaleY = s
        }
    ) {
        content()
    }
}

/**
 * Compact 5-bar animated emerald equalizer VFX indicator for active audio & startup polish.
 */
@Composable
fun ZpwAudioWaveVisualizer(
    active: Boolean,
    modifier: Modifier = Modifier,
    width: Dp = 26.dp,
    height: Dp = 18.dp
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val phase = if (active && motion.isMotionActive) {
        val transition = rememberInfiniteTransition(label = "zpw_eq_bars")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "eq_phase"
        )
        value
    } else {
        0.8f
    }

    Canvas(
        modifier = modifier
            .width(width)
            .height(height)
    ) {
        val barCount = 5
        val gap = 2.5.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
        for (i in 0 until barCount) {
            val amp = if (active) {
                val wave = 0.35f + 0.65f * ((sin(phase + i * 1.15f) + 1f) * 0.5f)
                wave.coerceIn(0.22f, 1f)
            } else {
                0.24f
            }
            val barH = size.height * amp
            val x = i * (barWidth + gap)
            val y = (size.height - barH) / 2f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.emeraldGlow, colors.emerald)
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
