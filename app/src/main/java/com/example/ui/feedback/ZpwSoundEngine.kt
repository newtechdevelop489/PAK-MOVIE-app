package com.example.ui.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

private const val TAG = "ZpwSoundEngine"
internal const val ZPW_AUDIO_SAMPLE_RATE = 22050
internal const val ZPW_MAX_CONCURRENT_VOICES = 3
internal const val ZPW_ORIGINAL_LICENSE = "Original procedural synthesis — ZindaPakWatch"

/**
 * All 13 sound categories spanning the ZindaPakWatch Pakistani cinematic sound identity.
 */
enum class ZpwSoundCategory(val displayName: String) {
    STARTUP("Startup"),
    NAVIGATION("Navigation"),
    BUTTONS("Buttons"),
    NOTIFICATIONS("Notifications"),
    MOVIES("Movies"),
    SHORTS("Shorts"),
    LIVE("LIVE"),
    CREATOR_STUDIO("Creator Studio"),
    ADMIN_DASHBOARD("Admin Dashboard"),
    AI_AGENTS("AI Agents"),
    SUCCESS("Success"),
    WARNINGS("Warnings"),
    ERRORS("Errors")
}

@Immutable
data class ZpwSoundMetadata(
    val id: String,
    val displayLabel: String,
    val category: ZpwSoundCategory,
    val format: String = "PCM_16BIT_22KHZ_MONO",
    val durationMs: Int,
    val defaultVolume: Float = 1f,
    val inspiration: String,
    val licenseInfo: String = ZPW_ORIGINAL_LICENSE,
    val enabledByDefault: Boolean = true,
    val debounceMs: Long = 75L
)

/**
 * Original Pakistani-inspired + modern cinematic SFX identifiers.
 * Existing 13 enum values are preserved for backward compatibility.
 */
enum class ZpwSoundEffect(val displayLabel: String) {
    NavSelect("Tabla Tap"),
    ButtonPress("Console Click"),
    ChipFilter("Tumbi Tick"),
    CardSelect("Rabab Focus"),
    MenuOpen("Bansuri Open"),
    MenuClose("Bansuri Close"),
    PlayStart("Dhol Impact"),
    SwipeWhoosh("Flute Whoosh"),
    ToggleOn("Tumbi On"),
    ToggleOff("Tumbi Off"),
    Success("Raga Sparkle"),
    ErrorShake("Dhol Alert"),
    Startup("ZPW Bumper"),
    NotificationChime("Algoza Ping"),
    ShortsLike("Tumbi Heart"),
    LiveStart("LIVE Pulse"),
    CreatorPublish("Rabab Triad"),
    AdminAlert("Console Ping"),
    AiPulse("AI Sweep"),
    WarningTone("Soft Caution")
}

/**
 * Central sound library registry providing metadata, category lookup,
 * format/duration specs, and ownership/license verification for every effect.
 */
