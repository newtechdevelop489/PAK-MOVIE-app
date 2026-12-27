package com.example

import com.example.ui.feedback.ZPW_AUDIO_SAMPLE_RATE
import com.example.ui.feedback.ZPW_MAX_CONCURRENT_VOICES
import com.example.ui.feedback.ZpwPcmSynth
import com.example.ui.feedback.ZpwSoundCategory
import com.example.ui.feedback.ZpwSoundEffect
import com.example.ui.feedback.ZpwSoundPlaybackGuard
import com.example.ui.feedback.ZpwSoundPreferencesConfig
import com.example.ui.feedback.ZpwSoundRegistry
import com.example.ui.theme.ZpwAnimationLevel
import com.example.ui.theme.ZpwMotionSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SfxAndMotionTest {

    @Test
    fun `all synthesized SFX effects generate valid non-silent PCM waveforms within bounds`() {
        assertEquals(20, ZpwSoundEffect.entries.size)

        ZpwSoundEffect.entries.forEach { effect ->
            val samples = ZpwPcmSynth.synthesize(effect)
            assertTrue("${effect.name} should generate non-empty audio samples", samples.isNotEmpty())
            assertTrue(
                "${effect.name} duration should be under 1 second",
                samples.size <= ZPW_AUDIO_SAMPLE_RATE
            )

            var maxAbs = 0
            for (sample in samples) {
                val magnitude = abs(sample.toInt())
                if (magnitude > maxAbs) maxAbs = magnitude
            }
            assertTrue("${effect.name} should have audible amplitude energy", maxAbs > 500)
        }
    }

    @Test
    fun `sound registry covers all 13 Pakistani sound categories with unique original metadata`() {
        val allCategories = ZpwSoundCategory.entries.toSet()
        assertEquals(13, allCategories.size)
        assertEquals(allCategories, ZpwSoundRegistry.coveredCategories)

        val seenIds = mutableSetOf<String>()
        ZpwSoundRegistry.allMetadata.forEach { meta ->
            assertTrue("Duplicate sound ID: ${meta.id}", seenIds.add(meta.id))
            assertTrue("Format should specify PCM", meta.format.contains("PCM"))
            assertTrue("Duration must be positive", meta.durationMs > 0)
            assertTrue("Volume must be normalized", meta.defaultVolume in 0.1f..1f)
            assertTrue("Must document original synthesis license", meta.licenseInfo.contains("Original procedural synthesis"))
        }
    }

    @Test
    fun `playback guard enforces debounce, voice cap, mute all, and category toggles`() {
        val guard = ZpwSoundPlaybackGuard(maxConcurrentVoices = ZPW_MAX_CONCURRENT_VOICES)
        val cfg = ZpwSoundPreferencesConfig(
            masterEnabled = true,
            muteAll = false,
            masterVolume = 0.7f,
            effectsVolume = 0.8f
        )

        // First tap allowed, immediate duplicate blocked by debounce
        assertTrue(guard.canPlay(ZpwSoundEffect.ButtonPress, nowMs = 1_000L, activeVoices = 0, config = cfg))
        assertFalse(guard.canPlay(ZpwSoundEffect.ButtonPress, nowMs = 1_020L, activeVoices = 0, config = cfg))
        assertTrue(guard.canPlay(ZpwSoundEffect.ButtonPress, nowMs = 1_120L, activeVoices = 0, config = cfg))

        // Voice limit blocks extra concurrent sound
        assertFalse(guard.canPlay(ZpwSoundEffect.CardSelect, nowMs = 2_000L, activeVoices = ZPW_MAX_CONCURRENT_VOICES, config = cfg))

        // Mute all blocks every sound
        val muted = cfg.copy(muteAll = true)
        assertFalse(guard.canPlay(ZpwSoundEffect.Startup, nowMs = 5_000L, activeVoices = 0, config = muted))

        // Per-category toggles isolate only target categories
        val noShortsNoStartup = cfg.copy(shortsSfxEnabled = false, startupSoundEnabled = false, liveSfxEnabled = false, notificationSfxEnabled = false)
        assertFalse(noShortsNoStartup.isEffectAllowed(ZpwSoundEffect.ShortsLike))
        assertFalse(noShortsNoStartup.isEffectAllowed(ZpwSoundEffect.Startup))
        assertFalse(noShortsNoStartup.isEffectAllowed(ZpwSoundEffect.LiveStart))
        assertFalse(noShortsNoStartup.isEffectAllowed(ZpwSoundEffect.NotificationChime))
        assertTrue(noShortsNoStartup.isEffectAllowed(ZpwSoundEffect.PlayStart))
        assertTrue(noShortsNoStartup.isEffectAllowed(ZpwSoundEffect.ErrorShake))
    }

    @Test
    fun `cinema impact and startup bumper have distinct richer durations than micro taps`() {
        val buttonTap = ZpwPcmSynth.synthesize(ZpwSoundEffect.ButtonPress)
        val playStart = ZpwPcmSynth.synthesize(ZpwSoundEffect.PlayStart)
        val startup = ZpwPcmSynth.synthesize(ZpwSoundEffect.Startup)

        assertTrue(playStart.size > buttonTap.size * 5)
        assertTrue(startup.size > playStart.size)
    }

    @Test
    fun `motion settings respect animation levels, reducedMotion, decorative VFX, and battery saver`() {
        val full = ZpwMotionSettings(animationLevel = ZpwAnimationLevel.FULL)
        val reducedLevel = ZpwMotionSettings(animationLevel = ZpwAnimationLevel.REDUCED)
        val minimalLevel = ZpwMotionSettings(animationLevel = ZpwAnimationLevel.MINIMAL)
        val offLevel = ZpwMotionSettings(animationLevel = ZpwAnimationLevel.OFF)
        val reducedFlag = ZpwMotionSettings(animationsEnabled = true, reducedMotion = true)
        val disabledFlag = ZpwMotionSettings(animationsEnabled = false, reducedMotion = false)
        val batterySaver = ZpwMotionSettings(animationLevel = ZpwAnimationLevel.FULL, batterySaverEffects = true)
        val noDecor = ZpwMotionSettings(animationLevel = ZpwAnimationLevel.FULL, decorativeVfxEnabled = false)

        assertTrue(full.isMotionActive && full.isRichVfxActive)
        assertTrue(reducedLevel.isMotionActive && !reducedLevel.isRichVfxActive)
        assertTrue(minimalLevel.isMotionActive && !minimalLevel.isRichVfxActive)
        assertFalse(offLevel.isMotionActive || offLevel.isRichVfxActive)
        assertFalse(reducedFlag.isMotionActive)
        assertFalse(disabledFlag.isMotionActive)
        assertTrue(batterySaver.isMotionActive && !batterySaver.isRichVfxActive)
        assertTrue(noDecor.isMotionActive && !noDecor.isRichVfxActive)
        assertTrue(minimalLevel.scaledDuration(200) < reducedLevel.scaledDuration(200))
        assertTrue(reducedLevel.scaledDuration(200) < full.scaledDuration(200))
        assertEquals(0, offLevel.scaledDuration(200))
    }
}
