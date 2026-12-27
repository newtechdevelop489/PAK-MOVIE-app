package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.streaming.OfflineMovieDownloadManager
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ZpwFirestoreRepository(
    context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    private val policyRef get() = db.collection("appConfig").document("adminPolicy")
    private val adminSeatsCol get() = db.collection("adminSeats")
    private val usersCol get() = db.collection("users")
    private val moviesCol get() = db.collection("movies")
    private val shortsCol get() = db.collection("shorts")
    private val auditLogsCol get() = db.collection("adminAuditLogs")

    fun observeAdminPolicy(): Flow<ZpwFirestoreUiState<AdminPolicyDoc>> = callbackFlow {
        trySend(ZpwFirestoreUiState.Loading)
        val listener = policyRef.addSnapshotListener { snap, error ->
            if (error != null) {
                val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.GET, "appConfig/adminPolicy", auth)
                trySend(
                    ZpwFirestoreUiState.Error(
                        message = msg,
                        isPermissionDenied = fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    )
                )
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) {
                trySend(ZpwFirestoreUiState.Success(AdminPolicyDoc()))
            } else {
                trySend(ZpwFirestoreUiState.Success(snap.toAdminPolicyDoc()))
            }
        }
        awaitClose { listener.remove() }
    }

    fun observeAdminSeats(): Flow<ZpwFirestoreUiState<List<AdminSeatDoc>>> = callbackFlow {
        trySend(ZpwFirestoreUiState.Loading)
        val listener = adminSeatsCol
            .orderBy("seatNumber", Query.Direction.ASCENDING)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, "adminSeats", auth)
                    trySend(
                        ZpwFirestoreUiState.Error(
                            message = msg,
                            isPermissionDenied = fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        )
                    )
                    return@addSnapshotListener
                }
                val seats = snaps?.documents.orEmpty().mapNotNull { doc ->
                    doc.toAdminSeatDoc()
                }
                trySend(ZpwFirestoreUiState.Success(seats))
            }
        awaitClose { listener.remove() }
    }

    fun observeMovies(): Flow<ZpwFirestoreUiState<List<FirestoreMovieDoc>>> = callbackFlow {
        trySend(ZpwFirestoreUiState.Loading)
        val listener = moviesCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, "movies", auth)
                    trySend(
                        ZpwFirestoreUiState.Error(
                            message = msg,
                            isPermissionDenied = fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        )
                    )
                    return@addSnapshotListener
                }
                val movies = snaps?.documents.orEmpty().map { it.toMovieDoc() }
                trySend(ZpwFirestoreUiState.Success(movies))
            }
        awaitClose { listener.remove() }
    }

    fun observeShorts(): Flow<ZpwFirestoreUiState<List<FirestoreShortDoc>>> = callbackFlow {
        trySend(ZpwFirestoreUiState.Loading)
        val listener = shortsCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, "shorts", auth)
                    trySend(
                        ZpwFirestoreUiState.Error(
                            message = msg,
                            isPermissionDenied = fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        )
                    )
                    return@addSnapshotListener
                }
                val shorts = snaps?.documents.orEmpty().map { it.toShortDoc() }
                trySend(ZpwFirestoreUiState.Success(shorts))
            }
        awaitClose { listener.remove() }
    }

    fun observeShortComments(shortId: String): Flow<ZpwFirestoreUiState<List<FirestoreShortCommentDoc>>> = callbackFlow {
        if (shortId.isBlank()) {
            trySend(ZpwFirestoreUiState.Success(emptyList()))
            awaitClose { }
            return@callbackFlow
        }
        trySend(ZpwFirestoreUiState.Loading)
        val path = "shorts/$shortId/comments"
        val listener = shortsCol.document(shortId)
            .collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path, auth)
                    trySend(
                        ZpwFirestoreUiState.Error(
                            message = msg,
                            isPermissionDenied = fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        )
                    )
                    return@addSnapshotListener
                }
                val comments = snaps?.documents.orEmpty().map { it.toShortCommentDoc() }
                trySend(ZpwFirestoreUiState.Success(comments))
            }
        awaitClose { listener.remove() }
    }

    fun observeUserDownloads(userId: String): Flow<ZpwFirestoreUiState<List<OfflineDownloadDoc>>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(ZpwFirestoreUiState.Success(emptyList()))
            awaitClose { }
            return@callbackFlow
        }
        trySend(ZpwFirestoreUiState.Loading)
        val path = "users/$userId/downloads"
        val listener = usersCol.document(userId)
            .collection("downloads")
            .orderBy("downloadedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path, auth)
                    trySend(
                        ZpwFirestoreUiState.Error(
                            message = msg,
                            isPermissionDenied = fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        )
                    )
                    return@addSnapshotListener
                }
                val downloads = snaps?.documents.orEmpty().map { it.toOfflineDownloadDoc() }
                trySend(ZpwFirestoreUiState.Success(downloads))
            }
        awaitClose { listener.remove() }
    }

    fun observeWatchlist(userId: String): Flow<ZpwFirestoreUiState<List<WatchlistItemDoc>>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(ZpwFirestoreUiState.Success(emptyList()))
            awaitClose { }
            return@callbackFlow
        }
        trySend(ZpwFirestoreUiState.Loading)
        val path = "users/$userId/watchlist"
        val listener = usersCol.document(userId)
            .collection("watchlist")
            .orderBy("addedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path, auth)
                    trySend(
                        ZpwFirestoreUiState.Error(
                            message = msg,
                            isPermissionDenied = fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        )
                    )
                    return@addSnapshotListener
                }
                val items = snaps?.documents.orEmpty().map { it.toWatchlistItemDoc() }
                trySend(ZpwFirestoreUiState.Success(items))
            }
        awaitClose { listener.remove() }
    }

    fun observeWatchProgress(userId: String): Flow<ZpwFirestoreUiState<Map<String, WatchProgressDoc>>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(ZpwFirestoreUiState.Success(emptyMap()))
            awaitClose { }
            return@callbackFlow
        }
        trySend(ZpwFirestoreUiState.Loading)
        val path = "users/$userId/watchProgress"
        val listener = usersCol.document(userId)
            .collection("watchProgress")
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path, auth)
                    trySend(
                        ZpwFirestoreUiState.Error(
                            message = msg,
                            isPermissionDenied = fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        )
                    )
                    return@addSnapshotListener
                }
                val map = snaps?.documents.orEmpty()
                    .map { it.toWatchProgressDoc() }
                    .associateBy { it.contentId.ifBlank { it.id } }
                trySend(ZpwFirestoreUiState.Success(map))
            }
        awaitClose { listener.remove() }
    }

    fun observeAuditLogs(): Flow<ZpwFirestoreUiState<List<AdminAuditLogDoc>>> = callbackFlow {
        trySend(ZpwFirestoreUiState.Loading)
        val listener = auditLogsCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, "adminAuditLogs", auth)
                    trySend(
                        ZpwFirestoreUiState.Error(
                            message = msg,
                            isPermissionDenied = fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        )
                    )
                    return@addSnapshotListener
                }
                val logs = snaps?.documents.orEmpty().map { it.toAuditLogDoc() }
                trySend(ZpwFirestoreUiState.Success(logs))
            }
        awaitClose { listener.remove() }
    }

    suspend fun ensureUserDocument(
        user: FirebaseUser,
        providerId: String
    ): Result<UserAccountDoc> {
        val path = "users/${user.uid}"
        return try {
            val policySnap = policyRef.get().await()
            val policy = if (policySnap.exists()) policySnap.toAdminPolicyDoc() else AdminPolicyDoc()
            val isUserAdmin = policy.isAdmin(user.uid)
            val resolvedRole = if (isUserAdmin) "admin" else "user"

            val userRef = usersCol.document(user.uid)
            val existingSnap = userRef.get().await()
            val displayName = user.displayName?.trim()?.takeIf { it.isNotEmpty() }
                ?: user.email?.substringBefore("@")?.takeIf { it.isNotEmpty() }
                ?: "ZPW Viewer"
            val email = user.email.orEmpty()
            val normalizedProvider = if (providerId.contains("apple", ignoreCase = true)) "apple" else "google"

            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to displayName.take(80),
                    "email" to email.take(160),
                    "authProvider" to normalizedProvider,
                    "role" to resolvedRole,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to displayName.take(80),
                    "email" to email.take(160),
                    "authProvider" to normalizedProvider,
                    "role" to resolvedRole,
                    "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(payload).await()
            }
            Result.success(
                UserAccountDoc(
                    id = user.uid,
                    userId = user.uid,
                    displayName = displayName,
                    email = email,
                    authProvider = normalizedProvider,
                    role = resolvedRole
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path, auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    /**
     * Enforces the locked single-admin policy (max 1 Admin, email ddgo4763@gmail.com only).
     * Automatically tightens any legacy maxAdmins=2 document down to 1 seat for the verified owner.
     */
    suspend fun claimAdminSeat(user: FirebaseUser): Result<AdminSeatDoc> {
        val uid = user.uid
        val displayName = (user.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user.email?.substringBefore("@")
            ?: "ZPW Admin").take(80)
        val rawEmail = user.email?.trim().orEmpty()
        if (!AdminPolicyDoc.isAllowedAdminEmail(rawEmail)) {
            return Result.failure(
                IllegalStateException("Admin access is locked to ${AdminPolicyDoc.LOCKED_ADMIN_EMAIL} only (maximum 1 Admin allowed).")
            )
        }
        val email = AdminPolicyDoc.LOCKED_ADMIN_EMAIL

        return try {
            val existingSnap = policyRef.get().await()
            val batch = db.batch()
            val seatNumber = 1

            if (!existingSnap.exists()) {
                batch.set(
                    policyRef,
                    mapOf(
                        "maxAdmins" to 1,
                        "adminUids" to listOf(uid),
                        "storageProvider" to "cloudflare_stream_r2_unlimited",
                        "hlsRequireSignedTokens" to true,
                        "hlsStreamEnabled" to true,
                        "hlsDefaultStreamUrl" to "",
                        "serverStatus" to "online",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val policy = existingSnap.toAdminPolicyDoc()
                if (policy.isAdmin(uid, rawEmail) && policy.maxAdmins == 1 && policy.adminUids == listOf(uid)) {
                    return Result.success(
                        AdminSeatDoc(
                            id = uid,
                            uid = uid,
                            seatNumber = 1,
                            displayName = displayName,
                            email = email
                        )
                    )
                }
                if (!policy.isAdmin(uid, rawEmail) && policy.adminUids.isNotEmpty()) {
                    return Result.failure(
                        IllegalStateException("Admin access is already locked to a single verified owner account.")
                    )
                }
                batch.update(
                    policyRef,
                    mapOf(
                        "maxAdmins" to 1,
                        "adminUids" to listOf(uid),
                        "storageProvider" to policy.storageProvider,
                        "hlsRequireSignedTokens" to policy.hlsRequireSignedTokens,
                        "hlsStreamEnabled" to policy.hlsStreamEnabled,
                        "hlsDefaultStreamUrl" to policy.hlsDefaultStreamUrl,
                        "serverStatus" to policy.serverStatus,
                        "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val existingSeatSnap = adminSeatsCol.document(uid).get().await()
            batch.set(
                adminSeatsCol.document(uid),
                mapOf(
                    "uid" to uid,
                    "seatNumber" to seatNumber,
                    "displayName" to displayName,
                    "email" to email,
                    "claimedAt" to (existingSeatSnap.getTimestamp("claimedAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val userSnap = usersCol.document(uid).get().await()
            val provider = userSnap.getString("authProvider") ?: "google"
            batch.set(
                usersCol.document(uid),
                mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "authProvider" to provider,
                    "role" to "admin",
                    "createdAt" to (userSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            // Best-effort cleanup of any legacy extra adminSeats docs
            runCatching {
                val allSeats = adminSeatsCol.get().await()
                allSeats.documents.filter { it.id != uid }.forEach { extra ->
                    extra.reference.delete().await()
                }
            }
            recordAuditLog(
                action = "ADMIN_SEAT_LOCKED_SINGLE",
                targetId = uid,
                summary = "Single Admin lock verified (1/1) for $email"
            )
            Result.success(
                AdminSeatDoc(
                    id = uid,
                    uid = uid,
                    seatNumber = seatNumber,
                    displayName = displayName,
                    email = email
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "appConfig/adminPolicy", auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun lockSingleAdminPolicyIfNeeded(user: FirebaseUser) {
        if (!AdminPolicyDoc.isAllowedAdminEmail(user.email)) return
        try {
            val snap = policyRef.get().await()
            if (!snap.exists()) return
            val policy = snap.toAdminPolicyDoc()
            if (policy.isAdmin(user.uid, user.email) && (policy.maxAdmins != 1 || policy.adminUids != listOf(user.uid))) {
                claimAdminSeat(user)
            }
        } catch (_: Exception) {
            // Non-blocking migration check
        }
    }

    suspend fun uploadMovieAsAdmin(movie: FirestoreMovieDoc): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Authentication required."))
        val docRef = if (movie.id.isBlank()) moviesCol.document() else moviesCol.document(movie.id)
        val path = "movies/${docRef.id}"
        return try {
            val payload = mapOf(
                "title" to movie.title.trim().take(140),
                "description" to movie.description.trim().take(1500),
                "pillar" to movie.pillar.ifBlank { "Movies" },
                "genre" to movie.genre.trim().ifBlank { "Drama" }.take(60),
                "releaseYear" to movie.releaseYear.trim().ifBlank { "2026" }.take(12),
                "ageRating" to movie.ageRating.trim().ifBlank { "PG-13" }.take(16),
                "durationLabel" to movie.durationLabel.trim().ifBlank { "2h 00m" }.take(40),
                "formatLabel" to movie.formatLabel.trim().ifBlank { "4K HDR" }.take(30),
                "hlsManifestUrl" to movie.hlsManifestUrl.trim().take(600),
                "videoAssetId" to movie.videoAssetId.trim().take(120),
                "cloudflareUid" to movie.cloudflareUid.trim().take(120),
                "fileSizeLabel" to movie.fileSizeLabel.trim().ifBlank { "Unlimited Cloud" }.take(40),
                "featured" to movie.featured,
                "downloadable" to movie.downloadable,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            recordAuditLog(
                action = "ADMIN_MOVIE_UPLOADED",
                targetId = docRef.id,
                summary = "Published '${movie.title.trim()}' (${movie.pillar}) to Unlimited Stream Catalog"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path, auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun deleteMovieAsAdmin(movieId: String, movieTitle: String): Result<Unit> {
        val path = "movies/$movieId"
        return try {
            moviesCol.document(movieId).delete().await()
            recordAuditLog(
                action = "ADMIN_MOVIE_DELETED",
                targetId = movieId,
                summary = "Removed movie '$movieTitle' from catalog"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun updateAdminStorageSettings(hlsRequireSignedTokens: Boolean): Result<Unit> {
        val existing = try {
            val snap = policyRef.get().await()
            if (snap.exists()) snap.toAdminPolicyDoc() else AdminPolicyDoc()
        } catch (_: Exception) {
            AdminPolicyDoc()
        }
        return updateAdminHlsConfig(
            hlsStreamEnabled = existing.hlsStreamEnabled,
            hlsRequireSignedTokens = hlsRequireSignedTokens,
            hlsDefaultStreamUrl = existing.hlsDefaultStreamUrl,
            serverStatus = existing.serverStatus
        )
    }

    suspend fun updateAdminHlsConfig(
        hlsStreamEnabled: Boolean,
        hlsRequireSignedTokens: Boolean,
        hlsDefaultStreamUrl: String,
        serverStatus: String = "online"
    ): Result<Unit> {
        val cleanUrl = hlsDefaultStreamUrl.trim()
        if (cleanUrl.isNotEmpty() && !cleanUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Master HLS stream URL must start with https://"))
        }
        val normalizedStatus = if (serverStatus == "maintenance") "maintenance" else "online"
        return try {
            val existingSnap = policyRef.get().await()
            val policy = if (existingSnap.exists()) existingSnap.toAdminPolicyDoc() else AdminPolicyDoc()
            val singleAdminUid = auth.currentUser?.uid ?: policy.adminUids.firstOrNull().orEmpty()
            policyRef.update(
                mapOf(
                    "maxAdmins" to 1,
                    "adminUids" to listOf(singleAdminUid),
                    "storageProvider" to "cloudflare_stream_r2_unlimited",
                    "hlsRequireSignedTokens" to hlsRequireSignedTokens,
                    "hlsStreamEnabled" to hlsStreamEnabled,
                    "hlsDefaultStreamUrl" to cleanUrl.take(600),
                    "serverStatus" to normalizedStatus,
                    "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog(
                action = "ADMIN_HLS_POLICY_UPDATED",
                targetId = "adminPolicy",
                summary = "HLS stream=${if (hlsStreamEnabled) "ON" else "OFF"}, signedTokens=$hlsRequireSignedTokens, server=$normalizedStatus"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "appConfig/adminPolicy", auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun checkServerHealth(): Result<ServerHealthPing> {
        val startMs = System.currentTimeMillis()
        return try {
            val snap = policyRef.get().await()
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            com.example.data.telemetry.ZpwPerformanceTelemetry.recordDbLatency(latency, success = true)
            val policy = if (snap.exists()) snap.toAdminPolicyDoc() else AdminPolicyDoc()
            Result.success(
                ServerHealthPing(
                    online = true,
                    latencyMs = latency,
                    hlsStreamEnabled = policy.hlsStreamEnabled,
                    serverStatus = policy.serverStatus
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            com.example.data.telemetry.ZpwPerformanceTelemetry.recordDbLatency(latency, success = false)
            Result.failure(e)
        }
    }

    suspend fun saveWatchlistItem(item: WatchlistItemDoc): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in to save titles to My List."))
        val docRef = usersCol.document(uid).collection("watchlist").document(item.contentId)
        val path = "users/$uid/watchlist/${item.contentId}"
        return try {
            val existing = docRef.get().await()
            docRef.set(
                mapOf(
                    "contentId" to item.contentId.take(120),
                    "userId" to uid,
                    "title" to item.title.trim().ifBlank { "Untitled" }.take(140),
                    "pillar" to item.pillar.ifBlank { "Movies" }.take(40),
                    "genre" to item.genre.ifBlank { "Drama" }.take(60),
                    "formatLabel" to item.formatLabel.ifBlank { "4K HDR" }.take(40),
                    "hlsManifestUrl" to item.hlsManifestUrl.trim().take(600),
                    "addedAt" to (existing.getTimestamp("addedAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path, auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun removeWatchlistItem(contentId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Authentication required."))
        val path = "users/$uid/watchlist/$contentId"
        return try {
            usersCol.document(uid).collection("watchlist").document(contentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun saveWatchProgress(progress: WatchProgressDoc): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (progress.contentId.isBlank()) return Result.success(Unit)
        val path = "users/$uid/watchProgress/${progress.contentId}"
        val clampedDuration = progress.durationSeconds.coerceAtLeast(0.0)
        val clampedPos = progress.positionSeconds.coerceAtLeast(0.0)
        val ratio = if (clampedDuration > 0.0) (clampedPos / clampedDuration).coerceIn(0.0, 1.0) else progress.progressRatio.coerceIn(0.0, 1.0)
        return try {
            usersCol.document(uid).collection("watchProgress").document(progress.contentId).set(
                mapOf(
                    "contentId" to progress.contentId.take(120),
                    "userId" to uid,
                    "videoAssetId" to progress.videoAssetId.take(120),
                    "positionSeconds" to clampedPos,
                    "durationSeconds" to clampedDuration,
                    "progressRatio" to ratio,
                    "isCompleted" to (ratio >= 0.92 || progress.isCompleted),
                    "selectedAudioLang" to progress.selectedAudioLang.take(16),
                    "selectedSubtitleLang" to progress.selectedSubtitleLang.take(16),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path, auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun publishCommunityShort(
        title: String,
        caption: String,
        genre: String,
        durationLabel: String,
        mediaUri: String
    ): Result<String> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in to post a Short."))
        val docRef = shortsCol.document()
        val path = "shorts/${docRef.id}"
        val authorName = (user.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user.email?.substringBefore("@")
            ?: "Community Creator").take(80)
        return try {
            val payload = mapOf(
                "authorUid" to user.uid,
                "authorName" to authorName,
                "title" to title.trim().take(120),
                "caption" to caption.trim().take(600),
                "genre" to genre.trim().ifBlank { "Community" }.take(40),
                "durationLabel" to durationLabel.trim().ifBlank { "1m" }.take(20),
                "mediaUri" to mediaUri.trim().take(600),
                "cloudflareUid" to "",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path, auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun likeShort(shortId: String): Result<Unit> {
        val path = "shorts/$shortId"
        return try {
            val snap = shortsCol.document(shortId).get().await()
            val currentLikes = (snap.get("likesCount") as? Number)?.toLong() ?: 0L
            shortsCol.document(shortId).update(
                mapOf(
                    "likesCount" to currentLikes + 1L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun postShortComment(shortId: String, text: String): Result<String> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in to comment."))
        val shortRef = shortsCol.document(shortId)
        val commentRef = shortRef.collection("comments").document()
        val path = "shorts/$shortId/comments/${commentRef.id}"
        val authorName = (user.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user.email?.substringBefore("@")
            ?: "Viewer").take(80)
        return try {
            val shortSnap = shortRef.get().await()
            val currentComments = (shortSnap.get("commentsCount") as? Number)?.toLong() ?: 0L
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "shortId" to shortId,
                    "authorUid" to user.uid,
                    "authorName" to authorName,
                    "text" to text.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                shortRef,
                mapOf(
                    "commentsCount" to currentComments + 1L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(commentRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path, auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun deleteShortAsAdminOrOwner(shortId: String): Result<Unit> {
        val path = "shorts/$shortId"
        return try {
            shortsCol.document(shortId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun saveOfflineDownloadRecord(download: OfflineDownloadDoc): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in to manage downloads."))
        val path = "users/$uid/downloads/${download.movieId}"
        return try {
            usersCol.document(uid).collection("downloads").document(download.movieId)
                .set(
                    mapOf(
                        "movieId" to download.movieId,
                        "userId" to uid,
                        "title" to download.title.take(140),
                        "localFilePath" to download.localFilePath.take(400),
                        "hlsManifestUrl" to download.hlsManifestUrl.take(600),
                        "sizeBytes" to download.sizeBytes.coerceAtLeast(0L),
                        "qualityLabel" to download.qualityLabel.take(40),
                        "downloadedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path, auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun removeOfflineDownloadRecord(movieId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid/downloads/$movieId"
        return try {
            OfflineMovieDownloadManager(appContext).deleteLocalDownload(movieId)
            usersCol.document(uid).collection("downloads").document(movieId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path, auth)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    private suspend fun recordAuditLog(action: String, targetId: String, summary: String) {
        val uid = auth.currentUser?.uid ?: return
        try {
            auditLogsCol.document().set(
                mapOf(
                    "actorUid" to uid,
                    "action" to action.take(80),
                    "targetId" to targetId.take(140),
                    "summary" to summary.take(400),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Audit log failures should not crash primary user action
        }
    }

    private fun DocumentSnapshot.toAdminPolicyDoc(): AdminPolicyDoc {
        @Suppress("UNCHECKED_CAST")
        val rawUids = (get("adminUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return AdminPolicyDoc(
            id = id,
            maxAdmins = (get("maxAdmins") as? Number)?.toInt() ?: 1,
            adminUids = rawUids,
            storageProvider = getString("storageProvider") ?: "cloudflare_stream_r2_unlimited",
            hlsRequireSignedTokens = getBoolean("hlsRequireSignedTokens") ?: true,
            hlsStreamEnabled = getBoolean("hlsStreamEnabled") ?: true,
            hlsDefaultStreamUrl = getString("hlsDefaultStreamUrl") ?: "",
            serverStatus = getString("serverStatus") ?: "online",
            createdAt = getTimestamp("createdAt"),
            updatedAt = getTimestamp("updatedAt")
        )
    }

    private fun DocumentSnapshot.toAdminSeatDoc(): AdminSeatDoc? {
        val uid = getString("uid") ?: return null
        return AdminSeatDoc(
            id = id,
            uid = uid,
            seatNumber = (get("seatNumber") as? Number)?.toInt() ?: 1,
            displayName = getString("displayName") ?: "ZPW Admin",
            email = getString("email") ?: "",
            adminRole = getString("adminRole") ?: AdminRole.SUPER_ADMIN.id,
            claimedAt = getTimestamp("claimedAt"),
            updatedAt = getTimestamp("updatedAt")
        )
    }

    private fun DocumentSnapshot.toMovieDoc(): FirestoreMovieDoc {
        return FirestoreMovieDoc(
            id = id,
            title = getString("title") ?: "",
            description = getString("description") ?: "",
            pillar = getString("pillar") ?: "Movies",
            genre = getString("genre") ?: "Drama",
            releaseYear = getString("releaseYear") ?: "2026",
            ageRating = getString("ageRating") ?: "PG-13",
            durationLabel = getString("durationLabel") ?: "2h 00m",
            formatLabel = getString("formatLabel") ?: "4K HDR",
            hlsManifestUrl = getString("hlsManifestUrl") ?: "",
            videoAssetId = getString("videoAssetId") ?: "",
            cloudflareUid = getString("cloudflareUid") ?: "",
            fileSizeLabel = getString("fileSizeLabel") ?: "Unlimited Cloud",
            featured = getBoolean("featured") ?: false,
            downloadable = getBoolean("downloadable") ?: true,
            isPublished = getBoolean("isPublished") ?: true,
            language = getString("language") ?: "",
            country = getString("country") ?: "",
            director = getString("director") ?: "",
            cast = getString("cast") ?: "",
            trailerUrl = getString("trailerUrl") ?: "",
            posterUrl = getString("posterUrl") ?: "",
            backdropUrl = getString("backdropUrl") ?: "",
            subtitlesLabel = getString("subtitlesLabel") ?: "",
            audioLanguagesLabel = getString("audioLanguagesLabel") ?: "",
            createdBy = getString("createdBy") ?: "",
            createdAt = getTimestamp("createdAt"),
            updatedAt = getTimestamp("updatedAt")
        )
    }

    private fun DocumentSnapshot.toShortDoc(): FirestoreShortDoc {
        return FirestoreShortDoc(
            id = id,
            authorUid = getString("authorUid") ?: "",
            authorName = getString("authorName") ?: "Community Creator",
            title = getString("title") ?: "",
            caption = getString("caption") ?: "",
            genre = getString("genre") ?: "Community",
            durationLabel = getString("durationLabel") ?: "1m",
            mediaUri = getString("mediaUri") ?: "",
            cloudflareUid = getString("cloudflareUid") ?: "",
            likesCount = (get("likesCount") as? Number)?.toLong() ?: 0L,
            commentsCount = (get("commentsCount") as? Number)?.toLong() ?: 0L,
            createdAt = getTimestamp("createdAt"),
            updatedAt = getTimestamp("updatedAt")
        )
    }

    private fun DocumentSnapshot.toShortCommentDoc(): FirestoreShortCommentDoc {
        return FirestoreShortCommentDoc(
            id = id,
            shortId = getString("shortId") ?: "",
            authorUid = getString("authorUid") ?: "",
            authorName = getString("authorName") ?: "Viewer",
            text = getString("text") ?: "",
            createdAt = getTimestamp("createdAt"),
            updatedAt = getTimestamp("updatedAt")
        )
    }

    private fun DocumentSnapshot.toOfflineDownloadDoc(): OfflineDownloadDoc {
        return OfflineDownloadDoc(
            id = id,
            movieId = getString("movieId") ?: id,
            userId = getString("userId") ?: "",
            title = getString("title") ?: "",
            localFilePath = getString("localFilePath") ?: "",
            hlsManifestUrl = getString("hlsManifestUrl") ?: "",
            sizeBytes = (get("sizeBytes") as? Number)?.toLong() ?: 0L,
            qualityLabel = getString("qualityLabel") ?: "1080p Offline",
            downloadedAt = getTimestamp("downloadedAt"),
            updatedAt = getTimestamp("updatedAt")
        )
    }

    private fun DocumentSnapshot.toAuditLogDoc(): AdminAuditLogDoc {
        return AdminAuditLogDoc(
            id = id,
            actorUid = getString("actorUid") ?: "",
            action = getString("action") ?: "",
            targetId = getString("targetId") ?: "",
            summary = getString("summary") ?: "",
            createdAt = getTimestamp("createdAt")
        )
    }

    private fun DocumentSnapshot.toWatchlistItemDoc(): WatchlistItemDoc {
        return WatchlistItemDoc(
            id = id,
            contentId = getString("contentId") ?: id,
            userId = getString("userId") ?: "",
            title = getString("title") ?: "",
            pillar = getString("pillar") ?: "Movies",
            genre = getString("genre") ?: "Drama",
            formatLabel = getString("formatLabel") ?: "4K HDR",
            hlsManifestUrl = getString("hlsManifestUrl") ?: "",
            addedAt = getTimestamp("addedAt"),
            updatedAt = getTimestamp("updatedAt")
        )
    }

    private val reviewsCol get() = db.collection("movieReviews")
    private val collectionsCol get() = db.collection("movieCollections")
    private val aiRunsCol get() = db.collection("aiAgentRuns")
    private val aiApprovalsCol get() = db.collection("aiApprovals")

    fun observeMovieReviews(movieId: String): Flow<ZpwFirestoreUiState<List<MovieReviewDoc>>> = callbackFlow {
        if (movieId.isBlank()) {
            trySend(ZpwFirestoreUiState.Success(emptyList()))
            awaitClose { }
            return@callbackFlow
        }
        trySend(ZpwFirestoreUiState.Loading)
        val listener = reviewsCol
            .whereEqualTo("movieId", movieId)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, "movieReviews", auth)
                    trySend(ZpwFirestoreUiState.Error(msg, fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED))
                    return@addSnapshotListener
                }
                val list = snaps?.documents.orEmpty().map { it.toMovieReviewDoc() }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(ZpwFirestoreUiState.Success(list))
            }
        awaitClose { listener.remove() }
    }

    suspend fun submitMovieReview(movieId: String, rating: Int, comment: String): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in to rate this movie."))
        val docRef = reviewsCol.document()
        val path = "movieReviews/${docRef.id}"
        val authorName = (user.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user.email?.substringBefore("@") ?: "Viewer").take(80)
        val startMs = System.currentTimeMillis()
        return try {
            docRef.set(
                mapOf(
                    "movieId" to movieId.take(120),
                    "userId" to user.uid,
                    "authorName" to authorName,
                    "rating" to rating.coerceIn(1, 5),
                    "comment" to comment.trim().take(800),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            com.example.data.telemetry.ZpwPerformanceTelemetry.recordDbLatency(System.currentTimeMillis() - startMs, true)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.telemetry.ZpwPerformanceTelemetry.recordDbLatency(System.currentTimeMillis() - startMs, false)
            Result.failure(IllegalStateException(FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path, auth), e))
        }
    }

    suspend fun deleteMovieReview(reviewId: String): Result<Unit> = try {
        reviewsCol.document(reviewId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "movieReviews/$reviewId", auth), e))
    }

    fun observeMovieCollections(): Flow<ZpwFirestoreUiState<List<MovieCollectionDoc>>> = callbackFlow {
        trySend(ZpwFirestoreUiState.Loading)
        val listener = collectionsCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, "movieCollections", auth)
                    trySend(ZpwFirestoreUiState.Error(msg, fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED))
                    return@addSnapshotListener
                }
                trySend(ZpwFirestoreUiState.Success(snaps?.documents.orEmpty().map { it.toMovieCollectionDoc() }))
            }
        awaitClose { listener.remove() }
    }

    fun observeUserMoviePreferences(userId: String): Flow<ZpwFirestoreUiState<UserMoviePreferencesDoc>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(ZpwFirestoreUiState.Success(UserMoviePreferencesDoc()))
            awaitClose { }
            return@callbackFlow
        }
        val listener = usersCol.document(userId).collection("moviePreferences").document("settings")
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.GET, "users/$userId/moviePreferences/settings", auth)
                    trySend(ZpwFirestoreUiState.Error(msg, fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED))
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) {
                    trySend(ZpwFirestoreUiState.Success(UserMoviePreferencesDoc(userId = userId)))
                } else {
                    trySend(ZpwFirestoreUiState.Success(snap.toMoviePreferencesDoc()))
                }
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveUserMoviePreferences(prefs: UserMoviePreferencesDoc): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in to save preferences."))
        val mode = when (prefs.preferredQualityMode) {
            "Data Saver", "Best", "Max HD", "Auto" -> prefs.preferredQualityMode
            else -> "Auto"
        }
        return try {
            usersCol.document(uid).collection("moviePreferences").document("settings")
                .set(
                    mapOf(
                        "userId" to uid,
                        "favoriteGenres" to prefs.favoriteGenres.distinct().take(20),
                        "preferredQualityMode" to mode,
                        "preferredAudioLanguage" to prefs.preferredAudioLanguage.ifBlank { "en" }.take(16),
                        "newMovieNotifications" to prefs.newMovieNotifications,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "users/$uid/moviePreferences/settings", auth), e))
        }
    }

    fun observeWatchHistory(userId: String): Flow<ZpwFirestoreUiState<List<WatchHistoryDoc>>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(ZpwFirestoreUiState.Success(emptyList()))
            awaitClose { }
            return@callbackFlow
        }
        val listener = usersCol.document(userId).collection("watchHistory")
            .orderBy("viewedAt", Query.Direction.DESCENDING)
            .limit(30)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, "users/$userId/watchHistory", auth)
                    trySend(ZpwFirestoreUiState.Error(msg, fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED))
                    return@addSnapshotListener
                }
                trySend(ZpwFirestoreUiState.Success(snaps?.documents.orEmpty().map { it.toWatchHistoryDoc() }))
            }
        awaitClose { listener.remove() }
    }

    suspend fun recordWatchHistory(contentId: String, title: String, genre: String, durationLabel: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (contentId.isBlank()) return Result.success(Unit)
        return try {
            usersCol.document(uid).collection("watchHistory").document(contentId.take(120))
                .set(
                    mapOf(
                        "contentId" to contentId.take(120),
                        "userId" to uid,
                        "title" to title.trim().ifBlank { "Untitled Movie" }.take(140),
                        "genre" to genre.trim().take(60),
                        "durationLabel" to durationLabel.trim().take(40),
                        "viewedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearWatchHistory(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val docs = usersCol.document(uid).collection("watchHistory").get().await()
            val batch = db.batch()
            docs.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeAiAgentRuns(): Flow<ZpwFirestoreUiState<List<AiAgentRunDoc>>> = callbackFlow {
        val listener = aiRunsCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, "aiAgentRuns", auth)
                    trySend(ZpwFirestoreUiState.Error(msg, fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED))
                    return@addSnapshotListener
                }
                trySend(ZpwFirestoreUiState.Success(snaps?.documents.orEmpty().map { it.toAiAgentRunDoc() }))
            }
        awaitClose { listener.remove() }
    }

    suspend fun recordAiAgentRun(
        agentId: String,
        modelUsed: String,
        healthScoreLabel: String,
        summary: String,
        durationMs: Long,
        findingsCount: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            aiRunsCol.document().set(
                mapOf(
                    "agentId" to agentId.take(60),
                    "actorUid" to uid,
                    "modelUsed" to modelUsed.take(80),
                    "healthScoreLabel" to healthScoreLabel.take(40),
                    "summary" to summary.take(600),
                    "durationMs" to durationMs.coerceAtLeast(0L),
                    "findingsCount" to findingsCount.coerceAtLeast(0),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    fun observeAiApprovals(): Flow<ZpwFirestoreUiState<List<AiApprovalDoc>>> = callbackFlow {
        val listener = aiApprovalsCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, "aiApprovals", auth)
                    trySend(ZpwFirestoreUiState.Error(msg, fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED))
                    return@addSnapshotListener
                }
                trySend(ZpwFirestoreUiState.Success(snaps?.documents.orEmpty().map { it.toAiApprovalDoc() }))
            }
        awaitClose { listener.remove() }
    }

    suspend fun recordAiApprovalProposal(
        agentId: String,
        actionType: String,
        targetId: String,
        title: String,
        rationale: String,
        riskLevel: String
    ): Result<String> {
        val normalizedRisk = if (riskLevel in listOf("LOW", "MEDIUM", "HIGH")) riskLevel else "MEDIUM"
        val docRef = aiApprovalsCol.document()
        return try {
            docRef.set(
                mapOf(
                    "agentId" to agentId.take(60),
                    "actionType" to actionType.take(80),
                    "targetId" to targetId.take(140),
                    "title" to title.take(160),
                    "rationale" to rationale.take(600),
                    "riskLevel" to normalizedRisk,
                    "status" to "pending",
                    "decidedBy" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun decideAiApproval(approvalId: String, approved: Boolean, summary: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Admin auth required."))
        return try {
            val docRef = aiApprovalsCol.document(approvalId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val createdAt = snap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
                docRef.update(
                    mapOf(
                        "status" to if (approved) "approved" else "rejected",
                        "decidedBy" to uid,
                        "createdAt" to createdAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            recordAuditLog(
                action = if (approved) "AI_APPROVAL_GRANTED" else "AI_APPROVAL_REJECTED",
                targetId = approvalId,
                summary = summary.take(400)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun DocumentSnapshot.toMovieReviewDoc(): MovieReviewDoc = MovieReviewDoc(
        id = id,
        movieId = getString("movieId") ?: "",
        userId = getString("userId") ?: "",
        authorName = getString("authorName") ?: "Viewer",
        rating = (get("rating") as? Number)?.toInt() ?: 5,
        comment = getString("comment") ?: "",
        createdAt = getTimestamp("createdAt"),
        updatedAt = getTimestamp("updatedAt")
    )

    private fun DocumentSnapshot.toMovieCollectionDoc(): MovieCollectionDoc {
        @Suppress("UNCHECKED_CAST")
        val ids = (get("movieIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return MovieCollectionDoc(
            id = id,
            title = getString("title") ?: "",
            description = getString("description") ?: "",
            movieIds = ids,
            createdBy = getString("createdBy") ?: "",
            createdAt = getTimestamp("createdAt"),
            updatedAt = getTimestamp("updatedAt")
        )
    }

    private fun DocumentSnapshot.toMoviePreferencesDoc(): UserMoviePreferencesDoc {
        @Suppress("UNCHECKED_CAST")
        val genres = (get("favoriteGenres") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return UserMoviePreferencesDoc(
            id = id,
            userId = getString("userId") ?: "",
            favoriteGenres = genres,
            preferredQualityMode = getString("preferredQualityMode") ?: "Auto",
            preferredAudioLanguage = getString("preferredAudioLanguage") ?: "en",
            newMovieNotifications = getBoolean("newMovieNotifications") ?: true,
            updatedAt = getTimestamp("updatedAt")
        )
    }

    private fun DocumentSnapshot.toWatchHistoryDoc(): WatchHistoryDoc = WatchHistoryDoc(
        id = id,
        contentId = getString("contentId") ?: id,
        userId = getString("userId") ?: "",
        title = getString("title") ?: "",
        genre = getString("genre") ?: "Drama",
        durationLabel = getString("durationLabel") ?: "2h 00m",
        viewedAt = getTimestamp("viewedAt")
    )

    private fun DocumentSnapshot.toAiAgentRunDoc(): AiAgentRunDoc = AiAgentRunDoc(
        id = id,
        agentId = getString("agentId") ?: "",
        actorUid = getString("actorUid") ?: "",
        modelUsed = getString("modelUsed") ?: "",
        healthScoreLabel = getString("healthScoreLabel") ?: "",
        summary = getString("summary") ?: "",
        durationMs = (get("durationMs") as? Number)?.toLong() ?: 0L,
        findingsCount = (get("findingsCount") as? Number)?.toInt() ?: 0,
        createdAt = getTimestamp("createdAt")
    )

    private fun DocumentSnapshot.toAiApprovalDoc(): AiApprovalDoc = AiApprovalDoc(
        id = id,
        agentId = getString("agentId") ?: "",
        actionType = getString("actionType") ?: "",
        targetId = getString("targetId") ?: "",
        title = getString("title") ?: "",
        rationale = getString("rationale") ?: "",
        riskLevel = getString("riskLevel") ?: "MEDIUM",
        status = getString("status") ?: "pending",
        decidedBy = getString("decidedBy") ?: "",
        createdAt = getTimestamp("createdAt"),
        updatedAt = getTimestamp("updatedAt")
    )

    private fun DocumentSnapshot.toWatchProgressDoc(): WatchProgressDoc {
        return WatchProgressDoc(
            id = id,
            contentId = getString("contentId") ?: id,
            userId = getString("userId") ?: "",
            videoAssetId = getString("videoAssetId") ?: "",
            positionSeconds = (get("positionSeconds") as? Number)?.toDouble() ?: 0.0,
            durationSeconds = (get("durationSeconds") as? Number)?.toDouble() ?: 0.0,
            progressRatio = (get("progressRatio") as? Number)?.toDouble() ?: 0.0,
            isCompleted = getBoolean("isCompleted") ?: false,
            selectedAudioLang = getString("selectedAudioLang") ?: "",
            selectedSubtitleLang = getString("selectedSubtitleLang") ?: "",
            updatedAt = getTimestamp("updatedAt")
        )
    }

    private val announcementsCol get() = db.collection("platformAnnouncements")

    fun observeAllUsers(): Flow<ZpwFirestoreUiState<List<UserAccountDoc>>> = callbackFlow {
        trySend(ZpwFirestoreUiState.Loading)
        val listener = usersCol
            .limit(200)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, "users", auth)
                    trySend(ZpwFirestoreUiState.Error(msg, fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED))
                    return@addSnapshotListener
                }
                val users = snaps?.documents.orEmpty().map { d ->
                    UserAccountDoc(
                        id = d.id,
                        userId = d.getString("userId") ?: d.id,
                        displayName = d.getString("displayName") ?: "Viewer",
                        email = d.getString("email") ?: "",
                        authProvider = d.getString("authProvider") ?: "google",
                        role = d.getString("role") ?: "user",
                        accountStatus = d.getString("accountStatus") ?: "active",
                        createdAt = d.getTimestamp("createdAt"),
                        updatedAt = d.getTimestamp("updatedAt")
                    )
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(ZpwFirestoreUiState.Success(users))
            }
        awaitClose { listener.remove() }
    }

    suspend fun updateUserAccountStatus(targetUid: String, restrict: Boolean): Result<Unit> {
        val status = if (restrict) "restricted" else "active"
        return try {
            val docRef = usersCol.document(targetUid)
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.failure(IllegalStateException("User not found."))
            docRef.update(
                mapOf(
                    "userId" to (snap.getString("userId") ?: targetUid),
                    "displayName" to (snap.getString("displayName") ?: "Viewer"),
                    "email" to (snap.getString("email") ?: ""),
                    "authProvider" to (snap.getString("authProvider") ?: "google"),
                    "role" to (snap.getString("role") ?: "user"),
                    "accountStatus" to status,
                    "createdAt" to (snap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog(
                action = if (restrict) "USER_RESTRICTED" else "USER_RESTORED",
                targetId = targetUid,
                summary = "Updated account status to $status"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid", auth), e))
        }
    }

    suspend fun updateMovieAsAdmin(movie: FirestoreMovieDoc): Result<Unit> {
        if (movie.id.isBlank()) return Result.failure(IllegalArgumentException("Movie ID missing."))
        val safeUrl = movie.hlsManifestUrl.trim().takeIf { it.isEmpty() || it.startsWith("https://") }
            ?: return Result.failure(IllegalArgumentException("HLS URL must start with https://"))
        val safeTrailer = movie.trailerUrl.trim().takeIf { it.isEmpty() || it.startsWith("https://") } ?: ""
        val safePoster = movie.posterUrl.trim().takeIf { it.isEmpty() || it.startsWith("https://") } ?: ""
        val safeBackdrop = movie.backdropUrl.trim().takeIf { it.isEmpty() || it.startsWith("https://") } ?: ""
        val startMs = System.currentTimeMillis()
        return try {
            val docRef = moviesCol.document(movie.id)
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.failure(IllegalStateException("Movie record no longer exists."))
            docRef.set(
                mapOf(
                    "title" to movie.title.trim().take(140),
                    "description" to movie.description.trim().ifBlank { "Feature film on ZindaPakWatch." }.take(1500),
                    "pillar" to "Movies",
                    "genre" to movie.genre.trim().ifBlank { "Drama" }.take(60),
                    "releaseYear" to movie.releaseYear.trim().ifBlank { "2026" }.take(12),
                    "ageRating" to movie.ageRating.trim().ifBlank { "PG-13" }.take(16),
                    "durationLabel" to movie.durationLabel.trim().ifBlank { "2h 00m" }.take(40),
                    "formatLabel" to movie.formatLabel.trim().ifBlank { "4K HDR" }.take(30),
                    "hlsManifestUrl" to safeUrl.take(600),
                    "videoAssetId" to movie.videoAssetId.ifBlank { movie.id }.take(120),
                    "cloudflareUid" to movie.cloudflareUid.take(120),
                    "fileSizeLabel" to movie.fileSizeLabel.ifBlank { "Unlimited Cloud" }.take(40),
                    "featured" to movie.featured,
                    "downloadable" to movie.downloadable,
                    "isPublished" to movie.isPublished,
                    "language" to movie.language.trim().take(60),
                    "country" to movie.country.trim().take(60),
                    "director" to movie.director.trim().take(120),
                    "cast" to movie.cast.trim().take(300),
                    "trailerUrl" to safeTrailer.take(600),
                    "posterUrl" to safePoster.take(600),
                    "backdropUrl" to safeBackdrop.take(600),
                    "subtitlesLabel" to movie.subtitlesLabel.trim().take(120),
                    "audioLanguagesLabel" to movie.audioLanguagesLabel.trim().take(120),
                    "createdBy" to (snap.getString("createdBy") ?: auth.currentUser?.uid ?: ""),
                    "createdAt" to (snap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            com.example.data.telemetry.ZpwPerformanceTelemetry.recordDbLatency(System.currentTimeMillis() - startMs, true)
            recordAuditLog(
                action = if (movie.isPublished) "MOVIE_UPDATED" else "MOVIE_UNPUBLISHED",
                targetId = movie.id,
                summary = "Updated '${movie.title}' (published=${movie.isPublished})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.telemetry.ZpwPerformanceTelemetry.recordDbLatency(System.currentTimeMillis() - startMs, false)
            Result.failure(IllegalStateException(FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "movies/${movie.id}", auth), e))
        }
    }

    suspend fun updateAdminSeatRole(seatUid: String, role: AdminRole): Result<Unit> {
        return try {
            val docRef = adminSeatsCol.document(seatUid)
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.failure(IllegalStateException("Admin seat not found."))
            docRef.update(
                mapOf(
                    "adminRole" to role.id,
                    "claimedAt" to (snap.getTimestamp("claimedAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog(
                action = "ADMIN_ROLE_UPDATED",
                targetId = seatUid,
                summary = "Set seat role to ${role.displayName}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "adminSeats/$seatUid", auth), e))
        }
    }

    suspend fun createMovieCollection(title: String, description: String, movieIds: List<String>): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        val docRef = collectionsCol.document()
        return try {
            docRef.set(
                mapOf(
                    "title" to title.trim().take(100),
                    "description" to description.trim().take(500),
                    "movieIds" to movieIds.distinct().take(100),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog("COLLECTION_CREATED", docRef.id, "Created collection '$title'")
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteMovieCollection(collectionId: String): Result<Unit> = try {
        collectionsCol.document(collectionId).delete().await()
        recordAuditLog("COLLECTION_DELETED", collectionId, "Deleted movie collection $collectionId")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observePlatformAnnouncements(): Flow<ZpwFirestoreUiState<List<PlatformAnnouncementDoc>>> = callbackFlow {
        val listener = announcementsCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snaps, error ->
                if (error != null) {
                    val fsEx = FirestoreErrorHandler.unwrapFirestoreException(error)
                    val msg = FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, "platformAnnouncements", auth)
                    trySend(ZpwFirestoreUiState.Error(msg, fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED))
                    return@addSnapshotListener
                }
                val items = snaps?.documents.orEmpty().map { d ->
                    PlatformAnnouncementDoc(
                        id = d.id,
                        title = d.getString("title") ?: "",
                        message = d.getString("message") ?: "",
                        category = d.getString("category") ?: "announcement",
                        severity = d.getString("severity") ?: "INFO",
                        targetAudience = d.getString("targetAudience") ?: "all",
                        createdBy = d.getString("createdBy") ?: "",
                        createdAt = d.getTimestamp("createdAt")
                    )
                }
                trySend(ZpwFirestoreUiState.Success(items))
            }
        awaitClose { listener.remove() }
    }

    suspend fun publishAnnouncement(
        title: String,
        message: String,
        category: String = "announcement",
        severity: String = "INFO",
        targetAudience: String = "all"
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Admin sign-in required."))
        val safeCategory = if (category in listOf("announcement", "new_movie", "system", "security", "playback")) category else "announcement"
        val safeSeverity = if (severity in listOf("INFO", "WARNING", "CRITICAL")) severity else "INFO"
        val safeAudience = if (targetAudience in listOf("all", "admins")) targetAudience else "all"
        val docRef = announcementsCol.document()
        return try {
            docRef.set(
                mapOf(
                    "title" to title.trim().take(120),
                    "message" to message.trim().take(600),
                    "category" to safeCategory,
                    "severity" to safeSeverity,
                    "targetAudience" to safeAudience,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog("ANNOUNCEMENT_PUBLISHED", docRef.id, "[$safeSeverity] $title")
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "platformAnnouncements/${docRef.id}", auth), e))
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> = try {
        announcementsCol.document(announcementId).delete().await()
        recordAuditLog("ANNOUNCEMENT_DELETED", announcementId, "Removed announcement $announcementId")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
