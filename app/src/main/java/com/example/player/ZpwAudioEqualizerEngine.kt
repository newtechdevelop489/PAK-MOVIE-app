package com.example.player

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

private const val EQ_TAG = "ZpwAudioEq"
private const val EQ_PREFS = "zpw_movie_equalizer_prefs"

enum class ZpwEqPreset(
    val id: String,
    val label: String,
    val description: String,
    /** Normalized -1.0..1.0 ratios across 5 reference bands (60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz). */
    val bandRatios: List<Float>,
    val bassBoost: Int,
    val virtualizer: Int
) {
    CINEMA(
        id = "cinema",
        label = "Cinema",
        description = "Warm theatrical bass & crisp highs",
        bandRatios = listOf(0.45f, 0.15f, -0.05f, 0.25f, 0.40f),
        bassBoost = 350,
        virtualizer = 450
    ),
    DIALOGUE(
        id = "dialogue",
        label = "Dialogue",
        description = "Boosts voice clarity for movies",
        bandRatios = listOf(-0.20f, 0.0f, 0.45f, 0.55f, 0.20f),
        bassBoost = 100,
        virtualizer = 200
    ),
    BASS_BOOST(
        id = "bass_boost",
        label = "Bass Boost",
        description = "Deep low-end rumble & punch",
        bandRatios = listOf(0.75f, 0.45f, 0.0f, 0.05f, 0.10f),
        bassBoost = 800,
        virtualizer = 300
    ),
    NIGHT_MODE(
        id = "night_mode",
        label = "Night",
        description = "Balanced soft volume for late viewing",
        bandRatios = listOf(-0.35f, -0.10f, 0.30f, 0.35f, -0.25f),
        bassBoost = 0,
        virtualizer = 100
    ),
    DOCUMENTARY(
        id = "documentary",
        label = "Documentary",
        description = "Natural narration & ambient balance",
        bandRatios = listOf(-0.10f, 0.05f, 0.35f, 0.30f, 0.15f),
        bassBoost = 120,
        virtualizer = 250
    ),
    ACTION(
        id = "action",
        label = "Action",
        description = "High-impact V-curve dynamics",
        bandRatios = listOf(0.65f, 0.25f, -0.15f, 0.35f, 0.55f),
        bassBoost = 600,
        virtualizer = 650
    ),
    FLAT(
        id = "flat",
        label = "Flat",
        description = "Neutral studio reference",
        bandRatios = listOf(0f, 0f, 0f, 0f, 0f),
        bassBoost = 0,
        virtualizer = 0
    ),
    CUSTOM(
        id = "custom",
        label = "Custom",
        description = "Your manual band tuning",
        bandRatios = listOf(0f, 0f, 0f, 0f, 0f),
        bassBoost = 0,
        virtualizer = 0
    );

    companion object {
        fun fromId(id: String?): ZpwEqPreset =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: CINEMA

        fun computeBandLevelsMb(
            preset: ZpwEqPreset,
            bandCount: Int,
            minMb: Int,
            maxMb: Int
        ): List<Int> {
            val safeCount = bandCount.coerceAtLeast(1)
            val safeMax = maxMb.coerceAtLeast(minMb)
            return List(safeCount) { idx ->
                val ratioIndex = if (safeCount == 1) 0 else {
                    ((idx.toFloat() / (safeCount - 1)) * (preset.bandRatios.size - 1)).toInt()
                        .coerceIn(0, preset.bandRatios.lastIndex)
                }
                val ratio = preset.bandRatios[ratioIndex]
                val targetMb = if (ratio >= 0f) {
                    (ratio * safeMax).toInt()
                } else {
                    (ratio * -minMb).toInt()
                }
                targetMb.coerceIn(minMb, safeMax)
            }
        }

        fun formatFrequencyHz(milliHz: Int): String {
            val hz = milliHz / 1000
            return if (hz >= 1000) {
                val khz = hz / 1000f
                if (khz == khz.toInt().toFloat()) "${khz.toInt()} kHz"
                else String.format(Locale.US, "%.1f kHz", khz)
            } else {
                "$hz Hz"
            }
        }

        fun formatGainDb(milliBel: Int): String {
            val db = milliBel / 100f
            val sign = if (db > 0.05f) "+" else ""
            return String.format(Locale.US, "%s%.1f dB", sign, db)
        }
    }
}

data class ZpwEqBandUi(
    val index: Int,
    val labelHz: String,
    val levelMb: Int,
    val minMb: Int,
    val maxMb: Int
)

