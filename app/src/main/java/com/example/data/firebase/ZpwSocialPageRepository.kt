package com.example.data.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private const val SOCIAL_PAGES_TAG = "ZpwSocialPageRepo"

class ZpwSocialPageRepository(
    context: Context,
    private val auth: FirebaseAuth
) {
    private val appContext = context.applicationContext

    private val db: FirebaseFirestore by lazy {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        val dbId = appContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    private val socialPagesCol get() = db.collection("socialPages")
    private val socialAiPostsCol get() = db.collection("socialAiPosts")

    fun observeSocialPages(): Flow<List<SocialPageDoc>> = callbackFlow {
        if (auth.currentUser == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = socialPagesCol
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w(SOCIAL_PAGES_TAG, "observeSocialPages error: ${error.message}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { doc ->
                    runCatching {
                        SocialPageDoc(
                            id = doc.id,
                            label = doc.getString("label").orEmpty(),
                            handle = doc.getString("handle").orEmpty(),
                            platform = doc.getString("platform").orEmpty().ifBlank { SocialPlatform.WEBSITE_RSS.id },
                            pageUrl = doc.getString("pageUrl").orEmpty(),
                            description = doc.getString("description").orEmpty(),
                            autoPublishEnabled = doc.getBoolean("autoPublishEnabled") ?: false,
                            requireApprovalBeforePublish = doc.getBoolean("requireApprovalBeforePublish") ?: true,
                            cadenceHours = (doc.getLong("cadenceHours") ?: 24L).toInt().coerceIn(1, 168),
                            publishTarget = doc.getString("publishTarget").orEmpty().ifBlank { SocialPublishTarget.BOTH.id },
                            lastPublishedAtMs = doc.getLong("lastPublishedAtMs") ?: 0L,
                            postsPublishedCount = (doc.getLong("postsPublishedCount") ?: 0L).toInt().coerceAtLeast(0),
                            createdBy = doc.getString("createdBy").orEmpty(),
                            createdAt = doc.getTimestamp("createdAt"),
                            updatedAt = doc.getTimestamp("updatedAt")
                        )
                    }.getOrNull()
                }
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeSocialAiPosts(isAdmin: Boolean): Flow<List<SocialAiPostDoc>> = callbackFlow {
        if (auth.currentUser == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val query = if (isAdmin) {
            socialAiPostsCol
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
        } else {
            socialAiPostsCol
                .whereEqualTo("status", SocialPostStatus.PUBLISHED.id)
                .limit(40)
        }
        val listener = query.addSnapshotListener { snap, error ->
            if (error != null) {
                Log.w(SOCIAL_PAGES_TAG, "observeSocialAiPosts error: ${error.message}")
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents.orEmpty().mapNotNull { doc ->
                runCatching {
                    val tags = (doc.get("hashtags") as? List<*>)
                        ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                        .orEmpty()
                    SocialAiPostDoc(
                        id = doc.id,
                        pageId = doc.getString("pageId").orEmpty(),
                        pageLabel = doc.getString("pageLabel").orEmpty(),
                        platform = doc.getString("platform").orEmpty().ifBlank { SocialPlatform.WEBSITE_RSS.id },
                        sourcePageUrl = doc.getString("sourcePageUrl").orEmpty(),
                        title = doc.getString("title").orEmpty(),
                        caption = doc.getString("caption").orEmpty(),
                        hashtags = tags,
                        callToAction = doc.getString("callToAction").orEmpty(),
                        relatedMovieTitle = doc.getString("relatedMovieTitle").orEmpty(),
                        publishTarget = doc.getString("publishTarget").orEmpty().ifBlank { SocialPublishTarget.COMMUNITY_FEED.id },
                        status = doc.getString("status").orEmpty().ifBlank { SocialPostStatus.DRAFT.id },
                        aiGenerated = doc.getBoolean("aiGenerated") ?: true,
                        modelUsed = doc.getString("modelUsed").orEmpty(),
                        createdBy = doc.getString("createdBy").orEmpty(),
                        publishedAt = doc.getTimestamp("publishedAt"),
                        createdAt = doc.getTimestamp("createdAt"),
                        updatedAt = doc.getTimestamp("updatedAt")
                    )
                }.getOrNull()
            }.sortedByDescending {
                (it.publishedAt?.seconds ?: it.createdAt?.seconds ?: 0L)
            }
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    suspend fun saveSocialPage(page: SocialPageDoc): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        val validUrl = SocialUrlValidator.normalizeAndValidateHttpsUrl(page.pageUrl)
            ?: return Result.failure(IllegalArgumentException("Enter a valid https:// social page link."))
        val safeLabel = page.label.trim().take(80)
        if (safeLabel.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a display label for this social page."))
        }
        val safeHandle = page.handle.trim().take(60)
        val safeDesc = page.description.trim().take(300)
        val detectedPlatform = if (page.platform.isBlank()) {
            SocialPlatform.detectFromUrl(validUrl)
        } else {
            SocialPlatform.fromId(page.platform)
        }
        val safeTarget = SocialPublishTarget.fromId(page.publishTarget).id
        val safeCadence = page.cadenceHours.coerceIn(1, 168)

        val isCreate = page.id.isBlank()
        val docRef = if (isCreate) socialPagesCol.document() else socialPagesCol.document(page.id)
        return try {
            if (isCreate) {
                docRef.set(
                    mapOf(
                        "label" to safeLabel,
                        "handle" to safeHandle,
                        "platform" to detectedPlatform.id,
                        "pageUrl" to validUrl,
                        "description" to safeDesc,
                        "autoPublishEnabled" to page.autoPublishEnabled,
                        "requireApprovalBeforePublish" to page.requireApprovalBeforePublish,
                        "cadenceHours" to safeCadence,
                        "publishTarget" to safeTarget,
                        "lastPublishedAtMs" to page.lastPublishedAtMs.coerceAtLeast(0L),
                        "postsPublishedCount" to page.postsPublishedCount.coerceAtLeast(0),
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "label" to safeLabel,
                        "handle" to safeHandle,
                        "platform" to detectedPlatform.id,
                        "pageUrl" to validUrl,
                        "description" to safeDesc,
                        "autoPublishEnabled" to page.autoPublishEnabled,
                        "requireApprovalBeforePublish" to page.requireApprovalBeforePublish,
                        "cadenceHours" to safeCadence,
                        "publishTarget" to safeTarget,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val op = if (isCreate) OperationType.CREATE else OperationType.UPDATE
            Result.failure(
                IllegalStateException(
                    FirestoreErrorHandler.handleFirestoreError(e, op, "socialPages/${docRef.id}", auth),
                    e
                )
            )
        }
    }

    suspend fun toggleAutoPublish(pageId: String, enabled: Boolean): Result<Unit> = try {
        socialPagesCol.document(pageId).update(
            mapOf(
                "autoPublishEnabled" to enabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(
            IllegalStateException(
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "socialPages/$pageId", auth),
                e
            )
        )
    }

    suspend fun deleteSocialPage(pageId: String): Result<Unit> = try {
        socialPagesCol.document(pageId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(
            IllegalStateException(
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "socialPages/$pageId", auth),
                e
            )
        )
    }

    suspend fun createSocialAiPost(post: SocialAiPostDoc): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        val validUrl = SocialUrlValidator.normalizeAndValidateHttpsUrl(post.sourcePageUrl)
            ?: return Result.failure(IllegalArgumentException("Source social page link must use https://."))
        val safeTitle = post.title.trim().take(120)
        val safeCaption = post.caption.trim().take(1000)
        if (safeTitle.isEmpty() || safeCaption.isEmpty()) {
            return Result.failure(IllegalArgumentException("AI post title and caption cannot be empty."))
        }
        val safeTags = post.hashtags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(8)
        val safeStatus = SocialPostStatus.fromId(post.status).id
        val safeTarget = SocialPublishTarget.fromId(post.publishTarget).id
        val safePlatform = SocialPlatform.fromId(post.platform).id
        val docRef = socialAiPostsCol.document()
        val payload = hashMapOf<String, Any?>(
            "pageId" to post.pageId.trim().take(128),
            "pageLabel" to post.pageLabel.trim().take(80),
            "platform" to safePlatform,
            "sourcePageUrl" to validUrl,
            "title" to safeTitle,
            "caption" to safeCaption,
            "hashtags" to safeTags,
            "callToAction" to post.callToAction.trim().take(120),
            "relatedMovieTitle" to post.relatedMovieTitle.trim().take(140),
            "publishTarget" to safeTarget,
            "status" to safeStatus,
            "aiGenerated" to post.aiGenerated,
            "modelUsed" to post.modelUsed.trim().take(80),
            "createdBy" to uid,
            "publishedAt" to if (safeStatus == SocialPostStatus.PUBLISHED.id) FieldValue.serverTimestamp() else null,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.set(payload).await()
            if (safeStatus == SocialPostStatus.PUBLISHED.id && post.pageId.isNotBlank()) {
                markPagePublishedNow(post.pageId)
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "socialAiPosts/${docRef.id}", auth),
                    e
                )
            )
        }
    }

    suspend fun updateSocialAiPostStatus(
        post: SocialAiPostDoc,
        newStatus: SocialPostStatus
    ): Result<Unit> = try {
        val updates = hashMapOf<String, Any?>(
            "status" to newStatus.id,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (newStatus == SocialPostStatus.PUBLISHED) {
            updates["publishedAt"] = FieldValue.serverTimestamp()
        }
        socialAiPostsCol.document(post.id).update(updates).await()
        if (newStatus == SocialPostStatus.PUBLISHED && post.pageId.isNotBlank()) {
            markPagePublishedNow(post.pageId)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(
            IllegalStateException(
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "socialAiPosts/${post.id}", auth),
                e
            )
        )
    }

    suspend fun deleteSocialAiPost(postId: String): Result<Unit> = try {
        socialAiPostsCol.document(postId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(
            IllegalStateException(
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "socialAiPosts/$postId", auth),
                e
            )
        )
    }

    suspend fun markPagePublishedNow(pageId: String): Result<Unit> = try {
        socialPagesCol.document(pageId).update(
            mapOf(
                "lastPublishedAtMs" to System.currentTimeMillis(),
                "postsPublishedCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(SOCIAL_PAGES_TAG, "markPagePublishedNow failed for $pageId: ${e.message}")
        Result.failure(e)
    }
}