object ZpwSoundRegistry {
    private val map: Map<ZpwSoundEffect, ZpwSoundMetadata> = mapOf(
        ZpwSoundEffect.Startup to ZpwSoundMetadata(
            id = "zpw_sfx_startup_bumper",
            displayLabel = ZpwSoundEffect.Startup.displayLabel,
            category = ZpwSoundCategory.STARTUP,
            durationMs = 520,
            defaultVolume = 0.92f,
            inspiration = "Dhol bass roll + Rabab fifth drone + rising Bansuri shimmer",
            debounceMs = 800L
        ),
        ZpwSoundEffect.NavSelect to ZpwSoundMetadata(
            id = "zpw_sfx_nav_tabla",
            displayLabel = ZpwSoundEffect.NavSelect.displayLabel,
            category = ZpwSoundCategory.NAVIGATION,
            durationMs = 34,
            defaultVolume = 0.72f,
            inspiration = "Soft tabla kinara tap blended with crisp UI click",
            debounceMs = 65L
        ),
        ZpwSoundEffect.ChipFilter to ZpwSoundMetadata(
            id = "zpw_sfx_nav_tumbi_tick",
            displayLabel = ZpwSoundEffect.ChipFilter.displayLabel,
            category = ZpwSoundCategory.NAVIGATION,
            durationMs = 42,
            defaultVolume = 0.68f,
            inspiration = "Micro tumbi upward pitch-pluck glide",
            debounceMs = 65L
        ),
        ZpwSoundEffect.MenuOpen to ZpwSoundMetadata(
            id = "zpw_sfx_nav_bansuri_open",
            displayLabel = ZpwSoundEffect.MenuOpen.displayLabel,
            category = ZpwSoundCategory.NAVIGATION,
            durationMs = 128,
            defaultVolume = 0.78f,
            inspiration = "Airy bansuri ascending triad sweep",
            debounceMs = 140L
        ),
        ZpwSoundEffect.MenuClose to ZpwSoundMetadata(
            id = "zpw_sfx_nav_bansuri_close",
            displayLabel = ZpwSoundEffect.MenuClose.displayLabel,
            category = ZpwSoundCategory.NAVIGATION,
            durationMs = 95,
            defaultVolume = 0.72f,
            inspiration = "Soft bansuri descending interval",
            debounceMs = 140L
        ),
        ZpwSoundEffect.ButtonPress to ZpwSoundMetadata(
            id = "zpw_sfx_btn_click",
            displayLabel = ZpwSoundEffect.ButtonPress.displayLabel,
            category = ZpwSoundCategory.BUTTONS,
            durationMs = 26,
            defaultVolume = 0.68f,
            inspiration = "Tactile wood-tabla rim micro-click",
            debounceMs = 60L
        ),
        ZpwSoundEffect.CardSelect to ZpwSoundMetadata(
            id = "zpw_sfx_btn_rabab_focus",
            displayLabel = ZpwSoundEffect.CardSelect.displayLabel,
            category = ZpwSoundCategory.BUTTONS,
            durationMs = 62,
            defaultVolume = 0.75f,
            inspiration = "Warm rabab fifth harmonic pluck",
            debounceMs = 80L
        ),
        ZpwSoundEffect.ToggleOn to ZpwSoundMetadata(
            id = "zpw_sfx_btn_toggle_on",
            displayLabel = ZpwSoundEffect.ToggleOn.displayLabel,
            category = ZpwSoundCategory.BUTTONS,
            durationMs = 68,
            defaultVolume = 0.76f,
            inspiration = "Bright ascending two-note tumbi chime",
            debounceMs = 80L
        ),
        ZpwSoundEffect.ToggleOff to ZpwSoundMetadata(
            id = "zpw_sfx_btn_toggle_off",
            displayLabel = ZpwSoundEffect.ToggleOff.displayLabel,
            category = ZpwSoundCategory.BUTTONS,
            durationMs = 68,
            defaultVolume = 0.70f,
            inspiration = "Soft descending tabla-chime pair",
            debounceMs = 80L
        ),
        ZpwSoundEffect.NotificationChime to ZpwSoundMetadata(
            id = "zpw_sfx_notify_algoza",
            displayLabel = ZpwSoundEffect.NotificationChime.displayLabel,
            category = ZpwSoundCategory.NOTIFICATIONS,
            durationMs = 150,
            defaultVolume = 0.80f,
            inspiration = "Paired algoza-inspired harmonic notification ping",
            debounceMs = 250L
        ),
        ZpwSoundEffect.PlayStart to ZpwSoundMetadata(
            id = "zpw_sfx_movie_dhol_impact",
            displayLabel = ZpwSoundEffect.PlayStart.displayLabel,
            category = ZpwSoundCategory.MOVIES,
            durationMs = 260,
            defaultVolume = 0.94f,
            inspiration = "Deep cinema sub-bass + dhol transient + orchestral fifth",
            debounceMs = 300L
        ),
        ZpwSoundEffect.SwipeWhoosh to ZpwSoundMetadata(
            id = "zpw_sfx_shorts_whoosh",
            displayLabel = ZpwSoundEffect.SwipeWhoosh.displayLabel,
            category = ZpwSoundCategory.SHORTS,
            durationMs = 86,
            defaultVolume = 0.68f,
            inspiration = "Breathy flute-inspired air sweep",
            debounceMs = 95L
        ),
        ZpwSoundEffect.ShortsLike to ZpwSoundMetadata(
            id = "zpw_sfx_shorts_tumbi_heart",
            displayLabel = ZpwSoundEffect.ShortsLike.displayLabel,
            category = ZpwSoundCategory.SHORTS,
            durationMs = 98,
            defaultVolume = 0.80f,
            inspiration = "Snappy tumbi pluck with sparkling overtone",
            debounceMs = 110L
        ),
        ZpwSoundEffect.LiveStart to ZpwSoundMetadata(
            id = "zpw_sfx_live_pulse",
            displayLabel = ZpwSoundEffect.LiveStart.displayLabel,
            category = ZpwSoundCategory.LIVE,
            durationMs = 210,
            defaultVolume = 0.88f,
            inspiration = "Double dhol-roll pulse with broadcast riser",
            debounceMs = 320L
        ),
        ZpwSoundEffect.CreatorPublish to ZpwSoundMetadata(
            id = "zpw_sfx_creator_rabab_triad",
            displayLabel = ZpwSoundEffect.CreatorPublish.displayLabel,
            category = ZpwSoundCategory.CREATOR_STUDIO,
            durationMs = 195,
            defaultVolume = 0.84f,
            inspiration = "Ascending rabab triad celebration motif",
            debounceMs = 260L
        ),
        ZpwSoundEffect.AdminAlert to ZpwSoundMetadata(
            id = "zpw_sfx_admin_console_ping",
            displayLabel = ZpwSoundEffect.AdminAlert.displayLabel,
            category = ZpwSoundCategory.ADMIN_DASHBOARD,
            durationMs = 110,
            defaultVolume = 0.72f,
            inspiration = "Restrained studio brass/digital governance ping",
            debounceMs = 240L
        ),
        ZpwSoundEffect.AiPulse to ZpwSoundMetadata(
            id = "zpw_sfx_ai_emerald_sweep",
            displayLabel = ZpwSoundEffect.AiPulse.displayLabel,
            category = ZpwSoundCategory.AI_AGENTS,
            durationMs = 165,
            defaultVolume = 0.74f,
            inspiration = "Futuristic harmonic sweep over subtle drone fifth",
            debounceMs = 220L
        ),
        ZpwSoundEffect.Success to ZpwSoundMetadata(
            id = "zpw_sfx_success_raga_sparkle",
            displayLabel = ZpwSoundEffect.Success.displayLabel,
            category = ZpwSoundCategory.SUCCESS,
            durationMs = 185,
            defaultVolume = 0.84f,
            inspiration = "Pakistani-inspired bright pentatonic chime arpeggio",
            debounceMs = 200L
        ),
        ZpwSoundEffect.WarningTone to ZpwSoundMetadata(
            id = "zpw_sfx_warning_caution",
            displayLabel = ZpwSoundEffect.WarningTone.displayLabel,
            category = ZpwSoundCategory.WARNINGS,
            durationMs = 140,
            defaultVolume = 0.78f,
            inspiration = "Muffled mid-low tabla warning double-chime",
            debounceMs = 240L
        ),
        ZpwSoundEffect.ErrorShake to ZpwSoundMetadata(
            id = "zpw_sfx_error_dhol_thud",
            displayLabel = ZpwSoundEffect.ErrorShake.displayLabel,
            category = ZpwSoundCategory.ERRORS,
            durationMs = 120,
            defaultVolume = 0.86f,
            inspiration = "Deep double dhol low thud",
            debounceMs = 220L
        )
    )

