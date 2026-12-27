package com.example

import com.example.data.ai.AdminAvailabilityMode
import com.example.data.ai.AdminContactPolicy
import com.example.data.ai.AgentControlState
import com.example.data.ai.AgentRunReport
import com.example.data.ai.AiAgentId
import com.example.data.ai.AiHandoverMode
import com.example.data.ai.AiHandoverPolicyDoc
import com.example.data.ai.OperationsReportPeriod
import com.example.data.ai.OrchestratorContextSnapshot
import com.example.data.ai.ZpwAiOrchestrator
import com.example.data.ai.buildLiveOperationsReport
import com.example.data.firebase.AdminPolicyDoc
import com.example.data.firebase.FirestoreShortDoc
import com.example.data.firebase.GroupPrivacyMode
import com.example.data.firebase.PlatformEventDoc
import com.example.data.firebase.ShortsSoundDoc
import com.example.data.firebase.SoundLicenseType
import com.example.data.firebase.ZpwDiscoveryAndCreatorEngine
import com.example.data.storage.FileIntegrityReport
import com.example.data.storage.StorageQuotaPolicyDoc
import com.example.data.telemetry.NetworkSnapshot
import com.example.data.telemetry.PerformanceTelemetrySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvancedEcosystemExpansionTest {

    @Test
    fun handoverPolicy_defaultsToManualAndRequiresExplicitConsent() {
        val policy = AiHandoverPolicyDoc()
        assertFalse(policy.handoverActive)
        assertTrue(policy.autoHandoverOnExitDisabled)
        assertEquals(AdminAvailabilityMode.AVAILABLE, policy.parsedAvailability)
        assertEquals(AiHandoverMode.SUPERVISED, policy.parsedHandoverMode)
        assertEquals(AdminContactPolicy.FRIEND_REQUEST_REQUIRED, policy.parsedContactPolicy)
        assertEquals(13, policy.authorizedAgentsSet.size)

        val activated = policy.copy(
            availabilityMode = AdminAvailabilityMode.AI_HANDOVER_ACTIVE.id,
            handoverActive = true
        )
        assertEquals(
            "AI Management Handover Activated. Your authorised AI agents will manage their assigned responsibilities.",
            activated.bannerMessage()
        )
    }

    @Test
    fun liveOperationsReport_computesStrictlyFromRealRunsAndCounts() {
        val now = 10_000_000L
        val recentRun = AgentRunReport(
            runId = "r1",
            agentId = AiAgentId.GUARDIAN,
            executedAtMs = now - 60_000L,
            durationMs = 420L,
            usedGeminiAi = true,
            modelUsed = "gemini-4-hydrogen",
            status = "completed",
            healthScoreLabel = "OK",
            summary = "Healthy",
            findings = emptyList(),
            recommendations = emptyList(),
            localChecksSummary = "pass"
        )
        val oldRun = recentRun.copy(
            runId = "r_old",
            executedAtMs = now - (40L * 24L * 3_600_000L),
            status = "failed"
        )
        val report = buildLiveOperationsReport(
            period = OperationsReportPeriod.DAILY,
            nowMs = now,
            handoverPolicy = AiHandoverPolicyDoc(),
            runHistory = listOf(recentRun, oldRun),
            pendingApprovalsCount = 2,
            openModerationReportsCount = 1,
            publishedMoviesCount = 5,
            publishedShortsCount = 9,
            activeEventsCount = 2,
            activeGroupRoomsCount = 3,
            soundsCount = 4,
            failedUploadJobsCount = 0
        )
        assertEquals(1, report.totalAgentRuns)
        assertEquals(1, report.successfulRuns)
        assertEquals(0, report.failedRuns)
        assertEquals(420L, report.avgAgentDurationMs)
        assertEquals(2, report.pendingApprovalsCount)
        assertTrue(report.highlights.any { it.contains("5 movie(s)") })
    }

    @Test
    fun trendingHashtags_capsRepeatedAuthorPostsForAntiSpam() {
        val spammerShorts = List(6) {
            FirestoreShortDoc(id = "sp_$it", authorUid = "spam_1", caption = "Watch #cinema", likesCount = 100)
        }
        val genuineShorts = listOf(
            FirestoreShortDoc(id = "g1", authorUid = "u1", caption = "Love #lahore", likesCount = 10),
            FirestoreShortDoc(id = "g2", authorUid = "u2", caption = "Night #lahore", likesCount = 12),
            FirestoreShortDoc(id = "g3", authorUid = "u3", caption = "Dawn #lahore", likesCount = 15)
        )
        val trends = ZpwDiscoveryAndCreatorEngine.computeTrendingHashtags(spammerShorts + genuineShorts)
        val cinema = trends.first { it.tag == "#cinema" }
        val lahore = trends.first { it.tag == "#lahore" }
        assertEquals(2, cinema.shortCount)
        assertEquals(1, cinema.uniqueAuthors)
        assertEquals(3, lahore.shortCount)
        assertEquals(3, lahore.uniqueAuthors)
    }

    @Test
    fun creatorAchievements_zeroFakeStatsAndRespectsThresholds() {
        val empty = ZpwDiscoveryAndCreatorEngine.computeCreatorAchievements(
            userUid = "creator_1",
            allShorts = emptyList(),
            allSounds = emptyList(),
            friendshipsCount = 0
        )
        assertTrue(empty.none { it.unlocked })
        assertTrue(empty.all { it.currentValue == 0L })

        val shorts = listOf(
            FirestoreShortDoc(id = "s1", authorUid = "creator_1", likesCount = 12, commentsCount = 5)
        )
        val sounds = listOf(
            ShortsSoundDoc(id = "snd_1", creatorUid = "creator_1", licenseType = SoundLicenseType.ORIGINAL_ONLY.id)
        )
        val earned = ZpwDiscoveryAndCreatorEngine.computeCreatorAchievements(
            userUid = "creator_1",
            allShorts = shorts,
            allSounds = sounds,
            friendshipsCount = 3
        ).associateBy { it.id }

        assertTrue(earned["first_short"]!!.unlocked)
        assertFalse(earned["active_creator_5"]!!.unlocked)
        assertTrue(earned["appreciated_10_likes"]!!.unlocked)
        assertTrue(earned["conversation_starter"]!!.unlocked)
        assertTrue(earned["sound_contributor"]!!.unlocked)
        assertTrue(earned["community_connector"]!!.unlocked)
    }

    @Test
    fun soundCopyrightAndEventCountdownRules() {
        val originalOnly = ShortsSoundDoc(
            licenseType = SoundLicenseType.ORIGINAL_ONLY.id,
            allowReuse = true,
            isActive = true
        )
        assertFalse(originalOnly.canReuseInShort)

        val reusable = ShortsSoundDoc(
            licenseType = SoundLicenseType.REUSABLE_PERMITTED.id,
            allowReuse = true,
            isActive = true
        )
        assertTrue(reusable.canReuseInShort)

        val now = 1_000_000L
        val upcoming = PlatformEventDoc(startAtMs = now + 90_000L, endAtMs = now + 3_600_000L)
        assertEquals("1m 30s left", upcoming.countdownLabel(now))

        val liveEvent = PlatformEventDoc(
            startAtMs = now - 5_000L,
            endAtMs = now + 60_000L,
            streamUrl = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
        )
        assertEquals("LIVE NOW", liveEvent.countdownLabel(now))

        val startedNoStream = PlatformEventDoc(startAtMs = now - 5_000L, endAtMs = now + 60_000L)
        assertEquals("Started", startedNoStream.countdownLabel(now))
        assertEquals(GroupPrivacyMode.FRIENDS_ONLY, GroupPrivacyMode.fromId("unknown"))
    }

    @Test
    fun selfTest_reports14PassingChecksIncludingHandoverAndEcosystemGuards() {
        val orchestrator = ZpwAiOrchestrator()
        val agents = AiAgentId.entries.associateWith { AgentControlState(it) }
        val ctx = OrchestratorContextSnapshot(
            movies = emptyList(),
            builtInMovieCount = 5,
            adminPolicy = AdminPolicyDoc(maxAdmins = 1, hlsStreamEnabled = true, hlsRequireSignedTokens = true),
            adminSeats = emptyList(),
            isServerOnline = true,
            serverLatencyMs = 42L,
            telemetry = PerformanceTelemetrySnapshot(),
            network = NetworkSnapshot(
                isConnected = true,
                isMetered = false,
                transportLabel = "WIFI",
                downstreamKbps = 25_000,
                recommendedMaxHeightPx = 1080
            ),
            totalWatchlistItems = 0,
            totalOfflineDownloads = 0,
            totalReviews = 0,
            recentErrorsCount = 0,
            openReportsCount = 0,
            totalShortsCount = 0,
            pendingUploadJobsCount = 0,
            failedUploadJobsCount = 0,
            fileIntegrityReport = FileIntegrityReport(),
            storageQuotaPolicy = StorageQuotaPolicyDoc(freeTierOnly = true, allowPaidOverages = false)
        )
        val report = orchestrator.runFullSystemSelfTest(
            agents = agents,
            ctx = ctx,
            linkedSocialPagesCount = 2
        )
        assertEquals(18, report.items.size)
        assertTrue(report.items.any { it.id == "ai_handover_policy" && it.status == "PASS" })
        assertTrue(report.items.any { it.id == "ecosystem_realtime_modules" && it.status == "PASS" })
        assertTrue(report.items.any { it.id == "download_engine_integrity" && it.status == "PASS" })
        assertTrue(report.items.any { it.id == "android_deeplinks_and_adaptive_ui" && it.status == "PASS" })
        assertTrue(report.items.any { it.id == "sfx_library_and_engine" && it.status == "PASS" })
        assertTrue(report.items.any { it.id == "vfx_and_animation_settings" && it.status == "PASS" })
        assertEquals(0, report.failedCount)
    }

    @Test
    fun emptyOperationsReport_hasNullAvgDuration() {
        val report = buildLiveOperationsReport(
            period = OperationsReportPeriod.WEEKLY,
            nowMs = 1_000_000L,
            handoverPolicy = AiHandoverPolicyDoc(),
            runHistory = emptyList(),
            pendingApprovalsCount = 0,
            openModerationReportsCount = 0,
            publishedMoviesCount = 0,
            publishedShortsCount = 0,
            activeEventsCount = 0,
            activeGroupRoomsCount = 0,
            soundsCount = 0,
            failedUploadJobsCount = 0
        )
        assertNull(report.avgAgentDurationMs)
    }

    @Test
    fun downloadEngine_formatsSizesEtaAndExactOfflineMessages() {
        assertEquals(
            "Internet connection required to download.",
            com.example.data.streaming.OfflineMovieDownloadManager.MSG_INTERNET_REQUIRED
        )
        assertEquals(
            "Your internet connection was interrupted. Reconnect to continue downloading.",
            com.example.data.streaming.OfflineMovieDownloadManager.MSG_INTERNET_INTERRUPTED
        )
        assertEquals("512 B", com.example.data.streaming.OfflineMovieDownloadManager.formatBytes(512L))
        assertEquals("2 KB", com.example.data.streaming.OfflineMovieDownloadManager.formatBytes(2_048L))
        assertEquals("1.5 MB", com.example.data.streaming.OfflineMovieDownloadManager.formatBytes(1_572_864L))
        assertEquals("1m 30s left", com.example.data.streaming.OfflineMovieDownloadManager.formatEta(90L))
        assertEquals("", com.example.data.streaming.OfflineMovieDownloadManager.formatEta(null))

        val partial = com.example.data.streaming.DownloadTaskState(
            movieId = "m1",
            title = "Lahore Dusk",
            hlsManifestUrl = "https://example.com/a.mp4",
            status = com.example.data.streaming.DownloadTaskStatus.ACTIVE,
            downloadedBytes = 500L,
            totalBytes = 1000L
        )
        assertEquals(50, partial.progressPercent)

        val done = partial.copy(status = com.example.data.streaming.DownloadTaskStatus.COMPLETED)
        assertEquals(100, done.progressPercent)
    }
}
