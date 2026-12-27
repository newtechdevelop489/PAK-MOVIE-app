package com.example.ui.state

import androidx.annotation.DrawableRes
import com.example.R
import com.example.data.config.BackendEnvironmentConfig
import com.example.data.model.AuthSessionDto
import com.example.data.model.BackendConnectivityReport

enum class ContentPillar(val displayName: String) {
    Movies("Movies"),
    Series("TV Series"),
    Documentaries("Documentaries"),
    Shorts("Shorts")
}

data class PlaceholderSlotSpec(
    val id: String,
    val slotTitle: String,
    val pillar: ContentPillar,
    val formatLabel: String,
    val description: String,
    @param:DrawableRes val artworkRes: Int,
    @param:DrawableRes val landscapeArtworkRes: Int = artworkRes,
    val releaseYear: String = "2026",
    val genre: String = "Drama",
    val ageRating: String = "PG-13",
    val regionLabel: String = "Global",
    val durationLabel: String = "2h 14m",
    val watchProgress: Float? = null,
    val continueSubtitle: String? = null,
    val videoAssetId: String? = null,
    val hlsManifestUrl: String = "",
    val cloudflareUid: String = "",
    val fileSizeLabel: String = "",
    val downloadable: Boolean = true,
    val isAdminUploaded: Boolean = false,
    val castList: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val directorOrCreator: String = ""
)

data class HomeCarouselSection(
    val id: String,
    val title: String,
    val items: List<PlaceholderSlotSpec>,
    val isContinueWatching: Boolean = false
)

object VerifiedFreeHlsStreams {
    const val TEARS_OF_STEEL = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8"
    const val BIG_BUCK_BUNNY = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
    const val SINTEL = "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8"
    const val APPLE_BIPBOP_FMP4 = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8"
    const val LIVE_CHANNEL = "https://demo.unified-streaming.com/k8s/live/stable/live.isml/.m3u8"
}

