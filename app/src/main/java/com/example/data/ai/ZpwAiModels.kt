package com.example.data.ai

enum class AiAgentId(
    val id: String,
    val displayName: String,
    val shortTitle: String,
    val roleSummary: String,
    val category: String,
    val permittedActions: Set<AgentPermission>,
    val defaultIntervalSeconds: Int
) {
    GUARDIAN(
        id = "guardian",
        displayName = "ZPW AI GUARDIAN",
        shortTitle = "Platform Guardian",
        roleSummary = "Monitors app health, API/DB failures, bottlenecks, and proposes safe verified repairs.",
        category = "Maintenance",
        permittedActions = setOf(
            AgentPermission.READ_TELEMETRY,
            AgentPermission.READ_MOVIES,
            AgentPermission.READ_CONFIG,
            AgentPermission.PROPOSE_REPAIR,
            AgentPermission.WRITE_AUDIT_LOG
        ),
        defaultIntervalSeconds = 60
    ),
    STREAM_AI(
        id = "stream_ai",
        displayName = "ZPW STREAM INTELLIGENCE",
        shortTitle = "Streaming Engine",
        roleSummary = "Diagnoses buffering, startup latency, HLS segment delivery, ABR quality & network bottlenecks.",
        category = "Streaming",
        permittedActions = setOf(
            AgentPermission.READ_TELEMETRY,
            AgentPermission.READ_MOVIES,
            AgentPermission.PROPOSE_REPAIR,
            AgentPermission.WRITE_AUDIT_LOG
        ),
        defaultIntervalSeconds = 30
    ),
    MOVIE_MANAGER(
        id = "movie_manager",
        displayName = "ZPW MOVIE MANAGER",
        shortTitle = "Movie Manager",
        roleSummary = "Organises movie records, spots duplicate titles, validates genres & metadata completeness.",
        category = "Movies",
        permittedActions = setOf(
            AgentPermission.READ_MOVIES,
            AgentPermission.PROPOSE_METADATA,
            AgentPermission.WRITE_AUDIT_LOG
        ),
        defaultIntervalSeconds = 300
    ),
    MOVIE_DISCOVERY(
        id = "movie_discovery",
        displayName = "ZPW DISCOVERY AI",
        shortTitle = "Movie Discovery",
        roleSummary = "Generates personalised movie recommendations, mood matches & similar movie pairings.",
        category = "Movies",
        permittedActions = setOf(
            AgentPermission.READ_MOVIES,
            AgentPermission.READ_PREFERENCES
        ),
        defaultIntervalSeconds = 300
    ),
    MOVIE_METADATA(
        id = "movie_metadata",
        displayName = "ZPW METADATA INTELLIGENCE",
        shortTitle = "Movie Metadata",
        roleSummary = "Checks descriptions, release dates, cast/director fields, posters & trailers without inventing facts.",
        category = "Movies",
        permittedActions = setOf(
            AgentPermission.READ_MOVIES,
            AgentPermission.PROPOSE_METADATA,
            AgentPermission.WRITE_AUDIT_LOG
        ),
        defaultIntervalSeconds = 300
    ),
    MOVIE_LIBRARY(
        id = "movie_library",
        displayName = "ZPW LIBRARY INTELLIGENCE",
        shortTitle = "Movie Library",
        roleSummary = "Audits movie availability, duplicate entries, invalid HLS URLs & missing assets.",
        category = "Movies",
        permittedActions = setOf(
            AgentPermission.READ_MOVIES,
            AgentPermission.PROPOSE_REPAIR,
            AgentPermission.WRITE_AUDIT_LOG
        ),
        defaultIntervalSeconds = 300
    ),
    CONTENT_MODERATION(
        id = "content_moderation",
        displayName = "ZPW CONTENT MODERATION",
        shortTitle = "Moderation",
        roleSummary = "Reviews movie descriptions for inappropriate/misleading metadata & assists age classifications.",
        category = "Safety",
        permittedActions = setOf(
            AgentPermission.READ_MOVIES,
            AgentPermission.PROPOSE_MODERATION,
            AgentPermission.WRITE_AUDIT_LOG
        ),
        defaultIntervalSeconds = 180
    ),
    SECURITY_SENTINEL(
        id = "security_sentinel",
        displayName = "ZPW SECURITY SENTINEL",
        shortTitle = "Security Sentinel",
        roleSummary = "Audits locked single-admin (1/1) rules, access posture, error spikes & exposed config risks.",
        category = "Security",
        permittedActions = setOf(
            AgentPermission.READ_TELEMETRY,
            AgentPermission.READ_CONFIG,
            AgentPermission.PROPOSE_SECURITY_ALERT,
            AgentPermission.WRITE_AUDIT_LOG
        ),
        defaultIntervalSeconds = 60
    ),
    DATABASE_INTELLIGENCE(
        id = "database_intelligence",
        displayName = "ZPW DATABASE AI",
        shortTitle = "DB Intelligence",
        roleSummary = "Tracks measured Firestore latency, duplicate records, index ideas & query efficiency.",
        category = "Database",
        permittedActions = setOf(
            AgentPermission.READ_TELEMETRY,
            AgentPermission.READ_MOVIES,
            AgentPermission.PROPOSE_INDEX,
            AgentPermission.WRITE_AUDIT_LOG
        ),
        defaultIntervalSeconds = 120
    ),
    NOTIFICATION_AI(
        id = "notification_ai",
        displayName = "ZPW NOTIFICATION AI",
        shortTitle = "Notifications",
        roleSummary = "Drafts restrained new-movie, availability, playback & security alerts respecting user preferences.",
        category = "Notifications",
        permittedActions = setOf(
            AgentPermission.READ_TELEMETRY,
            AgentPermission.READ_MOVIES,
            AgentPermission.READ_PREFERENCES,
            AgentPermission.PROPOSE_REPAIR
        ),
        defaultIntervalSeconds = 300
    ),
    SOCIAL_AI(
        id = "social_ai",
        displayName = "ZPW SOCIAL AI",
        shortTitle = "Social & Safety",
        roleSummary = "Assists with spam detection, community reports, suspicious content & moderation recommendations.",
        category = "Community",
        permittedActions = setOf(
            AgentPermission.READ_CONFIG,
            AgentPermission.PROPOSE_MODERATION,
            AgentPermission.WRITE_AUDIT_LOG
        ),
        defaultIntervalSeconds = 120
    ),
    CREATOR_AI(
        id = "creator_ai",
        displayName = "ZPW CREATOR AI",
        shortTitle = "Shorts Creator",
        roleSummary = "Helps Shorts creators draft clear titles, captions, categories & discoverability improvements.",
        category = "Shorts",
        permittedActions = setOf(
            AgentPermission.PROPOSE_METADATA
        ),
        defaultIntervalSeconds = 300
    ),
    MEDIA_PROCESSING_AI(
        id = "media_processing_ai",
        displayName = "ZPW MEDIA PROCESSING AI",
        shortTitle = "Media Pipeline",
        roleSummary = "Monitors batch movie uploads, Shorts processing, HLS generation, thumbnails & failed job queues.",
        category = "Studio",
        permittedActions = setOf(
            AgentPermission.READ_TELEMETRY,
            AgentPermission.READ_MOVIES,
            AgentPermission.PROPOSE_REPAIR,
            AgentPermission.WRITE_AUDIT_LOG
        ),
        defaultIntervalSeconds = 45
    );

    companion object {
        fun fromId(id: String): AiAgentId? = entries.firstOrNull { it.id == id }
    }
}

