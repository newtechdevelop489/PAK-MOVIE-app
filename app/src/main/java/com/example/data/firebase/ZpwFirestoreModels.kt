package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class AdminPolicyDoc(
    @DocumentId val id: String = "adminPolicy",
    val maxAdmins: Int = 1,
    val adminUids: List<String> = emptyList(),
    val storageProvider: String = "cloudflare_stream_r2_unlimited",
    val hlsRequireSignedTokens: Boolean = true,
    val hlsStreamEnabled: Boolean = true,
    val hlsDefaultStreamUrl: String = "",
    val serverStatus: String = "online",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val seatsUsed: Int get() = adminUids.size.coerceAtLeast(0)
    val seatsRemaining: Int get() = (maxAdmins - seatsUsed).coerceAtLeast(0)
    fun isAdmin(uid: String?, email: String? = null): Boolean {
        if (uid.isNullOrBlank() || uid !in adminUids) return false
        return email == null || isAllowedAdminEmail(email)
    }

    companion object {
        const val LOCKED_ADMIN_EMAIL = "ddgo4763@gmail.com"
        fun isAllowedAdminEmail(email: String?): Boolean =
            email?.trim()?.equals(LOCKED_ADMIN_EMAIL, ignoreCase = true) == true
    }
}

@Keep
@IgnoreExtraProperties
data class AdminSeatDoc(
    @DocumentId val id: String = "",
    val uid: String = "",
    val seatNumber: Int = 1,
    val displayName: String = "",
    val email: String = "",
    val adminRole: String = AdminRole.SUPER_ADMIN.id,
    val claimedAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

enum class AdminRole(
    val id: String,
    val displayName: String,
    val summary: String,
    val permissions: Set<String>
) {
    SUPER_ADMIN(
        id = "super_admin",
        displayName = "Super Administrator",
        summary = "Full platform control (locked to 1 verified Admin account).",
        permissions = setOf("movies", "users", "ai", "streaming", "security", "database", "notifications", "analytics", "settings", "roles")
    ),
    ADMINISTRATOR(
        id = "administrator",
        displayName = "Administrator",
        summary = "Manages movies, users, AI agents, streaming and notifications.",
        permissions = setOf("movies", "users", "ai", "streaming", "notifications", "analytics", "settings")
    ),
    MOVIE_MANAGER(
        id = "movie_manager",
        displayName = "Movie Manager",
        summary = "Adds, edits, publishes and organises movies and collections.",
        permissions = setOf("movies", "analytics")
    ),
    MODERATOR(
        id = "moderator",
        displayName = "Moderator",
        summary = "Moderates reviews, shorts, reports and flags metadata issues.",
        permissions = setOf("movies", "shorts", "reports", "users", "security")
    ),
    COMMUNITY_MANAGER(
        id = "community_manager",
        displayName = "Community Manager",
        summary = "Manages creators, Shorts feeds, community reports and notifications.",
        permissions = setOf("shorts", "creators", "community", "reports", "notifications", "analytics")
    ),
    ANALYTICS_VIEWER(
        id = "analytics_viewer",
        displayName = "Analytics Viewer",
        summary = "Read-only access to platform & streaming analytics.",
        permissions = setOf("analytics")
    ),
    TECHNICAL_SUPPORT(
        id = "technical_support",
        displayName = "Technical Support",
        summary = "Monitors streaming diagnostics, storage, database health & server uptime.",
        permissions = setOf("streaming", "database", "storage", "analytics")
    );

    companion object {
        fun fromId(id: String?): AdminRole = entries.firstOrNull { it.id == id } ?: SUPER_ADMIN
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccountDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val bio: String = "",
    val isPrivate: Boolean = false,
    val messagingPrivacy: String = "friends_and_following",
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val authProvider: String = "google",
    val role: String = "user",
    val accountStatus: String = "active",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreMovieDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val pillar: String = "Movies",
    val genre: String = "Drama",
    val releaseYear: String = "2026",
    val ageRating: String = "PG-13",
    val durationLabel: String = "2h 00m",
    val formatLabel: String = "4K HDR",
    val hlsManifestUrl: String = "",
    val videoAssetId: String = "",
    val cloudflareUid: String = "",
    val fileSizeLabel: String = "Unlimited Cloud",
    val featured: Boolean = false,
    val downloadable: Boolean = true,
    val isPublished: Boolean = true,
    val language: String = "",
    val country: String = "",
    val director: String = "",
    val cast: String = "",
    val trailerUrl: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val subtitlesLabel: String = "",
    val audioLanguagesLabel: String = "",
    val originalTitle: String = "",
    val archiveStatus: String = "active",
    val aiMetadataGenerated: Boolean = false,
    val createdBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformAnnouncementDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "announcement",
    val severity: String = "INFO",
    val targetAudience: String = "all",
    val createdBy: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreShortDoc(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val title: String = "",
    val caption: String = "",
    val genre: String = "Community",
    val durationLabel: String = "1m",
    val mediaUri: String = "",
    val cloudflareUid: String = "",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreShortCommentDoc(
    @DocumentId val id: String = "",
    val shortId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OfflineDownloadDoc(
    @DocumentId val id: String = "",
    val movieId: String = "",
    val userId: String = "",
    val title: String = "",
    val localFilePath: String = "",
    val hlsManifestUrl: String = "",
    val sizeBytes: Long = 0L,
    val qualityLabel: String = "1080p Offline",
    val downloadedAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLogDoc(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val action: String = "",
    val targetId: String = "",
    val summary: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchlistItemDoc(
    @DocumentId val id: String = "",
    val contentId: String = "",
    val userId: String = "",
    val title: String = "",
    val pillar: String = "Movies",
    val genre: String = "Drama",
    val formatLabel: String = "4K HDR",
    val hlsManifestUrl: String = "",
    val addedAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchProgressDoc(
    @DocumentId val id: String = "",
    val contentId: String = "",
    val userId: String = "",
    val videoAssetId: String = "",
    val positionSeconds: Double = 0.0,
    val durationSeconds: Double = 0.0,
    val progressRatio: Double = 0.0,
    val isCompleted: Boolean = false,
    val selectedAudioLang: String = "",
    val selectedSubtitleLang: String = "",
    val updatedAt: Timestamp? = null
)

data class ServerHealthPing(
    val online: Boolean,
    val latencyMs: Long,
    val hlsStreamEnabled: Boolean,
    val serverStatus: String
)

@Keep
@IgnoreExtraProperties
data class MovieReviewDoc(
    @DocumentId val id: String = "",
    val movieId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val rating: Int = 5,
    val comment: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MovieCollectionDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val movieIds: List<String> = emptyList(),
    val createdBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserMoviePreferencesDoc(
    @DocumentId val id: String = "settings",
    val userId: String = "",
    val favoriteGenres: List<String> = emptyList(),
    val preferredQualityMode: String = "Auto",
    val preferredAudioLanguage: String = "en",
    val newMovieNotifications: Boolean = true,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WatchHistoryDoc(
    @DocumentId val id: String = "",
    val contentId: String = "",
    val userId: String = "",
    val title: String = "",
    val genre: String = "Drama",
    val durationLabel: String = "2h 00m",
    val viewedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiAgentRunDoc(
    @DocumentId val id: String = "",
    val agentId: String = "",
    val actorUid: String = "",
    val modelUsed: String = "",
    val healthScoreLabel: String = "",
    val summary: String = "",
    val durationMs: Long = 0L,
    val findingsCount: Int = 0,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiApprovalDoc(
    @DocumentId val id: String = "",
    val agentId: String = "",
    val actionType: String = "",
    val targetId: String = "",
    val title: String = "",
    val rationale: String = "",
    val riskLevel: String = "MEDIUM",
    val status: String = "pending",
    val decidedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

sealed class ZpwFirestoreUiState<out T> {
    data object Loading : ZpwFirestoreUiState<Nothing>()
    data class Success<T>(val data: T) : ZpwFirestoreUiState<T>()
    data class Error(val message: String, val isPermissionDenied: Boolean = false) : ZpwFirestoreUiState<Nothing>()
}