data class ZpwUiState(
    val selectedMovieFilter: String = "All",
    val selectedSeriesFilter: String = "All",
    val selectedDocFilter: String = "All",
    val selectedShortSlotIndex: Int = 0,
    val searchQuery: String = "",
    val selectedSearchPillar: ContentPillar? = null,
    val preferences: ZpwUserPreferences = ZpwUserPreferences(),
    val activePlayerSlot: PlaceholderSlotSpec? = null,
    val authInitialized: Boolean = false,
    val isSignedIn: Boolean = false,
    val currentUserUid: String = "",
    val currentUserName: String = "",
    val currentUserEmail: String = "",
    val authProvider: String = "",
    val linkedProviders: List<String> = emptyList(),
    val authConnectionStageLabel: String = "",
    val isAdmin: Boolean = false,
    val adminPolicy: com.example.data.firebase.AdminPolicyDoc = com.example.data.firebase.AdminPolicyDoc(),
    val adminSeats: List<com.example.data.firebase.AdminSeatDoc> = emptyList(),
    val firestoreMovies: List<com.example.data.firebase.FirestoreMovieDoc> = emptyList(),
    val communityShorts: List<com.example.data.firebase.FirestoreShortDoc> = emptyList(),
    val activeCommentShortId: String? = null,
    val activeShortComments: List<com.example.data.firebase.FirestoreShortCommentDoc> = emptyList(),
    val offlineDownloads: List<com.example.data.firebase.OfflineDownloadDoc> = emptyList(),
    val watchlistItems: List<com.example.data.firebase.WatchlistItemDoc> = emptyList(),
    val watchProgressMap: Map<String, com.example.data.firebase.WatchProgressDoc> = emptyMap(),
    val downloadingMovieIds: Set<String> = emptySet(),
    val downloadTasks: Map<String, com.example.data.streaming.DownloadTaskState> = emptyMap(),
    val localDownloadUsedBytes: Long = 0L,
    val deviceFreeStorageBytes: Long = 0L,
    val adminAuditLogs: List<com.example.data.firebase.AdminAuditLogDoc> = emptyList(),
    val movieReviewsMap: Map<String, List<com.example.data.firebase.MovieReviewDoc>> = emptyMap(),
    val movieCollections: List<com.example.data.firebase.MovieCollectionDoc> = emptyList(),
    val moviePreferences: com.example.data.firebase.UserMoviePreferencesDoc = com.example.data.firebase.UserMoviePreferencesDoc(),
    val watchHistory: List<com.example.data.firebase.WatchHistoryDoc> = emptyList(),
    val aiState: com.example.data.ai.AiControlCentreUiState = com.example.data.ai.AiControlCentreUiState(),
    val allUsers: List<com.example.data.firebase.UserAccountDoc> = emptyList(),
    val announcements: List<com.example.data.firebase.PlatformAnnouncementDoc> = emptyList(),
    val aiRunDocs: List<com.example.data.firebase.AiAgentRunDoc> = emptyList(),
    val studioPolicy: com.example.data.firebase.StudioPolicyDoc = com.example.data.firebase.StudioPolicyDoc(),
    val movieUploadJobs: List<com.example.data.firebase.MovieUploadJobDoc> = emptyList(),
    val friendRequests: List<com.example.data.firebase.FriendRequestDoc> = emptyList(),
    val friendships: List<com.example.data.firebase.FriendshipDoc> = emptyList(),
    val follows: List<com.example.data.firebase.FollowDoc> = emptyList(),
    val blockedUsers: List<com.example.data.firebase.UserBlockDoc> = emptyList(),
    val conversations: List<com.example.data.firebase.ConversationDoc> = emptyList(),
    val activeConversationId: String? = null,
    val activeMessages: List<com.example.data.firebase.MessageDoc> = emptyList(),
    val notifications: List<com.example.data.firebase.UserNotificationDoc> = emptyList(),
    val reports: List<com.example.data.firebase.ContentReportDoc> = emptyList(),
    val savedShorts: List<com.example.data.firebase.SavedShortDoc> = emptyList(),
    val socialPages: List<com.example.data.firebase.SocialPageDoc> = emptyList(),
    val socialAiPosts: List<com.example.data.firebase.SocialAiPostDoc> = emptyList(),
    val isSocialAiBusy: Boolean = false,
    val handoverPolicy: com.example.data.ai.AiHandoverPolicyDoc = com.example.data.ai.AiHandoverPolicyDoc(),
    val selectedReportPeriod: com.example.data.ai.OperationsReportPeriod = com.example.data.ai.OperationsReportPeriod.DAILY,
    val platformEvents: List<com.example.data.firebase.PlatformEventDoc> = emptyList(),
    val eventReminders: List<com.example.data.firebase.EventReminderDoc> = emptyList(),
    val shortsSounds: List<com.example.data.firebase.ShortsSoundDoc> = emptyList(),
    val favoriteSoundIds: Set<String> = emptySet(),
    val groupRooms: List<com.example.data.firebase.GroupRoomDoc> = emptyList(),
    val activeGroupRoomId: String? = null,
    val activeGroupMessages: List<com.example.data.firebase.GroupMessageDoc> = emptyList(),
    val userSearchResults: List<com.example.data.firebase.PublicUserProfileSummary> = emptyList(),
    val myUsername: String = "",
    val myBio: String = "",
    val myIsPrivate: Boolean = false,
    val myMessagingPrivacy: com.example.data.firebase.MessagingPrivacy = com.example.data.firebase.MessagingPrivacy.FRIENDS_AND_FOLLOWING,
    val availableStorageGb: Double = 0.0,
    val managedFiles: List<com.example.data.storage.ManagedFileDoc> = emptyList(),
    val storageQuotaPolicy: com.example.data.storage.StorageQuotaPolicyDoc = com.example.data.storage.StorageQuotaPolicyDoc(),
    val fileIntegrityReport: com.example.data.storage.FileIntegrityReport = com.example.data.storage.FileIntegrityReport(),
    val fileAnalytics: com.example.data.storage.FileStorageAnalytics = com.example.data.storage.FileStorageAnalytics(),
    val aiAgentTaskDocs: List<com.example.data.storage.AiAgentTaskDoc> = emptyList(),
    val fcmTokenRegistered: Boolean = false,
    val fcmTokenPreview: String = "",
    val fcmPermissionGranted: Boolean = false,
    val fcmStatusMessage: String = "Checking push notification status...",
    val isServerOnline: Boolean = true,
    val serverLatencyMs: Long? = null,
    val lastServerCheckLabel: String = "Server Online · Authorised HLS Active",
    val serverCluster: com.example.data.network.ServerClusterSummary = com.example.data.network.ZpwServerClusterManager.summary.value,
    val maxHdCapability: com.example.player.MaxHdCapabilityReport? = null,
    val authSession: AuthSessionDto? = null,
    val availableProfiles: List<com.example.data.model.ViewingProfileDto> = emptyList(),
    val activeViewingProfile: com.example.data.model.ViewingProfileDto? = null,
    val isAuthBusy: Boolean = false,
    val isAdminActionBusy: Boolean = false,
    val backendStatus: BackendConnectivityReport = BackendEnvironmentConfig().let { cfg ->
        BackendConnectivityReport(
            environment = cfg.environment,
            supabaseConfigured = cfg.isSupabaseConfigured,
            supabaseReachable = true,
            missingClientKeys = cfg.missingClientKeys,
            statusDetail = "Firebase Server ONLINE · Authorised HLS Stream ON"
        )
    },
    val statusNotice: String? = null
) {
    fun isInMyList(contentId: String): Boolean =
        watchlistItems.any { it.contentId == contentId || it.id == contentId }
}

