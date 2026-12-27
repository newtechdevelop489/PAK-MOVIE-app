package com.example.data.firebase

/**
 * Computes real trending hashtags (with anti-spam per-author capping) and real
 * non-monetary Creator Achievements directly from published Shorts & sounds.
 * Zero fake statistics or inflated metrics.
 */
object ZpwDiscoveryAndCreatorEngine {

    private val hashtagRegex = Regex("#([A-Za-z0-9_]{2,28})")
    private const val MAX_TAGS_PER_SHORT = 5
    private const val MAX_COUNTED_SHORTS_PER_AUTHOR_PER_TAG = 2

    fun computeTrendingHashtags(
        shorts: List<FirestoreShortDoc>,
        maxResults: Int = 20
    ): List<TrendingHashtagItem> {
        val tagAuthors = mutableMapOf<String, MutableSet<String>>()
        val tagAuthorShortCounts = mutableMapOf<String, MutableMap<String, Int>>()
        val tagShortCount = mutableMapOf<String, Int>()
        val tagLikes = mutableMapOf<String, Long>()

        for (short in shorts) {
            val authorKey = short.authorUid.ifBlank { short.authorName.ifBlank { "unknown" } }
            val rawTags = hashtagRegex.findAll("${short.title} ${short.caption}")
                .map { it.groupValues[1].lowercase() }
                .distinct()
                .take(MAX_TAGS_PER_SHORT)
                .toList()

            for (tag in rawTags) {
                val perAuthor = tagAuthorShortCounts.getOrPut(tag) { mutableMapOf() }
                val currentAuthorCount = perAuthor[authorKey] ?: 0
                if (currentAuthorCount >= MAX_COUNTED_SHORTS_PER_AUTHOR_PER_TAG) {
                    continue // anti-spam cap: prevents one account flooding a tag
                }
                perAuthor[authorKey] = currentAuthorCount + 1
                tagAuthors.getOrPut(tag) { mutableSetOf() }.add(authorKey)
                tagShortCount[tag] = (tagShortCount[tag] ?: 0) + 1
                tagLikes[tag] = (tagLikes[tag] ?: 0L) + short.likesCount.coerceAtLeast(0L)
            }
        }

        return tagShortCount.entries.map { (tag, count) ->
            val uniqueAuthors = tagAuthors[tag]?.size ?: 0
            val likes = tagLikes[tag] ?: 0L
            // Score rewards distinct creators over repeated single-author posts
            val score = (uniqueAuthors * 10L) + (count * 3L) + likes.coerceAtMost(500L)
            TrendingHashtagItem(
                tag = "#$tag",
                shortCount = count,
                uniqueAuthors = uniqueAuthors,
                totalLikes = likes,
                score = score
            )
        }.sortedWith(
            compareByDescending<TrendingHashtagItem> { it.score }
                .thenByDescending { it.uniqueAuthors }
                .thenBy { it.tag }
        ).take(maxResults)
    }

    fun computeCreatorAchievements(
        userUid: String,
        allShorts: List<FirestoreShortDoc>,
        allSounds: List<ShortsSoundDoc>,
        friendshipsCount: Int
    ): List<CreatorAchievementItem> {
        val myShorts = if (userUid.isBlank()) emptyList() else allShorts.filter { it.authorUid == userUid }
        val myShortsCount = myShorts.size.toLong()
        val myTotalLikes = myShorts.sumOf { it.likesCount.coerceAtLeast(0L) }
        val myTotalComments = myShorts.sumOf { it.commentsCount.coerceAtLeast(0L) }
        val mySoundsCount = if (userUid.isBlank()) 0L else allSounds.count { it.creatorUid == userUid }.toLong()
        val friendsLong = friendshipsCount.toLong().coerceAtLeast(0L)

        return listOf(
            CreatorAchievementItem(
                id = "first_short",
                title = "First Short Published",
                description = "Publish your first real Short on ZindaPakWatch.",
                currentValue = myShortsCount.coerceAtMost(1L),
                targetValue = 1L,
                unlocked = myShortsCount >= 1L
            ),
            CreatorAchievementItem(
                id = "active_creator_5",
                title = "Consistent Creator",
                description = "Publish 5 real Shorts to the community feed.",
                currentValue = myShortsCount.coerceAtMost(5L),
                targetValue = 5L,
                unlocked = myShortsCount >= 5L
            ),
            CreatorAchievementItem(
                id = "appreciated_10_likes",
                title = "Audience Spark",
                description = "Earn 10 genuine likes across your published Shorts.",
                currentValue = myTotalLikes.coerceAtMost(10L),
                targetValue = 10L,
                unlocked = myTotalLikes >= 10L
            ),
            CreatorAchievementItem(
                id = "conversation_starter",
                title = "Conversation Starter",
                description = "Receive 5 real comments on your Shorts.",
                currentValue = myTotalComments.coerceAtMost(5L),
                targetValue = 5L,
                unlocked = myTotalComments >= 5L
            ),
            CreatorAchievementItem(
                id = "sound_contributor",
                title = "Original Sound Creator",
                description = "Share 1 original or properly licensed sound in the library.",
                currentValue = mySoundsCount.coerceAtMost(1L),
                targetValue = 1L,
                unlocked = mySoundsCount >= 1L
            ),
            CreatorAchievementItem(
                id = "community_connector",
                title = "Community Connector",
                description = "Build 3 mutual friendships on ZindaPakWatch.",
                currentValue = friendsLong.coerceAtMost(3L),
                targetValue = 3L,
                unlocked = friendsLong >= 3L
            )
        )
    }
}
