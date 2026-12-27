package com.example.data.ai

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class AdminAvailabilityMode(
    val id: String,
    val label: String,
    val shortDescription: String
) {
    AVAILABLE("available", "Available", "Administrator is online and handling tasks directly."),
    BUSY("busy", "Busy", "Administrator is busy; non-critical queues are batched."),
    TEMPORARILY_AWAY("temporarily_away", "Temporarily Away", "Administrator is away; alerts remain logged for review."),
    AI_HANDOVER_ACTIVE("ai_handover_active", "AI Handover Active", "Authorised AI agents manage assigned responsibilities with audit logging."),
    MANUAL_ONLY("manual_only", "Manual Only", "AI handover is paused; all management stays strictly manual.");

    companion object {
        fun fromId(id: String?): AdminAvailabilityMode =
            entries.firstOrNull { it.id == id } ?: AVAILABLE
    }
}

enum class AiHandoverMode(
    val id: String,
    val label: String,
    val description: String
) {
    SUPERVISED(
        id = "supervised",
        label = "Supervised Mode",
        description = "AI prepares diagnostics, flags, and drafts; sensitive actions wait for Admin approval."
    ),
    AUTONOMOUS(
        id = "autonomous",
        label = "Autonomous Mode",
        description = "Authorised AI agents automatically handle pre-approved routine checks while logging every action. Cannot change security rules or admin seats."
    );

    companion object {
        fun fromId(id: String?): AiHandoverMode =
            entries.firstOrNull { it.id == id } ?: SUPERVISED
    }
}

enum class AdminContactPolicy(
    val id: String,
    val label: String,
    val summary: String
) {
    FRIEND_REQUEST_REQUIRED(
        id = "friend_request_required",
        label = "Friend Request Required",
        summary = "Users must send a friend request before messaging the Administrator."
    ),
    APPROVAL_BEFORE_PRIVATE(
        id = "approval_before_private",
        label = "Approval Before Private Chat",
        summary = "Message requests to the Administrator wait in an approval queue."
    ),
    APPROVED_FRIENDS_ONLY(
        id = "approved_friends_only",
        label = "Approved Friends Only",
        summary = "Only mutually approved friends can open a direct chat with the Administrator."
    );

    companion object {
        fun fromId(id: String?): AdminContactPolicy =
            entries.firstOrNull { it.id == id } ?: FRIEND_REQUEST_REQUIRED
    }
}

@Keep
@IgnoreExtraProperties
data class AiHandoverPolicyDoc(
    @DocumentId val id: String = "aiHandoverPolicy",
    val availabilityMode: String = AdminAvailabilityMode.AVAILABLE.id,
    val handoverActive: Boolean = false,
    val handoverMode: String = AiHandoverMode.SUPERVISED.id,
    val authorizedAgentIds: List<String> = AiAgentId.entries.map { it.id },
    val adminContactPolicy: String = AdminContactPolicy.FRIEND_REQUEST_REQUIRED.id,
    val consentConfirmedAtMs: Long = 0L,
    val lastStoppedAtMs: Long = 0L,
    val autoHandoverOnExitDisabled: Boolean = true,
    val updatedBy: String = "",
    val updatedAt: Timestamp? = null
) {
    val parsedAvailability: AdminAvailabilityMode
        get() = AdminAvailabilityMode.fromId(availabilityMode)

    val parsedHandoverMode: AiHandoverMode
        get() = AiHandoverMode.fromId(handoverMode)

    val parsedContactPolicy: AdminContactPolicy
        get() = AdminContactPolicy.fromId(adminContactPolicy)

    val authorizedAgentsSet: Set<AiAgentId>
        get() = authorizedAgentIds.mapNotNull { AiAgentId.fromId(it) }.toSet()

    fun bannerMessage(): String = when {
        handoverActive && parsedAvailability == AdminAvailabilityMode.AI_HANDOVER_ACTIVE ->
            HANDOVER_ACTIVATED_BANNER
        parsedAvailability == AdminAvailabilityMode.MANUAL_ONLY ->
            "Manual Control Active. AI Management Handover is disabled."
        else ->
            "Admin Mode: ${parsedAvailability.label}. Handover only activates after explicit confirmation."
    }

    companion object {
        const val HANDOVER_ACTIVATED_BANNER =
            "AI Management Handover Activated. Your authorised AI agents will manage their assigned responsibilities."
        const val HONEST_FREE_TIER_EXECUTION_NOTE =
            "Free-tier note: AI agents execute live while the app session is active; continuous offline server-side cron workers require a separate cloud backend."
    }
}