object StepOnePlaceholderCatalog {
    val heroFeaturedSlot = PlaceholderSlotSpec(
        id = "hero_featured_01",
        slotTitle = "Horizon of Emerald Mist",
        pillar = ContentPillar.Movies,
        formatLabel = "4K HDR",
        description = "Two estranged siblings cross northern mountain valleys in search of a lost family archive before winter closes the passes.",
        artworkRes = R.drawable.img_poster_portrait,
        landscapeArtworkRes = R.drawable.img_hero_showcase,
        releaseYear = "2026",
        genre = "Drama",
        ageRating = "PG-13",
        regionLabel = "Pakistani",
        durationLabel = "2h 18m",
        videoAssetId = "zpw_hls_hero_01",
        hlsManifestUrl = VerifiedFreeHlsStreams.TEARS_OF_STEEL,
        directorOrCreator = "Bilal Ahmed",
        castList = listOf("Zoya Tariq", "Hamza Malik", "Sana Qureshi", "Tariq Mehmood"),
        tags = listOf("4K HDR", "Mountain Drama", "Pakistani Cinema", "Family", "Award Pick")
    )

    val movieSlots: List<PlaceholderSlotSpec> = listOf(
        PlaceholderSlotSpec(
            id = "movie_slot_01",
            slotTitle = "Lahore Dusk",
            pillar = ContentPillar.Movies,
            formatLabel = "4K",
            description = "An architectural restorer uncovers a forgotten civic blueprint hidden in old Lahore.",
            artworkRes = R.drawable.img_poster_portrait,
            landscapeArtworkRes = R.drawable.img_hero_showcase,
            releaseYear = "2026",
            genre = "Drama",
            ageRating = "PG-13",
            regionLabel = "Pakistani",
            durationLabel = "2h 06m",
            watchProgress = 0.64f,
            continueSubtitle = "44m remaining",
            videoAssetId = "zpw_hls_movie_01",
            hlsManifestUrl = VerifiedFreeHlsStreams.SINTEL,
            directorOrCreator = "Amina Raza",
            castList = listOf("Faisal Siddiqui", "Maham Noor", "Kamran Mirza", "Nadia Sheikh"),
            tags = listOf("Lahore", "Heritage", "4K", "Drama", "Critics Choice")
        ),
        PlaceholderSlotSpec(
            id = "movie_slot_02",
            slotTitle = "Obsidian Lens",
            pillar = ContentPillar.Movies,
            formatLabel = "HD",
            description = "A veteran cinematographer traces a missing 35mm reel inside a shuttered studio.",
            artworkRes = R.drawable.img_cinema_placeholder,
            landscapeArtworkRes = R.drawable.img_cinema_placeholder,
            releaseYear = "2025",
            genre = "Thriller",
            ageRating = "16+",
            regionLabel = "International",
            durationLabel = "1h 54m",
            videoAssetId = "zpw_hls_movie_02",
            hlsManifestUrl = VerifiedFreeHlsStreams.TEARS_OF_STEEL,
            directorOrCreator = "Omar Farooq",
            castList = listOf("Haris Javed", "Elena Vance", "Rehan Ali"),
            tags = listOf("Thriller", "Mystery", "Cinema Noir", "HD")
        ),
        PlaceholderSlotSpec(
            id = "movie_slot_03",
            slotTitle = "Canyon Echo",
            pillar = ContentPillar.Movies,
            formatLabel = "4K",
            description = "Surveyors along a remote river canyon race rising monsoon currents.",
            artworkRes = R.drawable.img_doc_placeholder,
            landscapeArtworkRes = R.drawable.img_doc_placeholder,
            releaseYear = "2025",
            genre = "Mystery",
            ageRating = "PG-13",
            regionLabel = "International",
            durationLabel = "2h 11m",
            videoAssetId = "zpw_hls_movie_03",
            hlsManifestUrl = VerifiedFreeHlsStreams.BIG_BUCK_BUNNY,
            directorOrCreator = "Salman Baig",
            castList = listOf("Danyal Shah", "Hira Abbasi", "Usman Iqbal"),
            tags = listOf("4K", "Survival", "Mystery", "Expedition")
        ),
        PlaceholderSlotSpec(
            id = "movie_slot_04",
            slotTitle = "Golden Archway",
            pillar = ContentPillar.Movies,
            formatLabel = "HD",
            description = "Restored heritage cinema chronicling music and resilience across three generations.",
            artworkRes = R.drawable.img_hero_showcase,
            landscapeArtworkRes = R.drawable.img_hero_showcase,
            releaseYear = "2024",
            genre = "Classic",
            ageRating = "PG",
            regionLabel = "Pakistani",
            durationLabel = "2h 28m",
            videoAssetId = "zpw_hls_movie_04",
            hlsManifestUrl = VerifiedFreeHlsStreams.APPLE_BIPBOP_FMP4,
            directorOrCreator = "Zafar Qadri",
            castList = listOf("Mehwish Hayat", "Arsalan Butt", "Shabnam Raza"),
            tags = listOf("Classic", "Restored", "Music", "Family", "Pakistani")
        ),
        PlaceholderSlotSpec(
            id = "movie_slot_05",
            slotTitle = "Velvet Frame",
            pillar = ContentPillar.Movies,
            formatLabel = "4K",
            description = "A late-night jazz pianist becomes entangled in a quiet city-wide disappearance.",
            artworkRes = R.drawable.img_poster_portrait,
            landscapeArtworkRes = R.drawable.img_cinema_placeholder,
            releaseYear = "2026",
            genre = "Noir",
            ageRating = "16+",
            regionLabel = "International",
            durationLabel = "1h 49m",
            videoAssetId = "zpw_hls_movie_05",
            hlsManifestUrl = VerifiedFreeHlsStreams.SINTEL,
            directorOrCreator = "Raza Gillani",
            castList = listOf("Adnan Malik", "Sofia Khan", "Victor Hale"),
            tags = listOf("Noir", "4K", "Jazz", "Late Night")
        )
    )

