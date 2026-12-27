package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.ai.AdminAvailabilityMode
import com.example.data.ai.AdminContactPolicy
import com.example.data.ai.AiHandoverMode
import com.example.data.ai.AiHandoverPolicyDoc
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Real-time Firestore repository for the advanced ZindaPakWatch platform modules:
 * - AI Management Handover & Admin Availability / Contact Policy (appConfig/aiHandoverPolicy)
 * - Platform Events & Premieres (platformEvents) + per-user event reminders
 * - Shorts Sounds & Music Library (shortsSounds) with copyright-aware reuse metadata
 * - Group Chat & Community Rooms (groupRooms + messages subcollection)
 * - Private message reactions & pin state enhancements
 */
class ZpwAdvancedEcosystemRepository(
    context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    private fun uidOrNull(): String? = auth.currentUser?.uid
    private fun displayNameOrFallback(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "ZPW Member"

    fun isValidOptionalHttpsUrl(url: String): Boolean {
        val clean = url.trim()
        if (clean.isEmpty()) return true
        return clean.startsWith("https://") && clean.length in 10..600 && !clean.contains(" ")
    }

    // ---------- AI Handover & Admin Availability / Contact Policy ----------

    fun observeAiHandoverPolicy(): Flow<AiHandoverPolicyDoc> = callbackFlow {
        val listener = db.collection("appConfig").document("aiHandoverPolicy")
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                if (snap == null || !snap.exists()) {
                    trySend(AiHandoverPolicyDoc())
                } else {
                    trySend(
                        AiHandoverPolicyDoc(
                            id = snap.id,
                            availabilityMode = snap.getString("availabilityMode") ?: AdminAvailabilityMode.AVAILABLE.id,
                            handoverActive = snap.getBoolean("handoverActive") ?: false,
                            handoverMode = snap.getString("handoverMode") ?: AiHandoverMode.SUPERVISED.id,
                            authorizedAgentIds = (snap.get("authorizedAgentIds") as? List<*>)
                                ?.mapNotNull { it as? String }
                                .orEmpty(),
                            adminContactPolicy = snap.getString("adminContactPolicy") ?: AdminContactPolicy.FRIEND_REQUEST_REQUIRED.id,
                            consentConfirmedAtMs = snap.getLong("consentConfirmedAtMs") ?: 0L,
                            lastStoppedAtMs = snap.getLong("lastStoppedAtMs") ?: 0L,
                            autoHandoverOnExitDisabled = snap.getBoolean("autoHandoverOnExitDisabled") ?: true,
                            updatedBy = snap.getString("updatedBy").orEmpty(),
                            updatedAt = snap.getTimestamp("updatedAt")
                        )
                    )
                }
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveAiHandoverPolicy(policy: AiHandoverPolicyDoc): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Admin sign in required."))
        return try {
            db.collection("appConfig").document("aiHandoverPolicy").set(
                mapOf(
                    "availabilityMode" to policy.availabilityMode,
                    "handoverActive" to policy.handoverActive,
                    "handoverMode" to policy.handoverMode,
                    "authorizedAgentIds" to policy.authorizedAgentIds.distinct().take(20),
                    "adminContactPolicy" to policy.adminContactPolicy,
                    "consentConfirmedAtMs" to policy.consentConfirmedAtMs.coerceAtLeast(0L),
                    "lastStoppedAtMs" to policy.lastStoppedAtMs.coerceAtLeast(0L),
                    "autoHandoverOnExitDisabled" to true,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---------- Platform Events & Premieres ----------

    fun observePlatformEvents(): Flow<List<PlatformEventDoc>> = callbackFlow {
        val listener = db.collection("platformEvents")
            .orderBy("startAtMs", Query.Direction.ASCENDING)
            .limit(60)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    PlatformEventDoc(
                        id = doc.id,
                        title = doc.getString("title").orEmpty(),
                        description = doc.getString("description").orEmpty(),
                        eventType = doc.getString("eventType") ?: PlatformEventType.PREMIERE.id,
                        startAtMs = doc.getLong("startAtMs") ?: 0L,
                        endAtMs = doc.getLong("endAtMs") ?: 0L,
                        relatedMovieId = doc.getString("relatedMovieId").orEmpty(),
                        streamUrl = doc.getString("streamUrl").orEmpty(),
                        hostName = doc.getString("hostName").orEmpty().ifBlank { "ZindaPakWatch Official" },
                        status = doc.getString("status").orEmpty().ifBlank { "scheduled" },
                        reminderCount = doc.getLong("reminderCount") ?: 0L,
                        createdBy = doc.getString("createdBy").orEmpty(),
                        createdAt = doc.getTimestamp("createdAt"),
                        updatedAt = doc.getTimestamp("updatedAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun createPlatformEvent(
        title: String,
        description: String,
        eventType: PlatformEventType,
        startAtMs: Long,
        durationMinutes: Long,
        streamUrl: String
    ): Result<String> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Admin sign in required."))
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Event title is required."))
        val cleanUrl = streamUrl.trim()
        if (!isValidOptionalHttpsUrl(cleanUrl)) {
            return Result.failure(IllegalArgumentException("Optional stream URL must start with https://."))
        }
        val safeStart = startAtMs.coerceAtLeast(System.currentTimeMillis())
        val safeEnd = safeStart + (durationMinutes.coerceIn(15L, 720L) * 60_000L)
        val id = "evt_${UUID.randomUUID().toString().take(10)}"
        return try {
            db.collection("platformEvents").document(id).set(
                mapOf(
                    "title" to cleanTitle.take(120),
                    "description" to description.trim().take(500),
                    "eventType" to eventType.id,
                    "startAtMs" to safeStart,
                    "endAtMs" to safeEnd,
                    "relatedMovieId" to "",
                    "streamUrl" to cleanUrl.take(600),
                    "hostName" to displayNameOrFallback().take(80),
                    "status" to "scheduled",
                    "reminderCount" to 0L,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePlatformEvent(eventId: String): Result<Unit> = try {
        db.collection("platformEvents").document(eventId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeMyEventReminders(): Flow<List<EventReminderDoc>> = callbackFlow {
        val uid = uidOrNull()
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = db.collection("users").document(uid)
            .collection("eventReminders")
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    EventReminderDoc(
                        id = doc.id,
                        eventId = doc.getString("eventId").orEmpty(),
                        userId = uid,
                        eventTitle = doc.getString("eventTitle").orEmpty(),
                        startAtMs = doc.getLong("startAtMs") ?: 0L,
                        createdAt = doc.getTimestamp("createdAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun toggleEventReminder(event: PlatformEventDoc, currentlySet: Boolean): Result<Boolean> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        return try {
            val ref = db.collection("users").document(uid)
                .collection("eventReminders").document(event.id)
            if (currentlySet) {
                ref.delete().await()
                Result.success(false)
            } else {
                ref.set(
                    mapOf(
                        "eventId" to event.id,
                        "userId" to uid,
                        "eventTitle" to event.title.take(120),
                        "startAtMs" to event.startAtMs,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---------- Shorts Sounds & Music Library ----------

    fun observeShortsSounds(): Flow<List<ShortsSoundDoc>> = callbackFlow {
        val listener = db.collection("shortsSounds")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(80)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    ShortsSoundDoc(
                        id = doc.id,
                        title = doc.getString("title").orEmpty(),
                        creatorUid = doc.getString("creatorUid").orEmpty(),
                        creatorName = doc.getString("creatorName").orEmpty(),
                        audioUrl = doc.getString("audioUrl").orEmpty(),
                        durationLabel = doc.getString("durationLabel").orEmpty().ifBlank { "0:30" },
                        category = doc.getString("category").orEmpty().ifBlank { "Original" },
                        licenseType = doc.getString("licenseType") ?: SoundLicenseType.ORIGINAL_ONLY.id,
                        allowReuse = doc.getBoolean("allowReuse") ?: false,
                        attributionNote = doc.getString("attributionNote").orEmpty(),
                        usageCount = doc.getLong("usageCount") ?: 0L,
                        isActive = doc.getBoolean("isActive") ?: true,
                        createdAt = doc.getTimestamp("createdAt"),
                        updatedAt = doc.getTimestamp("updatedAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun addShortsSound(
        title: String,
        audioUrl: String,
        durationLabel: String,
        category: String,
        licenseType: SoundLicenseType,
        attributionNote: String
    ): Result<String> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Sound title is required."))
        val cleanUrl = audioUrl.trim()
        if (!isValidOptionalHttpsUrl(cleanUrl)) {
            return Result.failure(IllegalArgumentException("Audio URL must start with https://."))
        }
        val id = "snd_${UUID.randomUUID().toString().take(10)}"
        return try {
            db.collection("shortsSounds").document(id).set(
                mapOf(
                    "title" to cleanTitle.take(100),
                    "creatorUid" to uid,
                    "creatorName" to displayNameOrFallback().take(80),
                    "audioUrl" to cleanUrl.take(600),
                    "durationLabel" to durationLabel.trim().ifBlank { "0:30" }.take(20),
                    "category" to category.trim().ifBlank { "Original" }.take(40),
                    "licenseType" to licenseType.id,
                    "allowReuse" to licenseType.reusableByOthers,
                    "attributionNote" to attributionNote.trim().take(240),
                    "usageCount" to 0L,
                    "isActive" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeFavoriteSoundIds(): Flow<Set<String>> = callbackFlow {
        val uid = uidOrNull()
        if (uid == null) {
            trySend(emptySet())
            awaitClose { }
            return@callbackFlow
        }
        val listener = db.collection("users").document(uid)
            .collection("favoriteSounds")
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                trySend(snap?.documents.orEmpty().map { it.id }.toSet())
            }
        awaitClose { listener.remove() }
    }

    suspend fun toggleFavoriteSound(sound: ShortsSoundDoc, currentlyFav: Boolean): Result<Boolean> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        return try {
            val ref = db.collection("users").document(uid).collection("favoriteSounds").document(sound.id)
            if (currentlyFav) {
                ref.delete().await()
                Result.success(false)
            } else {
                ref.set(
                    mapOf(
                        "soundId" to sound.id,
                        "title" to sound.title.take(100),
                        "creatorName" to sound.creatorName.take(80),
                        "savedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---------- Group Chat & Community Rooms ----------

    fun observeGroupRooms(): Flow<List<GroupRoomDoc>> = callbackFlow {
        val listener = db.collection("groupRooms")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(60)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    GroupRoomDoc(
                        id = doc.id,
                        name = doc.getString("name").orEmpty(),
                        description = doc.getString("description").orEmpty(),
                        privacy = doc.getString("privacy") ?: GroupPrivacyMode.FRIENDS_ONLY.id,
                        ownerUid = doc.getString("ownerUid").orEmpty(),
                        ownerName = doc.getString("ownerName").orEmpty(),
                        memberUids = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                        moderatorUids = (doc.get("moderatorUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                        lastMessagePreview = doc.getString("lastMessagePreview").orEmpty(),
                        lastSenderName = doc.getString("lastSenderName").orEmpty(),
                        isMutedByDefault = doc.getBoolean("isMutedByDefault") ?: false,
                        isActive = doc.getBoolean("isActive") ?: true,
                        createdAt = doc.getTimestamp("createdAt"),
                        updatedAt = doc.getTimestamp("updatedAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun createGroupRoom(
        name: String,
        description: String,
        privacy: GroupPrivacyMode
    ): Result<String> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        val cleanName = name.trim()
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Group name must be at least 2 characters."))
        val id = "grp_${UUID.randomUUID().toString().take(10)}"
        return try {
            db.collection("groupRooms").document(id).set(
                mapOf(
                    "name" to cleanName.take(60),
                    "description" to description.trim().take(240),
                    "privacy" to privacy.id,
                    "ownerUid" to uid,
                    "ownerName" to displayNameOrFallback().take(80),
                    "memberUids" to listOf(uid),
                    "moderatorUids" to listOf(uid),
                    "lastMessagePreview" to "",
                    "lastSenderName" to "",
                    "isMutedByDefault" to false,
                    "isActive" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun joinGroupRoom(roomId: String): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        return try {
            db.collection("groupRooms").document(roomId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun leaveGroupRoom(roomId: String): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        return try {
            db.collection("groupRooms").document(roomId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeGroupMessages(roomId: String): Flow<List<GroupMessageDoc>> = callbackFlow {
        if (roomId.isBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = db.collection("groupRooms").document(roomId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(120)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    @Suppress("UNCHECKED_CAST")
                    val reactions = (doc.get("reactions") as? Map<String, String>).orEmpty()
                    GroupMessageDoc(
                        id = doc.id,
                        roomId = roomId,
                        senderUid = doc.getString("senderUid").orEmpty(),
                        senderName = doc.getString("senderName").orEmpty(),
                        text = doc.getString("text").orEmpty(),
                        replyToId = doc.getString("replyToId").orEmpty(),
                        sharedLink = doc.getString("sharedLink").orEmpty(),
                        pinned = doc.getBoolean("pinned") ?: false,
                        reactions = reactions,
                        createdAt = doc.getTimestamp("createdAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun sendGroupMessage(roomId: String, text: String, sharedLink: String = ""): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        val cleanLink = sharedLink.trim()
        if (!isValidOptionalHttpsUrl(cleanLink)) {
            return Result.failure(IllegalArgumentException("Shared links must start with https://."))
        }
        val msgId = "gmsg_${UUID.randomUUID().toString().take(12)}"
        return try {
            val roomRef = db.collection("groupRooms").document(roomId)
            roomRef.collection("messages").document(msgId).set(
                mapOf(
                    "roomId" to roomId,
                    "senderUid" to uid,
                    "senderName" to displayNameOrFallback().take(80),
                    "text" to trimmed.take(1500),
                    "replyToId" to "",
                    "sharedLink" to cleanLink.take(600),
                    "pinned" to false,
                    "reactions" to emptyMap<String, String>(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            roomRef.update(
                mapOf(
                    "lastMessagePreview" to trimmed.take(80),
                    "lastSenderName" to displayNameOrFallback().take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleGroupMessageReaction(roomId: String, messageId: String, emoji: String): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        return try {
            db.collection("groupRooms").document(roomId)
                .collection("messages").document(messageId)
                .update("reactions.$uid", emoji.take(8))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteGroupRoom(roomId: String): Result<Unit> = try {
        db.collection("groupRooms").document(roomId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
