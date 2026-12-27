package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class MessagingPrivacy(val id: String, val label: String) {
    FRIENDS_ONLY("friends_only", "Friends Only"),
    FRIENDS_AND_FOLLOWING("friends_and_following", "Friends & Following"),
    APPROVED_ONLY("approved_only", "Approved Users Only");

    companion object {
        fun fromId(id: String?): MessagingPrivacy =
            entries.firstOrNull { it.id == id } ?: FRIENDS_AND_FOLLOWING
    }
}

@Keep
@IgnoreExtraProperties
data class UsernameClaimDoc(
    @DocumentId val id: String = "",
    val username: String = "",
    val userId: String = "",
    val claimedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendRequestDoc(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val toUid: String = "",
    val toName: String = "",
    val status: String = "pending", // pending, accepted, rejected, cancelled
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendshipDoc(
    @DocumentId val id: String = "",
    val participants: List<String> = emptyList(),
    val userAName: String = "",
    val userBName: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowDoc(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val followerName: String = "",
    val targetUid: String = "",
    val targetName: String = "",
    val status: String = "approved", // pending (for private accounts), approved
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserBlockDoc(
    @DocumentId val id: String = "",
    val blockerUid: String = "",
    val blockedUid: String = "",
    val blockedName: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationDoc(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val lastMessagePreview: String = "",
    val lastSenderUid: String = "",
    val unreadCountByUid: Map<String, Long> = emptyMap(),
    val updatedAt: Timestamp? = null,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessageDoc(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val deliveryStatus: String = "sent", // sent, delivered, read
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotificationDoc(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val type: String = "announcement", // friend_request, friend_accepted, new_follower, comment, reply, like, message, new_movie, announcement, security
    val title: String = "",
    val body: String = "",
    val actorUid: String = "",
    val targetId: String = "",
    val isRead: Boolean = false,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContentReportDoc(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val targetType: String = "short", // short, comment, user, message, movie
    val targetId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "open", // open, reviewed, actioned, dismissed
    val reviewedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationActionDoc(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val action: String = "",
    val note: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MovieUploadJobDoc(
    @DocumentId val id: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val sourceUriLabel: String = "",
    val hlsManifestUrl: String = "",
    val title: String = "",
    val genre: String = "",
    val language: String = "",
    val durationLabel: String = "",
    val synopsisDraft: String = "",
    val aiMetadataGenerated: Boolean = false,
    val missingMetadataNotes: String = "",
    val stage: String = "queued", // queued, validating, analyzing_ai, processing_hls, ready, auto_published, paused, failed, cancelled
    val progressPercent: Int = 0,
    val autoPublishEnabled: Boolean = true,
    val publishedMovieId: String = "",
    val errorMessage: String = "",
    val uploadedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShortCommentReplyDoc(
    @DocumentId val id: String = "",
    val shortId: String = "",
    val commentId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedShortDoc(
    @DocumentId val id: String = "",
    val shortId: String = "",
    val userId: String = "",
    val title: String = "",
    val authorName: String = "",
    val savedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudioPolicyDoc(
    @DocumentId val id: String = "studioPolicy",
    val autoPublishEnabled: Boolean = true,
    val maxSingleFileGb: Int = 50,
    val keepOriginalFile: Boolean = true,
    val requireMetadataCheck: Boolean = true,
    val requirePlaybackValidation: Boolean = true,
    val updatedBy: String = "",
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicUserProfileSummary(
    val userId: String,
    val username: String,
    val displayName: String,
    val bio: String,
    val isPrivate: Boolean,
    val messagingPrivacy: String,
    val followersCount: Long,
    val followingCount: Long
)