    val seriesSlots: List<PlaceholderSlotSpec> = listOf(
        PlaceholderSlotSpec(
            id = "series_slot_01",
            slotTitle = "Karachi Chronicles",
            pillar = ContentPillar.Series,
            formatLabel = "2 Seasons",
            description = "Interlocking stories of ambition, loyalty, and coastal nights in a bustling port city.",
            artworkRes = R.drawable.img_cinema_placeholder,
            landscapeArtworkRes = R.drawable.img_cinema_placeholder,
            releaseYear = "2026",
            genre = "Drama",
            ageRating = "TV-14",
            regionLabel = "Pakistani",
            durationLabel = "S1 · E4",
            watchProgress = 0.40f,
            continueSubtitle = "S1:E4 · 26m left",
            videoAssetId = "zpw_hls_series_01",
            hlsManifestUrl = VerifiedFreeHlsStreams.TEARS_OF_STEEL,
            directorOrCreator = "Sadia Bukhari",
            castList = listOf("Bilal Qureshi", "Ayesha Omar", "Waqas Khan", "Anum Dar"),
            tags = listOf("Series", "Karachi", "Coastal Drama", "2 Seasons")
        ),
        PlaceholderSlotSpec(
            id = "series_slot_02",
            slotTitle = "Northern Ridges",
            pillar = ContentPillar.Series,
            formatLabel = "Limited Series",
            description = "An expedition team charts forgotten mountain passes across Karakoram winter peaks.",
            artworkRes = R.drawable.img_poster_portrait,
            landscapeArtworkRes = R.drawable.img_hero_showcase,
            releaseYear = "2025",
            genre = "Adventure",
            ageRating = "TV-PG",
            regionLabel = "Pakistani",
            durationLabel = "8 Episodes",
            videoAssetId = "zpw_hls_series_02",
            hlsManifestUrl = VerifiedFreeHlsStreams.SINTEL,
            directorOrCreator = "Taimur Shah",
            castList = listOf("Zainab Ali", "Saad Niazi", "Imran Ashraf"),
            tags = listOf("Limited Series", "Karakoram", "Adventure", "Pakistani")
        ),
        PlaceholderSlotSpec(
            id = "series_slot_03",
            slotTitle = "Meridian",
            pillar = ContentPillar.Series,
            formatLabel = "3 Seasons",
            description = "An investigative reporter decodes maritime dispatches across three continents.",
            artworkRes = R.drawable.img_hero_showcase,
            landscapeArtworkRes = R.drawable.img_hero_showcase,
            releaseYear = "2026",
            genre = "Crime",
            ageRating = "TV-MA",
            regionLabel = "International",
            durationLabel = "S2 · E7",
            watchProgress = 0.78f,
            continueSubtitle = "S2:E7 · 12m left",
            videoAssetId = "zpw_hls_series_03",
            hlsManifestUrl = VerifiedFreeHlsStreams.APPLE_BIPBOP_FMP4,
            directorOrCreator = "Nadia Hussain",
            castList = listOf("Ali Kazmi", "Maya Vance", "Hassan Rizvi"),
            tags = listOf("Crime", "Investigative", "3 Seasons", "TV-MA")
        ),
        PlaceholderSlotSpec(
            id = "series_slot_04",
            slotTitle = "Riverlands",
            pillar = ContentPillar.Series,
            formatLabel = "1 Season",
            description = "A multi-generational family saga along fertile riverbanks during a season of change.",
            artworkRes = R.drawable.img_doc_placeholder,
            landscapeArtworkRes = R.drawable.img_doc_placeholder,
            releaseYear = "2024",
            genre = "Drama",
            ageRating = "TV-14",
            regionLabel = "Pakistani",
            durationLabel = "10 Episodes",
            videoAssetId = "zpw_hls_series_04",
            hlsManifestUrl = VerifiedFreeHlsStreams.BIG_BUCK_BUNNY,
            directorOrCreator = "Farhan Saeed",
            castList = listOf("Saba Hamid", "Noman Ijaz", "Hania Mirza"),
            tags = listOf("Drama", "Family Saga", "Pakistani", "10 Episodes")
        )
    )

