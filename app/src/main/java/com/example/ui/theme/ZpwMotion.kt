package com.example.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

enum class ZpwAnimationLevel(val id: String, val label: String) {
    FULL("full", "Full"),
    REDUCED("reduced", "Reduced"),
    MINIMAL("minimal", "Minimal"),
    OFF("off", "Off");

    companion object {
        fun fromId(raw: String?): ZpwAnimationLevel =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: FULL
    }
}

@Immutable
data class ZpwMotionSettings(
    val animationsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val animationLevel: ZpwAnimationLevel = ZpwAnimationLevel.FULL,
    val batterySaverEffects: Boolean = false,
    val decorativeVfxEnabled: Boolean = true
) {
    val isMotionActive: Boolean
        get() = animationsEnabled && !reducedMotion && animationLevel != ZpwAnimationLevel.OFF

    /**
     * Heavy decorative VFX (floating particle fields, specular sweeps, multi-ring auras)
     * run only when Full motion is enabled, decorative VFX are allowed, and battery saver is off.
     */
    val isRichVfxActive: Boolean
        get() = isMotionActive &&
            decorativeVfxEnabled &&
            !batterySaverEffects &&
            animationLevel == ZpwAnimationLevel.FULL

    /** Duration multiplier applied to non-spring tweens. */
    val durationScale: Float
        get() {
            if (!isMotionActive) return 0f
            val base = when (animationLevel) {
                ZpwAnimationLevel.FULL -> 1f
                ZpwAnimationLevel.REDUCED -> 0.55f
                ZpwAnimationLevel.MINIMAL -> 0.28f
                ZpwAnimationLevel.OFF -> 0f
            }
            return if (batterySaverEffects) base * 0.65f else base
        }

    fun scaledDuration(baseMs: Int): Int =
        if (!isMotionActive) 0 else (baseMs * durationScale).roundToInt().coerceAtLeast(16)

    fun <T> standardSpring(): FiniteAnimationSpec<T> =
        if (isMotionActive && animationLevel == ZpwAnimationLevel.FULL && !batterySaverEffects) {
            spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
        } else if (isMotionActive) {
            tween(durationMillis = scaledDuration(160), easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 0)
        }

    fun dpSpring(): FiniteAnimationSpec<Dp> =
        if (isMotionActive && animationLevel == ZpwAnimationLevel.FULL && !batterySaverEffects) {
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
        } else if (isMotionActive) {
            tween(durationMillis = scaledDuration(150), easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 0)
        }

    fun floatSpring(): FiniteAnimationSpec<Float> =
        if (isMotionActive && animationLevel == ZpwAnimationLevel.FULL && !batterySaverEffects) {
            spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
        } else if (isMotionActive) {
            tween(durationMillis = scaledDuration(140), easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 0)
        }

    fun bouncySpring(): FiniteAnimationSpec<Float> =
        if (isMotionActive && animationLevel == ZpwAnimationLevel.FULL && !batterySaverEffects) {
            spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
        } else if (isMotionActive) {
            tween(durationMillis = scaledDuration(150), easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 0)
        }

    fun intOffsetTransition(): FiniteAnimationSpec<IntOffset> =
        if (isMotionActive) {
            tween(durationMillis = scaledDuration(220), easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 0)
        }

    fun fadeTween(durationMs: Int = 200): FiniteAnimationSpec<Float> =
        tween(durationMillis = scaledDuration(durationMs))

    fun linearTween(durationMs: Int = 1800): FiniteAnimationSpec<Float> =
        tween(durationMillis = scaledDuration(durationMs), easing = LinearEasing)
}

val LocalZpwMotion = staticCompositionLocalOf { ZpwMotionSettings() }

@Composable
fun ProvideZpwMotion(
    animationsEnabled: Boolean,
    reducedMotion: Boolean,
    animationLevel: ZpwAnimationLevel = ZpwAnimationLevel.FULL,
    batterySaverEffects: Boolean = false,
    decorativeVfxEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalZpwMotion provides ZpwMotionSettings(
            animationsEnabled = animationsEnabled,
            reducedMotion = reducedMotion,
            animationLevel = animationLevel,
            batterySaverEffects = batterySaverEffects,
            decorativeVfxEnabled = decorativeVfxEnabled
        ),
        content = content
    )
}
