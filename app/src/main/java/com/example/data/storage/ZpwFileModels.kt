package com.example.data.storage

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * Unified media category catalog for ZindaPakWatch's single central file system.
 * Covers all platform assets without creating separate storage backends.
 */
enum class MediaCategory(
    val id: String,
    val displayName: String,
    val folderPath: String,
    val allowedExtensions: Set<String>,
    val adminOnlyUpload: Boolean
) {
    MOVIES("movies", "Movies", "media/movies", setOf("mp4", "mkv", "mov", "webm", "m3u8"), true),
    SHORTS("shorts", "Shorts", "media/shorts", setOf("mp4", "mov", "webm", "m3u8"), false),
    POSTERS("posters", "Posters", "media/posters", setOf("jpg", "jpeg", "png", "webp"), true),
    BACKDROPS("backdrops", "Backdrops", "media/backdrops", setOf("jpg", "jpeg", "png", "webp"), true),
    THUMBNAILS("thumbnails", "Thumbnails", "media/thumbnails", setOf("jpg", "jpeg", "png", "webp"), false),
    TRAILERS("trailers", "Trailers", "media/trailers", setOf("mp4", "webm", "m3u8"), true),
    SUBTITLES("subtitles", "Subtitles", "media/subtitles", setOf("vtt", "srt", "ass"), true),
    AUDIO_TRACKS("audio_tracks", "Audio Tracks", "media/audio", setOf("aac", "mp3", "m4a", "flac", "ogg"), true),
    PROFILE_PICTURES("profile_pictures", "Profile Pictures", "media/profiles", setOf("jpg", "jpeg", "png", "webp"), false),
    CREATOR_IMAGES("creator_images", "Creator Images", "media/creators", setOf("jpg", "jpeg", "png", "webp"), false),
    COMMUNITY_MEDIA("community_media", "Community Media", "media/community", setOf("jpg", "jpeg", "png", "webp", "mp4"), false),
    OTHER("other", "Other Assets", "media/other", setOf("json", "txt", "pdf", "jpg", "png", "mp4", "m3u8"), true);

    companion object {
        fun fromId(id: String?): MediaCategory =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: OTHER
    }
}

enum class FileProcessingStatus(val id: String, val label: String) {
    PENDING("pending", "Pending"),
    VALIDATING("validating", "Validating"),
    READY("ready", "Ready"),
    FAILED("failed", "Failed"),
    ARCHIVED("archived", "Archived");

    companion object {
        fun fromId(id: String?): FileProcessingStatus =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PENDING
    }
}

enum class FileIntegrityStatus(val id: String, val label: String) {
    VERIFIED("verified", "Verified"),
    UNCHECKED("unchecked", "Unchecked"),
    CHECKSUM_MISMATCH("checksum_mismatch", "Corrupted / Mismatch"),
    MISSING("missing", "Missing"),
    BROKEN_REF("broken_ref", "Broken Reference");

    companion object {
        fun fromId(id: String?): FileIntegrityStatus =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: UNCHECKED
    }
}

