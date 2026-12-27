package com.example.ui.screens.admin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.ai.AiAgentId
import com.example.data.ai.AiControlCentreUiState
import com.example.data.firebase.AdminAuditLogDoc
import com.example.data.firebase.AdminPolicyDoc
import com.example.data.firebase.AdminRole
import com.example.data.firebase.AdminSeatDoc
import com.example.data.firebase.AiAgentRunDoc
import com.example.data.firebase.ContentReportDoc
import com.example.data.firebase.FirestoreMovieDoc
import com.example.data.firebase.FirestoreShortDoc
import com.example.data.firebase.MovieCollectionDoc
import com.example.data.firebase.MovieUploadJobDoc
import com.example.data.firebase.PlatformAnnouncementDoc
import com.example.data.firebase.StudioPolicyDoc
import com.example.data.firebase.UserAccountDoc
import com.example.data.telemetry.NetworkSnapshot
import com.example.data.telemetry.PerformanceTelemetrySnapshot

enum class AdminSection(
    val title: String,
    val shortTitle: String,
    val icon: ImageVector,
    val requiredPermission: String
) {
    OVERVIEW("Overview", "Overview", Icons.Outlined.Dashboard, "analytics"),
    MOVIE_STUDIO("Movie Studio", "Studio", Icons.Outlined.CloudUpload, "movies"),
    MOVIES("Movie Management", "Movies", Icons.Outlined.Movie, "movies"),
    SHORTS("Shorts Management", "Shorts", Icons.Outlined.VideoLibrary, "shorts"),
    CREATORS("Creator Management", "Creators", Icons.Outlined.StarOutline, "creators"),
    USERS("User Management", "Users", Icons.Outlined.People, "users"),
    COMMUNITY("Friends & Community", "Community", Icons.Outlined.Groups, "community"),
    REPORTS("Reports & Moderation", "Reports", Icons.Outlined.Flag, "reports"),
    AI_AGENTS("AI Control Centre", "AI Centre", Icons.Outlined.AutoAwesome, "ai"),
    STREAMING("Streaming Health", "Streaming", Icons.Outlined.Speed, "streaming"),
    DATABASE("Database Health", "Database", Icons.Outlined.Storage, "database"),
    STORAGE("Storage Management", "Storage", Icons.Outlined.SdStorage, "storage"),
    DOWNLOADS("Download Controls", "Downloads", Icons.Outlined.CloudUpload, "storage"),
    DEVICES("Devices & Sessions", "Devices", Icons.Outlined.Security, "security"),
    SECURITY("Security Centre", "Security", Icons.Outlined.Security, "security"),
    NOTIFICATIONS("Notifications", "Alerts", Icons.Outlined.NotificationsActive, "notifications"),
    SOCIAL_PAGES("Social & AI Publish", "Social AI", Icons.Outlined.Share, "notifications"),
    ANALYTICS("Analytics", "Analytics", Icons.Outlined.Assessment, "analytics"),
    ADMIN_ACCOUNTS("Admin Accounts", "Admins", Icons.Outlined.AdminPanelSettings, "roles"),
    AUDIT_LOGS("Audit Logs", "Audit", Icons.Outlined.History, "roles"),
    SETTINGS("Platform Settings", "Settings", Icons.Outlined.Settings, "settings")
}

data class AdminDashboardData(
    val isAdmin: Boolean,
    val isBusy: Boolean,
    val currentUserUid: String = "",
    val activeRole: AdminRole = AdminRole.SUPER_ADMIN,
    val isServerOnline: Boolean = true,
    val serverLatencyMs: Long? = null,
    val adminPolicy: AdminPolicyDoc = AdminPolicyDoc(),
    val adminSeats: List<AdminSeatDoc> = emptyList(),
    val movies: List<FirestoreMovieDoc> = emptyList(),
    val collections: List<MovieCollectionDoc> = emptyList(),
    val users: List<UserAccountDoc> = emptyList(),
    val announcements: List<PlatformAnnouncementDoc> = emptyList(),
    val communityShorts: List<FirestoreShortDoc> = emptyList(),
    val auditLogs: List<AdminAuditLogDoc> = emptyList(),
    val aiRunDocs: List<AiAgentRunDoc> = emptyList(),
    val uploadJobs: List<MovieUploadJobDoc> = emptyList(),
    val studioPolicy: StudioPolicyDoc = StudioPolicyDoc(),
    val reports: List<ContentReportDoc> = emptyList(),
    val followsCount: Int = 0,
    val availableStorageGb: Double = 0.0,
    val managedFiles: List<com.example.data.storage.ManagedFileDoc> = emptyList(),
    val storageQuotaPolicy: com.example.data.storage.StorageQuotaPolicyDoc = com.example.data.storage.StorageQuotaPolicyDoc(),
    val fileIntegrityReport: com.example.data.storage.FileIntegrityReport = com.example.data.storage.FileIntegrityReport(),
    val fileAnalytics: com.example.data.storage.FileStorageAnalytics = com.example.data.storage.FileStorageAnalytics(),
    val fcmTokenRegistered: Boolean = false,
    val fcmStatusMessage: String = "Checking FCM status...",
    val externalCdnConfigured: Boolean = false,
    val missingExternalCdnKeys: List<String> = emptyList(),
    val socialPages: List<com.example.data.firebase.SocialPageDoc> = emptyList(),
    val socialAiPosts: List<com.example.data.firebase.SocialAiPostDoc> = emptyList(),
    val isSocialAiBusy: Boolean = false,
    val aiState: AiControlCentreUiState = AiControlCentreUiState(),
    val telemetry: PerformanceTelemetrySnapshot = PerformanceTelemetrySnapshot(),
    val network: NetworkSnapshot = NetworkSnapshot(),
    val serverCluster: com.example.data.network.ServerClusterSummary = com.example.data.network.ZpwServerClusterManager.summary.value
)

