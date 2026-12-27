package com.example.data.storage

import android.content.Context
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Firestore repository for ZindaPakWatch's single central file catalog,
 * version backups, free-tier quota policy, and persistent AI task logs.
 */
class ZpwFileRepository(
    context: Context,
    private val auth: FirebaseAuth
) {
    private val appContext: Context = context.applicationContext
    private val db: FirebaseFirestore by lazy {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        FirebaseFirestore.getInstance(
            appContext.getString(R.string.firestore_database_id)
        )
    }

    private fun managedFilesCol() = db.collection("managedFiles")
    private fun storageQuotaPolicyRef() = db.collection("appConfig").document("storageQuotaPolicy")
    private fun aiAgentTasksCol() = db.collection("aiAgentTasks")

    fun observeManagedFiles(): Flow<List<ManagedFileDoc>> = callbackFlow {
        val reg = managedFilesCol()
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(300)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val docs = snap?.documents?.mapNotNull { it.toObject(ManagedFileDoc::class.java) }.orEmpty()
                trySend(docs)
            }
        awaitClose { reg.remove() }
    }

    fun observeStorageQuotaPolicy(): Flow<StorageQuotaPolicyDoc> = callbackFlow {
        val reg = storageQuotaPolicyRef().addSnapshotListener { snap, err ->
            if (err != null || snap == null || !snap.exists()) {
                trySend(StorageQuotaPolicyDoc())
                return@addSnapshotListener
            }
            trySend(snap.toObject(StorageQuotaPolicyDoc::class.java) ?: StorageQuotaPolicyDoc())
        }
        awaitClose { reg.remove() }
    }

    fun observeFileVersions(fileId: String): Flow<List<FileVersionBackupDoc>> = callbackFlow {
        val reg = managedFilesCol().document(fileId).collection("versions")
            .orderBy("versionNumber", Query.Direction.DESCENDING)
            .limit(25)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val docs = snap?.documents?.mapNotNull { it.toObject(FileVersionBackupDoc::class.java) }.orEmpty()
                trySend(docs)
            }
        awaitClose { reg.remove() }
    }

    fun observeAiAgentTasks(): Flow<List<AiAgentTaskDoc>> = callbackFlow {
        val reg = aiAgentTasksCol()
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(120)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val docs = snap?.documents?.mapNotNull { it.toObject(AiAgentTaskDoc::class.java) }.orEmpty()
                trySend(docs)
            }
        awaitClose { reg.remove() }
    }

    suspend fun upsertManagedFile(doc: ManagedFileDoc): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in required to register media files."))
        return try {
            val id = doc.id.ifBlank { "file_${UUID.randomUUID().toString().take(12)}" }
            val ref = managedFilesCol().document(id)
            val existing = ref.get().await()
            val payload = hashMapOf<String, Any?>(
                "fileName" to doc.fileName.trim().take(200),
                "normalizedName" to ZpwFileManager.normalizeFileName(doc.fileName).take(200),
                "category" to MediaCategory.fromId(doc.category).id,
                "formatLabel" to doc.formatLabel.take(40),
                "mimeType" to doc.mimeType.take(80),
                "sizeBytes" to doc.sizeBytes.coerceAtLeast(0L),
                "storageLocation" to doc.storageLocation.take(80),
                "storagePath" to doc.storagePath.take(400),
                "publicUrl" to doc.publicUrl.take(600),
                "sha256Checksum" to doc.sha256Checksum.take(128),
                "linkedRecordType" to doc.linkedRecordType.take(40),
                "linkedRecordId" to doc.linkedRecordId.take(140),
                "processingStatus" to FileProcessingStatus.fromId(doc.processingStatus).id,
                "integrityStatus" to FileIntegrityStatus.fromId(doc.integrityStatus).id,
                "available" to doc.available,
                "isPublic" to doc.isPublic,
                "versionNumber" to doc.versionNumber.coerceAtLeast(1),
                "backupVersionId" to doc.backupVersionId.take(128),
                "notes" to doc.notes.take(400),
                "uploadedBy" to if (existing.exists()) (existing.getString("uploadedBy") ?: uid) else uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!existing.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
            }
            ref.set(payload, com.google.firebase.firestore.SetOptions.merge()).await()
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun safeRenameFile(file: ManagedFileDoc, newFileName: String): Result<Unit> {
        val clean = newFileName.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("New filename cannot be empty."))
        return upsertManagedFile(
            file.copy(
                fileName = clean,
                normalizedName = ZpwFileManager.normalizeFileName(clean),
                formatLabel = ZpwFileManager.extensionOf(clean).uppercase().ifBlank { file.formatLabel }
            )
        ).map { }
    }

    suspend fun replaceFileWithBackup(
        existing: ManagedFileDoc,
        newFileName: String,
        newSizeBytes: Long,
        newStoragePath: String,
        newPublicUrl: String,
        newChecksum: String,
        reason: String = "Admin file replacement with automatic backup"
    ): Result<FileVersionBackupDoc> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in required."))
        return try {
            val backupId = "v${existing.versionNumber}_${UUID.randomUUID().toString().take(8)}"
            val (updatedFile, backup) = ZpwFileManager.planVersionBackupForReplace(
                existing = existing,
                newFileName = newFileName,
                newSizeBytes = newSizeBytes,
                newStoragePath = newStoragePath,
                newPublicUrl = newPublicUrl,
                newChecksum = newChecksum,
                actorUid = uid,
                backupVersionId = backupId,
                reason = reason
            )
            val batch = db.batch()
            val backupRef = managedFilesCol().document(existing.id).collection("versions").document(backupId)
            batch.set(
                backupRef,
                hashMapOf(
                    "fileId" to backup.fileId,
                    "versionNumber" to backup.versionNumber,
                    "fileName" to backup.fileName,
                    "sizeBytes" to backup.sizeBytes,
                    "storagePath" to backup.storagePath,
                    "publicUrl" to backup.publicUrl,
                    "sha256Checksum" to backup.sha256Checksum,
                    "reason" to backup.reason.take(300),
                    "backedUpBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val fileRef = managedFilesCol().document(existing.id)
            batch.update(
                fileRef,
                hashMapOf<String, Any>(
                    "fileName" to updatedFile.fileName,
                    "normalizedName" to updatedFile.normalizedName,
                    "formatLabel" to updatedFile.formatLabel,
                    "sizeBytes" to updatedFile.sizeBytes,
                    "storagePath" to updatedFile.storagePath,
                    "publicUrl" to updatedFile.publicUrl,
                    "sha256Checksum" to updatedFile.sha256Checksum,
                    "processingStatus" to updatedFile.processingStatus,
                    "integrityStatus" to updatedFile.integrityStatus,
                    "versionNumber" to updatedFile.versionNumber,
                    "backupVersionId" to updatedFile.backupVersionId,
                    "available" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(backup)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreBackupVersion(file: ManagedFileDoc, backup: FileVersionBackupDoc): Result<Unit> {
        return replaceFileWithBackup(
            existing = file,
            newFileName = backup.fileName,
            newSizeBytes = backup.sizeBytes,
            newStoragePath = backup.storagePath,
            newPublicUrl = backup.publicUrl,
            newChecksum = backup.sha256Checksum,
            reason = "Restored from backup v${backup.versionNumber}"
        ).map { }
    }

    suspend fun deleteManagedFileRecord(fileId: String): Result<Unit> = try {
        managedFilesCol().document(fileId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun saveStorageQuotaPolicy(policy: StorageQuotaPolicyDoc): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        return try {
            // Hard enforcement: free-tier only, paid overages locked OFF
            storageQuotaPolicyRef().set(
                hashMapOf(
                    "freeTierOnly" to true,
                    "allowPaidOverages" to false,
                    "firestoreFreeLimitMb" to policy.firestoreFreeLimitMb.coerceIn(64L, 1024L),
                    "alertThresholdPercent" to policy.alertThresholdPercent.coerceIn(50, 95),
                    "hardStopThresholdPercent" to policy.hardStopThresholdPercent.coerceIn(60, 99),
                    "maxSingleFileMb" to policy.maxSingleFileMb.coerceIn(5L, 500L),
                    "externalCdnConfigured" to policy.externalCdnConfigured,
                    "freeTierNote" to policy.freeTierNote.take(400),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordAiAgentTask(doc: AiAgentTaskDoc): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        return try {
            val id = doc.taskId.ifBlank { "task_${UUID.randomUUID().toString().take(10)}" }
            aiAgentTasksCol().document(id).set(
                hashMapOf(
                    "taskId" to id,
                    "parentTaskId" to doc.parentTaskId.take(128),
                    "ownerAgentId" to doc.ownerAgentId.take(60),
                    "requestedByAgentId" to doc.requestedByAgentId.take(60),
                    "hopCount" to doc.hopCount.coerceIn(0, 5),
                    "state" to doc.state.take(30),
                    "retryCount" to doc.retryCount.coerceIn(0, 10),
                    "confidencePercent" to doc.confidencePercent.coerceIn(0, 100),
                    "escalatedToAdmin" to doc.escalatedToAdmin,
                    "summary" to doc.summary.take(500),
                    "errorDetail" to doc.errorDetail.take(400),
                    "actorUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
