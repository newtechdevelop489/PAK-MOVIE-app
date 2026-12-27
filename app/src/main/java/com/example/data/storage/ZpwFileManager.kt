package com.example.data.storage

import com.example.data.firebase.FirestoreMovieDoc
import com.example.data.firebase.FirestoreShortDoc
import com.example.data.firebase.MovieUploadJobDoc
import com.example.data.firebase.OfflineDownloadDoc
import java.io.File
import java.security.MessageDigest
import java.util.Locale

/**
 * Single central file management & integrity engine for ZindaPakWatch.
 * Handles:
 * - Format & free-tier quota validation (strictly free-tier only, never activates paid billing)
 * - SHA-256 checksum computation & verification
 * - Duplicate, missing, corrupted, orphaned & broken-reference detection
 * - DB-to-storage synchronization verification
 * - Safe version backup planning before replacing any file (zero silent overwrites/deletions)
 */
object ZpwFileManager {

    private const val BYTES_PER_MB = 1024L * 1024L

    fun computeSha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).joinToString("") { "%02x".format(it) }
    }

    fun computeSha256HexForString(value: String): String =
        computeSha256Hex(value.toByteArray(Charsets.UTF_8))

    fun computeSha256ForFile(file: File): String? {
        if (!file.exists() || !file.isFile) return null
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(16 * 1024)
                var read = input.read(buf)
                while (read != -1) {
                    digest.update(buf, 0, read)
                    read = input.read(buf)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    fun normalizeFileName(raw: String): String =
        raw.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9._-]"), "_")

    fun extensionOf(fileName: String): String =
        fileName.substringAfterLast('.', "").lowercase(Locale.US)

    fun evaluateFreeTierGuard(
        usedBytes: Long,
        policy: StorageQuotaPolicyDoc
    ): QuotaGuardResult {
        val safeUsed = usedBytes.coerceAtLeast(0L)
        val limitBytes = (policy.firestoreFreeLimitMb.coerceAtLeast(1L)) * BYTES_PER_MB
        val usedPct = ((safeUsed.toDouble() / limitBytes.toDouble()) * 100.0).coerceAtLeast(0.0)
        val alternatives = listOf(
            "Keep large feature videos as verified HTTPS HLS manifests instead of binary DB storage.",
            "Archive or review duplicate/unused assets (requires explicit Admin approval).",
            "Compress posters/thumbnails to WebP/optimized JPEG before cataloging."
        )
        return when {
            usedPct >= policy.hardStopThresholdPercent -> QuotaGuardResult(
                level = QuotaGuardLevel.BLOCKED,
                usedBytes = safeUsed,
                limitBytes = limitBytes,
                usedPercent = usedPct,
                message = String.format(
                    Locale.US,
                    "FREE-TIER HARD STOP: %.1f%% of %d MB free quota used (stop threshold %d%%). Non-essential writes paused to prevent charges.",
                    usedPct,
                    policy.firestoreFreeLimitMb,
                    policy.hardStopThresholdPercent
                ),
                safeAlternatives = alternatives
            )
            usedPct >= policy.alertThresholdPercent -> QuotaGuardResult(
                level = QuotaGuardLevel.WARNING,
                usedBytes = safeUsed,
                limitBytes = limitBytes,
                usedPercent = usedPct,
                message = String.format(
                    Locale.US,
                    "FREE-TIER WARNING: %.1f%% of %d MB free quota used (alert threshold %d%%). Review duplicates & external HLS hosting.",
                    usedPct,
                    policy.firestoreFreeLimitMb,
                    policy.alertThresholdPercent
                ),
                safeAlternatives = alternatives
            )
            else -> QuotaGuardResult(
                level = QuotaGuardLevel.OK,
                usedBytes = safeUsed,
                limitBytes = limitBytes,
                usedPercent = usedPct,
                message = String.format(
                    Locale.US,
                    "Free-tier healthy: %.1f%% of %d MB tracked quota used (paid overages disabled).",
                    usedPct,
                    policy.firestoreFreeLimitMb
                ),
                safeAlternatives = emptyList()
            )
        }
    }

    fun validateUploadFile(
        fileName: String,
        category: MediaCategory,
        sizeBytes: Long,
        urlOrPath: String,
        policy: StorageQuotaPolicyDoc,
        currentUsedBytes: Long
    ): FileValidationResult {
        val trimmedName = fileName.trim()
        if (trimmedName.isEmpty()) {
            return FileValidationResult(false, "File name cannot be empty.")
        }
        if (sizeBytes < 0L) {
            return FileValidationResult(false, "File size cannot be negative.")
        }
        val ext = extensionOf(trimmedName)
        if (ext.isNotEmpty() && ext !in category.allowedExtensions) {
            return FileValidationResult(
                isValid = false,
                errorMessage = "Unsupported format '.$ext' for ${category.displayName}. Allowed: ${category.allowedExtensions.joinToString()}."
            )
        }
        val maxSingleBytes = policy.maxSingleFileMb.coerceAtLeast(1L) * BYTES_PER_MB
        if (sizeBytes > maxSingleBytes && !policy.externalCdnConfigured) {
            return FileValidationResult(
                isValid = false,
                errorMessage = "File exceeds free-tier single-file guard (${policy.maxSingleFileMb} MB). External CDN is not configured; use a verified HTTPS HLS stream URL instead."
            )
        }
        val projectedGuard = evaluateFreeTierGuard(currentUsedBytes + sizeBytes, policy)
        if (policy.freeTierOnly && projectedGuard.level == QuotaGuardLevel.BLOCKED) {
            return FileValidationResult(
                isValid = false,
                errorMessage = projectedGuard.message
            )
        }
        val trimmedUrl = urlOrPath.trim()
        if (trimmedUrl.startsWith("http://", ignoreCase = true)) {
            return FileValidationResult(
                isValid = false,
                errorMessage = "Insecure HTTP URL rejected. Remote streams/assets must use HTTPS."
            )
        }
        val warning = if (projectedGuard.level == QuotaGuardLevel.WARNING) projectedGuard.message else null
        return FileValidationResult(isValid = true, warningMessage = warning)
    }

    fun planVersionBackupForReplace(
        existing: ManagedFileDoc,
        newFileName: String,
        newSizeBytes: Long,
        newStoragePath: String,
        newPublicUrl: String,
        newChecksum: String,
        actorUid: String,
        backupVersionId: String,
        reason: String = "Previous version preserved before file replacement"
    ): Pair<ManagedFileDoc, FileVersionBackupDoc> {
        val backup = FileVersionBackupDoc(
            id = backupVersionId,
            fileId = existing.id,
            versionNumber = existing.versionNumber,
            fileName = existing.fileName,
            sizeBytes = existing.sizeBytes,
            storagePath = existing.storagePath,
            publicUrl = existing.publicUrl,
            sha256Checksum = existing.sha256Checksum,
            reason = reason,
            backedUpBy = actorUid
        )
        val updated = existing.copy(
            fileName = newFileName.trim(),
            normalizedName = normalizeFileName(newFileName),
            formatLabel = extensionOf(newFileName).uppercase(Locale.US).ifBlank { existing.formatLabel },
            sizeBytes = newSizeBytes.coerceAtLeast(0L),
            storagePath = newStoragePath.ifBlank { existing.storagePath },
            publicUrl = newPublicUrl.ifBlank { existing.publicUrl },
            sha256Checksum = newChecksum,
            processingStatus = FileProcessingStatus.READY.id,
            integrityStatus = if (newChecksum.isNotBlank()) FileIntegrityStatus.VERIFIED.id else FileIntegrityStatus.UNCHECKED.id,
            versionNumber = existing.versionNumber + 1,
            backupVersionId = backupVersionId,
            available = true
        )
        return updated to backup
    }

    fun auditSyncAndIntegrity(
        managedFiles: List<ManagedFileDoc>,
        movies: List<FirestoreMovieDoc>,
        shorts: List<FirestoreShortDoc>,
        offlineDownloads: List<OfflineDownloadDoc>,
        uploadJobs: List<MovieUploadJobDoc>,
        policy: StorageQuotaPolicyDoc,
        localFileExists: (String) -> Boolean = { path -> File(path).exists() }
    ): FileIntegrityReport {
        val movieIds = movies.map { it.id }.toSet()
        val shortIds = shorts.map { it.id }.toSet()
        val downloadIds = offlineDownloads.map { it.movieId }.toSet()
        val jobIds = uploadJobs.map { it.id }.toSet()

        val missing = mutableListOf<ManagedFileDoc>()
        val broken = mutableListOf<ManagedFileDoc>()
        val corrupted = mutableListOf<ManagedFileDoc>()
        val orphaned = mutableListOf<ManagedFileDoc>()
        val syncIssues = mutableListOf<StorageSyncIssue>()

        managedFiles.forEach { f ->
            if (f.integrityStatus == FileIntegrityStatus.CHECKSUM_MISMATCH.id) {
                corrupted += f
                syncIssues += StorageSyncIssue(
                    issueType = "CHECKSUM_MISMATCH",
                    targetId = f.id,
                    title = "Integrity mismatch: ${f.fileName}",
                    detail = "Recorded SHA-256 checksum failed verification. Restore backup version or re-upload.",
                    severity = "HIGH"
                )
            }
            val isLocalPath = f.storagePath.startsWith("/")
            val hasRemoteHttps = f.publicUrl.startsWith("https://")
            val isMissingRef = f.processingStatus == FileProcessingStatus.READY.id &&
                !hasRemoteHttps &&
                (f.storagePath.isBlank() || (isLocalPath && !localFileExists(f.storagePath)))
            if (isMissingRef || !f.available) {
                missing += f
            }
            if (f.publicUrl.startsWith("http://", ignoreCase = true)) {
                broken += f
                syncIssues += StorageSyncIssue(
                    issueType = "NON_HTTPS_URL",
                    targetId = f.id,
                    title = "Insecure URL: ${f.fileName}",
                    detail = "Asset uses http:// instead of https://.",
                    severity = "HIGH"
                )
            }
            when (f.linkedRecordType.lowercase(Locale.US)) {
                "movie" -> if (f.linkedRecordId.isNotBlank() && f.linkedRecordId !in movieIds) {
                    broken += f
                    syncIssues += StorageSyncIssue(
                        issueType = "BROKEN_REF",
                        targetId = f.id,
                        title = "Broken movie link: ${f.fileName}",
                        detail = "References missing movie ID '${f.linkedRecordId}'.",
                        severity = "WARNING"
                    )
                }
                "short" -> if (f.linkedRecordId.isNotBlank() && f.linkedRecordId !in shortIds) {
                    broken += f
                    syncIssues += StorageSyncIssue(
                        issueType = "BROKEN_REF",
                        targetId = f.id,
                        title = "Broken short link: ${f.fileName}",
                        detail = "References missing short ID '${f.linkedRecordId}'.",
                        severity = "WARNING"
                    )
                }
                "download" -> if (f.linkedRecordId.isNotBlank() && f.linkedRecordId !in downloadIds) {
                    orphaned += f
                }
                "upload_job" -> if (f.linkedRecordId.isNotBlank() && f.linkedRecordId !in jobIds) {
                    orphaned += f
                }
                "", "standalone" -> if (f.processingStatus != FileProcessingStatus.PENDING.id && f.linkedRecordId.isBlank()) {
                    orphaned += f
                }
            }
        }

        // Duplicate detection: first by non-empty SHA-256, else by normalizedName + category
        val dupByHash = managedFiles
            .filter { it.sha256Checksum.isNotBlank() }
            .groupBy { it.sha256Checksum }
            .filter { it.value.size > 1 }
            .map { (hash, docs) ->
                DuplicateFileGroup(
                    matchKey = "sha256:${hash.take(12)}",
                    matchReason = "Identical SHA-256 checksum",
                    fileIds = docs.map { it.id },
                    fileNames = docs.map { it.fileName },
                    totalBytes = docs.sumOf { it.sizeBytes }
                )
            }
        val hashMatchedIds = dupByHash.flatMap { it.fileIds }.toSet()
        val dupByName = managedFiles
            .filter { it.id !in hashMatchedIds }
            .groupBy { "${it.category}:${it.normalizedName.ifBlank { normalizeFileName(it.fileName) }}" }
            .filter { it.value.size > 1 }
            .map { (key, docs) ->
                DuplicateFileGroup(
                    matchKey = key,
                    matchReason = "Duplicate filename in same category",
                    fileIds = docs.map { it.id },
                    fileNames = docs.map { it.fileName },
                    totalBytes = docs.sumOf { it.sizeBytes }
                )
            }
        val duplicateGroups = dupByHash + dupByName

        // DB-to-storage sync check: movies & shorts without a managedFiles catalog record
        val indexedMovieIds = managedFiles.filter { it.linkedRecordType == "movie" }.map { it.linkedRecordId }.toSet()
        val indexedShortIds = managedFiles.filter { it.linkedRecordType == "short" }.map { it.linkedRecordId }.toSet()
        movies.filter { it.id.isNotBlank() && it.id !in indexedMovieIds }.take(15).forEach { m ->
            syncIssues += StorageSyncIssue(
                issueType = "MISSING_CATALOG_ENTRY",
                targetId = m.id,
                title = "Unindexed movie: ${m.title}",
                detail = "Movie exists in Firestore without a central managedFiles record.",
                severity = "INFO"
            )
        }
        shorts.filter { it.id.isNotBlank() && it.id !in indexedShortIds }.take(15).forEach { s ->
            syncIssues += StorageSyncIssue(
                issueType = "MISSING_CATALOG_ENTRY",
                targetId = s.id,
                title = "Unindexed Short: ${s.title}",
                detail = "Short exists in Firestore without a central managedFiles record.",
                severity = "INFO"
            )
        }

        val totalBytes = managedFiles.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val guard = evaluateFreeTierGuard(totalBytes, policy)

        return FileIntegrityReport(
            totalTrackedFiles = managedFiles.size,
            totalTrackedBytes = totalBytes,
            missingFiles = missing.distinctBy { it.id },
            brokenReferences = broken.distinctBy { it.id },
            corruptedFiles = corrupted.distinctBy { it.id },
            orphanedFiles = orphaned.distinctBy { it.id },
            duplicateGroups = duplicateGroups,
            syncIssues = syncIssues,
            freeTierGuard = guard
        )
    }

    fun buildAnalytics(
        managedFiles: List<ManagedFileDoc>,
        uploadJobs: List<MovieUploadJobDoc>,
        policy: StorageQuotaPolicyDoc,
        availableDeviceBytes: Long
    ): FileStorageAnalytics {
        val grouped = managedFiles.groupBy { MediaCategory.fromId(it.category) }
        val categoryUsage = MediaCategory.entries.mapNotNull { cat ->
            val items = grouped[cat].orEmpty()
            if (items.isEmpty()) null
            else FileCategoryUsage(
                category = cat,
                fileCount = items.size,
                totalBytes = items.sumOf { it.sizeBytes.coerceAtLeast(0L) }
            )
        }.sortedByDescending { it.totalBytes }

        val totalTrackedBytes = managedFiles.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val activeJobs = uploadJobs.count {
            it.stage in setOf("queued", "validating", "analyzing_ai", "processing_hls", "paused")
        }
        val failedJobs = uploadJobs.count { it.stage == "failed" }
        val unavailable = managedFiles.count { !it.available }

        return FileStorageAnalytics(
            totalFiles = managedFiles.size,
            totalTrackedBytes = totalTrackedBytes,
            availableDeviceBytes = availableDeviceBytes.coerceAtLeast(0L),
            activeProcessingCount = activeJobs,
            failedUploadCount = failedJobs,
            unavailableFilesCount = unavailable,
            categoryUsage = categoryUsage,
            freeTierGuard = evaluateFreeTierGuard(totalTrackedBytes, policy)
        )
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
            safe >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
            safe >= 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            else -> "$safe B"
        }
    }
}