    val allMetadata: List<ZpwSoundMetadata>
        get() = ZpwSoundEffect.entries.map { metadataFor(it) }

    val coveredCategories: Set<ZpwSoundCategory>
        get() = map.values.map { it.category }.toSet()

    fun metadataFor(effect: ZpwSoundEffect): ZpwSoundMetadata =
        map[effect] ?: error("Missing metadata for ZpwSoundEffect.$effect")

    fun byCategory(category: ZpwSoundCategory): List<ZpwSoundEffect> =
        ZpwSoundEffect.entries.filter { metadataFor(it).category == category }
}

/**
 * Runtime sound routing & preference snapshot synced from user preferences.
 */
@Immutable
data class ZpwSoundPreferencesConfig(
    val masterEnabled: Boolean = true,
    val muteAll: Boolean = false,
    val masterVolume: Float = 0.6f,
    val effectsVolume: Float = 0.75f,
    val startupSoundEnabled: Boolean = true,
    val uiSfxEnabled: Boolean = true,
    val shortsSfxEnabled: Boolean = true,
    val liveSfxEnabled: Boolean = true,
    val notificationSfxEnabled: Boolean = true
) {
    fun isEffectAllowed(effect: ZpwSoundEffect): Boolean {
        if (!masterEnabled || muteAll || masterVolume <= 0.02f) return false
        val category = ZpwSoundRegistry.metadataFor(effect).category
        return when (category) {
            ZpwSoundCategory.STARTUP -> startupSoundEnabled
            ZpwSoundCategory.NAVIGATION,
            ZpwSoundCategory.BUTTONS,
            ZpwSoundCategory.ADMIN_DASHBOARD,
            ZpwSoundCategory.AI_AGENTS,
            ZpwSoundCategory.CREATOR_STUDIO -> uiSfxEnabled
            ZpwSoundCategory.SHORTS -> shortsSfxEnabled
            ZpwSoundCategory.LIVE -> liveSfxEnabled
            ZpwSoundCategory.NOTIFICATIONS -> notificationSfxEnabled
            ZpwSoundCategory.MOVIES,
            ZpwSoundCategory.SUCCESS,
            ZpwSoundCategory.WARNINGS,
            ZpwSoundCategory.ERRORS -> true
        }
    }

    fun effectiveGainFor(effect: ZpwSoundEffect): Float {
        if (!isEffectAllowed(effect)) return 0f
        val meta = ZpwSoundRegistry.metadataFor(effect)
        val tierMultiplier = when (meta.category) {
            ZpwSoundCategory.NAVIGATION, ZpwSoundCategory.BUTTONS -> 1f
            else -> effectsVolume.coerceIn(0f, 1f)
        }
        return (masterVolume.coerceIn(0f, 1f) * tierMultiplier * meta.defaultVolume * 0.32f)
            .coerceIn(0f, 0.36f)
    }
}