    val documentarySlots: List<PlaceholderSlotSpec> = listOf(
        PlaceholderSlotSpec(
            id = "doc_slot_01",
            slotTitle = "Indus Valley",
            pillar = ContentPillar.Documentaries,
            formatLabel = "Feature Doc",
            description = "Aerial cinematography tracing life, trade, and ancient settlements along the Indus.",
            artworkRes = R.drawable.img_doc_placeholder,
            landscapeArtworkRes = R.drawable.img_doc_placeholder,
            releaseYear = "2026",
            genre = "Nature",
            ageRating = "G",
            regionLabel = "Pakistani",
            durationLabel = "1h 32m",
            watchProgress = 0.25f,
            continueSubtitle = "1h 09m left",
            videoAssetId = "zpw_hls_doc_01",
            hlsManifestUrl = VerifiedFreeHlsStreams.BIG_BUCK_BUNNY
        ),
        PlaceholderSlotSpec(
            id = "doc_slot_02",
            slotTitle = "Craft & Light",
            pillar = ContentPillar.Documentaries,
            formatLabel = "Archival",
            description = "Master artisans preserving hand-carved woodwork, ceramics, and classical music.",
            artworkRes = R.drawable.img_poster_portrait,
            landscapeArtworkRes = R.drawable.img_hero_showcase,
            releaseYear = "2025",
            genre = "Culture",
            ageRating = "PG",
            regionLabel = "Pakistani",
            durationLabel = "1h 18m",
            videoAssetId = "zpw_hls_doc_02",
            hlsManifestUrl = VerifiedFreeHlsStreams.SINTEL
        ),
        PlaceholderSlotSpec(
            id = "doc_slot_03",
            slotTitle = "Silent Aperture",
            pillar = ContentPillar.Documentaries,
            formatLabel = "Docuseries",
            description = "Behind the lens with photojournalists documenting vanishing landscapes.",
            artworkRes = R.drawable.img_cinema_placeholder,
            landscapeArtworkRes = R.drawable.img_cinema_placeholder,
            releaseYear = "2025",
            genre = "Investigative",
            ageRating = "PG-13",
            regionLabel = "International",
            durationLabel = "4 Parts",
            videoAssetId = "zpw_hls_doc_03",
            hlsManifestUrl = VerifiedFreeHlsStreams.LIVE_CHANNEL
        ),
        PlaceholderSlotSpec(
            id = "doc_slot_04",
            slotTitle = "Highland Horizon",
            pillar = ContentPillar.Documentaries,
            formatLabel = "Expedition",
            description = "Intimate portrait of high-altitude communities adapting to shifting alpine climates.",
            artworkRes = R.drawable.img_hero_showcase,
            landscapeArtworkRes = R.drawable.img_hero_showcase,
            releaseYear = "2024",
            genre = "Expedition",
            ageRating = "G",
            regionLabel = "International",
            durationLabel = "1h 25m",
            videoAssetId = "zpw_hls_doc_04",
            hlsManifestUrl = VerifiedFreeHlsStreams.TEARS_OF_STEEL
        )
    )

