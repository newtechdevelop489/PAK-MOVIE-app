package com.example

import com.example.data.ai.AgentControlState
import com.example.data.ai.AiAgentId
import com.example.data.ai.OrchestratorContextSnapshot
import com.example.data.ai.ZpwAiOrchestrator
import com.example.data.firebase.AdminPolicyDoc
import com.example.data.firebase.AdminSeatDoc
import com.example.data.firebase.FirestoreMovieDoc
import com.example.data.firebase.FirestoreShortDoc
import com.example.data.storage.FileIntegrityStatus
import com.example.data.storage.FileProcessingStatus
import com.example.data.storage.ManagedFileDoc
import com.example.data.storage.MediaCategory
import com.example.data.storage.QuotaGuardLevel
import com.example.data.storage.StorageQuotaPolicyDoc
import com.example.data.storage.ZpwFileManager
import com.example.data.telemetry.NetworkSnapshot
import com.example.data.telemetry.PerformanceTelemetrySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FileAndAgentUpgradeTest {

    @Test
    fun fileManager_sha256AndValidation_enforceFormatHttpsAndFreeTierLimits() {
        val hashA = ZpwFileManager.computeSha256HexForString("lahore_dusk.m3u8")
        val hashB = ZpwFileManager.computeSha256HexForString("lahore_dusk.m3u8")
        assertEquals(64, hashA.length)
        assertEquals(hashA, hashB)

        val policy = StorageQuotaPolicyDoc(
            freeTierOnly = true,
            allowPaidOverages = false,
            firestoreFreeLimitMb = 100L,
            alertThresholdPercent = 75,
            hardStopThresholdPercent = 90,
            maxSingleFileMb = 50L
        )

        // Unsupported format blocked
        val badExt = ZpwFileManager.validateUploadFile(
            fileName = "script.exe",
            category = MediaCategory.MOVIES,
            sizeBytes = 1024L,
            urlOrPath = "https://cdn.example/a.m3u8",
            policy = policy,
            currentUsedBytes = 0L
        )
        assertFalse(badExt.isValid)

        // Insecure HTTP rejected
        val badHttp = ZpwFileManager.validateUploadFile(
            fileName = "poster.webp",
            category = MediaCategory.POSTERS,
            sizeBytes = 1024L,
            urlOrPath = "http://insecure.example/poster.webp",
            policy = policy,
            currentUsedBytes = 0L
        )
        assertFalse(badHttp.isValid)

        // Single-file free-tier limit enforced when external CDN not configured
        val tooBig = ZpwFileManager.validateUploadFile(
            fileName = "raw_4k.mp4",
            category = MediaCategory.MOVIES,
            sizeBytes = 80L * 1024L * 1024L,
            urlOrPath = "",
            policy = policy,
            currentUsedBytes = 0L
        )
        assertFalse(tooBig.isValid)

        // Quota guard transitions: OK -> WARNING -> BLOCKED
        assertEquals(QuotaGuardLevel.OK, ZpwFileManager.evaluateFreeTierGuard(10L * 1024L * 1024L, policy).level)
        assertEquals(QuotaGuardLevel.WARNING, ZpwFileManager.evaluateFreeTierGuard(80L * 1024L * 1024L, policy).level)
        assertEquals(QuotaGuardLevel.BLOCKED, ZpwFileManager.evaluateFreeTierGuard(92L * 1024L * 1024L, policy).level)

        // Hard stop blocks additional writes
        val blockedUpload = ZpwFileManager.validateUploadFile(
            fileName = "poster_ok.webp",
            category = MediaCategory.POSTERS,
            sizeBytes = 2L * 1024L * 1024L,
            urlOrPath = "https://cdn.example/p.webp",
            policy = policy,
            currentUsedBytes = 90L * 1024L * 1024L
        )
        assertFalse(blockedUpload.isValid)
    }

    @Test
    fun fileManager_syncIntegrityAndBackupReplace_detectDuplicatesCorruptedMissingAndBrokenRefs() {
        val dupHash = ZpwFileManager.computeSha256HexForString("same-bytes")
        val files = listOf(
            ManagedFileDoc(
                id = "f1",
                fileName = "poster_a.webp",
                category = MediaCategory.POSTERS.id,
                sizeBytes = 1024L,
                publicUrl = "https://cdn.example/a.webp",
                sha256Checksum = dupHash,
                linkedRecordType = "movie",
                linkedRecordId = "m1",
                processingStatus = FileProcessingStatus.READY.id,
                integrityStatus = FileIntegrityStatus.VERIFIED.id,
                available = true
            ),
            ManagedFileDoc(
                id = "f2",
                fileName = "poster_copy.webp",
                category = MediaCategory.POSTERS.id,
                sizeBytes = 1024L,
                publicUrl = "https://cdn.example/b.webp",
                sha256Checksum = dupHash,
                linkedRecordType = "movie",
                linkedRecordId = "missing_movie",
                processingStatus = FileProcessingStatus.READY.id,
                integrityStatus = FileIntegrityStatus.CHECKSUM_MISMATCH.id,
                available = false
            )
        )
        val movies = listOf(
            FirestoreMovieDoc(id = "m1", title = "Lahore Dusk", pillar = "Movies"),
            FirestoreMovieDoc(id = "m_unindexed", title = "Hunza Horizon", pillar = "Movies")
        )
        val shorts = listOf(
            FirestoreShortDoc(id = "s_unindexed", title = "Clip 1")
        )
        val policy = StorageQuotaPolicyDoc(firestoreFreeLimitMb = 100L)

        val report = ZpwFileManager.auditSyncAndIntegrity(
            managedFiles = files,
            movies = movies,
            shorts = shorts,
            offlineDownloads = emptyList(),
            uploadJobs = emptyList(),
            policy = policy,
            localFileExists = { false }
        )

        assertEquals(2, report.totalTrackedFiles)
        assertEquals(1, report.duplicateGroups.size)
        assertEquals(1, report.corruptedFiles.size)
        assertEquals(1, report.missingFiles.size)
        assertEquals(1, report.brokenReferences.size)
        assertTrue(report.syncIssues.any { it.issueType == "MISSING_CATALOG_ENTRY" && it.targetId == "m_unindexed" })
        assertTrue(report.syncIssues.any { it.issueType == "MISSING_CATALOG_ENTRY" && it.targetId == "s_unindexed" })

        val (updated, backup) = ZpwFileManager.planVersionBackupForReplace(
            existing = files.first(),
            newFileName = "poster_a_v2.webp",
            newSizeBytes = 2048L,
            newStoragePath = "media/posters/poster_a_v2.webp",
            newPublicUrl = "https://cdn.example/a_v2.webp",
            newChecksum = "new_hash_123",
            actorUid = "admin_1",
            backupVersionId = "v1_bak"
        )
        assertEquals(2, updated.versionNumber)
        assertEquals("v1_bak", updated.backupVersionId)
        assertEquals("poster_a.webp", backup.fileName)
        assertEquals(1, backup.versionNumber)
    }

    @Test
    fun orchestrator_enforcesHandoffLoopGuardDedupAndFileAwarePreChecks() {
        val orchestrator = ZpwAiOrchestrator(maxDelegationHops = 2)
        val agents = AiAgentId.entries.associateWith { AgentControlState(it) }

        // Inventory covers exact 13 existing agents
        val inventory = orchestrator.buildAgentAuditInventory(agents, externalCdnConfigured = false)
        assertEquals(13, inventory.size)
        assertTrue(inventory.first { it.agentId == AiAgentId.STREAM_AI }.limitations.contains("External CDN"))

        // Self-delegation ignored
        assertNull(orchestrator.evaluateHandoff("t1", AiAgentId.GUARDIAN, "guardian", "self", "test", 0, agents))

        // First valid handoff accepted
        val h1 = orchestrator.evaluateHandoff("t1", AiAgentId.GUARDIAN, "stream_ai", "check buffer", "Buffering spike", 0, agents)
        assertNotNull(h1)
        assertEquals("ACCEPTED", h1!!.status)
        assertEquals(1, h1.hopCount)

        // Duplicate handoff rejected
        val dup = orchestrator.evaluateHandoff("t2", AiAgentId.GUARDIAN, "stream_ai", "check buffer", "Buffering spike", 0, agents)
        assertEquals("SKIPPED_DEDUP", dup!!.status)

        // Infinite loop blocked at maxHops
        val looped = orchestrator.evaluateHandoff("t3", AiAgentId.STREAM_AI, "database_intelligence", "deep dive", "Loop check", 2, agents)
        assertEquals("SKIPPED_LOOP_GUARD", looped!!.status)

        // Disabled target blocked
        val disabledAgents = agents + (AiAgentId.SECURITY_SENTINEL to AgentControlState(AiAgentId.SECURITY_SENTINEL, enabled = false))
        val skippedDisabled = orchestrator.evaluateHandoff("t4", AiAgentId.GUARDIAN, "security_sentinel", "audit", "Disabled test", 0, disabledAgents)
        assertEquals("SKIPPED_DISABLED", skippedDisabled!!.status)

        // Restart clears dedup cache for that agent
        orchestrator.restartAgent(AiAgentId.GUARDIAN)
        val afterRestart = orchestrator.evaluateHandoff("t5", AiAgentId.GUARDIAN, "stream_ai", "check buffer", "Buffering spike", 0, agents)
        assertEquals("ACCEPTED", afterRestart!!.status)

        // File integrity & free-tier hard stop propagate into GUARDIAN / SECURITY_SENTINEL / MEDIA_PROCESSING_AI pre-checks
        val policy = StorageQuotaPolicyDoc(firestoreFreeLimitMb = 100L, hardStopThresholdPercent = 90)
        val report = ZpwFileManager.auditSyncAndIntegrity(
            managedFiles = listOf(
                ManagedFileDoc(
                    id = "c1",
                    fileName = "corrupt.m3u8",
                    category = MediaCategory.MOVIES.id,
                    sizeBytes = 95L * 1024L * 1024L,
                    integrityStatus = FileIntegrityStatus.CHECKSUM_MISMATCH.id,
                    available = true
                )
            ),
            movies = emptyList(),
            shorts = emptyList(),
            offlineDownloads = emptyList(),
            uploadJobs = emptyList(),
            policy = policy
        )
        val ctx = OrchestratorContextSnapshot(
            movies = emptyList(),
            builtInMovieCount = 8,
            adminPolicy = AdminPolicyDoc(hlsStreamEnabled = true, hlsRequireSignedTokens = true),
            adminSeats = listOf(AdminSeatDoc(seatNumber = 1)),
            isServerOnline = true,
            serverLatencyMs = 30L,
            telemetry = PerformanceTelemetrySnapshot(),
            network = NetworkSnapshot(),
            totalWatchlistItems = 0,
            totalOfflineDownloads = 0,
            totalReviews = 0,
            recentErrorsCount = 0,
            fileIntegrityReport = report,
            storageQuotaPolicy = policy
        )

        val (gText, gApprovals) = orchestrator.runDeterministicPreCheck(AiAgentId.GUARDIAN, ctx)
        assertTrue(gText.contains("BLOCKED"))
        assertTrue(gApprovals.any { it.actionType == "FREE_TIER_QUOTA_REVIEW" })

        val (_, secApprovals) = orchestrator.runDeterministicPreCheck(AiAgentId.SECURITY_SENTINEL, ctx)
        assertTrue(secApprovals.any { it.actionType == "SECURITY_CHECKSUM_ALERT" })

        val (_, mediaApprovals) = orchestrator.runDeterministicPreCheck(AiAgentId.MEDIA_PROCESSING_AI, ctx)
        assertTrue(mediaApprovals.any { it.actionType == "REPAIR_MISSING_OR_CORRUPTED_MEDIA" })
    }
}