enum class OperationsReportPeriod(val id: String, val label: String, val windowMs: Long) {
    DAILY("daily", "Daily (24h)", 24L * 60L * 60L * 1000L),
    WEEKLY("weekly", "Weekly (7d)", 7L * 24L * 60L * 60L * 1000L),
    MONTHLY("monthly", "Monthly (30d)", 30L * 24L * 60L * 60L * 1000L)
}

data class AiOperationsReport(
    val period: OperationsReportPeriod,
    val generatedAtMs: Long,
    val totalAgentRuns: Int,
    val successfulRuns: Int,
    val failedRuns: Int,
    val pendingApprovalsCount: Int,
    val openModerationReportsCount: Int,
    val publishedMoviesCount: Int,
    val publishedShortsCount: Int,
    val activeEventsCount: Int,
    val activeGroupRoomsCount: Int,
    val soundsCount: Int,
    val failedUploadJobsCount: Int,
    val avgAgentDurationMs: Long?,
    val handoverStatusLabel: String,
    val highlights: List<String>
)

/**
 * Computes an operations report strictly from real runtime state counts.
 * Never fabricates statistics or historical numbers.
 */
fun buildLiveOperationsReport(
    period: OperationsReportPeriod,
    nowMs: Long,
    handoverPolicy: AiHandoverPolicyDoc,
    runHistory: List<AgentRunReport>,
    pendingApprovalsCount: Int,
    openModerationReportsCount: Int,
    publishedMoviesCount: Int,
    publishedShortsCount: Int,
    activeEventsCount: Int,
    activeGroupRoomsCount: Int,
    soundsCount: Int,
    failedUploadJobsCount: Int
): AiOperationsReport {
    val cutoffMs = nowMs - period.windowMs
    val scopedRuns = runHistory.filter { it.executedAtMs >= cutoffMs }
    val successCount = scopedRuns.count {
        it.status.equals("completed", ignoreCase = true) ||
            it.status.equals("healthy", ignoreCase = true) ||
            it.status.equals("ok", ignoreCase = true) ||
            it.status.equals("warning", ignoreCase = true)
    }
    val failCount = scopedRuns.size - successCount
    val avgDuration = if (scopedRuns.isNotEmpty()) {
        scopedRuns.map { it.durationMs.coerceAtLeast(0L) }.average().toLong()
    } else {
        null
    }
    val statusLabel = if (handoverPolicy.handoverActive) {
        "Active (${handoverPolicy.parsedHandoverMode.label}, ${handoverPolicy.authorizedAgentsSet.size} agents)"
    } else {
        "Manual (${handoverPolicy.parsedAvailability.label})"
    }

    val highlights = buildList {
        if (scopedRuns.isEmpty()) {
            add("No AI runs recorded within the ${period.label.lowercase()} window yet.")
        } else {
            add("${scopedRuns.size} real AI run(s) completed ($successCount succeeded, $failCount failed).")
        }
        if (pendingApprovalsCount > 0) {
            add("$pendingApprovalsCount sensitive AI action(s) await Admin review.")
        }
        if (openModerationReportsCount > 0) {
            add("$openModerationReportsCount open community report(s) need moderation.")
        }
        if (failedUploadJobsCount > 0) {
            add("$failedUploadJobsCount failed upload job(s) require retry or cleanup.")
        }
        add("Live catalog: $publishedMoviesCount movie(s), $publishedShortsCount short(s), $soundsCount sound(s), $activeEventsCount event(s), $activeGroupRoomsCount room(s).")
    }

    return AiOperationsReport(
        period = period,
        generatedAtMs = nowMs,
        totalAgentRuns = scopedRuns.size,
        successfulRuns = successCount,
        failedRuns = failCount,
        pendingApprovalsCount = pendingApprovalsCount,
        openModerationReportsCount = openModerationReportsCount,
        publishedMoviesCount = publishedMoviesCount,
        publishedShortsCount = publishedShortsCount,
        activeEventsCount = activeEventsCount,
        activeGroupRoomsCount = activeGroupRoomsCount,
        soundsCount = soundsCount,
        failedUploadJobsCount = failedUploadJobsCount,
        avgAgentDurationMs = avgDuration,
        handoverStatusLabel = statusLabel,
        highlights = highlights
    )
}