enum class AgentPermission(val label: String) {
    READ_TELEMETRY("Read Telemetry"),
    READ_MOVIES("Read Movies"),
    READ_CONFIG("Read Config"),
    READ_PREFERENCES("Read Prefs"),
    PROPOSE_REPAIR("Propose Repair"),
    PROPOSE_METADATA("Propose Metadata"),
    PROPOSE_MODERATION("Flag Moderation"),
    PROPOSE_SECURITY_ALERT("Security Alert"),
    PROPOSE_INDEX("Index Advice"),
    WRITE_AUDIT_LOG("Write Audit")
}

/**
 * Authorized tool bindings for the 13 existing ZindaPakWatch AI agents.
 */
enum class AgentToolId(val id: String, val label: String) {
    TELEMETRY_READ("telemetry_read", "Telemetry"),
    MOVIES_READ("movies_read", "Movie Catalog"),
    CONFIG_READ("config_read", "Policy Config"),
    PREFS_READ("prefs_read", "User Prefs"),
    FILE_CATALOG_READ("file_catalog_read", "File Catalog"),
    FILE_INTEGRITY_AUDIT("file_integrity_audit", "Integrity & SHA-256"),
    DB_SYNC_AUDIT("db_sync_audit", "DB-Storage Sync"),
    UPLOAD_QUEUE_READ("upload_queue_read", "Upload Queue"),
    REPORTS_READ("reports_read", "Moderation Reports"),
    QUOTA_GUARD_READ("quota_guard_read", "Free-Tier Quota"),
    AUDIT_LOG_WRITE("audit_log_write", "Audit Log"),
    GEMINI_INFERENCE("gemini_inference", "Gemini AI Logic")
}