/**
 * Pure-Kotlin playback guard preventing rapid duplicate triggers and capping
 * simultaneous voices for smooth low-latency performance.
 */
class ZpwSoundPlaybackGuard(
    private val maxConcurrentVoices: Int = ZPW_MAX_CONCURRENT_VOICES
) {
    private val lastTriggeredMs = ConcurrentHashMap<ZpwSoundEffect, Long>()

    fun canPlay(
        effect: ZpwSoundEffect,
        nowMs: Long,
        activeVoices: Int,
        config: ZpwSoundPreferencesConfig
    ): Boolean {
        if (!config.isEffectAllowed(effect)) return false
        if (config.effectiveGainFor(effect) <= 0.005f) return false
        if (activeVoices >= maxConcurrentVoices) return false
        val meta = ZpwSoundRegistry.metadataFor(effect)
        val prev = lastTriggeredMs[effect]
        if (prev != null && (nowMs - prev) < meta.debounceMs) return false
        lastTriggeredMs[effect] = nowMs
        return true
    }

    fun reset() {
        lastTriggeredMs.clear()
    }
}

/**
 * Pure-Kotlin PCM waveform synthesizer producing original Pakistani-inspired
 * (dhol, tabla, tumbi, rabab, bansuri, algoza) and modern cinematic audio cues
 * with zero copyrighted samples or external audio files.
 */
