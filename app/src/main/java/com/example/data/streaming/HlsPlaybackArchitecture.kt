package com.example.data.streaming

import com.example.data.model.AudioTrackDto
import com.example.data.model.PlaybackAuthorizationDto
import com.example.data.model.SubtitleTrackDto

/**
 * Step 1 Streaming Architecture Preparation:
 * Defines adaptive HLS playback contracts, ABR quality presets, subtitle/audio binding,
 * orientation handling, and progress synchronization thresholds for Step 2 player implementation.
 */
enum class HlsEngineStrategy {
    NativeAndroidMedia3Hls,
    NativeAppleAvPlayerHls,
    WebHlsJsAdaptiveBitrate
}

enum class AbrResolutionPreset(val label: String, val maxHeightPx: Int) {
    Auto("Auto", Int.MAX_VALUE),
    Uhd4K("2160p", 2160),
    FullHd("1080p", 1080),
    Hd("720p", 720),
    Sd("480p", 480),
    DataSaver("360p", 360)
}

enum class PlaybackOrientationMode {
    PortraitInline,
    LandscapeFullscreen
}

data class PreparedHlsStream(
    val videoAssetId: String,
    val manifestUrl: String,
    val engineStrategy: HlsEngineStrategy,
    val isSignedTokenStream: Boolean,
    val resumePositionSeconds: Double,
    val subtitles: List<SubtitleTrackDto>,
    val audioTracks: List<AudioTrackDto>,
    val supportedQualities: List<AbrResolutionPreset> = AbrResolutionPreset.entries,
    val defaultOrientationMode: PlaybackOrientationMode = PlaybackOrientationMode.LandscapeFullscreen
)

object HlsPlaybackPreparation {
    const val PROGRESS_SYNC_INTERVAL_MS: Long = 10_000L
    const val COMPLETION_THRESHOLD_RATIO: Float = 0.92f

    fun prepareStream(
        authorization: PlaybackAuthorizationDto,
        engineStrategy: HlsEngineStrategy = HlsEngineStrategy.NativeAndroidMedia3Hls
    ): Result<PreparedHlsStream> {
        val cleanUrl = authorization.hlsManifestUrl.trim()
        if (!cleanUrl.startsWith("https://") || !cleanUrl.contains(".m3u8")) {
            return Result.failure(
                IllegalArgumentException("Authorized stream must provide a valid HTTPS HLS (.m3u8) manifest URL.")
            )
        }

        return Result.success(
            PreparedHlsStream(
                videoAssetId = authorization.videoAssetId,
                manifestUrl = cleanUrl,
                engineStrategy = engineStrategy,
                isSignedTokenStream = authorization.playbackTokenExpiresInSeconds != null,
                resumePositionSeconds = (authorization.resumeSession?.positionSeconds ?: 0.0).coerceAtLeast(0.0),
                subtitles = authorization.subtitles,
                audioTracks = authorization.audioTracks
            )
        )
    }
}
