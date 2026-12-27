package com.example.ui.state

import android.app.ActivityManager
import android.content.Context
import android.provider.Settings

data class ZpwUserPreferences(
    val soundEnabled: Boolean = true,
    val muteAllSfx: Boolean = false,
    val soundVolume: Float = 0.6f,
    val effectsVolume: Float = 0.75f,
    val startupSoundEnabled: Boolean = true,
    val uiSfxEnabled: Boolean = true,
    val shortsSfxEnabled: Boolean = true,
    val liveSfxEnabled: Boolean = true,
    val notificationSfxEnabled: Boolean = true,
    val skipStartupIntro: Boolean = false,
    val animationsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val animationLevel: String = "full",
    val batterySaverEffects: Boolean = false,
    val decorativeVfxEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val languageCode: String = "en",
    val preferredQualityMode: String = "Auto",
    val autoPlayNextMovie: Boolean = true,
    val subtitleDelayMs: Long = 0L,
    val preferredAudioLang: String = "",
    val preferredSubtitleLang: String = "",
    val wifiOnlyDownloads: Boolean = false,
    val dataSaverMode: Boolean = false,
    val themeMode: String = "dark"
)

class ZpwPreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val appContext = context.applicationContext

    fun load(): ZpwUserPreferences {
        val systemReduced = try {
            Settings.Global.getFloat(
                appContext.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
        val lowRamDevice = try {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.isLowRamDevice == true
        } catch (_: Exception) {
            false
        }
        val defaultAnimLevel = when {
            systemReduced -> "off"
            lowRamDevice -> "reduced"
            else -> "full"
        }

        return ZpwUserPreferences(
            soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true),
            muteAllSfx = prefs.getBoolean(KEY_MUTE_ALL_SFX, false),
            soundVolume = prefs.getFloat(KEY_SOUND_VOLUME, 0.6f).coerceIn(0f, 1f),
            effectsVolume = prefs.getFloat(KEY_EFFECTS_VOLUME, 0.75f).coerceIn(0f, 1f),
            startupSoundEnabled = prefs.getBoolean(KEY_STARTUP_SOUND_ENABLED, true),
            uiSfxEnabled = prefs.getBoolean(KEY_UI_SFX_ENABLED, true),
            shortsSfxEnabled = prefs.getBoolean(KEY_SHORTS_SFX_ENABLED, true),
            liveSfxEnabled = prefs.getBoolean(KEY_LIVE_SFX_ENABLED, true),
            notificationSfxEnabled = prefs.getBoolean(KEY_NOTIFICATION_SFX_ENABLED, true),
            skipStartupIntro = prefs.getBoolean(KEY_SKIP_STARTUP_INTRO, false),
            animationsEnabled = prefs.getBoolean(KEY_ANIMATIONS_ENABLED, true),
            reducedMotion = prefs.getBoolean(KEY_REDUCED_MOTION, systemReduced),
            animationLevel = prefs.getString(KEY_ANIMATION_LEVEL, defaultAnimLevel)?.ifBlank { defaultAnimLevel } ?: defaultAnimLevel,
            batterySaverEffects = prefs.getBoolean(KEY_BATTERY_SAVER_EFFECTS, lowRamDevice),
            decorativeVfxEnabled = prefs.getBoolean(KEY_DECORATIVE_VFX_ENABLED, !lowRamDevice),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, true),
            languageCode = prefs.getString(KEY_LANGUAGE_CODE, "en")?.ifBlank { "en" } ?: "en",
            preferredQualityMode = prefs.getString(KEY_QUALITY_MODE, "Auto")?.ifBlank { "Auto" } ?: "Auto",
            autoPlayNextMovie = prefs.getBoolean(KEY_AUTO_PLAY_NEXT, true),
            subtitleDelayMs = prefs.getLong(KEY_SUBTITLE_DELAY_MS, 0L).coerceIn(-2000L, 2000L),
            preferredAudioLang = prefs.getString(KEY_PREFERRED_AUDIO_LANG, "") ?: "",
            preferredSubtitleLang = prefs.getString(KEY_PREFERRED_SUBTITLE_LANG, "") ?: "",
            wifiOnlyDownloads = prefs.getBoolean(KEY_WIFI_ONLY_DOWNLOADS, false),
            dataSaverMode = prefs.getBoolean(KEY_DATA_SAVER_MODE, false),
            themeMode = prefs.getString(KEY_THEME_MODE, "dark")?.ifBlank { "dark" } ?: "dark"
        )
    }

    fun save(updated: ZpwUserPreferences) {
        prefs.edit()
            .putBoolean(KEY_SOUND_ENABLED, updated.soundEnabled)
            .putBoolean(KEY_MUTE_ALL_SFX, updated.muteAllSfx)
            .putFloat(KEY_SOUND_VOLUME, updated.soundVolume.coerceIn(0f, 1f))
            .putFloat(KEY_EFFECTS_VOLUME, updated.effectsVolume.coerceIn(0f, 1f))
            .putBoolean(KEY_STARTUP_SOUND_ENABLED, updated.startupSoundEnabled)
            .putBoolean(KEY_UI_SFX_ENABLED, updated.uiSfxEnabled)
            .putBoolean(KEY_SHORTS_SFX_ENABLED, updated.shortsSfxEnabled)
            .putBoolean(KEY_LIVE_SFX_ENABLED, updated.liveSfxEnabled)
            .putBoolean(KEY_NOTIFICATION_SFX_ENABLED, updated.notificationSfxEnabled)
            .putBoolean(KEY_SKIP_STARTUP_INTRO, updated.skipStartupIntro)
            .putBoolean(KEY_ANIMATIONS_ENABLED, updated.animationsEnabled)
            .putBoolean(KEY_REDUCED_MOTION, updated.reducedMotion)
            .putString(KEY_ANIMATION_LEVEL, updated.animationLevel.ifBlank { "full" })
            .putBoolean(KEY_BATTERY_SAVER_EFFECTS, updated.batterySaverEffects)
            .putBoolean(KEY_DECORATIVE_VFX_ENABLED, updated.decorativeVfxEnabled)
            .putBoolean(KEY_HAPTICS_ENABLED, updated.hapticsEnabled)
            .putString(KEY_LANGUAGE_CODE, updated.languageCode.ifBlank { "en" })
            .putString(KEY_QUALITY_MODE, updated.preferredQualityMode.ifBlank { "Auto" })
            .putBoolean(KEY_AUTO_PLAY_NEXT, updated.autoPlayNextMovie)
            .putLong(KEY_SUBTITLE_DELAY_MS, updated.subtitleDelayMs.coerceIn(-2000L, 2000L))
            .putString(KEY_PREFERRED_AUDIO_LANG, updated.preferredAudioLang)
            .putString(KEY_PREFERRED_SUBTITLE_LANG, updated.preferredSubtitleLang)
            .putBoolean(KEY_WIFI_ONLY_DOWNLOADS, updated.wifiOnlyDownloads)
            .putBoolean(KEY_DATA_SAVER_MODE, updated.dataSaverMode)
            .putString(KEY_THEME_MODE, updated.themeMode.ifBlank { "dark" })
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "zpw_user_preferences"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_MUTE_ALL_SFX = "mute_all_sfx"
        private const val KEY_SOUND_VOLUME = "sound_volume"
        private const val KEY_EFFECTS_VOLUME = "effects_volume"
        private const val KEY_STARTUP_SOUND_ENABLED = "startup_sound_enabled"
        private const val KEY_UI_SFX_ENABLED = "ui_sfx_enabled"
        private const val KEY_SHORTS_SFX_ENABLED = "shorts_sfx_enabled"
        private const val KEY_LIVE_SFX_ENABLED = "live_sfx_enabled"
        private const val KEY_NOTIFICATION_SFX_ENABLED = "notification_sfx_enabled"
        private const val KEY_SKIP_STARTUP_INTRO = "skip_startup_intro"
        private const val KEY_ANIMATIONS_ENABLED = "animations_enabled"
        private const val KEY_REDUCED_MOTION = "reduced_motion"
        private const val KEY_ANIMATION_LEVEL = "animation_level"
        private const val KEY_BATTERY_SAVER_EFFECTS = "battery_saver_effects"
        private const val KEY_DECORATIVE_VFX_ENABLED = "decorative_vfx_enabled"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_LANGUAGE_CODE = "language_code"
        private const val KEY_QUALITY_MODE = "preferred_quality_mode"
        private const val KEY_AUTO_PLAY_NEXT = "auto_play_next_movie"
        private const val KEY_SUBTITLE_DELAY_MS = "subtitle_delay_ms"
        private const val KEY_PREFERRED_AUDIO_LANG = "preferred_audio_lang"
        private const val KEY_PREFERRED_SUBTITLE_LANG = "preferred_subtitle_lang"
        private const val KEY_WIFI_ONLY_DOWNLOADS = "wifi_only_downloads"
        private const val KEY_DATA_SAVER_MODE = "data_saver_mode"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}