object ZpwPcmSynth {
    fun synthesize(effect: ZpwSoundEffect): ShortArray = when (effect) {
        ZpwSoundEffect.NavSelect -> synthesizeTablaTap(
            bodyHz = 285.0,
            rimHz = 740.0,
            durationMs = 34,
            decayRate = 170.0
        )

        ZpwSoundEffect.ButtonPress -> synthesizeTablaTap(
            bodyHz = 360.0,
            rimHz = 860.0,
            durationMs = 26,
            decayRate = 225.0
        )

        ZpwSoundEffect.ChipFilter -> synthesizePluckGlide(
            startHz = 560.0,
            endHz = 840.0,
            durationMs = 42,
            decayRate = 120.0
        )

        ZpwSoundEffect.CardSelect -> synthesizeRababChord(
            frequencies = listOf(392.0, 587.33),
            durationMs = 62,
            decayRate = 58.0
        )

        ZpwSoundEffect.MenuOpen -> synthesizeBansuriPhrase(
            notesHz = listOf(523.25, 659.25, 783.99),
            durationMs = 128,
            noteDecay = 30.0
        )

        ZpwSoundEffect.MenuClose -> synthesizeBansuriPhrase(
            notesHz = listOf(659.25, 493.88, 392.00),
            durationMs = 95,
            noteDecay = 38.0
        )

        ZpwSoundEffect.PlayStart -> synthesizeCinemaDholImpact()

        ZpwSoundEffect.SwipeWhoosh -> synthesizeWhoosh(
            startHz = 260.0,
            endHz = 960.0,
            durationMs = 86
        )

        ZpwSoundEffect.ToggleOn -> synthesizeBansuriPhrase(
            notesHz = listOf(493.88, 739.99),
            durationMs = 68,
            noteDecay = 48.0
        )

        ZpwSoundEffect.ToggleOff -> synthesizeBansuriPhrase(
            notesHz = listOf(587.33, 392.00),
            durationMs = 68,
            noteDecay = 48.0
        )

        ZpwSoundEffect.Success -> synthesizeBansuriPhrase(
            notesHz = listOf(440.0, 554.37, 659.25, 880.0, 1108.73),
            durationMs = 185,
            noteDecay = 26.0
        )

        ZpwSoundEffect.ErrorShake -> synthesizeDholDoublePulse(
            freq1Hz = 165.0,
            freq2Hz = 124.0,
            durationMs = 120
        )

        ZpwSoundEffect.Startup -> synthesizeStartupBumper()

        ZpwSoundEffect.NotificationChime -> synthesizeAlgozaPing()

        ZpwSoundEffect.ShortsLike -> synthesizeTumbiPluck(
            baseHz = 587.33,
            overtoneHz = 1174.66,
            durationMs = 98
        )

        ZpwSoundEffect.LiveStart -> synthesizeLiveDholRiser()

        ZpwSoundEffect.CreatorPublish -> synthesizeRababChord(
            frequencies = listOf(293.66, 440.0, 587.33, 880.0),
            durationMs = 195,
            decayRate = 18.0
        )

        ZpwSoundEffect.AdminAlert -> synthesizeBansuriPhrase(
            notesHz = listOf(698.46, 523.25),
            durationMs = 110,
            noteDecay = 42.0
        )

        ZpwSoundEffect.AiPulse -> synthesizeAiSweep()

        ZpwSoundEffect.WarningTone -> synthesizeDholDoublePulse(
            freq1Hz = 293.66,
            freq2Hz = 246.94,
            durationMs = 140
        )
    }

    private fun synthesizeTablaTap(
        bodyHz: Double,
        rimHz: Double,
        durationMs: Int,
        decayRate: Double
    ): ShortArray {
        val count = (ZPW_AUDIO_SAMPLE_RATE * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toDouble() / ZPW_AUDIO_SAMPLE_RATE
            val attack = 1.0 - exp(-t * 1600.0)
            val env = exp(-t * decayRate) * attack
            val wave = 0.56 * sin(2.0 * PI * bodyHz * (1.0 - t * 2.2) * t) +
                0.30 * sin(2.0 * PI * rimHz * t) +
                0.14 * sin(2.0 * PI * rimHz * 1.52 * t)
            toPcmSample(wave * env)
        }
    }

    private fun synthesizePluckGlide(
        startHz: Double,
        endHz: Double,
        durationMs: Int,
        decayRate: Double
    ): ShortArray {
        val count = (ZPW_AUDIO_SAMPLE_RATE * durationMs) / 1000
        var phase = 0.0
        return ShortArray(count) { i ->
            val frac = i.toDouble() / count.coerceAtLeast(1)
            val t = i.toDouble() / ZPW_AUDIO_SAMPLE_RATE
            val freq = startHz + (endHz - startHz) * frac
            phase += 2.0 * PI * freq / ZPW_AUDIO_SAMPLE_RATE
            val env = exp(-t * decayRate) * (1.0 - exp(-t * 1250.0))
            val wave = 0.72 * sin(phase) + 0.28 * sin(phase * 2.0)
            toPcmSample(wave * env)
        }
    }

    private fun synthesizeTumbiPluck(
        baseHz: Double,
        overtoneHz: Double,
        durationMs: Int
    ): ShortArray {
        val count = (ZPW_AUDIO_SAMPLE_RATE * durationMs) / 1000
        var phase = 0.0
        return ShortArray(count) { i ->
            val t = i.toDouble() / ZPW_AUDIO_SAMPLE_RATE
            val bend = baseHz * (1.0 + 0.08 * exp(-t * 36.0))
            phase += 2.0 * PI * bend / ZPW_AUDIO_SAMPLE_RATE
            val env = exp(-t * 28.0) * (1.0 - exp(-t * 1400.0))
            val wave = 0.54 * sin(phase) +
                0.28 * sin(phase * 2.0) * exp(-t * 18.0) +
                0.18 * sin(2.0 * PI * overtoneHz * t) * exp(-t * 42.0)
            toPcmSample(wave * env)
        }
    }

