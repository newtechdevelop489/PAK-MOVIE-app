package com.example.data.firebase

import android.content.Context
import android.os.Environment
import android.os.StatFs
import com.example.R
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
 * Modular Firestore repository for:
 * - Unique usernames & editable social profiles (public/private + messaging privacy)
 * - Friend requests & mutual friendships (strictly separate from Following)
 * - Follow / unfollow system & private follow approvals
 * - Private user-to-user conversations & messages (participant-only access)
 * - Unified notifications inbox
 * - User blocks & content reports + immutable moderation action logs
 * - Shorts comment replies & saved Shorts
 * - Admin Movie Studio policy & batch upload pipeline jobs
 */
class ZpwSocialRepository(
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

    fun availableDeviceStorageGb(): Double {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.availableBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        } catch (_: Exception) {
            0.0
        }
    }

    // ---------- Profiles & Unique Usernames ----------

    suspend fun claimUniqueUsernameAndUpdateProfile(
        usernameRaw: String,
        displayName: String,
        bio: String,
        isPrivate: Boolean,
        messagingPrivacy: MessagingPrivacy
    ): Result<String> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        val normalized = usernameRaw.trim().lowercase()
        if (!normalized.matches(Regex("^[a-z0-9_]{3,24}$"))) {
            return Result.failure(IllegalArgumentException("Username must be 3-24 chars: lowercase letters, numbers, or underscore."))
        }
        return try {
            val claimRef = db.collection("usernames").document(normalized)
            val existing = claimRef.get().await()
            if (existing.exists() && existing.getString("userId") != uid) {
                return Result.failure(IllegalStateException("Username @$normalized is already taken."))
            }
            if (!existing.exists()) {
                claimRef.set(
                    mapOf(
                        "username" to normalized,
                        "userId" to uid,
                        "claimedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "username" to normalized,
                    "displayName" to displayName.trim().ifBlank { displayNameOrFallback() },
                    "bio" to bio.trim().take(300),
                    "isPrivate" to isPrivate,
                    "messagingPrivacy" to messagingPrivacy.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(normalized)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchPublicUsers(queryText: String): List<PublicUserProfileSummary> {
        val q = queryText.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return try {
            val byUsername = db.collection("usernames")
                .orderBy("username")
                .startAt(q)
                .endAt(q + "\uf8ff")
                .limit(12)
                .get()
                .await()
            val results = mutableListOf<PublicUserProfileSummary>()
            for (doc in byUsername.documents) {
                val targetUid = doc.getString("userId") ?: continue
                val uname = doc.getString("username").orEmpty()
                results += PublicUserProfileSummary(
                    userId = targetUid,
                    username = uname,
                    displayName = uname.replaceFirstChar { it.uppercase() },
                    bio = "",
                    isPrivate = false,
                    messagingPrivacy = MessagingPrivacy.FRIENDS_AND_FOLLOWING.id,
                    followersCount = 0L,
                    followingCount = 0L
                )
            }
            results
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ---------- Friends (Mutual Relationship, Separate from Following) ----------

    fun observeFriendRequests(): Flow<List<FriendRequestDoc>> = callbackFlow {
        val uid = uidOrNull()
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = db.collection("friendRequests")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(80)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().mapNotNull { doc ->
                    val from = doc.getString("fromUid").orEmpty()
                    val to = doc.getString("toUid").orEmpty()
                    if (from != uid && to != uid) return@mapNotNull null
                    FriendRequestDoc(
                        id = doc.id,
                        fromUid = from,
                        fromName = doc.getString("fromName").orEmpty(),
                        toUid = to,
                        toName = doc.getString("toName").orEmpty(),
                        status = doc.getString("status").orEmpty().ifBlank { "pending" },
                        createdAt = doc.getTimestamp("createdAt"),
                        updatedAt = doc.getTimestamp("updatedAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    fun observeFriendships(): Flow<List<FriendshipDoc>> = callbackFlow {
        val uid = uidOrNull()
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = db.collection("friendships")
            .whereArrayContains("participants", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    FriendshipDoc(
                        id = doc.id,
                        participants = (doc.get("participants") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                        userAName = doc.getString("userAName").orEmpty(),
                        userBName = doc.getString("userBName").orEmpty(),
                        createdAt = doc.getTimestamp("createdAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun sendFriendRequest(toUid: String, toName: String): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        if (toUid == uid) return Result.failure(IllegalArgumentException("Cannot send a friend request to yourself."))
        val pairId = listOf(uid, toUid).sorted().joinToString("_")
        return try {
            val reqRef = db.collection("friendRequests").document(pairId)
            val existing = reqRef.get().await()
            if (existing.exists() && existing.getString("status") == "pending") {
                return Result.failure(IllegalStateException("A friend request is already pending."))
            }
            reqRef.set(
                mapOf(
                    "fromUid" to uid,
                    "fromName" to displayNameOrFallback(),
                    "toUid" to toUid,
                    "toName" to toName.ifBlank { "Member" },
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            pushNotification(
                recipientUid = toUid,
                type = "friend_request",
                title = "New Friend Request",
                body = "${displayNameOrFallback()} sent you a friend request.",
                targetId = pairId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun respondFriendRequest(req: FriendRequestDoc, accept: Boolean): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        val status = if (accept) "accepted" else "rejected"
        return try {
            db.collection("friendRequests").document(req.id).update(
                mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            if (accept) {
                val sorted = listOf(req.fromUid, req.toUid).sorted()
                val pairId = sorted.joinToString("_")
                db.collection("friendships").document(pairId).set(
                    mapOf(
                        "participants" to sorted,
                        "userAName" to if (sorted[0] == req.fromUid) req.fromName else req.toName,
                        "userBName" to if (sorted[1] == req.fromUid) req.fromName else req.toName,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                pushNotification(
                    recipientUid = if (req.fromUid == uid) req.toUid else req.fromUid,
                    type = "friend_accepted",
                    title = "Friend Request Accepted",
                    body = "${displayNameOrFallback()} accepted your friend request.",
                    targetId = pairId
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun cancelOrRemoveFriend(id: String, isFriendship: Boolean): Result<Unit> {
        return try {
            if (isFriendship) {
                db.collection("friendships").document(id).delete().await()
            } else {
                db.collection("friendRequests").document(id).delete().await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---------- Following (Separate from Friends) ----------

    fun observeFollows(): Flow<List<FollowDoc>> = callbackFlow {
        val listener = db.collection("follows")
            .limit(200)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    FollowDoc(
                        id = doc.id,
                        followerUid = doc.getString("followerUid").orEmpty(),
                        followerName = doc.getString("followerName").orEmpty(),
                        targetUid = doc.getString("targetUid").orEmpty(),
                        targetName = doc.getString("targetName").orEmpty(),
                        status = doc.getString("status").orEmpty().ifBlank { "approved" },
                        createdAt = doc.getTimestamp("createdAt"),
                        updatedAt = doc.getTimestamp("updatedAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun followUser(targetUid: String, targetName: String, isTargetPrivate: Boolean = false): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        if (targetUid == uid) return Result.failure(IllegalArgumentException("Cannot follow yourself."))
        val followId = "${uid}_$targetUid"
        return try {
            val status = if (isTargetPrivate) "pending" else "approved"
            db.collection("follows").document(followId).set(
                mapOf(
                    "followerUid" to uid,
                    "followerName" to displayNameOrFallback(),
                    "targetUid" to targetUid,
                    "targetName" to targetName.ifBlank { "Creator" },
                    "status" to status,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            pushNotification(
                recipientUid = targetUid,
                type = "new_follower",
                title = if (isTargetPrivate) "Follow Request" else "New Follower",
                body = "${displayNameOrFallback()} ${if (isTargetPrivate) "requested to follow" else "started following"} you.",
                targetId = followId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unfollowUser(targetUid: String): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        return try {
            db.collection("follows").document("${uid}_$targetUid").delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun approveFollowRequest(followId: String): Result<Unit> {
        return try {
            db.collection("follows").document(followId).update(
                mapOf("status" to "approved", "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---------- Blocking & Reports ----------

    fun observeBlockedUsers(): Flow<List<UserBlockDoc>> = callbackFlow {
        val uid = uidOrNull()
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = db.collection("users").document(uid)
            .collection("blocks")
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    UserBlockDoc(
                        id = doc.id,
                        blockerUid = doc.getString("blockerUid").orEmpty(),
                        blockedUid = doc.getString("blockedUid").orEmpty(),
                        blockedName = doc.getString("blockedName").orEmpty(),
                        createdAt = doc.getTimestamp("createdAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun blockUser(blockedUid: String, blockedName: String): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        return try {
            db.collection("users").document(uid)
                .collection("blocks").document(blockedUid)
                .set(
                    mapOf(
                        "blockerUid" to uid,
                        "blockedUid" to blockedUid,
                        "blockedName" to blockedName.ifBlank { "Member" },
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockedUid: String): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        return try {
            db.collection("users").document(uid)
                .collection("blocks").document(blockedUid).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        return try {
            val id = "rep_${UUID.randomUUID().toString().take(10)}"
            db.collection("reports").document(id).set(
                mapOf(
                    "reporterUid" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "reason" to reason.take(120),
                    "details" to details.take(400),
                    "status" to "open",
                    "reviewedBy" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeReportsForAdmin(): Flow<List<ContentReportDoc>> = callbackFlow {
        val listener = db.collection("reports")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    ContentReportDoc(
                        id = doc.id,
                        reporterUid = doc.getString("reporterUid").orEmpty(),
                        targetType = doc.getString("targetType").orEmpty(),
                        targetId = doc.getString("targetId").orEmpty(),
                        reason = doc.getString("reason").orEmpty(),
                        details = doc.getString("details").orEmpty(),
                        status = doc.getString("status").orEmpty().ifBlank { "open" },
                        reviewedBy = doc.getString("reviewedBy").orEmpty(),
                        createdAt = doc.getTimestamp("createdAt"),
                        updatedAt = doc.getTimestamp("updatedAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun resolveReport(reportId: String, status: String, note: String): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Admin sign in required."))
        return try {
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status,
                    "reviewedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("moderationActions").document("mod_${UUID.randomUUID().toString().take(10)}").set(
                mapOf(
                    "actorUid" to uid,
                    "targetType" to "report",
                    "targetId" to reportId,
                    "action" to status,
                    "note" to note.take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---------- Private Messaging (Participants Only) ----------

    fun observeConversations(): Flow<List<ConversationDoc>> = callbackFlow {
        val uid = uidOrNull()
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = db.collection("conversations")
            .whereArrayContains("participantUids", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    @Suppress("UNCHECKED_CAST")
                    val names = (doc.get("participantNames") as? Map<String, String>).orEmpty()
                    @Suppress("UNCHECKED_CAST")
                    val unread = (doc.get("unreadCountByUid") as? Map<String, Long>).orEmpty()
                    ConversationDoc(
                        id = doc.id,
                        participantUids = (doc.get("participantUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                        participantNames = names,
                        lastMessagePreview = doc.getString("lastMessagePreview").orEmpty(),
                        lastSenderUid = doc.getString("lastSenderUid").orEmpty(),
                        unreadCountByUid = unread,
                        updatedAt = doc.getTimestamp("updatedAt"),
                        createdAt = doc.getTimestamp("createdAt")
                    )
                }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    fun observeMessages(conversationId: String): Flow<List<MessageDoc>> = callbackFlow {
        if (conversationId.isBlank()) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = db.collection("conversations").document(conversationId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(120)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    MessageDoc(
                        id = doc.id,
                        conversationId = conversationId,
                        senderUid = doc.getString("senderUid").orEmpty(),
                        senderName = doc.getString("senderName").orEmpty(),
                        text = doc.getString("text").orEmpty(),
                        deliveryStatus = doc.getString("deliveryStatus").orEmpty().ifBlank { "sent" },
                        createdAt = doc.getTimestamp("createdAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun openOrCreateConversation(peerUid: String, peerName: String): Result<String> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        val convId = listOf(uid, peerUid).sorted().joinToString("_")
        return try {
            val ref = db.collection("conversations").document(convId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "participantUids" to listOf(uid, peerUid).sorted(),
                        "participantNames" to mapOf(uid to displayNameOrFallback(), peerUid to peerName.ifBlank { "Member" }),
                        "lastMessagePreview" to "",
                        "lastSenderUid" to "",
                        "unreadCountByUid" to mapOf(uid to 0L, peerUid to 0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendMessage(conversationId: String, peerUid: String, text: String): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        return try {
            val msgId = "msg_${UUID.randomUUID().toString().take(12)}"
            val convRef = db.collection("conversations").document(conversationId)
            convRef.collection("messages").document(msgId).set(
                mapOf(
                    "conversationId" to conversationId,
                    "senderUid" to uid,
                    "senderName" to displayNameOrFallback(),
                    "text" to trimmed.take(1500),
                    "deliveryStatus" to "sent",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            convRef.update(
                mapOf(
                    "lastMessagePreview" to trimmed.take(80),
                    "lastSenderUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            pushNotification(
                recipientUid = peerUid,
                type = "message",
                title = "Message from ${displayNameOrFallback()}",
                body = trimmed.take(100),
                targetId = conversationId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---------- Notifications ----------

    fun observeMyNotifications(): Flow<List<UserNotificationDoc>> = callbackFlow {
        val uid = uidOrNull()
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = db.collection("users").document(uid)
            .collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(80)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    UserNotificationDoc(
                        id = doc.id,
                        recipientUid = uid,
                        type = doc.getString("type").orEmpty(),
                        title = doc.getString("title").orEmpty(),
                        body = doc.getString("body").orEmpty(),
                        actorUid = doc.getString("actorUid").orEmpty(),
                        targetId = doc.getString("targetId").orEmpty(),
                        isRead = doc.getBoolean("isRead") ?: false,
                        createdAt = doc.getTimestamp("createdAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun markNotificationRead(notifId: String) {
        val uid = uidOrNull() ?: return
        try {
            db.collection("users").document(uid)
                .collection("notifications").document(notifId)
                .update("isRead", true)
                .await()
        } catch (_: Exception) {
        }
    }

    private suspend fun pushNotification(
        recipientUid: String,
        type: String,
        title: String,
        body: String,
        targetId: String
    ) {
        val uid = uidOrNull() ?: return
        if (recipientUid == uid || recipientUid.isBlank()) return
        try {
            val id = "ntf_${UUID.randomUUID().toString().take(10)}"
            db.collection("users").document(recipientUid)
                .collection("notifications").document(id)
                .set(
                    mapOf(
                        "recipientUid" to recipientUid,
                        "type" to type,
                        "title" to title.take(140),
                        "body" to body.take(500),
                        "actorUid" to uid,
                        "targetId" to targetId,
                        "isRead" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (_: Exception) {
        }
    }

    // ---------- Shorts Saved & Comment Replies ----------

    fun observeSavedShorts(): Flow<List<SavedShortDoc>> = callbackFlow {
        val uid = uidOrNull()
        if (uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val listener = db.collection("users").document(uid)
            .collection("savedShorts")
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    SavedShortDoc(
                        id = doc.id,
                        shortId = doc.getString("shortId").orEmpty(),
                        userId = uid,
                        title = doc.getString("title").orEmpty(),
                        authorName = doc.getString("authorName").orEmpty(),
                        savedAt = doc.getTimestamp("savedAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun toggleSaveShort(short: FirestoreShortDoc, currentlySaved: Boolean): Result<Boolean> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        return try {
            val ref = db.collection("users").document(uid).collection("savedShorts").document(short.id)
            if (currentlySaved) {
                ref.delete().await()
                Result.success(false)
            } else {
                ref.set(
                    mapOf(
                        "shortId" to short.id,
                        "userId" to uid,
                        "title" to short.title,
                        "authorName" to short.authorName,
                        "savedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun postCommentReply(shortId: String, commentId: String, text: String): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Sign in required."))
        val clean = text.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Reply cannot be empty."))
        return try {
            val id = "rpl_${UUID.randomUUID().toString().take(10)}"
            db.collection("shorts").document(shortId)
                .collection("comments").document(commentId)
                .collection("replies").document(id)
                .set(
                    mapOf(
                        "shortId" to shortId,
                        "commentId" to commentId,
                        "authorUid" to uid,
                        "authorName" to displayNameOrFallback(),
                        "text" to clean.take(400),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---------- Admin Movie Studio Policy & Batch Upload Jobs ----------

    fun observeStudioPolicy(): Flow<StudioPolicyDoc> = callbackFlow {
        val listener = db.collection("appConfig").document("studioPolicy")
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                if (snap == null || !snap.exists()) {
                    trySend(StudioPolicyDoc())
                } else {
                    trySend(
                        StudioPolicyDoc(
                            id = snap.id,
                            autoPublishEnabled = snap.getBoolean("autoPublishEnabled") ?: true,
                            maxSingleFileGb = (snap.getLong("maxSingleFileGb") ?: 50L).toInt(),
                            keepOriginalFile = snap.getBoolean("keepOriginalFile") ?: true,
                            requireMetadataCheck = snap.getBoolean("requireMetadataCheck") ?: true,
                            requirePlaybackValidation = snap.getBoolean("requirePlaybackValidation") ?: true,
                            updatedBy = snap.getString("updatedBy").orEmpty(),
                            updatedAt = snap.getTimestamp("updatedAt")
                        )
                    )
                }
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveStudioPolicy(policy: StudioPolicyDoc): Result<Unit> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Admin sign in required."))
        return try {
            db.collection("appConfig").document("studioPolicy").set(
                mapOf(
                    "autoPublishEnabled" to policy.autoPublishEnabled,
                    "maxSingleFileGb" to policy.maxSingleFileGb.coerceIn(1, 500),
                    "keepOriginalFile" to policy.keepOriginalFile,
                    "requireMetadataCheck" to policy.requireMetadataCheck,
                    "requirePlaybackValidation" to policy.requirePlaybackValidation,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeMovieUploadJobs(): Flow<List<MovieUploadJobDoc>> = callbackFlow {
        val listener = db.collection("movieUploadJobs")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(80)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                val items = snap?.documents.orEmpty().map { doc ->
                    MovieUploadJobDoc(
                        id = doc.id,
                        fileName = doc.getString("fileName").orEmpty(),
                        fileSizeBytes = doc.getLong("fileSizeBytes") ?: 0L,
                        sourceUriLabel = doc.getString("sourceUriLabel").orEmpty(),
                        hlsManifestUrl = doc.getString("hlsManifestUrl").orEmpty(),
                        title = doc.getString("title").orEmpty(),
                        genre = doc.getString("genre").orEmpty(),
                        language = doc.getString("language").orEmpty(),
                        durationLabel = doc.getString("durationLabel").orEmpty(),
                        synopsisDraft = doc.getString("synopsisDraft").orEmpty(),
                        aiMetadataGenerated = doc.getBoolean("aiMetadataGenerated") ?: false,
                        missingMetadataNotes = doc.getString("missingMetadataNotes").orEmpty(),
                        stage = doc.getString("stage").orEmpty().ifBlank { "queued" },
                        progressPercent = (doc.getLong("progressPercent") ?: 0L).toInt(),
                        autoPublishEnabled = doc.getBoolean("autoPublishEnabled") ?: true,
                        publishedMovieId = doc.getString("publishedMovieId").orEmpty(),
                        errorMessage = doc.getString("errorMessage").orEmpty(),
                        uploadedBy = doc.getString("uploadedBy").orEmpty(),
                        createdAt = doc.getTimestamp("createdAt"),
                        updatedAt = doc.getTimestamp("updatedAt")
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun upsertMovieUploadJob(job: MovieUploadJobDoc): Result<String> {
        val uid = uidOrNull() ?: return Result.failure(IllegalStateException("Admin sign in required."))
        val id = job.id.ifBlank { "job_${UUID.randomUUID().toString().take(10)}" }
        return try {
            val ref = db.collection("movieUploadJobs").document(id)
            val exists = ref.get().await().exists()
            val payload = mutableMapOf<String, Any?>(
                "fileName" to job.fileName.take(200),
                "fileSizeBytes" to job.fileSizeBytes,
                "sourceUriLabel" to job.sourceUriLabel.take(300),
                "hlsManifestUrl" to job.hlsManifestUrl.take(600),
                "title" to job.title.take(140),
                "genre" to job.genre.take(60),
                "language" to job.language.take(60),
                "durationLabel" to job.durationLabel.take(40),
                "synopsisDraft" to job.synopsisDraft.take(1000),
                "aiMetadataGenerated" to job.aiMetadataGenerated,
                "missingMetadataNotes" to job.missingMetadataNotes.take(400),
                "stage" to job.stage,
                "progressPercent" to job.progressPercent.coerceIn(0, 100),
                "autoPublishEnabled" to job.autoPublishEnabled,
                "publishedMovieId" to job.publishedMovieId,
                "errorMessage" to job.errorMessage.take(300),
                "uploadedBy" to (job.uploadedBy.ifBlank { uid }),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) payload["createdAt"] = FieldValue.serverTimestamp()
            ref.set(payload, com.google.firebase.firestore.SetOptions.merge()).await()
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateMovieUploadJobStage(
        jobId: String,
        stage: String,
        progress: Int,
        errorMessage: String = ""
    ) {
        try {
            db.collection("movieUploadJobs").document(jobId).update(
                mapOf(
                    "stage" to stage,
                    "progressPercent" to progress.coerceIn(0, 100),
                    "errorMessage" to errorMessage.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }
}
