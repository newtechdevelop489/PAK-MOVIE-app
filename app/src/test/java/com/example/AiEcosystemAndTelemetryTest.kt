package com.example

import com.example.data.ai.AiAgentId
import com.example.data.ai.AiPrivacyRedactor
import com.example.data.ai.OrchestratorContextSnapshot
import com.example.data.ai.ZpwAiOrchestrator
import com.example.data.firebase.AdminPolicyDoc
import com.example.data.firebase.AdminRole
import com.example.data.firebase.AdminSeatDoc
import com.example.data.firebase.FirestoreMovieDoc
import com.example.data.telemetry.NetworkSnapshot
import com.example.data.telemetry.PerformanceTelemetrySnapshot
import com.example.data.telemetry.ZpwPerformanceTelemetry
import com.example.ui.navigation.ZpwDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiEcosystemAndTelemetryTest {

    @Test
    fun privacyRedactor_removesSensitiveFields() {
        val raw = "user=alice@example.com Authorization: Bearer abcdef123456.xyz token=supersecret123 uid=A1b2C3d4E5f6G7h8I9j0K1l2M3n4"
        val sanitized = AiPrivacyRedactor.redact(raw)

        assertFalse("Email must be redacted", sanitized.contains("alice@example.com"))
        assertFalse("Bearer token must be redacted", sanitized.contains("abcdef123456"))
        assertFalse("Secret token must be redacted", sanitized.contains("supersecret123"))
        assertFalse("UID must be redacted", sanitized.contains("A1b2C3d4E5f6G7h8I9j0K1l2M3n4"))
        assertTrue(sanitized.contains("[redacted-email]"))
        assertTrue(sanitized.contains("[redacted-token]"))
    }

    @Test
    fun abrGuardrail_neverForces4KOnWeakOrMeteredConnections() {
        assertEquals(360, ZpwPerformanceTelemetry.computeRecommendedMaxHeightPx(isConnected = false, isMetered = false, downstreamKbps = 50_000))
        assertEquals(360, ZpwPerformanceTelemetry.computeRecommendedMaxHeightPx(isConnected = true, isMetered = false, downstreamKbps = 900))
        assertEquals(480, ZpwPerformanceTelemetry.computeRecommendedMaxHeightPx(isConnected = true, isMetered = false, downstreamKbps = 1_800))
        assertEquals(720, ZpwPerformanceTelemetry.computeRecommendedMaxHeightPx(isConnected = true, isMetered = true, downstreamKbps = 35_000))
        assertEquals(1440, ZpwPerformanceTelemetry.computeRecommendedMaxHeightPx(isConnected = true, isMetered = false, downstreamKbps = 15_000))
        assertEquals(2160, ZpwPerformanceTelemetry.computeRecommendedMaxHeightPx(isConnected = true, isMetered = false, downstreamKbps = 30_000))
    }

    @Test
    fun allThirteenAgentsDefined_withUniqueIdsAndPermissions() {
        val agents = AiAgentId.entries
        assertEquals(13, agents.size)
        assertEquals(13, agents.map { it.id }.toSet().size)
        agents.forEach { agent ->
            assertTrue("${agent.name} must define permitted actions", agent.permittedActions.isNotEmpty())
            assertTrue("${agent.name} interval must be positive", agent.defaultIntervalSeconds > 0)
        }
    }

    @Test
    fun orchestratorPreCheck_detectsDuplicatesMetadataAndHlsState() {
        val orchestrator = ZpwAiOrchestrator()
        val ctx = OrchestratorContextSnapshot(
            movies = listOf(
                FirestoreMovieDoc(id = "m1", title = "Lahore Dusk", pillar = "Movies", genre = "Drama", releaseYear = "2026", description = "Short", hlsManifestUrl = "http://insecure.example/a.m3u8"),
                FirestoreMovieDoc(id = "m2", title = "lahore dusk", pillar = "Movies", genre = "", releaseYear = "26", description = "Complete synopsis for the duplicate film entry here.", hlsManifestUrl = "https://stream.example/b.m3u8")
            ),
            builtInMovieCount = 8,
            adminPolicy = AdminPolicyDoc(hlsStreamEnabled = false, hlsRequireSignedTokens = true, adminUids = listOf("admin_uid_1", "admin_uid_2")),
            adminSeats = listOf(AdminSeatDoc(email = "admin1@example.com", seatNumber = 1)),
            isServerOnline = true,
            serverLatencyMs = 42L,
            telemetry = PerformanceTelemetrySnapshot(bufferingEventCount = 3, playbackAttemptCount = 4),
            network = NetworkSnapshot(isConnected = true, isMetered = false, transportLabel = "Wi-Fi", downstreamKbps = 3_200, recommendedMaxHeightPx = 720),
            totalWatchlistItems = 2,
            totalOfflineDownloads = 1,
            totalReviews = 1,
            recentErrorsCount = 1,
            openReportsCount = 2,
            totalShortsCount = 5,
            pendingUploadJobsCount = 3,
            failedUploadJobsCount = 1
        )

        val (mgrSummary, mgrApprovals) = orchestrator.runDeterministicPreCheck(AiAgentId.MOVIE_MANAGER, ctx)
        assertTrue(mgrSummary.contains("Duplicate movie titles detected: 1"))
        assertTrue(mgrApprovals.any { it.actionType == "DEDUP_REVIEW" })

        val (metaSummary, _) = orchestrator.runDeterministicPreCheck(AiAgentId.MOVIE_METADATA, ctx)
        assertTrue(metaSummary.contains("short/incomplete description (<25 chars): 1"))
        assertTrue(metaSummary.contains("non-4-digit release year: 1"))
        assertTrue(metaSummary.contains("non-HTTPS stream URL: 1"))

        val (streamSummary, streamApprovals) = orchestrator.runDeterministicPreCheck(AiAgentId.STREAM_AI, ctx)
        assertTrue(streamSummary.contains("Low device downlink bandwidth"))
        assertTrue(streamApprovals.any { it.actionType == "ENABLE_HLS_STREAM" })

        val (notifySummary, notifyApprovals) = orchestrator.runDeterministicPreCheck(AiAgentId.NOTIFICATION_AI, ctx)
        assertTrue(notifySummary.contains("Published movies ready for release alerts"))
        assertTrue(notifyApprovals.any { it.actionType == "SEND_PLAYBACK_ADVISORY" })

        val (socialSummary, socialApprovals) = orchestrator.runDeterministicPreCheck(AiAgentId.SOCIAL_AI, ctx)
        assertTrue(socialSummary.contains("Open user reports: 2"))
        assertTrue(socialApprovals.any { it.actionType == "REVIEW_OPEN_REPORTS" })

        val (mediaSummary, mediaApprovals) = orchestrator.runDeterministicPreCheck(AiAgentId.MEDIA_PROCESSING_AI, ctx)
        assertTrue(mediaSummary.contains("Failed jobs: 1"))
        assertTrue(mediaApprovals.any { it.actionType == "RETRY_FAILED_UPLOAD_JOBS" })
    }

    @Test
    fun adminRoles_defineSevenRolesWithScopedPermissions() {
        assertEquals(7, AdminRole.entries.size)
        assertEquals(7, AdminRole.entries.map { it.id }.toSet().size)
        assertTrue(AdminRole.SUPER_ADMIN.permissions.contains("roles"))
        assertTrue(AdminRole.COMMUNITY_MANAGER.permissions.contains("community"))
        assertEquals(setOf("analytics"), AdminRole.ANALYTICS_VIEWER.permissions)
        assertEquals(AdminRole.SUPER_ADMIN, AdminRole.fromId("unknown_role"))
        assertEquals(AdminRole.MOVIE_MANAGER, AdminRole.fromId("movie_manager"))
    }

    @Test
    fun destinations_preserveCoreEightAndMapNewRoutesToProfile() {
        assertEquals(8, ZpwDestination.allCoreDestinations.size)
        assertEquals(ZpwDestination.Profile, ZpwDestination.fromRoute(ZpwDestination.ROUTE_AI_CONTROL))
        assertEquals(ZpwDestination.Profile, ZpwDestination.fromRoute(ZpwDestination.ROUTE_PERFORMANCE))
    }
}