    private fun synthesizeRababChord(
        frequencies: List<Double>,
        durationMs: Int,
        decayRate: Double
    ): ShortArray {
        val count = (ZPW_AUDIO_SAMPLE_RATE * durationMs) / 1000
        val weight = 1.0 / frequencies.size.coerceAtLeast(1)
        return ShortArray(count) { i ->
            val t = i.toDouble() / ZPW_AUDIO_SAMPLE_RATE
            val env = exp(-t * decayRate) * (1.0 - exp(-t * 820.0))
            var sum = 0.0
            frequencies.forEachIndexed { idx, f ->
                val delay = idx * 0.012
                if (t >= delay) {
                    val lt = t - delay
                    val stringWave = 0.68 * sin(2.0 * PI * f * t) +
                        0.22 * sin(2.0 * PI * f * 2.0 * t) * exp(-lt * 20.0) +
                        0.10 * sin(2.0 * PI * f * 3.0 * t) * exp(-lt * 34.0)
                    sum += stringWave * weight
                }
            }
            toPcmSample((sum * env).coerceIn(-1.0, 1.0))
        }
    }

    private fun synthesizeBansuriPhrase(
        notesHz: List<Double>,
        durationMs: Int,
        noteDecay: Double
    ): ShortArray {
        val count = (ZPW_AUDIO_SAMPLE_RATE * durationMs) / 1000
        val noteCount = notesHz.size.coerceAtLeast(1)
        val step = (count / noteCount).coerceAtLeast(1)
        return ShortArray(count) { i ->
            val t = i.toDouble() / ZPW_AUDIO_SAMPLE_RATE
            var mix = 0.0
            for (n in 0 until noteCount) {
                val startSample = n * step
                if (i >= startSample) {
                    val localT = (i - startSample).toDouble() / ZPW_AUDIO_SAMPLE_RATE
                    val env = exp(-localT * noteDecay) * (1.0 - exp(-localT * 520.0))
                    val f = notesHz[n] * (1.0 + 0.004 * sin(2.0 * PI * 5.2 * localT))
                    val tone = 0.78 * sin(2.0 * PI * f * t) + 0.22 * sin(2.0 * PI * f * 2.0 * t)
                    mix += tone * env * (0.85 / noteCount + 0.22)
                }
            }
            toPcmSample(mix.coerceIn(-1.0, 1.0))
        }
    }

    private fun synthesizeCinemaDholImpact(): ShortArray {
        val durationMs = 260
        val count = (ZPW_AUDIO_SAMPLE_RATE * durationMs) / 1000
        var subPhase = 0.0
        return ShortArray(count) { i ->
            val frac = i.toDouble() / count
            val t = i.toDouble() / ZPW_AUDIO_SAMPLE_RATE
            val subFreq = 104.0 - 52.0 * frac.pow(0.70)
            subPhase += 2.0 * PI * subFreq / ZPW_AUDIO_SAMPLE_RATE
            val subEnv = exp(-t * 11.5) * (1.0 - exp(-t * 480.0))
            val shimmerEnv = exp(-t * 9.5) * (1.0 - exp(-t * 160.0))
            val dholBass = 0.66 * sin(subPhase) * subEnv
            val chord = 0.34 * (
                0.50 * sin(2.0 * PI * 293.66 * t) +
                    0.35 * sin(2.0 * PI * 440.0 * t) +
                    0.15 * sin(2.0 * PI * 659.25 * t)
                ) * shimmerEnv
            toPcmSample((dholBass + chord).coerceIn(-1.0, 1.0))
        }
    }