@Keep
@IgnoreExtraProperties
data class ManagedFileDoc(
    @DocumentId val id: String = "",
    val fileName: String = "",
    val normalizedName: String = "",
    val category: String = MediaCategory.OTHER.id,
    val formatLabel: String = "",
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val storageLocation: String = "firebase_firestore_catalog",
    val storagePath: String = "",
    val publicUrl: String = "",
    val sha256Checksum: String = "",
    val linkedRecordType: String = "", // movie, short, user, download, upload_job, standalone
    val linkedRecordId: String = "",
    val processingStatus: String = FileProcessingStatus.PENDING.id,
    val integrityStatus: String = FileIntegrityStatus.UNCHECKED.id,
    val available: Boolean = true,
    val isPublic: Boolean = true,
    val versionNumber: Int = 1,
    val backupVersionId: String = "",
    val notes: String = "",
    val uploadedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FileVersionBackupDoc(
    @DocumentId val id: String = "",
    val fileId: String = "",
    val versionNumber: Int = 1,
    val fileName: String = "",
    val sizeBytes: Long = 0L,
    val storagePath: String = "",
    val publicUrl: String = "",
    val sha256Checksum: String = "",
    val reason: String = "Replaced with newer file version",
    val backedUpBy: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StorageQuotaPolicyDoc(
    @DocumentId val id: String = "storageQuotaPolicy",
    val freeTierOnly: Boolean = true,
    val allowPaidOverages: Boolean = false,
    val firestoreFreeLimitMb: Long = 1024L, // Firebase Spark free tier 1 GiB
    val alertThresholdPercent: Int = 75,
    val hardStopThresholdPercent: Int = 90,
    val maxSingleFileMb: Long = 100L,
    val externalCdnConfigured: Boolean = false,
    val freeTierNote: String = "Strict free-tier guard active: paid APIs/storage are disabled. Large multi-GB video hosting requires a separate free/external CDN setup.",
    val updatedBy: String = "",
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiAgentTaskDoc(
    @DocumentId val id: String = "",
    val taskId: String = "",
    val parentTaskId: String = "",
    val ownerAgentId: String = "",
    val requestedByAgentId: String = "",
    val hopCount: Int = 0,
    val state: String = "COMPLETED",
    val retryCount: Int = 0,
    val confidencePercent: Int = 0,
    val escalatedToAdmin: Boolean = false,
    val summary: String = "",
    val errorDetail: String = "",
    val actorUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

enum class QuotaGuardLevel {
    OK,
    WARNING,
    BLOCKED
}

data class QuotaGuardResult(
    val level: QuotaGuardLevel,
    val usedBytes: Long,
    val limitBytes: Long,
    val usedPercent: Double,
    val message: String,
    val safeAlternatives: List<String>
)

data class DuplicateFileGroup(
    val matchKey: String,
    val matchReason: String,
    val fileIds: List<String>,
    val fileNames: List<String>,
    val totalBytes: Long
)

data class StorageSyncIssue(
    val issueType: String, // MISSING_CATALOG_ENTRY, BROKEN_REF, NON_HTTPS_URL, ORPHANED_FILE, CHECKSUM_MISMATCH
    val targetId: String,
    val title: String,
    val detail: String,
    val severity: String // INFO, WARNING, HIGH
)

data class FileIntegrityReport(
    val totalTrackedFiles: Int = 0,
    val totalTrackedBytes: Long = 0L,
    val missingFiles: List<ManagedFileDoc> = emptyList(),
    val brokenReferences: List<ManagedFileDoc> = emptyList(),
    val corruptedFiles: List<ManagedFileDoc> = emptyList(),
    val orphanedFiles: List<ManagedFileDoc> = emptyList(),
    val duplicateGroups: List<DuplicateFileGroup> = emptyList(),
    val syncIssues: List<StorageSyncIssue> = emptyList(),
    val freeTierGuard: QuotaGuardResult = QuotaGuardResult(
        level = QuotaGuardLevel.OK,
        usedBytes = 0L,
        limitBytes = 1024L * 1024L * 1024L,
        usedPercent = 0.0,
        message = "Within free-tier limit.",
        safeAlternatives = emptyList()
    ),
    val checkedAtMs: Long = System.currentTimeMillis()
) {
    val totalIssueCount: Int
        get() = missingFiles.size + brokenReferences.size + corruptedFiles.size +
            orphanedFiles.size + duplicateGroups.size + syncIssues.size
}

data class FileCategoryUsage(
    val category: MediaCategory,
    val fileCount: Int,
    val totalBytes: Long
)

data class FileStorageAnalytics(
    val totalFiles: Int = 0,
    val totalTrackedBytes: Long = 0L,
    val availableDeviceBytes: Long = 0L,
    val activeProcessingCount: Int = 0,
    val failedUploadCount: Int = 0,
    val unavailableFilesCount: Int = 0,
    val categoryUsage: List<FileCategoryUsage> = emptyList(),
    val freeTierGuard: QuotaGuardResult? = null
)

data class FileValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val warningMessage: String? = null
)

enum class FileSortOrder(val label: String) {
    NEWEST("Newest"),
    NAME("Name A-Z"),
    SIZE_DESC("Largest"),
    CATEGORY("Category")
}
