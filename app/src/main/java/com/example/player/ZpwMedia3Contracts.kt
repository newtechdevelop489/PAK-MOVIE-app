package com.example.player

import com.example.data.model.PlaybackAuthorizationDto
import com.example.data.model.PlaybackProgressSyncDto
import com.example.data.model.SeriesEpisodeDto
import com.example.data.model.SkipSegmentsDto

enum class SubtitleSizePreset(val label: String, val fraction: Float) {
    Small("Small", 0.042f),
    Standard("Standard", 0.0533f),
    Large("Large", 0.068f),
    ExtraLarge("Extra Large", 0.082f)
}

enum class SubtitleBackgroundPreset(val label: String) {
    Transparent("Transparent"),
    SoftScrim("Soft Scrim"),
    BlackBox("Black Box")
}

data class SubtitleAppearanceSettings(
    val sizePreset: SubtitleSizePreset = SubtitleSizePreset.Standard,
    val backgroundPreset: SubtitleBackgroundPreset = SubtitleBackgroundPreset.SoftScrim
)

data class PlayerRenditionOption(
    val isAuto: Boolean,
    val label: String,
    val heightPx: Int? = null,
    val bitrateBps: Int? = null,
    val isMaxHd: Boolean = false
)

data class PlayerTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val languageCode: String,
    val label: String,
    val isSelected: Boolean
)

data class PlayerPlaybackUiState(
    val videoAssetId: String? = null,
    val contentId: String? = null,
    val episodeId: String? = null,
    val viewingProfileId: String? = null,
    val isLoadingAuthorization: Boolean = false,
    val authorizationError: String? = null,
    val isUnlinkedStream: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackError: String? = null,
    val positionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val availableQualities: List<PlayerRenditionOption> = listOf(PlayerRenditionOption(isAuto = true, label = "Auto")),
    val selectedQualityHeightPx: Int? = null,
    val isMaxHdModeSelected: Boolean = false,
    val maxHdReport: MaxHdCapabilityReport? = null,
    val activeServerLabel: String = "ZPW Edge 01 · Mux Global",
    val availableAudioTracks: List<PlayerTrackOption> = emptyList(),
    val availableSubtitleTracks: List<PlayerTrackOption> = emptyList(),
    val subtitleAppearance: SubtitleAppearanceSettings = SubtitleAppearanceSettings(),
    val subtitleDelayMs: Long = 0L,
    val isEnded: Boolean = false,
    val skipSegments: SkipSegmentsDto? = null,
    val seriesEpisodes: List<SeriesEpisodeDto> = emptyList(),
    val activeAuthorization: PlaybackAuthorizationDto? = null
) {
    val positionSeconds: Double
        get() = positionMs / 1000.0

    val durationSeconds: Double
        get() = durationMs / 1000.0

    val showSkipIntro: Boolean
        get() {
            val start = skipSegments?.introStartSeconds ?: return false
            val end = skipSegments.introEndSeconds ?: return false
            val sec = positionSeconds
            return sec in start..end
        }

    val showSkipCredits: Boolean
        get() {
            val start = skipSegments?.creditsStartSeconds ?: return false
            return positionSeconds >= start && durationMs > 0L
        }
}

/**
 * Throttles and deduplicates Supabase playback progress synchronization writes
 * across periodic intervals, pause transitions, and playback exit.
 */
class ProgressSyncCoordinator(
    private val minPeriodicIntervalMs: Long = 12_000L,
    private val minPositionDeltaSeconds: Double = 5.0
) {
    private var lastSyncedAtMs: Long = 0L
    private var lastSyncedPositionSeconds: Double = -1.0
    private var lastSyncedAssetId: String? = null

    fun shouldSync(
        videoAssetId: String,
        positionSeconds: Double,
        nowMs: Long,
        forceImmediate: Boolean
    ): Boolean {
        if (videoAssetId.isBlank() || positionSeconds < 0.0) return false
        if (lastSyncedAssetId != videoAssetId) return true
        val delta = kotlin.math.abs(positionSeconds - lastSyncedPositionSeconds)
        if (forceImmediate) {
            return delta >= 1.0
        }
        return (nowMs - lastSyncedAtMs) >= minPeriodicIntervalMs && delta >= minPositionDeltaSeconds
    }

    fun markSynced(videoAssetId: String, positionSeconds: Double, nowMs: Long) {
        lastSyncedAssetId = videoAssetId
        lastSyncedAtMs = nowMs
        lastSyncedPositionSeconds = positionSeconds
    }

    fun buildPayload(
        state: PlayerPlaybackUiState,
        platform: String = "android"
    ): PlaybackProgressSyncDto? {
        val assetId = state.videoAssetId ?: return null
        val contentId = state.contentId ?: return null
        val selectedSub = state.availableSubtitleTracks.firstOrNull { it.isSelected }?.languageCode
        val selectedAudio = state.availableAudioTracks.firstOrNull { it.isSelected }?.languageCode
        return PlaybackProgressSyncDto(
            videoAssetId = assetId,
            contentId = contentId,
            viewingProfileId = state.viewingProfileId,
            episodeId = state.episodeId,
            positionSeconds = state.positionSeconds,
            durationSeconds = state.durationSeconds,
            selectedSubtitleLang = selectedSub,
            selectedAudioLang = selectedAudio,
            devicePlatform = platform
        )
    }
}