    private fun synthesizeLiveDholRiser(): ShortArray {
        val durationMs = 210
        val count = (ZPW_AUDIO_SAMPLE_RATE * durationMs) / 1000
        var phase = 0.0
        return ShortArray(count) { i ->
            val frac = i.toDouble() / count
            val t = i.toDouble() / ZPW_AUDIO_SAMPLE_RATE
            val riserFreq = 220.0 + 440.0 * frac.pow(1.4)
            phase += 2.0 * PI * riserFreq / ZPW_AUDIO_SAMPLE_RATE
            val dhol1 = sin(2.0 * PI * 92.0 * t) * exp(-t * 24.0)
            val dhol2 = if (t >= 0.075) sin(2.0 * PI * 110.0 * (t - 0.075)) * exp(-(t - 0.075) * 18.0) else 0.0
            val riser = 0.35 * sin(phase) * sin(frac * PI)
            toPcmSample((0.52 * dhol1 + 0.45 * dhol2 + riser).coerceIn(-1.0, 1.0))
        }
    }

    private fun synthesizeAlgozaPing(): ShortArray {
        val durationMs = 150
        val count = (ZPW_AUDIO_SAMPLE_RATE * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toDouble() / ZPW_AUDIO_SAMPLE_RATE
            val env1 = exp(-t * 22.0) * (1.0 - exp(-t * 600.0))
            val env2 = if (t >= 0.055) exp(-(t - 0.055) * 18.0) * (1.0 - exp(-(t - 0.055) * 600.0)) else 0.0
            val note1 = 0.55 * (sin(2.0 * PI * 659.25 * t) + 0.25 * sin(2.0 * PI * 659.25 * 1.5 * t)) * env1
            val note2 = 0.60 * (sin(2.0 * PI * 880.0 * t) + 0.22 * sin(2.0 * PI * 1318.5 * t)) * env2
            toPcmSample((note1 + note2).coerceIn(-1.0, 1.0))
        }
    }

    private fun synthesizeAiSweep(): ShortArray {
        val durationMs = 165
        val count = (ZPW_AUDIO_SAMPLE_RATE * durationMs) / 1000
        var phase = 0.0
        return ShortArray(count) { i ->
            val frac = i.toDouble() / count
            val t = i.toDouble() / ZPW_AUDIO_SAMPLE_RATE
            val freq = 320.0 + 560.0 * sin(frac * PI * 0.5)
            phase += 2.0 * PI * freq / ZPW_AUDIO_SAMPLE_RATE
            val env = sin(frac * PI).pow(0.85)
            val wave = 0.56 * sin(phase) + 0.26 * sin(2.0 * PI * 220.0 * t) + 0.18 * sin(phase * 1.5)
            toPcmSample((wave * env).coerceIn(-1.0, 1.0))
        }
    }

    private fun synthesizeWhoosh(
        startHz: Double,
        endHz: Double,
        durationMs: Int
    ): ShortArray {
        val count = (ZPW_AUDIO_SAMPLE_RATE * durationMs) / 1000
        var phase = 0.0
        var seed = 0x5A17C9L
        return ShortArray(count) { i ->
            val frac = i.toDouble() / count.coerceAtLeast(1)
            val freq = startHz + (endHz - startHz) * sin(frac * PI * 0.5)
            phase += 2.0 * PI * freq / ZPW_AUDIO_SAMPLE_RATE
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            val noise = (((seed ushr 33).toInt() and 0xFFFF) / 32768.0 - 1.0)
            val archEnv = sin(frac * PI).pow(1.15)
            val wave = 0.56 * sin(phase) + 0.24 * noise * sin(phase * 0.5)
            toPcmSample((wave * archEnv).coerceIn(-1.0, 1.0))
        }
    }

    private fun synthesizeDholDoublePulse(
        freq1Hz: Double,
        freq2Hz: Double,
        durationMs: Int
    ): ShortArray {
        val count = (ZPW_AUDIO_SAMPLE_RATE * durationMs) / 1000
        val split = count / 2
        return ShortArray(count) { i ->
            val t = i.toDouble() / ZPW_AUDIO_SAMPLE_RATE
            val freq = if (i < split) freq1Hz else freq2Hz
            val localT = (if (i < split) i else i - split).toDouble() / ZPW_AUDIO_SAMPLE_RATE
            val env = exp(-localT * 38.0) * (1.0 - exp(-localT * 700.0))
            val wave = 0.74 * sin(2.0 * PI * freq * t) + 0.26 * sin(2.0 * PI * freq * 1.5 * t)
            toPcmSample(wave * env)
        }
    }