data class ZpwEqualizerUiState(
    val enabled: Boolean = false,
    val preset: ZpwEqPreset = ZpwEqPreset.CINEMA,
    val bands: List<ZpwEqBandUi> = defaultBands(),
    val bassBoostStrength: Int = ZpwEqPreset.CINEMA.bassBoost,
    val virtualizerStrength: Int = ZpwEqPreset.CINEMA.virtualizer,
    val isHardwareSupported: Boolean = false,
    val statusLabel: String = "Ready · Tap ON to tune movie audio"
) {
    companion object {
        private val defaultFreqs = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")
        fun defaultBands(): List<ZpwEqBandUi> {
            val levels = ZpwEqPreset.computeBandLevelsMb(ZpwEqPreset.CINEMA, 5, -1500, 1500)
            return defaultFreqs.mapIndexed { i, label ->
                ZpwEqBandUi(index = i, labelHz = label, levelMb = levels[i], minMb = -1500, maxMb = 1500)
            }
        }
    }
}

/**
 * Hardware-backed Android AudioEffect Equalizer, BassBoost & Virtualizer attached
 * to Media3 ExoPlayer's audio session ID, with graceful fallback and saved preferences.
 */
class ZpwAudioEqualizerEngine(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(EQ_PREFS, Context.MODE_PRIVATE)

    private var attachedSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<ZpwEqualizerUiState> = _state.asStateFlow()

    private fun loadInitialState(): ZpwEqualizerUiState {
        val enabled = prefs.getBoolean("enabled", false)
        val preset = ZpwEqPreset.fromId(prefs.getString("preset", ZpwEqPreset.CINEMA.id))
        val bass = prefs.getInt("bass", preset.bassBoost).coerceIn(0, 1000)
        val virt = prefs.getInt("virt", preset.virtualizer).coerceIn(0, 1000)
        val savedBandsRaw = prefs.getString("bands", null)
        val default = ZpwEqualizerUiState.defaultBands()
        val parsedLevels = savedBandsRaw?.split(",")?.mapNotNull { it.toIntOrNull() }
        val bands = if (parsedLevels != null && parsedLevels.size == default.size) {
            default.mapIndexed { i, b -> b.copy(levelMb = parsedLevels[i].coerceIn(b.minMb, b.maxMb)) }
        } else {
            val presetLevels = ZpwEqPreset.computeBandLevelsMb(preset, default.size, -1500, 1500)
            default.mapIndexed { i, b -> b.copy(levelMb = presetLevels[i]) }
        }
        return ZpwEqualizerUiState(
            enabled = enabled,
            preset = preset,
            bands = bands,
            bassBoostStrength = bass,
            virtualizerStrength = virt,
            isHardwareSupported = false,
            statusLabel = if (enabled) "Saved profile ready (${preset.label})" else "Equalizer Off · Flat playback"
        )
    }

    private fun persistState(s: ZpwEqualizerUiState) {
        prefs.edit()
            .putBoolean("enabled", s.enabled)
            .putString("preset", s.preset.id)
            .putInt("bass", s.bassBoostStrength)
            .putInt("virt", s.virtualizerStrength)
            .putString("bands", s.bands.joinToString(",") { it.levelMb.toString() })
            .apply()
    }

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return
        releaseEffects()
        attachedSessionId = audioSessionId

        var hwOk = false
        try {
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq
            val bandCount = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()

            val current = _state.value
            val levelsToApply = if (current.bands.size == bandCount) {
                current.bands.map { it.levelMb.coerceIn(minMb, maxMb) }
            } else {
                ZpwEqPreset.computeBandLevelsMb(current.preset, bandCount, minMb, maxMb)
            }

            val updatedBands = List(bandCount) { idx ->
                val centerFreq = runCatching { eq.getCenterFreq(idx.toShort()) }.getOrDefault(1000_000)
                val level = levelsToApply[idx]
                runCatching { eq.setBandLevel(idx.toShort(), level.toShort()) }
                ZpwEqBandUi(
                    index = idx,
                    labelHz = ZpwEqPreset.formatFrequencyHz(centerFreq),
                    levelMb = level,
                    minMb = minMb,
                    maxMb = maxMb
                )
            }
            eq.enabled = current.enabled
            hwOk = true

            bassBoost = runCatching {
                BassBoost(0, audioSessionId).apply {
                    setStrength(current.bassBoostStrength.coerceIn(0, 1000).toShort())
                    enabled = current.enabled
                }
            }.getOrNull()

            virtualizer = runCatching {
                Virtualizer(0, audioSessionId).apply {
                    setStrength(current.virtualizerStrength.coerceIn(0, 1000).toShort())
                    enabled = current.enabled
                }
            }.getOrNull()

            _state.update {
                it.copy(
                    bands = updatedBands,
                    isHardwareSupported = true,
                    statusLabel = if (it.enabled) "Live Movie DSP Active (${it.preset.label})" else "Hardware DSP Ready · Off"
                )
            }
        } catch (e: Exception) {
            Log.w(EQ_TAG, "Hardware Equalizer unavailable for session $audioSessionId: ${e.message}")
            _state.update {
                it.copy(
                    isHardwareSupported = hwOk,
                    statusLabel = "Profile saved · Device DSP unavailable"
                )
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled }
        runCatching { virtualizer?.enabled = enabled }
        _state.update { current ->
            val updated = current.copy(
                enabled = enabled,
                statusLabel = when {
                    !enabled -> if (current.isHardwareSupported) "Hardware DSP Ready · Off" else "Equalizer Off"
                    current.isHardwareSupported -> "Live Movie DSP Active (${current.preset.label})"
                    else -> "Profile saved · Device DSP unavailable"
                }
            )
            persistState(updated)
            updated
        }
    }

    fun selectPreset(preset: ZpwEqPreset) {
        _state.update { current ->
            val sampleMin = current.bands.firstOrNull()?.minMb ?: -1500
            val sampleMax = current.bands.firstOrNull()?.maxMb ?: 1500
            val levels = ZpwEqPreset.computeBandLevelsMb(preset, current.bands.size, sampleMin, sampleMax)
            val updatedBands = current.bands.mapIndexed { idx, band ->
                val lvl = levels[idx]
                runCatching { equalizer?.setBandLevel(band.index.toShort(), lvl.toShort()) }
                band.copy(levelMb = lvl)
            }
            val newBass = if (preset == ZpwEqPreset.CUSTOM) current.bassBoostStrength else preset.bassBoost
            val newVirt = if (preset == ZpwEqPreset.CUSTOM) current.virtualizerStrength else preset.virtualizer
            runCatching { bassBoost?.setStrength(newBass.toShort()) }
            runCatching { virtualizer?.setStrength(newVirt.toShort()) }
            runCatching { equalizer?.enabled = true }
            runCatching { bassBoost?.enabled = true }
            runCatching { virtualizer?.enabled = true }

            val updated = current.copy(
                enabled = true,
                preset = preset,
                bands = updatedBands,
                bassBoostStrength = newBass,
                virtualizerStrength = newVirt,
                statusLabel = if (current.isHardwareSupported) "Live Movie DSP Active (${preset.label})" else "Saved ${preset.label} profile"
            )
            persistState(updated)
            updated
        }
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        _state.update { current ->
            val updatedBands = current.bands.map { band ->
                if (band.index == bandIndex) {
                    val clamped = levelMb.coerceIn(band.minMb, band.maxMb)
                    runCatching { equalizer?.setBandLevel(band.index.toShort(), clamped.toShort()) }
                    band.copy(levelMb = clamped)
                } else {
                    band
                }
            }
            runCatching { equalizer?.enabled = true }
            val updated = current.copy(
                enabled = true,
                preset = ZpwEqPreset.CUSTOM,
                bands = updatedBands,
                statusLabel = if (current.isHardwareSupported) "Live Movie DSP Active (Custom)" else "Saved Custom profile"
            )
            persistState(updated)
            updated
        }
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching { bassBoost?.setStrength(clamped.toShort()) }
        runCatching { bassBoost?.enabled = true }
        _state.update { current ->
            val updated = current.copy(
                enabled = true,
                bassBoostStrength = clamped,
                preset = ZpwEqPreset.CUSTOM
            )
            persistState(updated)
            updated
        }
    }

    fun setVirtualizer(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching { virtualizer?.setStrength(clamped.toShort()) }
        runCatching { virtualizer?.enabled = true }
        _state.update { current ->
            val updated = current.copy(
                enabled = true,
                virtualizerStrength = clamped,
                preset = ZpwEqPreset.CUSTOM
            )
            persistState(updated)
            updated
        }
    }

    fun resetToFlat() {
        selectPreset(ZpwEqPreset.FLAT)
    }

    private fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        attachedSessionId = 0
    }

    fun release() {
        releaseEffects()
    }
}
