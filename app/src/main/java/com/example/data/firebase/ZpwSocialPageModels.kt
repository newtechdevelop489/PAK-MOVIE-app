package com.example.data.firebase

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import java.net.URI

enum class SocialPlatform(
    val id: String,
    val displayName: String,
    val shortLabel: String
) {
    YOUTUBE("youtube", "YouTube", "YT"),
    INSTAGRAM("instagram", "Instagram", "IG"),
    TIKTOK("tiktok", "TikTok", "TT"),
    FACEBOOK("facebook", "Facebook", "FB"),
    X_TWITTER("x_twitter", "X / Twitter", "X"),
    THREADS("threads", "Threads", "TH"),
    TELEGRAM("telegram", "Telegram", "TG"),
    WHATSAPP("whatsapp", "WhatsApp", "WA"),
    SNAPCHAT("snapchat", "Snapchat", "SC"),
    DISCORD("discord", "Discord", "DC"),
    LINKEDIN("linkedin", "LinkedIn", "IN"),
    REDDIT("reddit", "Reddit", "RD"),
    PINTEREST("pinterest", "Pinterest", "PI"),
    BLUESKY("bluesky", "Bluesky", "BS"),
    MASTODON("mastodon", "Mastodon", "MD"),
    TWITCH("twitch", "Twitch", "TW"),
    KICK("kick", "Kick", "KK"),
    VIMEO("vimeo", "Vimeo", "VM"),
    DAILYMOTION("dailymotion", "Dailymotion", "DM"),
    RUMBLE("rumble", "Rumble", "RB"),
    SUBSTACK("substack", "Substack", "SS"),
    MEDIUM("medium", "Medium", "ME"),
    PATREON("patreon", "Patreon", "PT"),
    LETTERBOXD("letterboxd", "Letterboxd", "LB"),
    IMDB("imdb", "IMDb", "IM"),
    SPOTIFY("spotify", "Spotify", "SP"),
    SOUNDCLOUD("soundcloud", "SoundCloud", "SD"),
    TUMBLR("tumblr", "Tumblr", "TB"),
    VK("vk", "VK", "VK"),
    WECHAT("wechat", "WeChat", "WC"),
    LINE("line", "LINE", "LN"),
    QUORA("quora", "Quora", "QR"),
    CLUBHOUSE("clubhouse", "Clubhouse", "CH"),
    SIGNAL("signal", "Signal", "SG"),
    BEREAL("bereal", "BeReal", "BR"),
    LEMON8("lemon8", "Lemon8", "L8"),
    SNACKVIDEO("snackvideo", "SnackVideo", "SV"),
    LIKEE("likee", "Likee", "LK"),
    WEBSITE_RSS("website_rss", "Official Website", "WEB");

    companion object {
        fun fromId(id: String?): SocialPlatform =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: WEBSITE_RSS

        fun detectFromUrl(url: String): SocialPlatform {
            val host = runCatching { URI(url.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
            return when {
                host == "t.me" || host.endsWith(".t.me") || host.contains("telegram.me") || host.contains("telegram.org") -> TELEGRAM
                host.contains("whatsapp.com") || host == "wa.me" || host.endsWith(".wa.me") || host.contains("whatsapp.net") -> WHATSAPP
                host.contains("youtube.com") || host.contains("youtu.be") -> YOUTUBE
                host.contains("instagram.com") || host.contains("instagr.am") -> INSTAGRAM
                host.contains("tiktok.com") -> TIKTOK
                host.contains("facebook.com") || host.contains("fb.com") || host.contains("fb.watch") -> FACEBOOK
                host == "x.com" || host.endsWith(".x.com") || host.contains("twitter.com") -> X_TWITTER
                host.contains("threads.net") || host.contains("threads.com") -> THREADS
                host.contains("snapchat.com") || host == "snap.com" || host.endsWith(".snap.com") -> SNAPCHAT
                host.contains("discord.gg") || host.contains("discord.com") -> DISCORD
                host.contains("linkedin.com") || host.contains("lnkd.in") -> LINKEDIN
                host.contains("reddit.com") || host == "redd.it" -> REDDIT
                host.contains("pinterest.com") || host == "pin.it" -> PINTEREST
                host.contains("bsky.app") || host.contains("bsky.social") -> BLUESKY
                host.contains("mastodon.") || host.contains("mstdn.") || host.contains("fosstodon.org") -> MASTODON
                host.contains("twitch.tv") -> TWITCH
                host.contains("kick.com") -> KICK
                host.contains("vimeo.com") -> VIMEO
                host.contains("dailymotion.com") || host == "dai.ly" -> DAILYMOTION
                host.contains("rumble.com") -> RUMBLE
                host.contains("substack.com") -> SUBSTACK
                host.contains("medium.com") -> MEDIUM
                host.contains("patreon.com") -> PATREON
                host.contains("letterboxd.com") || host == "boxd.it" -> LETTERBOXD
                host.contains("imdb.com") -> IMDB
                host.contains("spotify.com") -> SPOTIFY
                host.contains("soundcloud.com") -> SOUNDCLOUD
                host.contains("tumblr.com") -> TUMBLR
                host == "vk.com" || host.endsWith(".vk.com") || host == "vk.cc" -> VK
                host.contains("weixin.qq.com") || host.contains("wechat.com") -> WECHAT
                host.contains("line.me") -> LINE
                host.contains("quora.com") -> QUORA
                host.contains("clubhouse.com") || host.contains("joinclubhouse.com") -> CLUBHOUSE
                host.contains("signal.group") || host.contains("signal.me") || host.contains("signal.org") -> SIGNAL
                host.contains("bere.al") || host.contains("bereal.com") -> BEREAL
                host.contains("lemon8-app.com") || host.contains("lemon8.com") -> LEMON8
                host.contains("snackvideo.com") || host == "sck.io" -> SNACKVIDEO
                host.contains("likee.video") || host.contains("likee.com") -> LIKEE
                else -> WEBSITE_RSS
            }
        }
    }
}

enum class SocialPublishTarget(
    val id: String,
    val displayName: String
) {
    COMMUNITY_FEED("community_feed", "Community Feed"),
    ANNOUNCEMENT("announcement", "Announcements"),
    BOTH("both", "Community & Alerts");

    companion object {
        fun fromId(id: String?): SocialPublishTarget =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: COMMUNITY_FEED
    }
}

enum class SocialPostStatus(
    val id: String,
    val displayName: String
) {
    DRAFT("draft", "Pending Approval"),
    PUBLISHED("published", "Published"),
    REJECTED("rejected", "Rejected");

    companion object {
        fun fromId(id: String?): SocialPostStatus =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: DRAFT
    }
}

object SocialUrlValidator {
    const val MAX_URL_LENGTH = 600
    val VALID_CADENCE_HOURS = listOf(12, 24, 48, 72)

    /**
     * Validates and normalizes an external social page link to a strict HTTPS URL.
     * Rejects empty strings, non-HTTPS schemes (http, javascript, file, data),
     * whitespace, missing/invalid hosts, or URLs longer than [MAX_URL_LENGTH].
     */
    fun normalizeAndValidateHttpsUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_URL_LENGTH) return null
        if (trimmed.any { it.isWhitespace() }) return null
        val lower = trimmed.lowercase()
        if (!lower.startsWith("https://")) return null

        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "https") return null
        val host = uri.host?.lowercase() ?: return null
        if (host.isBlank() || !host.contains('.') || host.startsWith('.') || host.endsWith('.')) return null
        if (uri.userInfo != null) return null
        return trimmed
    }

    fun isDueForAutoPublish(
        autoPublishEnabled: Boolean,
        lastPublishedAtMs: Long,
        cadenceHours: Int,
        nowMs: Long
    ): Boolean {
        if (!autoPublishEnabled) return false
        val safeCadenceHours = cadenceHours.coerceIn(1, 168)
        if (lastPublishedAtMs <= 0L) return true
        val elapsedMs = nowMs - lastPublishedAtMs
        return elapsedMs >= safeCadenceHours * 3_600_000L
    }
}