    val shortSlots: List<PlaceholderSlotSpec> = listOf(
        PlaceholderSlotSpec(
            id = "short_slot_01",
            slotTitle = "Lantern Study",
            pillar = ContentPillar.Shorts,
            formatLabel = "Short · 4m",
            description = "A quiet twilight walk through illuminated courtyards after rain.",
            artworkRes = R.drawable.img_poster_portrait,
            landscapeArtworkRes = R.drawable.img_hero_showcase,
            releaseYear = "2026",
            genre = "Short Film",
            ageRating = "PG",
            regionLabel = "Pakistani",
            durationLabel = "4m",
            videoAssetId = "zpw_hls_short_01",
            hlsManifestUrl = VerifiedFreeHlsStreams.APPLE_BIPBOP_FMP4
        ),
        PlaceholderSlotSpec(
            id = "short_slot_02",
            slotTitle = "35mm Cut",
            pillar = ContentPillar.Shorts,
            formatLabel = "Short · 6m",
            description = "A director breaks down how anamorphic framing shapes tension.",
            artworkRes = R.drawable.img_cinema_placeholder,
            landscapeArtworkRes = R.drawable.img_cinema_placeholder,
            releaseYear = "2026",
            genre = "Behind the Scenes",
            ageRating = "G",
            regionLabel = "International",
            durationLabel = "6m",
            videoAssetId = "zpw_hls_short_02",
            hlsManifestUrl = VerifiedFreeHlsStreams.TEARS_OF_STEEL
        ),
        PlaceholderSlotSpec(
            id = "short_slot_03",
            slotTitle = "River Dispatch",
            pillar = ContentPillar.Shorts,
            formatLabel = "Short · 3m",
            description = "Dawn mist lifting over emerald canyon bends.",
            artworkRes = R.drawable.img_doc_placeholder,
            landscapeArtworkRes = R.drawable.img_doc_placeholder,
            releaseYear = "2025",
            genre = "Micro-Doc",
            ageRating = "G",
            regionLabel = "Pakistani",
            durationLabel = "3m",
            videoAssetId = "zpw_hls_short_03",
            hlsManifestUrl = VerifiedFreeHlsStreams.BIG_BUCK_BUNNY
        ),
        PlaceholderSlotSpec(
            id = "short_slot_04",
            slotTitle = "Twilight Frame",
            pillar = ContentPillar.Shorts,
            formatLabel = "Short · 5m",
            description = "Visual poetry crafted on location at dusk.",
            artworkRes = R.drawable.img_hero_showcase,
            landscapeArtworkRes = R.drawable.img_hero_showcase,
            releaseYear = "2026",
            genre = "Visual Essay",
            ageRating = "PG",
            regionLabel = "International",
            durationLabel = "5m",
            videoAssetId = "zpw_hls_short_04",
            hlsManifestUrl = VerifiedFreeHlsStreams.SINTEL
        )
    )

