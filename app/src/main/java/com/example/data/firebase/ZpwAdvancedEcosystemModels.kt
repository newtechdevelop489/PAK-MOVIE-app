package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class PlatformEventType(val id: String, val label: String) {
    PREMIERE("premiere", "Movie Premiere"),
    WATCH_PARTY("watch_party", "Watch Party"),
    LIVE_STREAM("live_stream", "Live Stream (HLS)"),
    ANNOUNCEMENT("announcement", "Community Event");

    companion object {
        fun fromId(id: String?): PlatformEventType =
            entries.firstOrNull { it.id == id } ?: PREMIERE
    }
}

@Keep
@IgnoreExtraProperties
data class PlatformEventDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val eventType: String = PlatformEventType.PREMIERE.id,
    val startAtMs: Long = 0L,
    val endAtMs: Long = 0L,
    val relatedMovieId: String = "",
    val streamUrl: String = "",
    val hostName: String = "ZindaPakWatch Official",
    val status: String = "scheduled", // scheduled, live, ended, cancelled
    val reminderCount: Long = 0L,
    val createdBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedType: PlatformEventType get() = PlatformEventType.fromId(eventType)
    val hasPlayableHttpsStream: Boolean get() = streamUrl.trim().startsWith("https://")

    fun countdownLabel(nowMs: Long): String {
        val diff = startAtMs - nowMs
        return when {
            status.equals("cancelled", ignoreCase = true) -> "Cancelled"
            status.equals("ended", ignoreCase = true) -> "Ended"
            endAtMs in 1..nowMs -> "Ended"
            diff <= 0L && hasPlayableHttpsStream -> "LIVE NOW"
            diff <= 0L -> "Started"
            else -> {
                val totalSec = diff / 1000L
                val days = totalSec / 86_400L
                val hours = (totalSec % 86_400L) / 3_600L
                val mins = (totalSec % 3_600L) / 60L
                val secs = totalSec % 60L
                when {
                    days > 0L -> "${days}d ${hours}h left"
                    hours > 0L -> "${hours}h ${mins}m left"
                    else -> "${mins}m ${secs}s left"
                }
            }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class EventReminderDoc(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val userId: String = "",
    val eventTitle: String = "",
    val startAtMs: Long = 0L,
    val createdAt: Timestamp? = null
)

enum class SoundLicenseType(val id: String, val label: String, val reusableByOthers: Boolean) {
    ORIGINAL_ONLY("original_only", "Original Audio (Creator Only)", false),
    REUSABLE_PERMITTED("reusable_permitted", "Permitted for Reuse", true),
    LICENSED_VERIFIED("licensed_verified", "Verified Licensed Track", true);

    companion object {
        fun fromId(id: String?): SoundLicenseType =
            entries.firstOrNull { it.id == id } ?: ORIGINAL_ONLY
    }
}

@Keep
@IgnoreExtraProperties
data class ShortsSoundDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val creatorUid: String = "",
    val creatorName: String = "",
    val audioUrl: String = "",
    val durationLabel: String = "0:30",
    val category: String = "Original",
    val licenseType: String = SoundLicenseType.ORIGINAL_ONLY.id,
    val allowReuse: Boolean = false,
    val attributionNote: String = "",
    val usageCount: Long = 0L,
    val isActive: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedLicense: SoundLicenseType get() = SoundLicenseType.fromId(licenseType)
    val canReuseInShort: Boolean get() = allowReuse && parsedLicense.reusableByOthers && isActive
}

enum class GroupPrivacyMode(val id: String, val label: String) {
    PUBLIC_INVITE("public_invite", "Public Invitation"),
    FRIENDS_ONLY("friends_only", "Friends Only"),
    INVITE_ONLY("invite_only", "Invite Only");

    companion object {
        fun fromId(id: String?): GroupPrivacyMode =
            entries.firstOrNull { it.id == id } ?: FRIENDS_ONLY
    }
}

@Keep
@IgnoreExtraProperties
data class GroupRoomDoc(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val privacy: String = GroupPrivacyMode.FRIENDS_ONLY.id,
    val ownerUid: String = "",
    val ownerName: String = "",
    val memberUids: List<String> = emptyList(),
    val moderatorUids: List<String> = emptyList(),
    val lastMessagePreview: String = "",
    val lastSenderName: String = "",
    val isMutedByDefault: Boolean = false,
    val isActive: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedPrivacy: GroupPrivacyMode get() = GroupPrivacyMode.fromId(privacy)
}

@Keep
@IgnoreExtraProperties
data class GroupMessageDoc(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val replyToId: String = "",
    val sharedLink: String = "",
    val pinned: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    val createdAt: Timestamp? = null
)

data class TrendingHashtagItem(
    val tag: String,
    val shortCount: Int,
    val uniqueAuthors: Int,
    val totalLikes: Long,
    val score: Long
)

data class CreatorAchievementItem(
    val id: String,
    val title: String,
    val description: String,
    val currentValue: Long,
    val targetValue: Long,
    val unlocked: Boolean
)