fun defaultToolsForAgent(agentId: AiAgentId): Set<AgentToolId> {
    val base = setOf(AgentToolId.GEMINI_INFERENCE, AgentToolId.AUDIT_LOG_WRITE)
    return when (agentId) {
        AiAgentId.GUARDIAN -> base + setOf(
            AgentToolId.TELEMETRY_READ, AgentToolId.MOVIES_READ, AgentToolId.CONFIG_READ,
            AgentToolId.FILE_INTEGRITY_AUDIT, AgentToolId.QUOTA_GUARD_READ
        )
        AiAgentId.STREAM_AI -> base + setOf(
            AgentToolId.TELEMETRY_READ, AgentToolId.MOVIES_READ, AgentToolId.FILE_CATALOG_READ
        )
        AiAgentId.MOVIE_MANAGER -> base + setOf(
            AgentToolId.MOVIES_READ, AgentToolId.FILE_CATALOG_READ, AgentToolId.DB_SYNC_AUDIT
        )
        AiAgentId.MOVIE_DISCOVERY -> setOf(
            AgentToolId.GEMINI_INFERENCE, AgentToolId.MOVIES_READ, AgentToolId.PREFS_READ
        )
        AiAgentId.MOVIE_METADATA -> base + setOf(
            AgentToolId.MOVIES_READ, AgentToolId.FILE_CATALOG_READ
        )
        AiAgentId.MOVIE_LIBRARY -> base + setOf(
            AgentToolId.MOVIES_READ, AgentToolId.FILE_CATALOG_READ,
            AgentToolId.FILE_INTEGRITY_AUDIT, AgentToolId.DB_SYNC_AUDIT, AgentToolId.QUOTA_GUARD_READ
        )
        AiAgentId.CONTENT_MODERATION -> base + setOf(
            AgentToolId.MOVIES_READ, AgentToolId.REPORTS_READ, AgentToolId.FILE_CATALOG_READ
        )
        AiAgentId.SECURITY_SENTINEL -> base + setOf(
            AgentToolId.TELEMETRY_READ, AgentToolId.CONFIG_READ,
            AgentToolId.QUOTA_GUARD_READ, AgentToolId.FILE_INTEGRITY_AUDIT
        )
        AiAgentId.DATABASE_INTELLIGENCE -> base + setOf(
            AgentToolId.TELEMETRY_READ, AgentToolId.MOVIES_READ,
            AgentToolId.DB_SYNC_AUDIT, AgentToolId.QUOTA_GUARD_READ
        )
        AiAgentId.NOTIFICATION_AI -> setOf(
            AgentToolId.GEMINI_INFERENCE, AgentToolId.TELEMETRY_READ,
            AgentToolId.MOVIES_READ, AgentToolId.PREFS_READ, AgentToolId.QUOTA_GUARD_READ
        )
        AiAgentId.SOCIAL_AI -> base + setOf(
            AgentToolId.CONFIG_READ, AgentToolId.REPORTS_READ, AgentToolId.FILE_CATALOG_READ
        )
        AiAgentId.CREATOR_AI -> setOf(
            AgentToolId.GEMINI_INFERENCE, AgentToolId.FILE_CATALOG_READ
        )
        AiAgentId.MEDIA_PROCESSING_AI -> base + setOf(
            AgentToolId.TELEMETRY_READ, AgentToolId.MOVIES_READ, AgentToolId.UPLOAD_QUEUE_READ,
            AgentToolId.FILE_CATALOG_READ, AgentToolId.FILE_INTEGRITY_AUDIT, AgentToolId.QUOTA_GUARD_READ
        )
    }
}