data class AdminDashboardCallbacks(
    val onBackClick: () -> Unit,
    val onOpenAiControlCentre: () -> Unit = {},
    val onOpenPerformanceDashboard: () -> Unit = {},
    val onPingServer: () -> Unit = {},
    val onUploadMovie: (
        title: String,
        description: String,
        pillar: String,
        genre: String,
        releaseYear: String,
        ageRating: String,
        durationLabel: String,
        formatLabel: String,
        hlsManifestUrl: String,
        selectedVideoLabel: String,
        featured: Boolean,
        downloadable: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    val onUpdateMovie: (FirestoreMovieDoc) -> Unit = {},
    val onToggleMoviePublished: (FirestoreMovieDoc) -> Unit = {},
    val onDeleteMovie: (movieId: String, title: String) -> Unit = { _, _ -> },
    val onCreateCollection: (title: String, description: String, movieIds: List<String>) -> Unit = { _, _, _ -> },
    val onDeleteCollection: (String) -> Unit = {},
    val onDeleteShort: (String) -> Unit = {},
    val onUpdateUserStatus: (targetUid: String, restrict: Boolean) -> Unit = { _, _ -> },
    val onUpdateAdminRole: (seatUid: String, role: AdminRole) -> Unit = { _, _ -> },
    val onToggleHlsSecurity: (Boolean) -> Unit = {},
    val onSaveHlsConfig: (hlsStreamEnabled: Boolean, hlsRequireSignedTokens: Boolean, hlsDefaultStreamUrl: String) -> Unit = { _, _, _ -> },
    val onPublishAnnouncement: (title: String, message: String, category: String, severity: String, audience: String) -> Unit = { _, _, _, _, _ -> },
    val onDeleteAnnouncement: (String) -> Unit = {},
    val onSaveStudioPolicy: (StudioPolicyDoc) -> Unit = {},
    val onStartBatchMovieUpload: (fileNames: List<String>, hintTitle: String, hintLanguage: String, hlsUrlOverride: String) -> Unit = { _, _, _, _ -> },
    val onPauseUploadJob: (String) -> Unit = {},
    val onRetryUploadJob: (MovieUploadJobDoc) -> Unit = {},
    val onCancelUploadJob: (String) -> Unit = {},
    val onResolveReport: (reportId: String, status: String, note: String) -> Unit = { _, _, _ -> },
    val onToggleAiAgentEnabled: (AiAgentId, Boolean) -> Unit = { _, _ -> },
    val onToggleAiAgentPaused: (AiAgentId, Boolean) -> Unit = { _, _ -> },
    val onRunAiAgent: (AiAgentId) -> Unit = {},
    val onRunFullAudit: () -> Unit = {},
    val onRunFileSyncAudit: () -> Unit = {},
    val onBulkVerifyFiles: (List<String>) -> Unit = {},
    val onRenameManagedFile: (com.example.data.storage.ManagedFileDoc, String) -> Unit = { _, _ -> },
    val onReplaceManagedFile: (com.example.data.storage.ManagedFileDoc, String, String) -> Unit = { _, _, _ -> },
    val onRegisterManagedFile: (String, com.example.data.storage.MediaCategory, String) -> Unit = { _, _, _ -> },
    val onSaveSocialPage: (com.example.data.firebase.SocialPageDoc) -> Unit = {},
    val onToggleSocialPageAutoPublish: (pageId: String, enabled: Boolean) -> Unit = { _, _ -> },
    val onDeleteSocialPage: (String) -> Unit = {},
    val onGenerateSocialAiPost: (com.example.data.firebase.SocialPageDoc) -> Unit = {},
    val onApproveSocialAiPost: (com.example.data.firebase.SocialAiPostDoc) -> Unit = {},
    val onRejectSocialAiPost: (com.example.data.firebase.SocialAiPostDoc) -> Unit = {},
    val onDeleteSocialAiPost: (String) -> Unit = {},
    val onProbeServerCluster: () -> Unit = {},
    val onAddCustomServerNode: (name: String, region: String, url: String) -> Unit = { _, _, _ -> },
    val onToggleServerNode: (nodeId: String, enabled: Boolean) -> Unit = { _, _ -> }
)