    private fun synthesizeStartupBumper(): ShortArray {
        val durationMs = 520
        val count = (ZPW_AUDIO_SAMPLE_RATE * durationMs) / 1000
        val rababChord = listOf(146.83, 220.0, 293.66, 440.0, 659.25)
        return ShortArray(count) { i ->
            val t = i.toDouble() / ZPW_AUDIO_SAMPLE_RATE
            // Soft dhol roll pulse at 0ms and 115ms
            val dhol1 = sin(2.0 * PI * (86.0 - 18.0 * t) * t) * exp(-t * 14.0) * (1.0 - exp(-t * 240.0))
            val dhol2 = if (t >= 0.115) {
                val lt = t - 0.115
                sin(2.0 * PI * (78.0 - 16.0 * lt) * lt) * exp(-lt * 6.5) * (1.0 - exp(-lt * 200.0))
            } else 0.0
            val shimmerEnv = exp(-t * 4.2) * (1.0 - exp(-t * 24.0))
            var shimmer = 0.0
            for (idx in rababChord.indices) {
                val delay = 0.045 + idx * 0.032
                if (t >= delay) {
                    val lt = t - delay
                    val attack = 1.0 - exp(-lt * 52.0)
                    shimmer += (
                        sin(2.0 * PI * rababChord[idx] * t) +
                            0.20 * sin(2.0 * PI * rababChord[idx] * 2.0 * t) * exp(-lt * 10.0)
                        ) * attack * 0.14
                }
            }
            val mixed = 0.28 * dhol1 + 0.34 * dhol2 + shimmer * shimmerEnv
            toPcmSample(mixed.coerceIn(-1.0, 1.0))
        }
    }

    private fun toPcmSample(normalized: Double): Short =
        (normalized.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
}

/**
 * Lightweight synthesized micro-SFX engine using Android AudioTrack.
 * Reuses cached PCM buffers, debounces duplicate rapid taps, caps concurrent voices,
 * respects mute/ringer/category settings, and stops/releases active tracks cleanly.
 */
class ZpwSoundEngine(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val playbackGuard = ZpwSoundPlaybackGuard()
    private val activeVoiceCount = AtomicInteger(0)
    private val activeTracks = Collections.synchronizedSet(mutableSetOf<AudioTrack>())

    @Volatile
    var preferences: ZpwSoundPreferencesConfig = ZpwSoundPreferencesConfig()

    // Legacy compatibility setters kept for callers modifying master enabled/volume directly.
    var enabled: Boolean
        get() = preferences.masterEnabled
        set(value) {
            preferences = preferences.copy(masterEnabled = value)
            if (!value) stopAll()
        }

    var volume: Float
        get() = preferences.masterVolume
        set(value) {
            preferences = preferences.copy(masterVolume = value.coerceIn(0f, 1f))
        }

    private val clipCache = ConcurrentHashMap<ZpwSoundEffect, ShortArray>()

    fun play(effect: ZpwSoundEffect) {
        val cfg = preferences
        val ringer = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        if (ringer != AudioManager.RINGER_MODE_NORMAL) return
        val now = System.currentTimeMillis()
        if (!playbackGuard.canPlay(effect, now, activeVoiceCount.get(), cfg)) return

        val gain = cfg.effectiveGainFor(effect)
        activeVoiceCount.incrementAndGet()
        scope.launch {
            try {
                val samples = clipCache.getOrPut(effect) { ZpwPcmSynth.synthesize(effect) }
                playPcm(samples, gain)
            } finally {
                activeVoiceCount.decrementAndGet()
            }
        }
    }

    private fun playPcm(samples: ShortArray, gain: Float) {
        var track: AudioTrack? = null
        try {
            val scaled = ShortArray(samples.size) { i ->
                (samples[i] * gain).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }
            val bufferBytes = scaled.size * 2
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(ZPW_AUDIO_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            activeTracks.add(track)
            track.write(scaled, 0, scaled.size)
            track.play()
            val sleepMs = (scaled.size * 1000L) / ZPW_AUDIO_SAMPLE_RATE + 18L
            Thread.sleep(sleepMs)
        } catch (e: Exception) {
            Log.w(TAG, "Audio playback skipped: ${e.message}")
        } finally {
            track?.let {
                activeTracks.remove(it)
                try {
                    it.stop()
                    it.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopAll() {
        val snapshot = synchronized(activeTracks) { activeTracks.toList() }
        snapshot.forEach { track ->
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {
            } finally {
                activeTracks.remove(track)
            }
        }
    }

    fun release() {
        stopAll()
        playbackGuard.reset()
        scope.cancel()
    }
}