enum class AgentPriority(val label: String, val weight: Int) {
    LOW("Low", 1),
    NORMAL("Normal", 2),
    HIGH("High", 3),
    CRITICAL("Critical", 4)
}

enum class AgentHealthStatus {
    READY,
    RUNNING,
    PAUSED,
    DISABLED,
    HEALTHY,
    WARNING,
    ERROR
}

enum class AiTaskState {
    QUEUED,
    PLANNING,
    EXECUTING,
    VERIFYING,
    DELEGATED,
    COMPLETED,
    FAILED,
    TIMED_OUT,
    ESCALATED
}

data class AgentControlState(
    val agentId: AiAgentId,
    val enabled: Boolean = true,
    val paused: Boolean = false,
    val intervalSeconds: Int = agentId.defaultIntervalSeconds,
    val health: AgentHealthStatus = AgentHealthStatus.READY,
    val lastRunAtMs: Long? = null,
    val lastDurationMs: Long? = null,
    val lastSummary: String = "Awaiting first diagnostic run.",
    val lastError: String? = null,
    val runCount: Int = 0,
    val priority: AgentPriority = when (agentId) {
        AiAgentId.GUARDIAN, AiAgentId.SECURITY_SENTINEL, AiAgentId.STREAM_AI -> AgentPriority.HIGH
        AiAgentId.MEDIA_PROCESSING_AI, AiAgentId.DATABASE_INTELLIGENCE -> AgentPriority.HIGH
        else -> AgentPriority.NORMAL
    },
    val maxRetries: Int = 2,
    val timeoutMs: Long = 25_000L,
    val authorizedTools: Set<AgentToolId> = defaultToolsForAgent(agentId),
    val successCount: Int = 0,
    val failureCount: Int = 0,
    val avgResponseMs: Long? = null,
    val lastSuccessAtMs: Long? = null,
    val lastConfidencePercent: Int? = null,
    val currentTaskId: String? = null,
    val activeTaskLabel: String = "",
    val providerStatus: String = "Firebase AI Logic (gemini-4-hydrogen / gemini-3.5-flash-lite)",
    val operationalFeedbackNotes: List<String> = emptyList()
)

data class AiFinding(
    val severity: String,
    val title: String,
    val detail: String,
    val recommendation: String,
    val requiresApproval: Boolean = false
)

data class AgentRunReport(
    val runId: String,
    val agentId: AiAgentId,
    val executedAtMs: Long,
    val durationMs: Long,
    val usedGeminiAi: Boolean,
    val modelUsed: String,
    val status: String,
    val healthScoreLabel: String,
    val summary: String,
    val findings: List<AiFinding>,
    val recommendations: List<String>,
    val localChecksSummary: String,
    val taskId: String = runId,
    val planSteps: List<String> = emptyList(),
    val confidencePercent: Int = 85,
    val uncertaintyNotes: String = "",
    val toolInvocations: List<String> = emptyList(),
    val delegatedToAgentId: AiAgentId? = null
)

data class AiTaskRecord(
    val taskId: String,
    val parentTaskId: String? = null,
    val hopCount: Int = 0,
    val ownerAgentId: AiAgentId,
    val requestedByAgentId: AiAgentId? = null,
    val state: AiTaskState = AiTaskState.QUEUED,
    val retryCount: Int = 0,
    val maxRetries: Int = 2,
    val planSteps: List<String> = emptyList(),
    val toolInvocations: List<String> = emptyList(),
    val confidencePercent: Int = 0,
    val uncertaintyNotes: String = "",
    val escalatedToAdmin: Boolean = false,
    val summary: String = "",
    val errorDetail: String? = null,
    val startedAtMs: Long = System.currentTimeMillis(),
    val finishedAtMs: Long? = null
)