@IgnoreExtraProperties
data class SocialPageDoc(
    val id: String = "",
    val label: String = "",
    val handle: String = "",
    val platform: String = SocialPlatform.WEBSITE_RSS.id,
    val pageUrl: String = "",
    val description: String = "",
    val autoPublishEnabled: Boolean = false,
    val requireApprovalBeforePublish: Boolean = true,
    val cadenceHours: Int = 24,
    val publishTarget: String = SocialPublishTarget.BOTH.id,
    val lastPublishedAtMs: Long = 0L,
    val postsPublishedCount: Int = 0,
    val createdBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val platformEnum: SocialPlatform get() = SocialPlatform.fromId(platform)
    val targetEnum: SocialPublishTarget get() = SocialPublishTarget.fromId(publishTarget)

    fun isDueForAutoPublish(nowMs: Long): Boolean = SocialUrlValidator.isDueForAutoPublish(
        autoPublishEnabled = autoPublishEnabled,
        lastPublishedAtMs = lastPublishedAtMs,
        cadenceHours = cadenceHours,
        nowMs = nowMs
    )
}

@IgnoreExtraProperties
data class SocialAiPostDoc(
    val id: String = "",
    val pageId: String = "",
    val pageLabel: String = "",
    val platform: String = SocialPlatform.WEBSITE_RSS.id,
    val sourcePageUrl: String = "",
    val title: String = "",
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val callToAction: String = "",
    val relatedMovieTitle: String = "",
    val publishTarget: String = SocialPublishTarget.COMMUNITY_FEED.id,
    val status: String = SocialPostStatus.DRAFT.id,
    val aiGenerated: Boolean = true,
    val modelUsed: String = "",
    val createdBy: String = "",
    val publishedAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val platformEnum: SocialPlatform get() = SocialPlatform.fromId(platform)
    val statusEnum: SocialPostStatus get() = SocialPostStatus.fromId(status)
    val targetEnum: SocialPublishTarget get() = SocialPublishTarget.fromId(publishTarget)
}