    val allCatalogSlots: List<PlaceholderSlotSpec> =
        listOf(heroFeaturedSlot) + movieSlots + seriesSlots + documentarySlots + shortSlots

    val allSearchablePlaceholders: List<PlaceholderSlotSpec> =
        movieSlots + seriesSlots + documentarySlots + shortSlots

    fun findById(id: String?): PlaceholderSlotSpec =
        allCatalogSlots.firstOrNull { it.id == id } ?: heroFeaturedSlot

    fun relatedFor(slot: PlaceholderSlotSpec): List<PlaceholderSlotSpec> =
        allSearchablePlaceholders.filter { it.id != slot.id && it.pillar == slot.pillar }
            .ifEmpty { allSearchablePlaceholders.take(6) }

    val homeCarousels: List<HomeCarouselSection> = listOf(
        HomeCarouselSection(
            id = "continue_watching",
            title = "Continue Watching",
            items = listOf(movieSlots[0], seriesSlots[0], seriesSlots[2], documentarySlots[0]),
            isContinueWatching = true
        ),
        HomeCarouselSection(
            id = "trending_now",
            title = "Trending Now",
            items = listOf(heroFeaturedSlot, movieSlots[0], seriesSlots[0], documentarySlots[0], movieSlots[1])
        ),
        HomeCarouselSection(
            id = "popular_movies",
            title = "Popular Movies",
            items = movieSlots
        ),
        HomeCarouselSection(
            id = "popular_series",
            title = "Popular Series",
            items = seriesSlots + listOf(movieSlots[4])
        ),
        HomeCarouselSection(
            id = "recently_added",
            title = "Recently Added",
            items = listOf(movieSlots[0], seriesSlots[2], documentarySlots[0], movieSlots[4], shortSlots[0])
        ),
        HomeCarouselSection(
            id = "pakistani_entertainment",
            title = "Pakistani Entertainment",
            items = allSearchablePlaceholders.filter { it.regionLabel == "Pakistani" }
        ),
        HomeCarouselSection(
            id = "documentaries",
            title = "Documentaries",
            items = documentarySlots
        ),
        HomeCarouselSection(
            id = "recommended_for_you",
            title = "Recommended for You",
            items = listOf(seriesSlots[0], movieSlots[1], documentarySlots[1], movieSlots[2], seriesSlots[1])
        )
    )
}