data class AgentHandoffMessage(
    val handoffId: String,
    val taskId: String,
    val dedupKey: String,
    val hopCount: Int,
    val fromAgentId: AiAgentId,
    val toAgentId: AiAgentId,
    val reason: String,
    val payloadSummary: String,
    val status: String, // ACCEPTED, SKIPPED_LOOP_GUARD, SKIPPED_DEDUP, SKIPPED_DISABLED, COMPLETED
    val createdAtMs: Long = System.currentTimeMillis()
)

data class AgentAuditInventoryItem(
    val agentId: AiAgentId,
    val providerModel: String,
    val connectionStatus: String,
    val permissionLevel: String,
    val authorizedTools: List<String>,
    val databaseAccess: String,
    val currentStatus: AgentHealthStatus,
    val limitations: String,
    val runCount: Int,
    val successCount: Int,
    val failureCount: Int
)

data class PendingApprovalItem(
    val id: String,
    val agentId: AiAgentId,
    val actionType: String,
    val targetId: String,
    val title: String,
    val rationale: String,
    val riskLevel: String,
    val status: String = "pending",
    val createdAtMs: Long = System.currentTimeMillis()
)

data class MovieRecommendationResult(
    val movieId: String,
    val title: String,
    val reason: String,
    val matchTag: String
)

data class SystemSelfTestItem(
    val id: String,
    val title: String,
    val status: String, // "PASS", "WARN", "FAIL"
    val detail: String
)

data class SystemSelfTestReport(
    val overallScorePercent: Int,
    val passedCount: Int,
    val warningCount: Int,
    val failedCount: Int,
    val checkedAtMs: Long,
    val items: List<SystemSelfTestItem>
)

data class AiControlCentreUiState(
    val agents: Map<AiAgentId, AgentControlState> = AiAgentId.entries.associateWith { AgentControlState(it) },
    val runHistory: List<AgentRunReport> = emptyList(),
    val pendingApprovals: List<PendingApprovalItem> = emptyList(),
    val recommendations: List<MovieRecommendationResult> = emptyList(),
    val recommendationsSummary: String = "",
    val isLoadingRecommendations: Boolean = false,
    val recommendationsError: String? = null,
    val isEcosystemAuditRunning: Boolean = false,
    val activeStreamingAgentId: AiAgentId? = null,
    val liveStreamingText: String = "",
    val selectedReport: AgentRunReport? = null,
    val lastGlobalError: String? = null,
    val tasks: List<AiTaskRecord> = emptyList(),
    val handoffs: List<AgentHandoffMessage> = emptyList(),
    val auditInventory: List<AgentAuditInventoryItem> = emptyList(),
    val lastSelfTestReport: SystemSelfTestReport? = null
) {
    val activeAgentsCount: Int get() = agents.values.count { it.enabled && !it.paused }
    val pendingApprovalCount: Int get() = pendingApprovals.count { it.status == "pending" }
    val warningAgentsCount: Int get() = agents.values.count { it.health == AgentHealthStatus.WARNING || it.health == AgentHealthStatus.ERROR }
    val totalSuccessfulRuns: Int get() = agents.values.sumOf { it.successCount }
    val totalFailedRuns: Int get() = agents.values.sumOf { it.failureCount }
}

/**
 * Redacts emails, bearer tokens, JWTs, API keys, and passwords before sending any
 * text context to cloud Gemini inference.
 */
object AiPrivacyRedactor {
    private val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val bearerRegex = Regex("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]+")
    private val secretKeyRegex = Regex("(?i)(api[_-]?key|token|secret|password|service[_-]?role)\\s*[:=]\\s*\\S+")
    private val uidRegex = Regex("\\b[A-Za-z0-9]{24,36}\\b")

    fun redact(input: String): String {
        return input
            .replace(emailRegex, "[redacted-email]")
            .replace(bearerRegex, "$1[redacted-token]")
            .replace(secretKeyRegex, "$1=[redacted]")
            .replace(uidRegex) { match ->
                if (match.value.contains("http") || match.value.contains(".")) match.value else "[redacted-id]"
            }
    }
}
