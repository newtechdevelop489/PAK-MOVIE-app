package com.example.data.model

enum class ContentCategory(val apiValue: String) {
    Movie("movie"),
    Series("series"),
    Episode("episode"),
    Documentary("documentary"),
    Short("short")
}

enum class RightsOwnershipType(val apiValue: String) {
    OriginalZpw("original_zpw"),
    LicensedExclusive("licensed_exclusive"),
    LicensedNonExclusive("licensed_non_exclusive"),
    PublicDomainCleared("public_domain_cleared")
}

data class ContentRightsMetadata(
    val ownershipType: RightsOwnershipType = RightsOwnershipType.OriginalZpw,
    val rightsHolder: String = "",
    val licenseReference: String? = null,
    val distributionTerritory: String = "WORLDWIDE",
    val rightsVerified: Boolean = false
) {
    fun isValidForUpload(): Boolean =
        rightsVerified && rightsHolder.trim().isNotEmpty() && distributionTerritory.trim().isNotEmpty()
}

enum class VideoProcessingState(val apiValue: String) {
    PendingUpload("pending_upload"),
    Uploading("uploading"),
    Queued("queued"),
    Encoding("encoding"),
    Ready("ready"),
    Error("error"),
    Archived("archived");

    companion object {
        fun fromApi(raw: String?): VideoProcessingState =
            entries.firstOrNull { it.apiValue.equals(raw, ignoreCase = true) } ?: Queued
    }
}

data class VideoUploadRequest(
    val contentId: String,
    val seasonId: String? = null,
    val episodeId: String? = null,
    val assetCategory: ContentCategory,
    val filename: String,
    val maxDurationSeconds: Int = 14400,
    val rights: ContentRightsMetadata
)

data class VideoUploadTicket(
    val videoAssetId: String,
    val cloudflareUid: String,
    val uploadUrl: String,
    val expiresAt: String
)

data class SubtitleTrackDto(
    val id: String,
    val languageCode: String,
    val label: String,
    val vttUrl: String,
    val isDefault: Boolean
)

data class AudioTrackDto(
    val id: String,
    val languageCode: String,
    val label: String,
    val codec: String,
    val channels: Int,
    val isDefault: Boolean
)

data class ResumeSessionDto(
    val positionSeconds: Double,
    val progressRatio: Float,
    val selectedSubtitleLang: String? = null,
    val selectedAudioLang: String? = null
)

data class ViewingProfileDto(
    val id: String,
    val profileName: String,
    val isKids: Boolean = false,
    val maxAgeRating: String = "TV-MA"
)

data class SkipSegmentsDto(
    val introStartSeconds: Double? = null,
    val introEndSeconds: Double? = null,
    val creditsStartSeconds: Double? = null
)

data class SeriesEpisodeDto(
    val id: String,
    val seasonId: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val durationSeconds: Double,
    val videoAssetId: String,
    val skipSegments: SkipSegmentsDto? = null
)

data class PlaybackAuthorizationDto(
    val videoAssetId: String,
    val hlsManifestUrl: String,
    val playbackTokenExpiresInSeconds: Int?,
    val thumbnailUrl: String?,
    val durationSeconds: Double,
    val ageRating: String = "PG-13",
    val skipSegments: SkipSegmentsDto? = null,
    val subtitles: List<SubtitleTrackDto>,
    val audioTracks: List<AudioTrackDto>,
    val resumeSession: ResumeSessionDto?,
    val seriesEpisodes: List<SeriesEpisodeDto> = emptyList()
)

data class PlaybackProgressSyncDto(
    val videoAssetId: String,
    val contentId: String,
    val viewingProfileId: String? = null,
    val episodeId: String? = null,
    val positionSeconds: Double,
    val durationSeconds: Double,
    val selectedSubtitleLang: String? = null,
    val selectedAudioLang: String? = null,
    val devicePlatform: String = "android"
)

data class AuthSessionDto(
    val userId: String,
    val email: String,
    val accessToken: String,
    val role: String = "viewer",
    val activeProfile: ViewingProfileDto? = null
)

data class BackendConnectivityReport(
    val environment: String,
    val supabaseConfigured: Boolean,
    val supabaseReachable: Boolean,
    val missingClientKeys: List<String>,
    val statusDetail: String
)

sealed class BackendResult<out T> {
    data class Success<T>(val data: T) : BackendResult<T>()
    data class NotConfigured(val missingKeys: List<String>, val detail: String) : BackendResult<Nothing>()
    data class Failure(val code: Int, val message: String) : BackendResult<Nothing>()
}
