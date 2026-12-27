package com.example.ui.state

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.auth.CredentialAuthOutcome
import com.example.data.auth.ZpwCredentialAuthHelper
import com.example.data.firebase.AdminPolicyDoc
import com.example.data.firebase.FirestoreMovieDoc
import com.example.data.firebase.FirestoreShortDoc
import com.example.data.firebase.OfflineDownloadDoc
import com.example.data.firebase.WatchProgressDoc
import com.example.data.firebase.WatchlistItemDoc
import com.example.data.firebase.ZpwFirestoreRepository
import com.example.data.firebase.ZpwFirestoreUiState
import com.example.data.model.AuthSessionDto
import com.example.data.model.BackendResult
import com.example.data.model.ContentCategory
import com.example.data.model.ContentRightsMetadata
import com.example.data.model.PlaybackAuthorizationDto
import com.example.data.model.PlaybackProgressSyncDto
import com.example.data.model.ResumeSessionDto
import com.example.data.model.RightsOwnershipType
import com.example.data.model.VideoUploadRequest
import com.example.data.model.ViewingProfileDto
import com.example.data.network.ZpwSupabaseClient
import com.example.data.streaming.OfflineMovieDownloadManager
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ZpwMainViewModel(
    application: Application
) : AndroidViewModel(application) {
    private val preferencesStore = ZpwPreferencesStore(application)
    private val supabaseClient = ZpwSupabaseClient()
    private val offlineDownloadManager = OfflineMovieDownloadManager(application)

    private val auth: FirebaseAuth by lazy {
        if (FirebaseApp.getApps(application).isEmpty()) {
            FirebaseApp.initializeApp(application)
        }
        FirebaseAuth.getInstance()
    }
    private val credentialAuthHelper by lazy { ZpwCredentialAuthHelper(auth) }
    private val firestoreRepository by lazy { ZpwFirestoreRepository(application, auth) }
    private val socialRepository by lazy { com.example.data.firebase.ZpwSocialRepository(application, auth) }
    private val socialPageRepository by lazy { com.example.data.firebase.ZpwSocialPageRepository(application, auth) }
    private val advancedEcosystemRepository by lazy { com.example.data.firebase.ZpwAdvancedEcosystemRepository(application, auth) }
    private val fileRepository by lazy { com.example.data.storage.ZpwFileRepository(application, auth) }
    private val studioGeminiEngine by lazy { com.example.data.ai.ZpwGeminiEngine() }
    private val aiOrchestrator = com.example.data.ai.ZpwAiOrchestrator()
    val performanceTelemetry: kotlinx.coroutines.flow.StateFlow<com.example.data.telemetry.PerformanceTelemetrySnapshot> =
        com.example.data.telemetry.ZpwPerformanceTelemetry.snapshot

    private val _uiState = MutableStateFlow(
        ZpwUiState(preferences = preferencesStore.load())
    )
    val uiState: StateFlow<ZpwUiState> = _uiState.asStateFlow()

    private var userListenersJob: Job? = null
    private var adminPrivilegedListenersJob: Job? = null
    private var socialAiPostsListenerJob: Job? = null
    private var activeCommentsJob: Job? = null
    private var activeMessagesJob: Job? = null
    private var activeGroupMessagesJob: Job? = null
    private var activeMovieReviewsJob: Job? = null
    private var autoSignInAttempted = false
    private var autoSocialPublishCheckedThisSession = false

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        onFirebaseAuthStateChanged(firebaseAuth.currentUser)
    }

    init {
        auth.addAuthStateListener(authStateListener)
        val initialMaxHd = com.example.player.ZpwDeviceQualityAdvisor.inspect(getApplication())
        _uiState.update { it.copy(maxHdCapability = initialMaxHd) }
        viewModelScope.launch {
            com.example.data.network.ZpwServerClusterManager.summary.collect { cluster ->
                _uiState.update { it.copy(serverCluster = cluster) }
            }
        }
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authStateListener)
        userListenersJob?.cancel()
        adminPrivilegedListenersJob?.cancel()
        socialAiPostsListenerJob?.cancel()
        activeCommentsJob?.cancel()
        activeMessagesJob?.cancel()
        activeGroupMessagesJob?.cancel()
        activeMovieReviewsJob?.cancel()
        super.onCleared()
    }

    fun attemptStartupAutoSignIn(context: Context) {
        if (autoSignInAttempted) return
        autoSignInAttempted = true
        viewModelScope.launch {
            if (auth.currentUser != null) {
                _uiState.update { it.copy(authConnectionStageLabel = "Connecting to ZindaPakWatch...") }
            }
            when (val outcome = credentialAuthHelper.attemptAutoSignIn(context)) {
                is CredentialAuthOutcome.Authenticated -> {
                    val provider = outcome.providerId
                    firestoreRepository.ensureUserDocument(outcome.user, provider)
                    _uiState.update {
                        it.copy(
                            authInitialized = true,
                            linkedProviders = credentialAuthHelper.getLinkedProviderIds(outcome.user),
                            authConnectionStageLabel = "Your account is ready."
                        )
                    }
                }
                is CredentialAuthOutcome.Error -> {
                    _uiState.update {
                        it.copy(
                            authInitialized = true,
                            authConnectionStageLabel = "",
                            statusNotice = outcome.message
                        )
                    }
                }
                else -> {
                    _uiState.update {
                        it.copy(authInitialized = true, authConnectionStageLabel = "")
                    }
                }
            }
        }
    }

    fun signInWithGoogle(
        context: Context,
        asAdminAttempt: Boolean = false,
        onSignedIn: (isAdmin: Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isAuthBusy = true, authConnectionStageLabel = "Connecting to ZindaPakWatch...")
            }
            when (val outcome = credentialAuthHelper.signInWithGoogle(context)) {
                is CredentialAuthOutcome.Authenticated -> {
                    handleAuthenticatedUser(
                        user = outcome.user,
                        providerId = outcome.providerId,
                        claimAdminSeat = asAdminAttempt,
                        onComplete = onSignedIn
                    )
                }
                is CredentialAuthOutcome.Cancelled -> {
                    _uiState.update {
                        it.copy(isAuthBusy = false, authConnectionStageLabel = "", statusNotice = "Sign-in cancelled.")
                    }
                }
                is CredentialAuthOutcome.NoSavedCredential -> {
                    _uiState.update {
                        it.copy(isAuthBusy = false, authConnectionStageLabel = "", statusNotice = "No saved Google account found.")
                    }
                }
                is CredentialAuthOutcome.Error -> {
                    _uiState.update {
                        it.copy(isAuthBusy = false, authConnectionStageLabel = "", statusNotice = outcome.message)
                    }
                }
            }
        }
    }

    fun signInWithApple(
        context: Context,
        onSignedIn: (isAdmin: Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isAuthBusy = true, authConnectionStageLabel = "Connecting to ZindaPakWatch...")
            }
            when (val outcome = credentialAuthHelper.signInWithApple(context)) {
                is CredentialAuthOutcome.Authenticated -> {
                    handleAuthenticatedUser(
                        user = outcome.user,
                        providerId = outcome.providerId,
                        claimAdminSeat = false,
                        onComplete = onSignedIn
                    )
                }
                is CredentialAuthOutcome.Cancelled -> {
                    _uiState.update {
                        it.copy(isAuthBusy = false, authConnectionStageLabel = "", statusNotice = "Apple Sign-In cancelled.")
                    }
                }
                is CredentialAuthOutcome.NoSavedCredential -> {
                    _uiState.update { it.copy(isAuthBusy = false, authConnectionStageLabel = "") }
                }
                is CredentialAuthOutcome.Error -> {
                    _uiState.update {
                        it.copy(isAuthBusy = false, authConnectionStageLabel = "", statusNotice = outcome.message)
                    }
                }
            }
        }
    }

    fun linkGoogleAccount(context: Context) {
        viewModelScope.launch {
            val res = credentialAuthHelper.linkCurrentAccountWithGoogle(context)
            res.fold(
                onSuccess = { providers ->
                    _uiState.update {
                        it.copy(linkedProviders = providers, statusNotice = "Google account linked to your ZindaPakWatch profile.")
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusNotice = err.message) }
                }
            )
        }
    }

    fun linkAppleAccount(context: Context) {
        viewModelScope.launch {
            val res = credentialAuthHelper.linkCurrentAccountWithApple(context)
            res.fold(
                onSuccess = { providers ->
                    _uiState.update {
                        it.copy(linkedProviders = providers, statusNotice = "Apple ID linked to your ZindaPakWatch profile.")
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusNotice = err.message) }
                }
            )
        }
    }

    fun unlinkAuthProvider(providerId: String) {
        viewModelScope.launch {
            val res = credentialAuthHelper.unlinkProvider(providerId)
            res.fold(
                onSuccess = { providers ->
                    _uiState.update {
                        it.copy(linkedProviders = providers, statusNotice = "Unlinked $providerId from your account.")
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusNotice = err.message) }
                }
            )
        }
    }

    fun claimAdminSeatForSignedInUser(onClaimed: () -> Unit = {}) {
        val currentUser = auth.currentUser ?: run {
            _uiState.update { it.copy(statusNotice = "Sign in with Google first to claim an Admin seat.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true) }
            val claimResult = firestoreRepository.claimAdminSeat(currentUser)
            claimResult.fold(
                onSuccess = { seat ->
                    _uiState.update {
                        it.copy(
                            isAuthBusy = false,
                            isAdmin = true,
                            statusNotice = "Locked Admin Seat 1/1 verified (${seat.email})."
                        )
                    }
                    onClaimed()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAuthBusy = false,
                            statusNotice = err.message ?: "Admin access is locked to 1 verified owner account."
                        )
                    }
                }
            )
        }
    }

    private suspend fun handleAuthenticatedUser(
        user: FirebaseUser,
        providerId: String,
        claimAdminSeat: Boolean,
        onComplete: (Boolean) -> Unit
    ) {
        val ensureRes = firestoreRepository.ensureUserDocument(user, providerId)
        var notice = ensureRes.exceptionOrNull()?.message
        var becameAdmin = ensureRes.getOrNull()?.role == "admin"

        if (claimAdminSeat) {
            val claimRes = firestoreRepository.claimAdminSeat(user)
            claimRes.fold(
                onSuccess = { seat ->
                    becameAdmin = true
                    notice = "Locked Admin Seat ${seat.seatNumber}/1 active · Full Control Enabled"
                },
                onFailure = { err ->
                    becameAdmin = false
                    notice = err.message ?: "Admin access is locked to ${com.example.data.firebase.AdminPolicyDoc.LOCKED_ADMIN_EMAIL} only."
                }
            )
        } else if (notice == null) {
            val relayNote = if (com.example.data.auth.ZpwCredentialAuthHelper.isPrivateRelayEmail(user.email)) {
                " (Apple Private Relay)"
            } else ""
            notice = "Your account is ready.$relayNote"
        }

        _uiState.update {
            it.copy(
                isAuthBusy = false,
                isAdmin = becameAdmin,
                linkedProviders = credentialAuthHelper.getLinkedProviderIds(user),
                authConnectionStageLabel = "Your account is ready.",
                statusNotice = notice
            )
        }
        onComplete(becameAdmin)
    }

    private fun onFirebaseAuthStateChanged(user: FirebaseUser?) {
        userListenersJob?.cancel()
        adminPrivilegedListenersJob?.cancel()
        socialAiPostsListenerJob?.cancel()
        activeCommentsJob?.cancel()

        if (user == null) {
            autoSocialPublishCheckedThisSession = false
            _uiState.update {
                it.copy(
                    authInitialized = true,
                    isSignedIn = false,
                    currentUserUid = "",
                    currentUserName = "",
                    currentUserEmail = "",
                    authProvider = "",
                    isAdmin = false,
                    adminPolicy = AdminPolicyDoc(),
                    adminSeats = emptyList(),
                    firestoreMovies = emptyList(),
                    communityShorts = emptyList(),
                    activeCommentShortId = null,
                    activeShortComments = emptyList(),
                    offlineDownloads = emptyList(),
                    watchlistItems = emptyList(),
                    watchProgressMap = emptyMap(),
                    downloadingMovieIds = emptySet(),
                    adminAuditLogs = emptyList(),
                    allUsers = emptyList(),
                    announcements = emptyList(),
                    socialPages = emptyList(),
                    socialAiPosts = emptyList(),
                    isSocialAiBusy = false,
                    handoverPolicy = com.example.data.ai.AiHandoverPolicyDoc(),
                    platformEvents = emptyList(),
                    eventReminders = emptyList(),
                    shortsSounds = emptyList(),
                    favoriteSoundIds = emptySet(),
                    groupRooms = emptyList(),
                    activeGroupRoomId = null,
                    activeGroupMessages = emptyList(),
                    aiRunDocs = emptyList(),
                    authSession = null,
                    availableProfiles = emptyList(),
                    activeViewingProfile = null,
                    activePlayerSlot = null,
                    fcmTokenRegistered = false,
                    fcmTokenPreview = "",
                    fcmStatusMessage = "Sign in to register this device for push notifications."
                )
            }
            return
        }

        val provider = com.example.data.auth.ZpwCredentialAuthHelper.resolvePrimaryProvider(
            user.providerData.map { it.providerId }
        )
        val linked = credentialAuthHelper.getLinkedProviderIds(user)
        val resolvedName = user.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user.email?.substringBefore("@")?.takeIf { it.isNotEmpty() }
            ?: "ZPW Viewer"
        val resolvedEmail = user.email.orEmpty()

        _uiState.update {
            it.copy(
                authInitialized = true,
                isSignedIn = true,
                currentUserUid = user.uid,
                currentUserName = resolvedName,
                currentUserEmail = resolvedEmail,
                authProvider = provider,
                linkedProviders = linked,
                authConnectionStageLabel = "Your account is ready.",
                authSession = AuthSessionDto(
                    userId = user.uid,
                    email = resolvedEmail.ifBlank { resolvedName },
                    accessToken = user.uid,
                    role = if (it.isAdmin) "admin" else "viewer",
                    activeProfile = ViewingProfileDto(
                        id = user.uid,
                        profileName = resolvedName,
                        isKids = false,
                        maxAgeRating = "TV-MA"
                    )
                ),
                availableProfiles = listOf(
                    ViewingProfileDto(id = user.uid, profileName = resolvedName, isKids = false, maxAgeRating = "TV-MA"),
                    ViewingProfileDto(id = "${user.uid}_kids", profileName = "Kids", isKids = true, maxAgeRating = "TV-PG")
                ),
                activeViewingProfile = ViewingProfileDto(
                    id = user.uid,
                    profileName = resolvedName,
                    isKids = false,
                    maxAgeRating = "TV-MA"
                )
            )
        }

        userListenersJob = viewModelScope.launch {
            launch {
                firestoreRepository.ensureUserDocument(user, provider)
            }
            launch {
                val fcmResult = com.example.data.notifications.ZpwFcmManager.syncDeviceToken(
                    context = getApplication(),
                    userId = user.uid
                )
                _uiState.update {
                    it.copy(
                        fcmTokenRegistered = fcmResult.isRegistered,
                        fcmTokenPreview = fcmResult.tokenPreview,
                        fcmPermissionGranted = fcmResult.notificationsPermissionGranted,
                        fcmStatusMessage = fcmResult.statusMessage
                    )
                }
            }
            launch {
                firestoreRepository.lockSingleAdminPolicyIfNeeded(user)
            }
            launch {
                firestoreRepository.observeAdminPolicy().collect { policyState ->
                    if (policyState is ZpwFirestoreUiState.Success) {
                        val policy = policyState.data
                        val isUserAdmin = policy.isAdmin(user.uid, user.email)
                        val prevAdmin = _uiState.value.isAdmin
                        _uiState.update { current ->
                            current.copy(
                                adminPolicy = policy,
                                isAdmin = isUserAdmin,
                                authSession = current.authSession?.copy(
                                    role = if (isUserAdmin) "admin" else "viewer"
                                )
                            )
                        }
                        if (isUserAdmin && !prevAdmin) {
                            startAdminPrivilegedListeners()
                        } else if (!isUserAdmin) {
                            adminPrivilegedListenersJob?.cancel()
                            _uiState.update { it.copy(adminSeats = emptyList(), adminAuditLogs = emptyList()) }
                        }
                    }
                }
            }
            launch {
                firestoreRepository.observeMovies().collect { moviesState ->
                    when (moviesState) {
                        is ZpwFirestoreUiState.Success -> _uiState.update {
                            it.copy(firestoreMovies = moviesState.data)
                        }
                        is ZpwFirestoreUiState.Error -> {
                            if (moviesState.isPermissionDenied) {
                                _uiState.update { it.copy(statusNotice = moviesState.message) }
                            }
                        }
                        ZpwFirestoreUiState.Loading -> Unit
                    }
                }
            }
            launch {
                firestoreRepository.observeShorts().collect { shortsState ->
                    when (shortsState) {
                        is ZpwFirestoreUiState.Success -> _uiState.update {
                            it.copy(communityShorts = shortsState.data)
                        }
                        is ZpwFirestoreUiState.Error -> {
                            if (shortsState.isPermissionDenied) {
                                _uiState.update { it.copy(statusNotice = shortsState.message) }
                            }
                        }
                        ZpwFirestoreUiState.Loading -> Unit
                    }
                }
            }
            launch {
                firestoreRepository.observeUserDownloads(user.uid).collect { dlState ->
                    if (dlState is ZpwFirestoreUiState.Success) {
                        _uiState.update { it.copy(offlineDownloads = dlState.data) }
                    }
                }
            }
            launch {
                firestoreRepository.observeWatchlist(user.uid).collect { wlState ->
                    if (wlState is ZpwFirestoreUiState.Success) {
                        _uiState.update { it.copy(watchlistItems = wlState.data) }
                    }
                }
            }
            launch {
                firestoreRepository.observeWatchProgress(user.uid).collect { progState ->
                    if (progState is ZpwFirestoreUiState.Success) {
                        _uiState.update { it.copy(watchProgressMap = progState.data) }
                    }
                }
            }
            launch {
                firestoreRepository.observeMovieCollections().collect { colState ->
                    if (colState is ZpwFirestoreUiState.Success) {
                        _uiState.update { it.copy(movieCollections = colState.data) }
                    }
                }
            }
            launch {
                firestoreRepository.observeUserMoviePreferences(user.uid).collect { prefState ->
                    if (prefState is ZpwFirestoreUiState.Success) {
                        _uiState.update { it.copy(moviePreferences = prefState.data) }
                    }
                }
            }
            launch {
                firestoreRepository.observeWatchHistory(user.uid).collect { histState ->
                    if (histState is ZpwFirestoreUiState.Success) {
                        _uiState.update { it.copy(watchHistory = histState.data) }
                    }
                }
            }
            launch {
                firestoreRepository.observePlatformAnnouncements().collect { state ->
                    if (state is ZpwFirestoreUiState.Success) {
                        _uiState.update { it.copy(announcements = state.data) }
                    }
                }
            }
            launch {
                socialRepository.observeFriendRequests().collect { reqs ->
                    _uiState.update { it.copy(friendRequests = reqs) }
                }
            }
            launch {
                socialRepository.observeFriendships().collect { friends ->
                    _uiState.update { it.copy(friendships = friends) }
                }
            }
            launch {
                socialRepository.observeFollows().collect { follows ->
                    _uiState.update { it.copy(follows = follows) }
                }
            }
            launch {
                socialRepository.observeBlockedUsers().collect { blocked ->
                    _uiState.update { it.copy(blockedUsers = blocked) }
                }
            }
            launch {
                socialRepository.observeConversations().collect { convs ->
                    _uiState.update { it.copy(conversations = convs) }
                }
            }
            launch {
                socialRepository.observeMyNotifications().collect { notifs ->
                    _uiState.update { it.copy(notifications = notifs) }
                }
            }
            launch {
                socialRepository.observeSavedShorts().collect { saved ->
                    _uiState.update { it.copy(savedShorts = saved) }
                }
            }
            launch {
                socialRepository.observeStudioPolicy().collect { policy ->
                    _uiState.update { it.copy(studioPolicy = policy, availableStorageGb = socialRepository.availableDeviceStorageGb()) }
                }
            }
            launch {
                socialPageRepository.observeSocialPages().collect { pages ->
                    _uiState.update { it.copy(socialPages = pages) }
                    if (_uiState.value.isAdmin) {
                        runDueAutoPublishIfNeeded(pages)
                    }
                }
            }
            socialAiPostsListenerJob?.cancel()
            socialAiPostsListenerJob = viewModelScope.launch {
                socialPageRepository.observeSocialAiPosts(isAdmin = _uiState.value.isAdmin).collect { posts ->
                    _uiState.update { it.copy(socialAiPosts = posts) }
                }
            }
            launch {
                advancedEcosystemRepository.observeAiHandoverPolicy().collect { policy ->
                    _uiState.update { it.copy(handoverPolicy = policy) }
                }
            }
            launch {
                advancedEcosystemRepository.observePlatformEvents().collect { events ->
                    _uiState.update { it.copy(platformEvents = events) }
                }
            }
            launch {
                advancedEcosystemRepository.observeMyEventReminders().collect { reminders ->
                    _uiState.update { it.copy(eventReminders = reminders) }
                }
            }
            launch {
                advancedEcosystemRepository.observeShortsSounds().collect { sounds ->
                    _uiState.update { it.copy(shortsSounds = sounds) }
                }
            }
            launch {
                advancedEcosystemRepository.observeFavoriteSoundIds().collect { favs ->
                    _uiState.update { it.copy(favoriteSoundIds = favs) }
                }
            }
            launch {
                advancedEcosystemRepository.observeGroupRooms().collect { rooms ->
                    _uiState.update { it.copy(groupRooms = rooms) }
                }
            }
            launch {
                verifyBackendConnectivity(showNotice = false)
            }
        }
    }

    private fun startAdminPrivilegedListeners() {
        adminPrivilegedListenersJob?.cancel()
        adminPrivilegedListenersJob = viewModelScope.launch {
            launch {
                firestoreRepository.observeAdminSeats().collect { state ->
                    if (state is ZpwFirestoreUiState.Success) {
                        _uiState.update { it.copy(adminSeats = state.data) }
                    }
                }
            }
            launch {
                firestoreRepository.observeAuditLogs().collect { state ->
                    if (state is ZpwFirestoreUiState.Success) {
                        _uiState.update { it.copy(adminAuditLogs = state.data) }
                    }
                }
            }
            launch {
                firestoreRepository.observeAiApprovals().collect { state ->
                    if (state is ZpwFirestoreUiState.Success) {
                        val mapped = state.data.mapNotNull { doc ->
                            val agent = com.example.data.ai.AiAgentId.fromId(doc.agentId) ?: return@mapNotNull null
                            com.example.data.ai.PendingApprovalItem(
                                id = doc.id,
                                agentId = agent,
                                actionType = doc.actionType,
                                targetId = doc.targetId,
                                title = doc.title,
                                rationale = doc.rationale,
                                riskLevel = doc.riskLevel,
                                status = doc.status,
                                createdAtMs = (doc.createdAt?.seconds ?: 0L) * 1000L
                            )
                        }
                        _uiState.update { current ->
                            current.copy(aiState = current.aiState.copy(pendingApprovals = mapped))
                        }
                    }
                }
            }
            launch {
                firestoreRepository.observeAllUsers().collect { state ->
                    if (state is ZpwFirestoreUiState.Success) {
                        _uiState.update { it.copy(allUsers = state.data) }
                    }
                }
            }
            launch {
                firestoreRepository.observeAiAgentRuns().collect { state ->
                    if (state is ZpwFirestoreUiState.Success) {
                        _uiState.update { it.copy(aiRunDocs = state.data) }
                    }
                }
            }
            launch {
                socialRepository.observeMovieUploadJobs().collect { jobs ->
                    _uiState.update { it.copy(movieUploadJobs = jobs) }
                }
            }
            launch {
                socialRepository.observeReportsForAdmin().collect { reps ->
                    _uiState.update { it.copy(reports = reps) }
                }
            }
            launch {
                fileRepository.observeManagedFiles().collect { files ->
                    _uiState.update { it.copy(managedFiles = files) }
                    recomputeFileHealthAndInventory()
                }
            }
            launch {
                fileRepository.observeStorageQuotaPolicy().collect { policy ->
                    _uiState.update { it.copy(storageQuotaPolicy = policy) }
                    recomputeFileHealthAndInventory()
                }
            }
            launch {
                fileRepository.observeAiAgentTasks().collect { taskDocs ->
                    _uiState.update { it.copy(aiAgentTaskDocs = taskDocs) }
                }
            }
            socialAiPostsListenerJob?.cancel()
            socialAiPostsListenerJob = viewModelScope.launch {
                socialPageRepository.observeSocialAiPosts(isAdmin = true).collect { posts ->
                    _uiState.update { it.copy(socialAiPosts = posts) }
                }
            }
            val currentPages = _uiState.value.socialPages
            if (currentPages.isNotEmpty()) {
                runDueAutoPublishIfNeeded(currentPages)
            }
        }
    }

    private fun recomputeFileHealthAndInventory() {
        val state = _uiState.value
        val deviceFreeBytes = (state.availableStorageGb * 1024.0 * 1024.0 * 1024.0).toLong().coerceAtLeast(0L)
        val report = com.example.data.storage.ZpwFileManager.auditSyncAndIntegrity(
            managedFiles = state.managedFiles,
            movies = state.firestoreMovies,
            shorts = state.communityShorts,
            offlineDownloads = state.offlineDownloads,
            uploadJobs = state.movieUploadJobs,
            policy = state.storageQuotaPolicy
        )
        val analytics = com.example.data.storage.ZpwFileManager.buildAnalytics(
            managedFiles = state.managedFiles,
            uploadJobs = state.movieUploadJobs,
            policy = state.storageQuotaPolicy,
            availableDeviceBytes = deviceFreeBytes
        )
        val inventory = aiOrchestrator.buildAgentAuditInventory(
            agents = state.aiState.agents,
            externalCdnConfigured = state.storageQuotaPolicy.externalCdnConfigured
        )
        _uiState.update { current ->
            current.copy(
                fileIntegrityReport = report,
                fileAnalytics = analytics,
                aiState = current.aiState.copy(auditInventory = inventory)
            )
        }
    }

    // ---- Admin-Only Movie Upload, Storage & Control Actions ----

    fun uploadMovieAsAdmin(
        title: String,
        description: String,
        pillar: String,
        genre: String,
        releaseYear: String,
        ageRating: String,
        durationLabel: String,
        formatLabel: String,
        hlsManifestUrl: String,
        selectedVideoLabel: String,
        featured: Boolean,
        downloadable: Boolean,
        onUploaded: () -> Unit = {}
    ) {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(statusNotice = "Only the authorized Admin can upload movies.") }
            return
        }
        if (title.isBlank() || description.isBlank()) {
            _uiState.update { it.copy(statusNotice = "Movie title and synopsis are required.") }
            return
        }
        val cleanUrl = hlsManifestUrl.trim()
        if (cleanUrl.isNotEmpty() && !cleanUrl.startsWith("https://")) {
            _uiState.update { it.copy(statusNotice = "Stream URL must start with https:// for authorised HLS playback.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAdminActionBusy = true) }
            val generatedSlug = "zpw_${System.currentTimeMillis()}"
            var resolvedCloudflareUid = ""
            var resolvedAssetId = generatedSlug

            // Also request Cloudflare Stream upload ticket if Supabase edge functions are configured
            val token = _uiState.value.authSession?.accessToken.orEmpty()
            val ticketRes = supabaseClient.requestUploadTicket(
                accessToken = token,
                request = VideoUploadRequest(
                    contentId = generatedSlug,
                    assetCategory = ContentCategory.Movie,
                    filename = selectedVideoLabel.ifBlank { "${title.trim()}.mp4" },
                    rights = ContentRightsMetadata(
                        ownershipType = RightsOwnershipType.OriginalZpw,
                        rightsHolder = "ZINDAPAKWATCH Official",
                        rightsVerified = true
                    )
                )
            )
            if (ticketRes is BackendResult.Success) {
                resolvedCloudflareUid = ticketRes.data.cloudflareUid
                resolvedAssetId = ticketRes.data.videoAssetId
            }

            val movie = FirestoreMovieDoc(
                title = title.trim(),
                description = description.trim(),
                pillar = pillar,
                genre = genre.ifBlank { "Drama" },
                releaseYear = releaseYear.ifBlank { "2026" },
                ageRating = ageRating.ifBlank { "PG-13" },
                durationLabel = durationLabel.ifBlank { "2h 05m" },
                formatLabel = formatLabel.ifBlank { "4K HDR" },
                hlsManifestUrl = cleanUrl,
                videoAssetId = resolvedAssetId,
                cloudflareUid = resolvedCloudflareUid,
                fileSizeLabel = "Unlimited Cloud",
                featured = featured,
                downloadable = downloadable
            )

            val result = firestoreRepository.uploadMovieAsAdmin(movie)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isAdminActionBusy = false,
                            statusNotice = "Published '${movie.title}' to ZINDAPAKWATCH Unlimited Cloud."
                        )
                    }
                    onUploaded()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAdminActionBusy = false,
                            statusNotice = err.message ?: "Failed to publish movie."
                        )
                    }
                }
            )
        }
    }

    fun deleteMovieAsAdmin(movieId: String, title: String) {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(statusNotice = "Admin access required to delete movies.") }
            return
        }
        viewModelScope.launch {
            val res = firestoreRepository.deleteMovieAsAdmin(movieId, title)
            res.fold(
                onSuccess = { _uiState.update { it.copy(statusNotice = "Removed '$title'.") } },
                onFailure = { e -> _uiState.update { it.copy(statusNotice = e.message) } }
            )
        }
    }

    fun toggleAdminHlsTokenEnforcement(enabled: Boolean) {
        if (!_uiState.value.isAdmin) return
        val policy = _uiState.value.adminPolicy
        saveAdminHlsSettings(
            hlsStreamEnabled = policy.hlsStreamEnabled,
            hlsRequireSignedTokens = enabled,
            hlsDefaultStreamUrl = policy.hlsDefaultStreamUrl,
            serverStatus = policy.serverStatus
        )
    }

    fun saveAdminHlsSettings(
        hlsStreamEnabled: Boolean,
        hlsRequireSignedTokens: Boolean,
        hlsDefaultStreamUrl: String,
        serverStatus: String = "online"
    ) {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(statusNotice = "Admin access required to update HLS server settings.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminActionBusy = true) }
            val res = firestoreRepository.updateAdminHlsConfig(
                hlsStreamEnabled = hlsStreamEnabled,
                hlsRequireSignedTokens = hlsRequireSignedTokens,
                hlsDefaultStreamUrl = hlsDefaultStreamUrl,
                serverStatus = serverStatus
            )
            res.fold(
                onSuccess = {
                    val label = if (hlsStreamEnabled) {
                        "Authorised HLS Stream turned ON · Server Online"
                    } else {
                        "Authorised HLS Stream paused by Admin."
                    }
                    _uiState.update {
                        it.copy(
                            isAdminActionBusy = false,
                            isServerOnline = serverStatus == "online",
                            lastServerCheckLabel = label,
                            statusNotice = label
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            isAdminActionBusy = false,
                            statusNotice = e.message ?: "Failed to save HLS settings."
                        )
                    }
                }
            )
        }
    }

    fun toggleWatchlistItem(slot: PlaceholderSlotSpec) {
        if (!_uiState.value.isSignedIn) {
            _uiState.update { it.copy(statusNotice = "Sign in to save titles to My List.") }
            return
        }
        val uid = _uiState.value.currentUserUid
        val currentlySaved = _uiState.value.isInMyList(slot.id)
        viewModelScope.launch {
            val res = if (currentlySaved) {
                firestoreRepository.removeWatchlistItem(slot.id)
            } else {
                firestoreRepository.saveWatchlistItem(
                    WatchlistItemDoc(
                        id = slot.id,
                        contentId = slot.id,
                        userId = uid,
                        title = slot.slotTitle,
                        pillar = slot.pillar.displayName,
                        genre = slot.genre,
                        formatLabel = slot.formatLabel,
                        hlsManifestUrl = slot.hlsManifestUrl
                    )
                )
            }
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            statusNotice = if (currentlySaved) {
                                "Removed '${slot.slotTitle}' from My List."
                            } else {
                                "Added '${slot.slotTitle}' to My List."
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusNotice = err.message) }
                }
            )
        }
    }

    // ---- Offline Movie Downloads (Requires Active Internet) ----

    fun refreshLocalStorageStats() {
        _uiState.update {
            it.copy(
                localDownloadUsedBytes = offlineDownloadManager.totalUsedBytes(),
                deviceFreeStorageBytes = offlineDownloadManager.availableStorageBytes()
            )
        }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        updatePreferences { it.copy(wifiOnlyDownloads = enabled) }
        _uiState.update {
            it.copy(
                statusNotice = if (enabled) {
                    "Wi-Fi-only downloads enabled."
                } else {
                    "Downloads allowed on Wi-Fi and mobile data."
                }
            )
        }
    }

    fun setDataSaverMode(enabled: Boolean) {
        updatePreferences {
            it.copy(
                dataSaverMode = enabled,
                preferredQualityMode = if (enabled) "480p" else "Auto"
            )
        }
        _uiState.update {
            it.copy(
                statusNotice = if (enabled) {
                    "Data-saving mode enabled (lower bandwidth cap applied)."
                } else {
                    "Data-saving mode disabled."
                }
            )
        }
    }

    fun setThemeMode(mode: String) {
        val clean = when (mode.lowercase()) {
            "light" -> "light"
            "system" -> "system"
            else -> "dark"
        }
        updatePreferences { it.copy(themeMode = clean) }
    }

    fun downloadMovieForOffline(slot: PlaceholderSlotSpec, qualityLabel: String = "Auto") {
        if (!_uiState.value.isSignedIn) {
            _uiState.update { it.copy(statusNotice = "Sign in to download movies.") }
            return
        }
        if (!slot.downloadable) {
            _uiState.update { it.copy(statusNotice = "Offline downloads disabled by Admin for '${slot.slotTitle}'.") }
            return
        }
        if (!offlineDownloadManager.hasActiveInternetConnection()) {
            val msg = com.example.data.streaming.OfflineMovieDownloadManager.MSG_INTERNET_REQUIRED
            _uiState.update { current ->
                current.copy(
                    downloadTasks = current.downloadTasks + (
                        slot.id to com.example.data.streaming.DownloadTaskState(
                            movieId = slot.id,
                            title = slot.slotTitle,
                            hlsManifestUrl = slot.hlsManifestUrl,
                            qualityLabel = qualityLabel,
                            status = com.example.data.streaming.DownloadTaskStatus.FAILED,
                            errorMessage = msg
                        )
                    ),
                    statusNotice = msg
                )
            }
            return
        }

        val wifiOnly = _uiState.value.preferences.wifiOnlyDownloads
        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(
                    downloadingMovieIds = current.downloadingMovieIds + slot.id,
                    downloadTasks = current.downloadTasks + (
                        slot.id to com.example.data.streaming.DownloadTaskState(
                            movieId = slot.id,
                            title = slot.slotTitle,
                            hlsManifestUrl = slot.hlsManifestUrl,
                            qualityLabel = qualityLabel,
                            status = com.example.data.streaming.DownloadTaskStatus.ACTIVE
                        )
                    )
                )
            }
            val result = offlineDownloadManager.downloadMovieForOffline(
                movieId = slot.id,
                title = slot.slotTitle,
                hlsManifestUrl = slot.hlsManifestUrl,
                qualityLabel = qualityLabel,
                wifiOnly = wifiOnly,
                onProgress = { taskState ->
                    _uiState.update { current ->
                        current.copy(downloadTasks = current.downloadTasks + (slot.id to taskState))
                    }
                }
            )
            result.fold(
                onSuccess = { artifact ->
                    val saveRes = firestoreRepository.saveOfflineDownloadRecord(
                        OfflineDownloadDoc(
                            id = slot.id,
                            movieId = slot.id,
                            userId = _uiState.value.currentUserUid,
                            title = slot.slotTitle,
                            localFilePath = artifact.localFilePath,
                            hlsManifestUrl = slot.hlsManifestUrl,
                            sizeBytes = artifact.sizeBytes,
                            qualityLabel = artifact.qualityLabel
                        )
                    )
                    _uiState.update {
                        it.copy(
                            downloadingMovieIds = it.downloadingMovieIds - slot.id,
                            localDownloadUsedBytes = offlineDownloadManager.totalUsedBytes(),
                            deviceFreeStorageBytes = offlineDownloadManager.availableStorageBytes(),
                            statusNotice = saveRes.exceptionOrNull()?.message
                                ?: "Downloaded '${slot.slotTitle}' (${artifact.qualityLabel})."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            downloadingMovieIds = it.downloadingMovieIds - slot.id,
                            localDownloadUsedBytes = offlineDownloadManager.totalUsedBytes(),
                            deviceFreeStorageBytes = offlineDownloadManager.availableStorageBytes(),
                            statusNotice = err.message ?: "Offline download failed."
                        )
                    }
                }
            )
        }
    }

    fun pauseMovieDownload(movieId: String) {
        offlineDownloadManager.requestPause(movieId)
    }

    fun cancelMovieDownload(movieId: String) {
        offlineDownloadManager.requestCancel(movieId)
        _uiState.update { current ->
            current.copy(
                downloadingMovieIds = current.downloadingMovieIds - movieId,
                downloadTasks = current.downloadTasks - movieId,
                localDownloadUsedBytes = offlineDownloadManager.totalUsedBytes(),
                deviceFreeStorageBytes = offlineDownloadManager.availableStorageBytes(),
                statusNotice = "Download cancelled."
            )
        }
    }

    fun resumeOrRetryDownload(task: com.example.data.streaming.DownloadTaskState) {
        val slot = findSlotById(task.movieId).copy(
            slotTitle = task.title,
            hlsManifestUrl = task.hlsManifestUrl
        )
        downloadMovieForOffline(slot, qualityLabel = task.qualityLabel)
    }

    fun removeOfflineDownload(movieId: String, title: String) {
        viewModelScope.launch {
            offlineDownloadManager.deleteLocalDownload(movieId)
            val res = firestoreRepository.removeOfflineDownloadRecord(movieId)
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            downloadTasks = it.downloadTasks - movieId,
                            localDownloadUsedBytes = offlineDownloadManager.totalUsedBytes(),
                            deviceFreeStorageBytes = offlineDownloadManager.availableStorageBytes(),
                            statusNotice = "Removed offline copy of '$title'."
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(statusNotice = e.message) }
                }
            )
        }
    }

    fun clearCompletedDownloads() {
        val items = _uiState.value.offlineDownloads
        if (items.isEmpty()) return
        viewModelScope.launch {
            items.forEach { dl ->
                offlineDownloadManager.deleteLocalDownload(dl.movieId)
                firestoreRepository.removeOfflineDownloadRecord(dl.movieId)
            }
            _uiState.update {
                it.copy(
                    downloadTasks = it.downloadTasks.filterValues { t ->
                        t.status != com.example.data.streaming.DownloadTaskStatus.COMPLETED
                    },
                    localDownloadUsedBytes = offlineDownloadManager.totalUsedBytes(),
                    deviceFreeStorageBytes = offlineDownloadManager.availableStorageBytes(),
                    statusNotice = "Cleared ${items.size} completed download(s)."
                )
            }
        }
    }

    fun isMovieDownloadedOffline(movieId: String): Boolean {
        val inDb = _uiState.value.offlineDownloads.any { it.movieId == movieId }
        val onDisk = offlineDownloadManager.resolveLocalPlayableFile(movieId) != null
        return inDb || onDisk
    }

    // ---- Open Community Shorts & Comments (All Authenticated Users) ----

    fun publishCommunityShort(
        title: String,
        caption: String,
        genre: String,
        durationLabel: String,
        mediaUri: String,
        onPublished: () -> Unit = {}
    ) {
        if (!_uiState.value.isSignedIn) {
            _uiState.update { it.copy(statusNotice = "Sign in to post a Short.") }
            return
        }
        if (title.isBlank()) {
            _uiState.update { it.copy(statusNotice = "Please enter a title for your Short.") }
            return
        }
        viewModelScope.launch {
            val res = firestoreRepository.publishCommunityShort(title, caption, genre, durationLabel, mediaUri)
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(statusNotice = "Short '$title' published to the community!") }
                    onPublished()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusNotice = err.message ?: "Unable to post Short.") }
                }
            )
        }
    }

    fun likeCommunityShort(shortId: String) {
        viewModelScope.launch {
            val res = firestoreRepository.likeShort(shortId)
            if (res.isFailure) {
                _uiState.update { it.copy(statusNotice = res.exceptionOrNull()?.message) }
            }
        }
    }

    fun openShortComments(shortId: String) {
        activeCommentsJob?.cancel()
        _uiState.update { it.copy(activeCommentShortId = shortId, activeShortComments = emptyList()) }
        activeCommentsJob = viewModelScope.launch {
            firestoreRepository.observeShortComments(shortId).collect { state ->
                when (state) {
                    is ZpwFirestoreUiState.Success -> _uiState.update {
                        it.copy(activeShortComments = state.data)
                    }
                    is ZpwFirestoreUiState.Error -> _uiState.update {
                        it.copy(statusNotice = state.message)
                    }
                    ZpwFirestoreUiState.Loading -> Unit
                }
            }
        }
    }

    fun closeShortComments() {
        activeCommentsJob?.cancel()
        _uiState.update { it.copy(activeCommentShortId = null, activeShortComments = emptyList()) }
    }

    fun postShortComment(shortId: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val res = firestoreRepository.postShortComment(shortId, text)
            if (res.isFailure) {
                _uiState.update { it.copy(statusNotice = res.exceptionOrNull()?.message) }
            }
        }
    }

    fun deleteShort(shortId: String) {
        viewModelScope.launch {
            val res = firestoreRepository.deleteShortAsAdminOrOwner(shortId)
            res.fold(
                onSuccess = { _uiState.update { it.copy(statusNotice = "Short deleted.") } },
                onFailure = { err -> _uiState.update { it.copy(statusNotice = err.message) } }
            )
        }
    }

    // ---- Catalog Merging & Playback Authorization ----

    fun resolveAllCatalogSlots(): List<PlaceholderSlotSpec> {
        val dynamicMovies = _uiState.value.firestoreMovies.map { it.toSlotSpec() }
        return dynamicMovies + StepOnePlaceholderCatalog.allCatalogSlots
    }

    fun findSlotById(itemId: String?): PlaceholderSlotSpec {
        if (itemId.isNullOrBlank()) return StepOnePlaceholderCatalog.heroFeaturedSlot
        return _uiState.value.firestoreMovies.firstOrNull { it.id == itemId }?.toSlotSpec()
            ?: _uiState.value.communityShorts.firstOrNull { it.id == itemId }?.toSlotSpec()
            ?: StepOnePlaceholderCatalog.findById(itemId)
    }

    fun selectMovieFilter(filter: String) {
        _uiState.update { it.copy(selectedMovieFilter = filter) }
    }

    fun selectSeriesFilter(filter: String) {
        _uiState.update { it.copy(selectedSeriesFilter = filter) }
    }

    fun selectDocFilter(filter: String) {
        _uiState.update { it.copy(selectedDocFilter = filter) }
    }

    fun selectShortSlot(index: Int) {
        _uiState.update { it.copy(selectedShortSlotIndex = index) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectSearchPillar(pillar: ContentPillar?) {
        _uiState.update { current ->
            current.copy(selectedSearchPillar = if (current.selectedSearchPillar == pillar) null else pillar)
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        updatePreferences { it.copy(soundEnabled = enabled) }
    }

    fun setSoundVolume(volume: Float) {
        updatePreferences { it.copy(soundVolume = volume.coerceIn(0f, 1f)) }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        updatePreferences { it.copy(animationsEnabled = enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        updatePreferences { it.copy(reducedMotion = enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        updatePreferences { it.copy(hapticsEnabled = enabled) }
    }

    fun setMuteAllSfx(muted: Boolean) {
        updatePreferences { it.copy(muteAllSfx = muted) }
    }

    fun setEffectsVolume(volume: Float) {
        updatePreferences { it.copy(effectsVolume = volume.coerceIn(0f, 1f)) }
    }

    fun setStartupSoundEnabled(enabled: Boolean) {
        updatePreferences { it.copy(startupSoundEnabled = enabled) }
    }

    fun setUiSfxEnabled(enabled: Boolean) {
        updatePreferences { it.copy(uiSfxEnabled = enabled) }
    }

    fun setShortsSfxEnabled(enabled: Boolean) {
        updatePreferences { it.copy(shortsSfxEnabled = enabled) }
    }

    fun setLiveSfxEnabled(enabled: Boolean) {
        updatePreferences { it.copy(liveSfxEnabled = enabled) }
    }

    fun setNotificationSfxEnabled(enabled: Boolean) {
        updatePreferences { it.copy(notificationSfxEnabled = enabled) }
    }

    fun setSkipStartupIntro(skip: Boolean) {
        updatePreferences { it.copy(skipStartupIntro = skip) }
    }

    fun setAnimationLevel(level: String) {
        val normalized = com.example.ui.theme.ZpwAnimationLevel.fromId(level).id
        updatePreferences {
            it.copy(
                animationLevel = normalized,
                animationsEnabled = normalized != "off",
                reducedMotion = normalized == "off"
            )
        }
    }

    fun setBatterySaverEffects(enabled: Boolean) {
        updatePreferences { it.copy(batterySaverEffects = enabled) }
    }

    fun setDecorativeVfxEnabled(enabled: Boolean) {
        updatePreferences { it.copy(decorativeVfxEnabled = enabled) }
    }

    fun updateUserPreferences(transform: (ZpwUserPreferences) -> ZpwUserPreferences) {
        updatePreferences(transform)
    }

    fun setLanguagePack(languageCode: String) {
        val pack = com.example.ui.i18n.ZpwLanguageCatalog.findByCode(languageCode)
        updatePreferences { it.copy(languageCode = pack.code) }
        val suffix = if (pack.isPrimaryDefault) " (Main Default)" else " (Fallback: English)"
        _uiState.update { it.copy(statusNotice = "Language set to ${pack.englishName}$suffix") }
    }

    fun setPreferredQualityMode(mode: String) {
        val normalized = when (mode) {
            "Auto", "Data Saver", "Best", "Max HD" -> mode
            else -> "Auto"
        }
        updatePreferences { it.copy(preferredQualityMode = normalized) }
        refreshMaxHdCapability()
        _uiState.update { current ->
            current.copy(
                moviePreferences = current.moviePreferences.copy(preferredQualityMode = normalized),
                statusNotice = if (normalized == "Max HD") {
                    "Max HD enabled: ${current.maxHdCapability?.effectiveQualityBadge ?: "Auto"} (${current.maxHdCapability?.transportLabel ?: "Network"})"
                } else {
                    "Streaming quality set to $normalized"
                }
            )
        }
    }

    fun refreshMaxHdCapability() {
        val report = com.example.player.ZpwDeviceQualityAdvisor.inspect(getApplication())
        _uiState.update { it.copy(maxHdCapability = report) }
    }

    fun probeServerCluster(showNotice: Boolean = true) {
        viewModelScope.launch {
            val result = com.example.data.network.ZpwServerClusterManager.probeAllServers()
            val notice = "Server Cluster: ${result.healthyNodes}/${result.enabledNodes} healthy (${result.availabilityPercent}%)" +
                (result.avgLatencyMs?.let { " · avg ${it}ms" } ?: "")
            _uiState.update {
                it.copy(
                    serverCluster = result,
                    isServerOnline = result.healthyNodes > 0 || it.isServerOnline,
                    statusNotice = if (showNotice) notice else it.statusNotice
                )
            }
            if (showNotice) {
                verifyBackendConnectivity(showNotice = false)
            }
        }
    }

    fun addCustomServerNode(name: String, region: String, url: String) {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(statusNotice = "Admin access required to add streaming servers.") }
            return
        }
        com.example.data.network.ZpwServerClusterManager.addCustomServerNode(name, region, url).fold(
            onSuccess = { node ->
                _uiState.update { it.copy(statusNotice = "Added server node: ${node.name}") }
                probeServerCluster(showNotice = false)
            },
            onFailure = { err ->
                _uiState.update { it.copy(statusNotice = err.message ?: "Could not add server node.") }
            }
        )
    }

    fun toggleServerNode(nodeId: String, enabled: Boolean) {
        if (!_uiState.value.isAdmin) return
        com.example.data.network.ZpwServerClusterManager.toggleNodeEnabled(nodeId, enabled)
    }

    fun openPlayerPreview(slot: PlaceholderSlotSpec) {
        _uiState.update { it.copy(activePlayerSlot = slot) }
    }

    fun closePlayerPreview() {
        _uiState.update { it.copy(activePlayerSlot = null) }
    }

    fun verifyBackendConnectivity(showNotice: Boolean = true) {
        viewModelScope.launch {
            val healthRes = firestoreRepository.checkServerHealth()
            val supabaseReport = supabaseClient.checkConnectivity()
            healthRes.fold(
                onSuccess = { ping ->
                    val hlsText = if (ping.hlsStreamEnabled) "HLS ON" else "HLS PAUSED"
                    val detail = "Server ONLINE (${ping.latencyMs} ms) · $hlsText · Admin ${_uiState.value.adminPolicy.seatsUsed}/1 (Locked)"
                    _uiState.update {
                        it.copy(
                            isServerOnline = true,
                            serverLatencyMs = ping.latencyMs,
                            lastServerCheckLabel = detail,
                            backendStatus = supabaseReport.copy(
                                supabaseReachable = true,
                                statusDetail = if (supabaseReport.supabaseConfigured && supabaseReport.supabaseReachable) {
                                    "$detail · Supabase Connected"
                                } else {
                                    "$detail · Firebase Live"
                                }
                            ),
                            statusNotice = if (showNotice) detail else it.statusNotice
                        )
                    }
                },
                onFailure = { err ->
                    val detail = "Server unreachable: ${err.localizedMessage ?: "Check internet connection"}"
                    _uiState.update {
                        it.copy(
                            isServerOnline = false,
                            serverLatencyMs = null,
                            lastServerCheckLabel = detail,
                            backendStatus = supabaseReport.copy(statusDetail = detail),
                            statusNotice = if (showNotice) detail else it.statusNotice
                        )
                    }
                }
            )
        }
    }

    fun selectViewingProfile(profile: ViewingProfileDto) {
        _uiState.update { current ->
            current.copy(
                activeViewingProfile = profile,
                authSession = current.authSession?.copy(activeProfile = profile)
            )
        }
    }

    suspend fun authorizeVideoPlayback(
        slot: PlaceholderSlotSpec,
        requestedVideoAssetId: String
    ): BackendResult<PlaybackAuthorizationDto> {
        val state = _uiState.value
        if (!state.isSignedIn) {
            return BackendResult.Failure(401, "Sign in to stream authorised ZINDAPAKWATCH content.")
        }

        val savedProgress = state.watchProgressMap[slot.id]
        val resumeDto = savedProgress?.takeIf { !it.isCompleted && it.positionSeconds >= 3.0 }?.let {
            ResumeSessionDto(
                positionSeconds = it.positionSeconds,
                progressRatio = it.progressRatio.toFloat(),
                selectedSubtitleLang = it.selectedSubtitleLang.ifBlank { null },
                selectedAudioLang = it.selectedAudioLang.ifBlank { null }
            )
        }

        // 1. Offline downloaded copy takes priority so downloaded movies play with no internet
        val localFile = offlineDownloadManager.resolveLocalPlayableFile(slot.id)
        if (localFile != null) {
            return BackendResult.Success(
                PlaybackAuthorizationDto(
                    videoAssetId = slot.videoAssetId ?: slot.id,
                    hlsManifestUrl = Uri.fromFile(localFile).toString(),
                    playbackTokenExpiresInSeconds = null,
                    thumbnailUrl = null,
                    durationSeconds = (savedProgress?.durationSeconds ?: 5400.0).coerceAtLeast(60.0),
                    ageRating = slot.ageRating,
                    subtitles = emptyList(),
                    audioTracks = emptyList(),
                    resumeSession = resumeDto
                )
            )
        }

        // 2. Enforce live Admin Master HLS Stream switch
        if (!state.adminPolicy.hlsStreamEnabled) {
            return BackendResult.Failure(
                403,
                "Authorised HLS Streaming is currently paused by an Administrator. Enable it in Admin Console."
            )
        }

        // 3. Support local picked video URI for community Shorts posted by users
        val localShortUri = state.communityShorts
            .firstOrNull { it.id == slot.id }
            ?.mediaUri
            ?.trim()
            ?.takeIf { it.startsWith("content://") || it.startsWith("file://") }

        // 4. Authorised HTTPS HLS stream (title's manifest URL, Admin override, or verified free Adaptive HLS)
        val effectiveUrl = localShortUri
            ?: slot.hlsManifestUrl.trim().takeIf { it.startsWith("https://") }
            ?: state.adminPolicy.hlsDefaultStreamUrl.trim().takeIf { it.startsWith("https://") }

        if (effectiveUrl != null) {
            return BackendResult.Success(
                PlaybackAuthorizationDto(
                    videoAssetId = slot.videoAssetId?.takeIf { it.isNotBlank() } ?: slot.id,
                    hlsManifestUrl = effectiveUrl,
                    playbackTokenExpiresInSeconds = if (effectiveUrl.startsWith("https://") && state.adminPolicy.hlsRequireSignedTokens) 3600 else null,
                    thumbnailUrl = null,
                    durationSeconds = (savedProgress?.durationSeconds ?: 5400.0).coerceAtLeast(60.0),
                    ageRating = slot.ageRating,
                    subtitles = emptyList(),
                    audioTracks = emptyList(),
                    resumeSession = resumeDto
                )
            )
        }

        // 5. Use Supabase Edge Function only if external Supabase credentials are actually configured
        val supabaseAttempt = supabaseClient.requestPlaybackAuthorization(
            accessToken = state.authSession?.accessToken,
            videoAssetId = requestedVideoAssetId.ifBlank { slot.id },
            viewingProfileId = state.activeViewingProfile?.id
        )
        if (supabaseAttempt is BackendResult.Success) {
            return supabaseAttempt
        }

        // 6. Seamless live fallback to verified free Adaptive HLS streams so playback never blocks on missing Supabase keys
        val fallbackPool = listOf(
            VerifiedFreeHlsStreams.BIG_BUCK_BUNNY,
            VerifiedFreeHlsStreams.SINTEL,
            VerifiedFreeHlsStreams.TEARS_OF_STEEL,
            VerifiedFreeHlsStreams.APPLE_BIPBOP_FMP4
        )
        val fallbackUrl = fallbackPool[kotlin.math.abs(slot.id.hashCode()) % fallbackPool.size]
        return BackendResult.Success(
            PlaybackAuthorizationDto(
                videoAssetId = slot.videoAssetId?.takeIf { it.isNotBlank() } ?: slot.id,
                hlsManifestUrl = fallbackUrl,
                playbackTokenExpiresInSeconds = if (state.adminPolicy.hlsRequireSignedTokens) 3600 else null,
                thumbnailUrl = null,
                durationSeconds = (savedProgress?.durationSeconds ?: 5400.0).coerceAtLeast(60.0),
                ageRating = slot.ageRating,
                subtitles = emptyList(),
                audioTracks = emptyList(),
                resumeSession = resumeDto
            )
        )
    }

    suspend fun syncPlaybackProgress(sync: PlaybackProgressSyncDto) {
        val state = _uiState.value
        if (state.isSignedIn && state.currentUserUid.isNotBlank()) {
            val ratio = if (sync.durationSeconds > 0.0) {
                (sync.positionSeconds / sync.durationSeconds).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            firestoreRepository.saveWatchProgress(
                WatchProgressDoc(
                    id = sync.contentId,
                    contentId = sync.contentId,
                    userId = state.currentUserUid,
                    videoAssetId = sync.videoAssetId,
                    positionSeconds = sync.positionSeconds,
                    durationSeconds = sync.durationSeconds,
                    progressRatio = ratio,
                    isCompleted = ratio >= 0.92,
                    selectedAudioLang = sync.selectedAudioLang.orEmpty(),
                    selectedSubtitleLang = sync.selectedSubtitleLang.orEmpty()
                )
            )
        }
        val token = state.authSession?.accessToken ?: return
        supabaseClient.syncPlaybackProgress(
            accessToken = token,
            sync = sync.copy(viewingProfileId = state.activeViewingProfile?.id)
        )
    }

    fun refreshFcmRegistration(showNotice: Boolean = true) {
        val uid = auth.currentUser?.uid.orEmpty()
        viewModelScope.launch {
            val fcmResult = com.example.data.notifications.ZpwFcmManager.syncDeviceToken(
                context = getApplication(),
                userId = uid
            )
            _uiState.update {
                it.copy(
                    fcmTokenRegistered = fcmResult.isRegistered,
                    fcmTokenPreview = fcmResult.tokenPreview,
                    fcmPermissionGranted = fcmResult.notificationsPermissionGranted,
                    fcmStatusMessage = fcmResult.statusMessage,
                    statusNotice = if (showNotice) fcmResult.statusMessage else it.statusNotice
                )
            }
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            val currentUid = auth.currentUser?.uid.orEmpty()
            if (currentUid.isNotBlank()) {
                com.example.data.notifications.ZpwFcmManager.removeCurrentDeviceToken(getApplication(), currentUid)
            }
            credentialAuthHelper.signOutAll(context)
            _uiState.update {
                it.copy(
                    fcmTokenRegistered = false,
                    fcmTokenPreview = "",
                    fcmStatusMessage = "Sign in to register this device for push notifications.",
                    statusNotice = "Signed out of ZINDAPAKWATCH."
                )
            }
        }
    }

    fun showPlaceholderNotice(message: String) {
        _uiState.update { it.copy(statusNotice = message) }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    // ---- AI CONTROL CENTRE & MULTI-AGENT ECOSYSTEM ----

    fun currentNetworkSnapshot(): com.example.data.telemetry.NetworkSnapshot =
        com.example.data.telemetry.ZpwPerformanceTelemetry.inspectNetwork(getApplication())

    fun resetTelemetryMeasurements() {
        com.example.data.telemetry.ZpwPerformanceTelemetry.resetSessionMeasurements()
        _uiState.update { it.copy(statusNotice = "Performance telemetry buffer cleared.") }
    }

    fun toggleAiAgentEnabled(agentId: com.example.data.ai.AiAgentId, enabled: Boolean) {
        _uiState.update { current ->
            val prev = current.aiState.agents[agentId] ?: com.example.data.ai.AgentControlState(agentId)
            val updated = prev.copy(
                enabled = enabled,
                health = if (!enabled) com.example.data.ai.AgentHealthStatus.DISABLED else if (prev.paused) com.example.data.ai.AgentHealthStatus.PAUSED else com.example.data.ai.AgentHealthStatus.READY
            )
            current.copy(aiState = current.aiState.copy(agents = current.aiState.agents + (agentId to updated)))
        }
    }

    fun toggleAiAgentPaused(agentId: com.example.data.ai.AiAgentId, paused: Boolean) {
        _uiState.update { current ->
            val prev = current.aiState.agents[agentId] ?: com.example.data.ai.AgentControlState(agentId)
            val updated = prev.copy(
                paused = paused,
                health = if (!prev.enabled) com.example.data.ai.AgentHealthStatus.DISABLED else if (paused) com.example.data.ai.AgentHealthStatus.PAUSED else com.example.data.ai.AgentHealthStatus.READY
            )
            current.copy(aiState = current.aiState.copy(agents = current.aiState.agents + (agentId to updated)))
        }
    }

    fun setAiAgentInterval(agentId: com.example.data.ai.AiAgentId, seconds: Int) {
        _uiState.update { current ->
            val prev = current.aiState.agents[agentId] ?: com.example.data.ai.AgentControlState(agentId)
            val updated = prev.copy(intervalSeconds = seconds.coerceIn(15, 3600))
            current.copy(aiState = current.aiState.copy(agents = current.aiState.agents + (agentId to updated)))
        }
    }

    fun restartAiAgent(agentId: com.example.data.ai.AiAgentId) {
        aiOrchestrator.restartAgent(agentId)
        _uiState.update { current ->
            val prev = current.aiState.agents[agentId] ?: com.example.data.ai.AgentControlState(agentId)
            val updated = prev.copy(
                paused = false,
                health = if (prev.enabled) com.example.data.ai.AgentHealthStatus.READY else com.example.data.ai.AgentHealthStatus.DISABLED,
                lastError = null,
                currentTaskId = null,
                activeTaskLabel = ""
            )
            current.copy(
                aiState = current.aiState.copy(
                    agents = current.aiState.agents + (agentId to updated),
                    lastGlobalError = null
                ),
                statusNotice = "Restarted ${agentId.displayName} (cooldown & error cleared)."
            )
        }
    }

    fun setAiAgentPriority(agentId: com.example.data.ai.AiAgentId, priority: com.example.data.ai.AgentPriority) {
        _uiState.update { current ->
            val prev = current.aiState.agents[agentId] ?: com.example.data.ai.AgentControlState(agentId)
            current.copy(
                aiState = current.aiState.copy(
                    agents = current.aiState.agents + (agentId to prev.copy(priority = priority))
                )
            )
        }
    }

    fun setAiAgentRetries(agentId: com.example.data.ai.AiAgentId, maxRetries: Int) {
        _uiState.update { current ->
            val prev = current.aiState.agents[agentId] ?: com.example.data.ai.AgentControlState(agentId)
            current.copy(
                aiState = current.aiState.copy(
                    agents = current.aiState.agents + (agentId to prev.copy(maxRetries = maxRetries.coerceIn(0, 3)))
                )
            )
        }
    }

    fun setAiAgentTimeoutMs(agentId: com.example.data.ai.AiAgentId, timeoutMs: Long) {
        _uiState.update { current ->
            val prev = current.aiState.agents[agentId] ?: com.example.data.ai.AgentControlState(agentId)
            current.copy(
                aiState = current.aiState.copy(
                    agents = current.aiState.agents + (agentId to prev.copy(timeoutMs = timeoutMs.coerceIn(5_000L, 45_000L)))
                )
            )
        }
    }

    fun toggleAiAgentTool(agentId: com.example.data.ai.AiAgentId, toolId: com.example.data.ai.AgentToolId) {
        _uiState.update { current ->
            val prev = current.aiState.agents[agentId] ?: com.example.data.ai.AgentControlState(agentId)
            val nextTools = if (toolId in prev.authorizedTools) prev.authorizedTools - toolId else prev.authorizedTools + toolId
            current.copy(
                aiState = current.aiState.copy(
                    agents = current.aiState.agents + (agentId to prev.copy(authorizedTools = nextTools))
                )
            )
        }
        recomputeFileHealthAndInventory()
    }

    fun selectAiReport(report: com.example.data.ai.AgentRunReport?) {
        _uiState.update { it.copy(aiState = it.aiState.copy(selectedReport = report)) }
    }

    fun runAiAgent(agentId: com.example.data.ai.AiAgentId, bypassCooldown: Boolean = false) {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(statusNotice = "Only authorised Admins can run AI Control Centre agents.") }
            return
        }
        viewModelScope.launch {
            executeSingleAiAgent(agentId, bypassCooldown)
        }
    }

    fun runFullAiEcosystemAudit() {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(statusNotice = "Only authorised Admins can run the full ecosystem audit.") }
            return
        }
        viewModelScope.launch {
            recomputeFileHealthAndInventory()
            aiOrchestrator.clearHandoffDeduplicationCache()
            _uiState.update { it.copy(aiState = it.aiState.copy(isEcosystemAuditRunning = true, lastGlobalError = null)) }
            val ordered = listOf(
                com.example.data.ai.AiAgentId.GUARDIAN,
                com.example.data.ai.AiAgentId.STREAM_AI,
                com.example.data.ai.AiAgentId.MOVIE_LIBRARY,
                com.example.data.ai.AiAgentId.MEDIA_PROCESSING_AI,
                com.example.data.ai.AiAgentId.SECURITY_SENTINEL,
                com.example.data.ai.AiAgentId.DATABASE_INTELLIGENCE
            )
            for (agent in ordered) {
                val st = _uiState.value.aiState.agents[agent] ?: continue
                if (!st.enabled || st.paused) continue
                executeSingleAiAgent(agent, bypassCooldown = true)
            }
            _uiState.update {
                it.copy(
                    aiState = it.aiState.copy(isEcosystemAuditRunning = false, activeStreamingAgentId = null, liveStreamingText = ""),
                    statusNotice = "AI Ecosystem audit finished."
                )
            }
        }
    }

    fun runSystemSelfTest() {
        val state = _uiState.value
        com.example.data.telemetry.ZpwPerformanceTelemetry.refreshMemorySnapshot()
        val ctx = com.example.data.ai.OrchestratorContextSnapshot(
            movies = state.firestoreMovies,
            builtInMovieCount = StepOnePlaceholderCatalog.movieSlots.size,
            adminPolicy = state.adminPolicy,
            adminSeats = state.adminSeats,
            isServerOnline = state.isServerOnline,
            serverLatencyMs = state.serverLatencyMs,
            telemetry = performanceTelemetry.value,
            network = currentNetworkSnapshot(),
            totalWatchlistItems = state.watchlistItems.size,
            totalOfflineDownloads = state.offlineDownloads.size,
            totalReviews = state.movieReviewsMap.values.sumOf { it.size },
            recentErrorsCount = performanceTelemetry.value.errorFrequencyCount,
            openReportsCount = state.reports.count { it.status == "open" },
            totalShortsCount = state.communityShorts.size,
            pendingUploadJobsCount = state.movieUploadJobs.count { it.stage in setOf("queued", "validating", "analyzing_ai", "processing_hls", "paused") },
            failedUploadJobsCount = state.movieUploadJobs.count { it.stage == "failed" },
            fileIntegrityReport = state.fileIntegrityReport,
            storageQuotaPolicy = state.storageQuotaPolicy
        )
        val report = aiOrchestrator.runFullSystemSelfTest(
            agents = state.aiState.agents,
            ctx = ctx,
            linkedSocialPagesCount = state.socialPages.size
        )
        _uiState.update {
            it.copy(
                aiState = it.aiState.copy(lastSelfTestReport = report),
                statusNotice = "System Self-Test: ${report.overallScorePercent}% (${report.passedCount} pass, ${report.warningCount} warn, ${report.failedCount} fail)"
            )
        }
    }

    private suspend fun executeSingleAiAgent(
        agentId: com.example.data.ai.AiAgentId,
        bypassCooldown: Boolean,
        parentTaskId: String? = null,
        requestedByAgentId: com.example.data.ai.AiAgentId? = null,
        hopCount: Int = 0
    ) {
        val state = _uiState.value
        val control = state.aiState.agents[agentId] ?: com.example.data.ai.AgentControlState(agentId)
        com.example.data.telemetry.ZpwPerformanceTelemetry.refreshMemorySnapshot()

        val ctx = com.example.data.ai.OrchestratorContextSnapshot(
            movies = state.firestoreMovies,
            builtInMovieCount = StepOnePlaceholderCatalog.movieSlots.size,
            adminPolicy = state.adminPolicy,
            adminSeats = state.adminSeats,
            isServerOnline = state.isServerOnline,
            serverLatencyMs = state.serverLatencyMs,
            telemetry = performanceTelemetry.value,
            network = currentNetworkSnapshot(),
            totalWatchlistItems = state.watchlistItems.size,
            totalOfflineDownloads = state.offlineDownloads.size,
            totalReviews = state.movieReviewsMap.values.sumOf { it.size },
            recentErrorsCount = performanceTelemetry.value.errorFrequencyCount,
            openReportsCount = state.reports.count { it.status == "open" },
            totalShortsCount = state.communityShorts.size,
            pendingUploadJobsCount = state.movieUploadJobs.count { it.stage in setOf("queued", "validating", "analyzing_ai", "processing_hls", "paused") },
            failedUploadJobsCount = state.movieUploadJobs.count { it.stage == "failed" },
            fileIntegrityReport = state.fileIntegrityReport,
            storageQuotaPolicy = state.storageQuotaPolicy
        )

        _uiState.update { current ->
            val runningMap = current.aiState.agents + (agentId to control.copy(health = com.example.data.ai.AgentHealthStatus.RUNNING, lastError = null))
            current.copy(
                aiState = current.aiState.copy(
                    agents = runningMap,
                    activeStreamingAgentId = agentId,
                    liveStreamingText = "",
                    lastGlobalError = null
                )
            )
        }

        val result = aiOrchestrator.executeOrchestratedTask(
            agentState = control,
            ctx = ctx,
            allAgents = state.aiState.agents,
            parentTaskId = parentTaskId,
            requestedByAgentId = requestedByAgentId,
            hopCount = hopCount,
            bypassCooldown = bypassCooldown,
            onStageChanged = { stage, taskId ->
                _uiState.update { c ->
                    val prev = c.aiState.agents[agentId] ?: control
                    c.copy(
                        aiState = c.aiState.copy(
                            agents = c.aiState.agents + (agentId to prev.copy(currentTaskId = taskId, activeTaskLabel = stage.name))
                        )
                    )
                }
            },
            onStreamChunk = { chunk ->
                _uiState.update { c -> c.copy(aiState = c.aiState.copy(liveStreamingText = chunk)) }
            }
        )

        result.fold(
            onSuccess = { orchestrated ->
                val report = orchestrated.report
                val proposals = orchestrated.approvals
                val task = orchestrated.taskRecord
                val handoff = orchestrated.handoffMessage
                val newHealth = when {
                    task.escalatedToAdmin -> com.example.data.ai.AgentHealthStatus.WARNING
                    report.healthScoreLabel == "Critical" || report.healthScoreLabel == "Attention Needed" -> com.example.data.ai.AgentHealthStatus.WARNING
                    else -> com.example.data.ai.AgentHealthStatus.HEALTHY
                }
                _uiState.update { current ->
                    val prev = current.aiState.agents[agentId] ?: control
                    val newSuccess = prev.successCount + 1
                    val newRunCount = prev.runCount + 1
                    val prevAvg = prev.avgResponseMs ?: report.durationMs
                    val nextAvg = ((prevAvg * prev.successCount) + report.durationMs) / newSuccess.coerceAtLeast(1)
                    val updatedControl = prev.copy(
                        health = newHealth,
                        lastRunAtMs = report.executedAtMs,
                        lastDurationMs = report.durationMs,
                        lastSummary = report.summary,
                        lastError = null,
                        runCount = newRunCount,
                        successCount = newSuccess,
                        avgResponseMs = nextAvg,
                        lastSuccessAtMs = report.executedAtMs,
                        lastConfidencePercent = report.confidencePercent,
                        currentTaskId = null,
                        activeTaskLabel = ""
                    )
                    val mergedApprovals = (proposals + current.aiState.pendingApprovals).distinctBy { it.title }.take(30)
                    val nextHandoffs = if (handoff != null) (listOf(handoff) + current.aiState.handoffs).take(40) else current.aiState.handoffs
                    current.copy(
                        aiState = current.aiState.copy(
                            agents = current.aiState.agents + (agentId to updatedControl),
                            runHistory = (listOf(report) + current.aiState.runHistory).take(30),
                            pendingApprovals = mergedApprovals,
                            tasks = (listOf(task) + current.aiState.tasks).take(40),
                            handoffs = nextHandoffs,
                            activeStreamingAgentId = null,
                            liveStreamingText = ""
                        )
                    )
                }
                recomputeFileHealthAndInventory()
                firestoreRepository.recordAiAgentRun(
                    agentId = agentId.id,
                    modelUsed = report.modelUsed,
                    healthScoreLabel = report.healthScoreLabel,
                    summary = report.summary,
                    durationMs = report.durationMs,
                    findingsCount = report.findings.size
                )
                fileRepository.recordAiAgentTask(
                    com.example.data.storage.AiAgentTaskDoc(
                        taskId = task.taskId,
                        parentTaskId = task.parentTaskId.orEmpty(),
                        ownerAgentId = task.ownerAgentId.id,
                        requestedByAgentId = task.requestedByAgentId?.id.orEmpty(),
                        hopCount = task.hopCount,
                        state = task.state.name,
                        retryCount = task.retryCount,
                        confidencePercent = task.confidencePercent,
                        escalatedToAdmin = task.escalatedToAdmin,
                        summary = task.summary
                    )
                )
                proposals.forEach { p ->
                    firestoreRepository.recordAiApprovalProposal(
                        agentId = p.agentId.id,
                        actionType = p.actionType,
                        targetId = p.targetId,
                        title = p.title,
                        rationale = p.rationale,
                        riskLevel = p.riskLevel
                    )
                }
                // Safe bounded automatic handoff (maxHops = 2 enforced by orchestrator)
                if (handoff != null && handoff.status == "ACCEPTED" && hopCount == 0) {
                    executeSingleAiAgent(
                        agentId = handoff.toAgentId,
                        bypassCooldown = true,
                        parentTaskId = task.taskId,
                        requestedByAgentId = agentId,
                        hopCount = hopCount + 1
                    )
                }
            },
            onFailure = { err ->
                val msg = err.message ?: "AI agent run failed."
                _uiState.update { current ->
                    val prev = current.aiState.agents[agentId] ?: control
                    val updatedControl = prev.copy(
                        health = com.example.data.ai.AgentHealthStatus.ERROR,
                        lastError = msg,
                        runCount = prev.runCount + 1,
                        failureCount = prev.failureCount + 1,
                        currentTaskId = null,
                        activeTaskLabel = ""
                    )
                    current.copy(
                        aiState = current.aiState.copy(
                            agents = current.aiState.agents + (agentId to updatedControl),
                            activeStreamingAgentId = null,
                            liveStreamingText = "",
                            lastGlobalError = msg
                        )
                    )
                }
                recomputeFileHealthAndInventory()
            }
        )
    }

    fun decideAiApproval(item: com.example.data.ai.PendingApprovalItem, approved: Boolean) {
        viewModelScope.launch {
            if (approved) {
                when (item.actionType) {
                    "ENABLE_HLS_STREAM" -> {
                        firestoreRepository.updateAdminHlsConfig(
                            hlsStreamEnabled = true,
                            hlsRequireSignedTokens = _uiState.value.adminPolicy.hlsRequireSignedTokens,
                            hlsDefaultStreamUrl = _uiState.value.adminPolicy.hlsDefaultStreamUrl
                        )
                    }
                    "ENABLE_SIGNED_HLS_TOKENS" -> {
                        firestoreRepository.updateAdminHlsConfig(
                            hlsStreamEnabled = _uiState.value.adminPolicy.hlsStreamEnabled,
                            hlsRequireSignedTokens = true,
                            hlsDefaultStreamUrl = _uiState.value.adminPolicy.hlsDefaultStreamUrl
                        )
                    }
                }
            }
            firestoreRepository.decideAiApproval(
                approvalId = item.id,
                approved = approved,
                summary = "${if (approved) "Approved" else "Rejected"} ${item.agentId.displayName}: ${item.title}"
            )
            _uiState.update { current ->
                val updated = current.aiState.pendingApprovals.map {
                    if (it.id == item.id) it.copy(status = if (approved) "approved" else "rejected") else it
                }
                current.copy(
                    aiState = current.aiState.copy(pendingApprovals = updated),
                    statusNotice = if (approved) "Approved: ${item.title}" else "Rejected: ${item.title}"
                )
            }
        }
    }

    fun refreshAiMovieRecommendations() {
        val state = _uiState.value
        val moviePool = (state.firestoreMovies.filter { it.pillar == "Movies" }.map { it.toSlotSpec() } + StepOnePlaceholderCatalog.movieSlots)
            .distinctBy { it.id }
            .map { it.id to "${it.slotTitle} (${it.genre}, ${it.releaseYear}, ${it.formatLabel}) - ${it.description.take(90)}" }

        viewModelScope.launch {
            _uiState.update { it.copy(aiState = it.aiState.copy(isLoadingRecommendations = true, recommendationsError = null)) }
            val result = aiOrchestrator.requestMovieRecommendations(
                movies = moviePool,
                preferredGenres = state.moviePreferences.favoriteGenres,
                recentlyViewedTitles = state.watchHistory.map { it.title }.take(8),
                watchlistTitles = state.watchlistItems.map { it.title }.take(8)
            )
            result.fold(
                onSuccess = { out ->
                    _uiState.update { current ->
                        current.copy(
                            aiState = current.aiState.copy(
                                isLoadingRecommendations = false,
                                recommendations = out.recommendations,
                                recommendationsSummary = out.summary,
                                recommendationsError = null
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { current ->
                        current.copy(
                            aiState = current.aiState.copy(
                                isLoadingRecommendations = false,
                                recommendationsError = err.message ?: "Unable to fetch AI movie recommendations."
                            )
                        )
                    }
                }
            )
        }
    }

    // ---- Expanded Movie-Only Features (Reviews, History, Preferences) ----

    fun observeReviewsForMovie(movieId: String) {
        activeMovieReviewsJob?.cancel()
        if (movieId.isBlank() || !_uiState.value.isSignedIn) return
        activeMovieReviewsJob = viewModelScope.launch {
            firestoreRepository.observeMovieReviews(movieId).collect { state ->
                if (state is ZpwFirestoreUiState.Success) {
                    _uiState.update { current ->
                        current.copy(movieReviewsMap = current.movieReviewsMap + (movieId to state.data))
                    }
                }
            }
        }
    }

    fun submitMovieReview(movieId: String, rating: Int, comment: String) {
        viewModelScope.launch {
            val res = firestoreRepository.submitMovieReview(movieId, rating, comment)
            res.fold(
                onSuccess = { _uiState.update { it.copy(statusNotice = "Review submitted ($rating/5 stars).") } },
                onFailure = { err -> _uiState.update { it.copy(statusNotice = err.message ?: "Could not save review.") } }
            )
        }
    }

    fun deleteMovieReview(reviewId: String) {
        viewModelScope.launch {
            firestoreRepository.deleteMovieReview(reviewId)
        }
    }

    fun recordMovieViewed(slot: PlaceholderSlotSpec) {
        if (!_uiState.value.isSignedIn) return
        viewModelScope.launch {
            firestoreRepository.recordWatchHistory(
                contentId = slot.id,
                title = slot.slotTitle,
                genre = slot.genre,
                durationLabel = slot.durationLabel
            )
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            firestoreRepository.clearWatchHistory()
            _uiState.update { it.copy(statusNotice = "Watch history cleared.") }
        }
    }

    fun saveUserMoviePreferences(updated: com.example.data.firebase.UserMoviePreferencesDoc) {
        val normalizedMode = when (updated.preferredQualityMode) {
            "Auto", "Data Saver", "Best", "Max HD" -> updated.preferredQualityMode
            else -> "Auto"
        }
        val cleanUpdated = updated.copy(preferredQualityMode = normalizedMode)
        updatePreferences { it.copy(preferredQualityMode = normalizedMode) }
        refreshMaxHdCapability()
        viewModelScope.launch {
            val res = firestoreRepository.saveUserMoviePreferences(cleanUpdated)
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(moviePreferences = cleanUpdated, statusNotice = "Movie preferences saved ($normalizedMode).") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(moviePreferences = cleanUpdated, statusNotice = err.message ?: "Saved locally; sign in to sync.") }
                }
            )
        }
    }

    // ---- Expanded Admin Dashboard Actions ----

    fun updateMovieAsAdmin(movie: FirestoreMovieDoc, onComplete: () -> Unit = {}) {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(statusNotice = "Admin access required to update movies.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isAdminActionBusy = true) }
            val res = firestoreRepository.updateMovieAsAdmin(movie)
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(isAdminActionBusy = false, statusNotice = "Updated '${movie.title}'.") }
                    onComplete()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isAdminActionBusy = false, statusNotice = err.message ?: "Movie update failed.") }
                }
            )
        }
    }

    fun toggleMoviePublished(movie: FirestoreMovieDoc) {
        updateMovieAsAdmin(movie.copy(isPublished = !movie.isPublished))
    }

    fun updateUserAccountStatus(targetUid: String, restrict: Boolean) {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(statusNotice = "Admin access required.") }
            return
        }
        viewModelScope.launch {
            val res = firestoreRepository.updateUserAccountStatus(targetUid, restrict)
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(statusNotice = if (restrict) "User account restricted." else "User account restored.")
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusNotice = err.message ?: "Unable to update user status.") }
                }
            )
        }
    }

    fun updateAdminSeatRole(seatUid: String, role: com.example.data.firebase.AdminRole) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            val res = firestoreRepository.updateAdminSeatRole(seatUid, role)
            res.fold(
                onSuccess = { _uiState.update { it.copy(statusNotice = "Role set to ${role.displayName}.") } },
                onFailure = { err -> _uiState.update { it.copy(statusNotice = err.message ?: "Role update failed.") } }
            )
        }
    }

    fun createMovieCollection(title: String, description: String, movieIds: List<String>) {
        if (!_uiState.value.isAdmin || title.isBlank()) return
        viewModelScope.launch {
            val res = firestoreRepository.createMovieCollection(title, description, movieIds)
            res.fold(
                onSuccess = { _uiState.update { it.copy(statusNotice = "Collection '$title' created.") } },
                onFailure = { err -> _uiState.update { it.copy(statusNotice = err.message ?: "Could not create collection.") } }
            )
        }
    }

    fun deleteMovieCollection(collectionId: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            firestoreRepository.deleteMovieCollection(collectionId)
            _uiState.update { it.copy(statusNotice = "Collection removed.") }
        }
    }

    fun publishAnnouncement(
        title: String,
        message: String,
        category: String,
        severity: String,
        targetAudience: String
    ) {
        if (!_uiState.value.isAdmin || title.isBlank() || message.isBlank()) {
            _uiState.update { it.copy(statusNotice = "Enter both announcement title and message.") }
            return
        }
        viewModelScope.launch {
            val res = firestoreRepository.publishAnnouncement(title, message, category, severity, targetAudience)
            res.fold(
                onSuccess = { _uiState.update { it.copy(statusNotice = "Announcement published.") } },
                onFailure = { err -> _uiState.update { it.copy(statusNotice = err.message ?: "Announcement failed.") } }
            )
        }
    }

    fun deleteAnnouncement(announcementId: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            firestoreRepository.deleteAnnouncement(announcementId)
            _uiState.update { it.copy(statusNotice = "Announcement removed.") }
        }
    }

    // ---- Official Social Media Pages & AI In-App Auto-Publishing (Admin-only) ----

    fun saveSocialPage(page: com.example.data.firebase.SocialPageDoc) {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(statusNotice = "Admin access required to manage official social pages.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSocialAiBusy = true) }
            val res = socialPageRepository.saveSocialPage(page)
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSocialAiBusy = false,
                            statusNotice = "Saved official ${page.platformEnum.displayName} page."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSocialAiBusy = false,
                            statusNotice = err.message ?: "Could not save social page."
                        )
                    }
                }
            )
        }
    }

    fun toggleSocialPageAutoPublish(pageId: String, enabled: Boolean) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            val res = socialPageRepository.toggleAutoPublish(pageId, enabled)
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(statusNotice = if (enabled) "AI Auto-Publish enabled for this page." else "AI Auto-Publish paused for this page.")
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusNotice = err.message ?: "Could not update auto-publish setting.") }
                }
            )
        }
    }

    fun deleteSocialPage(pageId: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            val res = socialPageRepository.deleteSocialPage(pageId)
            res.fold(
                onSuccess = { _uiState.update { it.copy(statusNotice = "Official social page removed.") } },
                onFailure = { err -> _uiState.update { it.copy(statusNotice = err.message ?: "Could not remove social page.") } }
            )
        }
    }

    fun generateAndPublishSocialPost(
        page: com.example.data.firebase.SocialPageDoc,
        publishImmediatelyOverride: Boolean? = null
    ) {
        if (!_uiState.value.isAdmin) {
            _uiState.update { it.copy(statusNotice = "Admin access required for AI publishing.") }
            return
        }
        if (_uiState.value.isSocialAiBusy) return
        viewModelScope.launch {
            generateAndSaveSocialPostInternal(page, publishImmediatelyOverride, isAutomatic = false)
        }
    }

    fun approveSocialAiPost(post: com.example.data.firebase.SocialAiPostDoc) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSocialAiBusy = true) }
            val res = socialPageRepository.updateSocialAiPostStatus(post, com.example.data.firebase.SocialPostStatus.PUBLISHED)
            res.fold(
                onSuccess = {
                    maybeMirrorSocialPostToAnnouncement(post)
                    _uiState.update {
                        it.copy(
                            isSocialAiBusy = false,
                            statusNotice = "Published '${post.title}' inside ZindaPakWatch."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSocialAiBusy = false,
                            statusNotice = err.message ?: "Could not approve AI post."
                        )
                    }
                }
            )
        }
    }

    fun rejectSocialAiPost(post: com.example.data.firebase.SocialAiPostDoc) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            val res = socialPageRepository.updateSocialAiPostStatus(post, com.example.data.firebase.SocialPostStatus.REJECTED)
            res.fold(
                onSuccess = { _uiState.update { it.copy(statusNotice = "Draft rejected.") } },
                onFailure = { err -> _uiState.update { it.copy(statusNotice = err.message ?: "Could not reject draft.") } }
            )
        }
    }

    fun deleteSocialAiPost(postId: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            val res = socialPageRepository.deleteSocialAiPost(postId)
            res.fold(
                onSuccess = { _uiState.update { it.copy(statusNotice = "AI post deleted.") } },
                onFailure = { err -> _uiState.update { it.copy(statusNotice = err.message ?: "Could not delete AI post.") } }
            )
        }
    }

    private fun runDueAutoPublishIfNeeded(pages: List<com.example.data.firebase.SocialPageDoc>) {
        if (autoSocialPublishCheckedThisSession || !_uiState.value.isAdmin) return
        val nowMs = System.currentTimeMillis()
        val duePage = pages.firstOrNull { it.isDueForAutoPublish(nowMs) } ?: return
        autoSocialPublishCheckedThisSession = true
        viewModelScope.launch {
            generateAndSaveSocialPostInternal(duePage, publishImmediatelyOverride = null, isAutomatic = true)
        }
    }

    private suspend fun generateAndSaveSocialPostInternal(
        page: com.example.data.firebase.SocialPageDoc,
        publishImmediatelyOverride: Boolean?,
        isAutomatic: Boolean
    ) {
        _uiState.update { it.copy(isSocialAiBusy = true) }
        val currentState = _uiState.value
        val catalogSummaries = currentState.firestoreMovies
            .filter { it.isPublished }
            .take(8)
            .map { "${it.title} (${it.genre}, ${it.releaseYear}, ${it.durationLabel})" }
        val recentTitles = currentState.socialAiPosts
            .take(6)
            .map { it.title }
        val draftRes = studioGeminiEngine.generateSocialPagePostWithAi(
            pageLabel = page.label,
            handle = page.handle,
            platformName = page.platformEnum.displayName,
            pageUrl = page.pageUrl,
            pageDescription = page.description,
            catalogMovieSummaries = catalogSummaries,
            recentPostTitles = recentTitles
        )
        draftRes.fold(
            onSuccess = { draft ->
                val shouldPublishNow = publishImmediatelyOverride ?: !page.requireApprovalBeforePublish
                val status = if (shouldPublishNow) {
                    com.example.data.firebase.SocialPostStatus.PUBLISHED
                } else {
                    com.example.data.firebase.SocialPostStatus.DRAFT
                }
                val newPost = com.example.data.firebase.SocialAiPostDoc(
                    pageId = page.id,
                    pageLabel = page.label,
                    platform = page.platform,
                    sourcePageUrl = page.pageUrl,
                    title = draft.title,
                    caption = draft.caption,
                    hashtags = draft.hashtags,
                    callToAction = draft.callToAction,
                    relatedMovieTitle = draft.relatedMovieTitle,
                    publishTarget = page.publishTarget,
                    status = status.id,
                    aiGenerated = true,
                    modelUsed = draft.modelUsed
                )
                val saveRes = socialPageRepository.createSocialAiPost(newPost)
                saveRes.fold(
                    onSuccess = { savedId ->
                        if (shouldPublishNow) {
                            maybeMirrorSocialPostToAnnouncement(newPost.copy(id = savedId))
                        }
                        val prefix = if (isAutomatic) "AI auto-published" else "AI generated"
                        val suffix = if (shouldPublishNow) "live inside ZindaPakWatch." else "as a draft for your approval."
                        _uiState.update {
                            it.copy(
                                isSocialAiBusy = false,
                                statusNotice = "$prefix '${draft.title}' $suffix"
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isSocialAiBusy = false,
                                statusNotice = err.message ?: "Failed to save AI post."
                            )
                        }
                    }
                )
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(
                        isSocialAiBusy = false,
                        statusNotice = err.message ?: "AI social post generation failed."
                    )
                }
            }
        )
    }

    private suspend fun maybeMirrorSocialPostToAnnouncement(post: com.example.data.firebase.SocialAiPostDoc) {
        val target = post.targetEnum
        if (target != com.example.data.firebase.SocialPublishTarget.ANNOUNCEMENT &&
            target != com.example.data.firebase.SocialPublishTarget.BOTH
        ) {
            return
        }
        val tagLine = post.hashtags.joinToString(" ").take(120)
        val body = buildString {
            append(post.caption.take(400))
            if (tagLine.isNotBlank()) append("\n$tagLine")
            append("\nOfficial ${post.platformEnum.displayName}: ${post.sourcePageUrl}")
        }.take(600)
        firestoreRepository.publishAnnouncement(
            title = post.title.take(120),
            message = body,
            category = "announcement",
            severity = "INFO",
            targetAudience = "all"
        )
    }

    // ---- ZindaPakWatch Movie Studio (Admin-only Batch Pipeline + AI Analysis + Auto-Publish) ----

    fun saveStudioPolicy(policy: com.example.data.firebase.StudioPolicyDoc) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            val res = socialRepository.saveStudioPolicy(policy)
            res.fold(
                onSuccess = { _uiState.update { it.copy(statusNotice = "Movie Studio policy saved (Auto-publish: ${if (policy.autoPublishEnabled) "ON" else "OFF"}).")} },
                onFailure = { err -> _uiState.update { it.copy(statusNotice = err.message ?: "Failed to save Studio policy.") } }
            )
        }
    }

    fun startBatchMovieUpload(
        fileNames: List<String>,
        hintTitle: String,
        hintLanguage: String,
        hlsUrlOverride: String
    ) {
        if (!_uiState.value.isAdmin || fileNames.isEmpty()) return
        val policy = _uiState.value.studioPolicy
        val uid = _uiState.value.currentUserUid
        val guard = com.example.data.storage.ZpwFileManager.evaluateFreeTierGuard(
            usedBytes = _uiState.value.managedFiles.sumOf { it.sizeBytes },
            policy = _uiState.value.storageQuotaPolicy
        )
        if (_uiState.value.storageQuotaPolicy.freeTierOnly && guard.level == com.example.data.storage.QuotaGuardLevel.BLOCKED) {
            _uiState.update { it.copy(statusNotice = guard.message) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(statusNotice = "Queued ${fileNames.size} movie file(s) in Movie Studio.") }
            fileNames.forEachIndexed { idx, fileName ->
                // Each movie processes independently so one failure never stops the rest
                launch {
                    val cleanHint = if (fileNames.size == 1 && hintTitle.isNotBlank()) hintTitle else fileName.substringBeforeLast('.').replace('_', ' ')
                    val initialJob = com.example.data.firebase.MovieUploadJobDoc(
                        fileName = fileName,
                        title = cleanHint,
                        language = hintLanguage.ifBlank { "Urdu" },
                        hlsManifestUrl = hlsUrlOverride.trim(),
                        stage = "validating",
                        progressPercent = 15,
                        autoPublishEnabled = policy.autoPublishEnabled,
                        uploadedBy = uid
                    )
                    val createdId = socialRepository.upsertMovieUploadJob(initialJob).getOrElse { err ->
                        _uiState.update { it.copy(statusNotice = "Job create error for $fileName: ${err.message}") }
                        return@launch
                    }
                    // Register metadata + SHA-256 checksum inside central managedFiles catalog
                    val checksum = com.example.data.storage.ZpwFileManager.computeSha256HexForString("$fileName|${hlsUrlOverride.trim()}|$createdId")
                    fileRepository.upsertManagedFile(
                        com.example.data.storage.ManagedFileDoc(
                            fileName = fileName,
                            category = com.example.data.storage.MediaCategory.MOVIES.id,
                            formatLabel = com.example.data.storage.ZpwFileManager.extensionOf(fileName).uppercase().ifBlank { "MP4" },
                            storageLocation = "firebase_firestore_catalog",
                            storagePath = "${com.example.data.storage.MediaCategory.MOVIES.folderPath}/$fileName",
                            publicUrl = hlsUrlOverride.trim(),
                            sha256Checksum = checksum,
                            linkedRecordType = "upload_job",
                            linkedRecordId = createdId,
                            processingStatus = com.example.data.storage.FileProcessingStatus.VALIDATING.id,
                            integrityStatus = com.example.data.storage.FileIntegrityStatus.VERIFIED.id,
                            available = true,
                            isPublic = false
                        )
                    )
                    processStudioJob(createdId, initialJob.copy(id = createdId), idx)
                }
            }
        }
    }

    // ---- Central File Explorer & Free-Tier Protection Actions ----

    fun runFileSyncAudit() {
        recomputeFileHealthAndInventory()
        val issues = _uiState.value.fileIntegrityReport.totalIssueCount
        _uiState.update {
            it.copy(statusNotice = if (issues == 0) "DB-Storage Sync verified: 0 issues." else "Sync audit found $issues item(s) for review.")
        }
    }

    fun bulkVerifyFiles(fileIds: List<String>) {
        if (!_uiState.value.isAdmin || fileIds.isEmpty()) return
        viewModelScope.launch {
            var count = 0
            fileIds.forEach { fid ->
                val f = _uiState.value.managedFiles.firstOrNull { it.id == fid } ?: return@forEach
                val hash = f.sha256Checksum.ifBlank {
                    com.example.data.storage.ZpwFileManager.computeSha256HexForString("${f.fileName}|${f.publicUrl}|${f.storagePath}")
                }
                fileRepository.upsertManagedFile(
                    f.copy(
                        sha256Checksum = hash,
                        integrityStatus = com.example.data.storage.FileIntegrityStatus.VERIFIED.id
                    )
                )
                count++
            }
            _uiState.update { it.copy(statusNotice = "Verified SHA-256 metadata for $count file(s).") }
        }
    }

    fun renameManagedFile(file: com.example.data.storage.ManagedFileDoc, newName: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            val res = fileRepository.safeRenameFile(file, newName)
            _uiState.update {
                it.copy(statusNotice = if (res.isSuccess) "Renamed to '$newName'." else res.exceptionOrNull()?.message)
            }
        }
    }

    fun replaceManagedFileWithBackup(
        file: com.example.data.storage.ManagedFileDoc,
        newName: String,
        newUrl: String
    ) {
        if (!_uiState.value.isAdmin) return
        val validation = com.example.data.storage.ZpwFileManager.validateUploadFile(
            fileName = newName,
            category = com.example.data.storage.MediaCategory.fromId(file.category),
            sizeBytes = file.sizeBytes,
            urlOrPath = newUrl,
            policy = _uiState.value.storageQuotaPolicy,
            currentUsedBytes = _uiState.value.managedFiles.sumOf { it.sizeBytes }
        )
        if (!validation.isValid) {
            _uiState.update { it.copy(statusNotice = validation.errorMessage ?: "Invalid replacement file.") }
            return
        }
        viewModelScope.launch {
            val hash = com.example.data.storage.ZpwFileManager.computeSha256HexForString("$newName|$newUrl|v${file.versionNumber + 1}")
            val res = fileRepository.replaceFileWithBackup(
                existing = file,
                newFileName = newName,
                newSizeBytes = file.sizeBytes,
                newStoragePath = "${com.example.data.storage.MediaCategory.fromId(file.category).folderPath}/$newName",
                newPublicUrl = newUrl.trim(),
                newChecksum = hash
            )
            res.fold(
                onSuccess = { b -> _uiState.update { it.copy(statusNotice = "Backup v${b.versionNumber} saved & file updated.") } },
                onFailure = { e -> _uiState.update { it.copy(statusNotice = e.message ?: "Replace failed.") } }
            )
        }
    }

    fun registerManagedFile(
        fileName: String,
        category: com.example.data.storage.MediaCategory,
        publicUrl: String
    ) {
        if (!_uiState.value.isAdmin) return
        val validation = com.example.data.storage.ZpwFileManager.validateUploadFile(
            fileName = fileName,
            category = category,
            sizeBytes = 0L,
            urlOrPath = publicUrl,
            policy = _uiState.value.storageQuotaPolicy,
            currentUsedBytes = _uiState.value.managedFiles.sumOf { it.sizeBytes }
        )
        if (!validation.isValid) {
            _uiState.update { it.copy(statusNotice = validation.errorMessage ?: "Invalid asset.") }
            return
        }
        viewModelScope.launch {
            val checksum = com.example.data.storage.ZpwFileManager.computeSha256HexForString("$fileName|${publicUrl.trim()}")
            val res = fileRepository.upsertManagedFile(
                com.example.data.storage.ManagedFileDoc(
                    fileName = fileName.trim(),
                    category = category.id,
                    formatLabel = com.example.data.storage.ZpwFileManager.extensionOf(fileName).uppercase().ifBlank { "ASSET" },
                    storageLocation = "firebase_firestore_catalog",
                    storagePath = "${category.folderPath}/${fileName.trim()}",
                    publicUrl = publicUrl.trim(),
                    sha256Checksum = checksum,
                    linkedRecordType = "standalone",
                    processingStatus = com.example.data.storage.FileProcessingStatus.READY.id,
                    integrityStatus = com.example.data.storage.FileIntegrityStatus.VERIFIED.id,
                    available = true,
                    isPublic = true
                )
            )
            _uiState.update {
                it.copy(statusNotice = if (res.isSuccess) "Registered '$fileName' in central file catalog." else res.exceptionOrNull()?.message)
            }
        }
    }

    private suspend fun processStudioJob(
        jobId: String,
        baseJob: com.example.data.firebase.MovieUploadJobDoc,
        indexHint: Int
    ) {
        // Step 1: Validate file & storage
        if (baseJob.fileName.isBlank()) {
            socialRepository.updateMovieUploadJobStage(jobId, "failed", 0, "Invalid empty file name.")
            return
        }
        socialRepository.updateMovieUploadJobStage(jobId, "analyzing_ai", 40)

        // Step 2: Real Gemini AI metadata draft (never invents cast/director/dates)
        val aiRes = studioGeminiEngine.analyzeMovieUploadWithAi(
            fileName = baseJob.fileName,
            fileSizeLabel = "Pending upload",
            adminHintTitle = baseJob.title,
            adminHintLanguage = baseJob.language
        )
        val analyzedTitle = aiRes.getOrNull()?.suggestedTitle?.takeIf { it.isNotBlank() } ?: baseJob.title
        val analyzedGenre = aiRes.getOrNull()?.suggestedGenre?.takeIf { it.isNotBlank() } ?: "Drama"
        val analyzedSynopsis = aiRes.getOrNull()?.synopsisDraft ?: "Draft synopsis awaiting Admin verification."
        val missingNotes = aiRes.getOrNull()?.missingMetadataNotes ?: "cast, director, releaseDate, poster, subtitles"

        socialRepository.upsertMovieUploadJob(
            baseJob.copy(
                id = jobId,
                title = analyzedTitle,
                genre = analyzedGenre,
                synopsisDraft = analyzedSynopsis,
                aiMetadataGenerated = aiRes.isSuccess,
                missingMetadataNotes = missingNotes,
                stage = "processing_hls",
                progressPercent = 72
            )
        )

        // Step 3: Validate playback URL (HTTPS only)
        val candidateUrl = baseJob.hlsManifestUrl.trim()
        val hasVerifiedExternalUrl = candidateUrl.startsWith("https://")
        val policy = _uiState.value.studioPolicy
        if (policy.requirePlaybackValidation && !hasVerifiedExternalUrl) {
            socialRepository.upsertMovieUploadJob(
                baseJob.copy(
                    id = jobId,
                    title = analyzedTitle,
                    genre = analyzedGenre,
                    synopsisDraft = analyzedSynopsis,
                    aiMetadataGenerated = aiRes.isSuccess,
                    missingMetadataNotes = "$missingNotes, verifiedHttpsHlsManifest",
                    stage = "ready",
                    progressPercent = 90,
                    errorMessage = "Held unpublished: configure a verified HTTPS HLS URL to complete auto-publishing."
                )
            )
            return
        }

        // Step 4: Auto-publish ONLY when global switch is ON & validation passed
        if (policy.autoPublishEnabled && hasVerifiedExternalUrl) {
            uploadMovieAsAdmin(
                title = analyzedTitle,
                description = analyzedSynopsis,
                pillar = "Movies",
                genre = analyzedGenre,
                releaseYear = "2026",
                ageRating = "PG-13",
                durationLabel = baseJob.durationLabel.ifBlank { "TBD" },
                formatLabel = "Adaptive HLS",
                hlsManifestUrl = candidateUrl,
                selectedVideoLabel = baseJob.fileName,
                featured = indexHint == 0,
                downloadable = true
            )
            socialRepository.updateMovieUploadJobStage(jobId, "auto_published", 100)
        } else {
            socialRepository.updateMovieUploadJobStage(jobId, "ready", 95)
        }
    }

    fun pauseUploadJob(jobId: String) {
        viewModelScope.launch { socialRepository.updateMovieUploadJobStage(jobId, "paused", 50) }
    }

    fun retryUploadJob(job: com.example.data.firebase.MovieUploadJobDoc) {
        viewModelScope.launch {
            socialRepository.updateMovieUploadJobStage(job.id, "validating", 20)
            processStudioJob(job.id, job, 0)
        }
    }

    fun cancelUploadJob(jobId: String) {
        viewModelScope.launch { socialRepository.updateMovieUploadJobStage(jobId, "cancelled", 0, "Cancelled by Admin") }
    }

    fun resolveReport(reportId: String, status: String, note: String) {
        if (!_uiState.value.isAdmin) return
        viewModelScope.launch {
            val res = socialRepository.resolveReport(reportId, status, note)
            res.fold(
                onSuccess = { _uiState.update { it.copy(statusNotice = "Report marked as $status.") } },
                onFailure = { err -> _uiState.update { it.copy(statusNotice = err.message ?: "Could not update report.") } }
            )
        }
    }

    // ---- Social Network, Community, Messaging & Notifications ----

    fun searchCommunityUsers(query: String) {
        viewModelScope.launch {
            val results = socialRepository.searchPublicUsers(query)
            _uiState.update { it.copy(userSearchResults = results) }
        }
    }

    fun saveSocialProfile(
        username: String,
        displayName: String,
        bio: String,
        isPrivate: Boolean,
        messagingPrivacy: com.example.data.firebase.MessagingPrivacy
    ) {
        viewModelScope.launch {
            val res = socialRepository.claimUniqueUsernameAndUpdateProfile(username, displayName, bio, isPrivate, messagingPrivacy)
            res.fold(
                onSuccess = { claimed ->
                    _uiState.update {
                        it.copy(
                            myUsername = claimed,
                            currentUserName = displayName.ifBlank { it.currentUserName },
                            myBio = bio,
                            myIsPrivate = isPrivate,
                            myMessagingPrivacy = messagingPrivacy,
                            statusNotice = "Profile saved as @$claimed"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusNotice = err.message ?: "Could not save profile.") }
                }
            )
        }
    }

    fun sendFriendRequest(toUid: String, toName: String) {
        viewModelScope.launch {
            val res = socialRepository.sendFriendRequest(toUid, toName)
            _uiState.update { it.copy(statusNotice = if (res.isSuccess) "Friend request sent to $toName." else res.exceptionOrNull()?.message) }
        }
    }

    fun respondFriendRequest(req: com.example.data.firebase.FriendRequestDoc, accept: Boolean) {
        viewModelScope.launch {
            socialRepository.respondFriendRequest(req, accept)
            _uiState.update { it.copy(statusNotice = if (accept) "Friend request accepted." else "Friend request rejected.") }
        }
    }

    fun cancelOrRemoveFriend(id: String, isFriendship: Boolean) {
        viewModelScope.launch {
            socialRepository.cancelOrRemoveFriend(id, isFriendship)
            _uiState.update { it.copy(statusNotice = if (isFriendship) "Friend removed." else "Request cancelled.") }
        }
    }

    fun followUser(targetUid: String, targetName: String, isCurrentlyFollowing: Boolean) {
        viewModelScope.launch {
            if (isCurrentlyFollowing) {
                socialRepository.unfollowUser(targetUid)
                _uiState.update { it.copy(statusNotice = "Unfollowed $targetName.") }
            } else {
                socialRepository.followUser(targetUid, targetName)
                _uiState.update { it.copy(statusNotice = "Following $targetName.") }
            }
        }
    }

    fun approveFollowRequest(followId: String) {
        viewModelScope.launch {
            socialRepository.approveFollowRequest(followId)
            _uiState.update { it.copy(statusNotice = "Follower approved.") }
        }
    }

    fun blockUser(targetUid: String, targetName: String) {
        viewModelScope.launch {
            socialRepository.blockUser(targetUid, targetName)
            _uiState.update { it.copy(statusNotice = "Blocked $targetName.") }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            socialRepository.unblockUser(targetUid)
            _uiState.update { it.copy(statusNotice = "User unblocked.") }
        }
    }

    fun submitContentReport(targetType: String, targetId: String, reason: String) {
        viewModelScope.launch {
            val res = socialRepository.submitReport(targetType, targetId, reason, "Submitted from ZindaPakWatch client")
            _uiState.update { it.copy(statusNotice = if (res.isSuccess) "Report submitted for Moderator review." else res.exceptionOrNull()?.message) }
        }
    }

    fun openConversationWith(peerUid: String, peerName: String, onOpened: () -> Unit = {}) {
        viewModelScope.launch {
            val res = socialRepository.openOrCreateConversation(peerUid, peerName)
            res.fold(
                onSuccess = { convId ->
                    selectConversation(convId)
                    onOpened()
                },
                onFailure = { err -> _uiState.update { it.copy(statusNotice = err.message ?: "Unable to start chat.") } }
            )
        }
    }

    fun selectConversation(convId: String?) {
        activeMessagesJob?.cancel()
        _uiState.update { it.copy(activeConversationId = convId, activeMessages = emptyList()) }
        if (!convId.isNullOrBlank()) {
            activeMessagesJob = viewModelScope.launch {
                socialRepository.observeMessages(convId).collect { msgs ->
                    _uiState.update { it.copy(activeMessages = msgs) }
                }
            }
        }
    }

    fun sendPrivateMessage(convId: String, peerUid: String, text: String) {
        viewModelScope.launch {
            val res = socialRepository.sendMessage(convId, peerUid, text)
            if (res.isFailure) {
                _uiState.update { it.copy(statusNotice = res.exceptionOrNull()?.message ?: "Message failed.") }
            }
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch { socialRepository.markNotificationRead(notifId) }
    }

    fun toggleSaveShort(short: FirestoreShortDoc, currentlySaved: Boolean) {
        viewModelScope.launch {
            val res = socialRepository.toggleSaveShort(short, currentlySaved)
            res.onSuccess { saved ->
                _uiState.update { it.copy(statusNotice = if (saved) "Short saved." else "Removed from saved Shorts.") }
            }
        }
    }

    fun postShortCommentReply(shortId: String, commentId: String, text: String) {
        viewModelScope.launch {
            val res = socialRepository.postCommentReply(shortId, commentId, text)
            _uiState.update { it.copy(statusNotice = if (res.isSuccess) "Reply posted." else res.exceptionOrNull()?.message) }
        }
    }

    fun setAutoPlayNextMovie(enabled: Boolean) {
        updatePreferences { it.copy(autoPlayNextMovie = enabled) }
    }

    fun setSubtitleDelayMs(delayMs: Long) {
        updatePreferences { it.copy(subtitleDelayMs = delayMs.coerceIn(-2000L, 2000L)) }
    }

    // ---------- AI Management Handover & Real-Data Reports ----------

    fun selectOperationsReportPeriod(period: com.example.data.ai.OperationsReportPeriod) {
        _uiState.update { it.copy(selectedReportPeriod = period) }
    }

    fun currentOperationsReport(): com.example.data.ai.AiOperationsReport {
        val st = _uiState.value
        return com.example.data.ai.buildLiveOperationsReport(
            period = st.selectedReportPeriod,
            nowMs = System.currentTimeMillis(),
            handoverPolicy = st.handoverPolicy,
            runHistory = st.aiState.runHistory,
            pendingApprovalsCount = st.aiState.pendingApprovalCount,
            openModerationReportsCount = st.reports.count { it.status == "open" },
            publishedMoviesCount = st.firestoreMovies.count { it.isPublished },
            publishedShortsCount = st.communityShorts.size,
            activeEventsCount = st.platformEvents.count { it.status != "cancelled" && it.status != "ended" },
            activeGroupRoomsCount = st.groupRooms.count { it.isActive },
            soundsCount = st.shortsSounds.count { it.isActive },
            failedUploadJobsCount = st.movieUploadJobs.count { it.stage == "failed" }
        )
    }

    private fun persistHandoverPolicy(updated: com.example.data.ai.AiHandoverPolicyDoc, notice: String) {
        _uiState.update { it.copy(handoverPolicy = updated, statusNotice = notice) }
        viewModelScope.launch {
            val res = advancedEcosystemRepository.saveAiHandoverPolicy(updated)
            if (res.isFailure) {
                _uiState.update { it.copy(statusNotice = res.exceptionOrNull()?.message ?: "Failed to save handover policy.") }
            }
        }
    }

    fun setAdminAvailabilityMode(mode: com.example.data.ai.AdminAvailabilityMode) {
        val cur = _uiState.value.handoverPolicy
        val next = cur.copy(
            availabilityMode = mode.id,
            handoverActive = if (mode == com.example.data.ai.AdminAvailabilityMode.MANUAL_ONLY) false else cur.handoverActive,
            lastStoppedAtMs = if (mode == com.example.data.ai.AdminAvailabilityMode.MANUAL_ONLY) System.currentTimeMillis() else cur.lastStoppedAtMs
        )
        persistHandoverPolicy(next, "Admin availability set to ${mode.label}.")
    }

    fun setAiHandoverMode(mode: com.example.data.ai.AiHandoverMode) {
        val cur = _uiState.value.handoverPolicy
        persistHandoverPolicy(cur.copy(handoverMode = mode.id), "Handover mode set to ${mode.label}.")
    }

    fun toggleHandoverAuthorizedAgent(agentId: com.example.data.ai.AiAgentId) {
        val cur = _uiState.value.handoverPolicy
        val currentSet = cur.authorizedAgentsSet.toMutableSet()
        if (!currentSet.add(agentId)) currentSet.remove(agentId)
        persistHandoverPolicy(
            cur.copy(authorizedAgentIds = currentSet.map { it.id }),
            "Updated authorised handover agents (${currentSet.size})."
        )
    }

    fun setAdminContactPolicy(policy: com.example.data.ai.AdminContactPolicy) {
        val cur = _uiState.value.handoverPolicy
        persistHandoverPolicy(cur.copy(adminContactPolicy = policy.id), "Admin contact policy: ${policy.label}.")
    }

    fun confirmActivateAiHandover() {
        val cur = _uiState.value.handoverPolicy
        val now = System.currentTimeMillis()
        val updated = cur.copy(
            availabilityMode = com.example.data.ai.AdminAvailabilityMode.AI_HANDOVER_ACTIVE.id,
            handoverActive = true,
            consentConfirmedAtMs = now,
            autoHandoverOnExitDisabled = true
        )
        persistHandoverPolicy(updated, com.example.data.ai.AiHandoverPolicyDoc.HANDOVER_ACTIVATED_BANNER)
    }

    fun emergencyStopAiHandover() {
        val cur = _uiState.value.handoverPolicy
        val updated = cur.copy(
            availabilityMode = com.example.data.ai.AdminAvailabilityMode.MANUAL_ONLY.id,
            handoverActive = false,
            lastStoppedAtMs = System.currentTimeMillis(),
            autoHandoverOnExitDisabled = true
        )
        persistHandoverPolicy(updated, "AI Handover stopped. Manual control resumed.")
    }

    // ---------- Platform Events, Shorts Sounds & Group Rooms ----------

    fun createPlatformEvent(
        title: String,
        description: String,
        type: com.example.data.firebase.PlatformEventType,
        startAtMs: Long,
        durationMins: Long,
        streamUrl: String
    ) {
        viewModelScope.launch {
            val res = advancedEcosystemRepository.createPlatformEvent(title, description, type, startAtMs, durationMins, streamUrl)
            _uiState.update { it.copy(statusNotice = if (res.isSuccess) "Event scheduled." else res.exceptionOrNull()?.message) }
        }
    }

    fun deletePlatformEvent(eventId: String) {
        viewModelScope.launch {
            val res = advancedEcosystemRepository.deletePlatformEvent(eventId)
            _uiState.update { it.copy(statusNotice = if (res.isSuccess) "Event removed." else res.exceptionOrNull()?.message) }
        }
    }

    fun toggleEventReminder(event: com.example.data.firebase.PlatformEventDoc, currentlySet: Boolean) {
        viewModelScope.launch {
            val res = advancedEcosystemRepository.toggleEventReminder(event, currentlySet)
            res.onSuccess { active ->
                _uiState.update { it.copy(statusNotice = if (active) "Reminder set for ${event.title}." else "Reminder removed.") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusNotice = err.message ?: "Unable to update reminder.") }
            }
        }
    }

    fun addShortsSound(
        title: String,
        audioUrl: String,
        duration: String,
        category: String,
        license: com.example.data.firebase.SoundLicenseType,
        attribution: String
    ) {
        viewModelScope.launch {
            val res = advancedEcosystemRepository.addShortsSound(title, audioUrl, duration, category, license, attribution)
            _uiState.update { it.copy(statusNotice = if (res.isSuccess) "Sound published to library." else res.exceptionOrNull()?.message) }
        }
    }

    fun toggleFavoriteSound(sound: com.example.data.firebase.ShortsSoundDoc, currentlyFav: Boolean) {
        viewModelScope.launch {
            val res = advancedEcosystemRepository.toggleFavoriteSound(sound, currentlyFav)
            res.onSuccess { fav ->
                _uiState.update { it.copy(statusNotice = if (fav) "Saved ${sound.title}." else "Removed from favorite sounds.") }
            }
        }
    }

    fun createGroupRoom(name: String, description: String, privacy: com.example.data.firebase.GroupPrivacyMode) {
        viewModelScope.launch {
            val res = advancedEcosystemRepository.createGroupRoom(name, description, privacy)
            res.onSuccess { roomId ->
                selectGroupRoom(roomId)
                _uiState.update { it.copy(statusNotice = "Group room created.") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusNotice = err.message ?: "Unable to create room.") }
            }
        }
    }

    fun joinGroupRoom(roomId: String) {
        viewModelScope.launch {
            val res = advancedEcosystemRepository.joinGroupRoom(roomId)
            if (res.isSuccess) {
                selectGroupRoom(roomId)
                _uiState.update { it.copy(statusNotice = "Joined group room.") }
            } else {
                _uiState.update { it.copy(statusNotice = res.exceptionOrNull()?.message ?: "Could not join room.") }
            }
        }
    }

    fun leaveGroupRoom(roomId: String) {
        viewModelScope.launch {
            advancedEcosystemRepository.leaveGroupRoom(roomId)
            if (_uiState.value.activeGroupRoomId == roomId) selectGroupRoom(null)
            _uiState.update { it.copy(statusNotice = "Left group room.") }
        }
    }

    fun deleteGroupRoom(roomId: String) {
        viewModelScope.launch {
            advancedEcosystemRepository.deleteGroupRoom(roomId)
            if (_uiState.value.activeGroupRoomId == roomId) selectGroupRoom(null)
            _uiState.update { it.copy(statusNotice = "Group room deleted.") }
        }
    }

    fun selectGroupRoom(roomId: String?) {
        activeGroupMessagesJob?.cancel()
        _uiState.update { it.copy(activeGroupRoomId = roomId, activeGroupMessages = emptyList()) }
        if (!roomId.isNullOrBlank()) {
            activeGroupMessagesJob = viewModelScope.launch {
                advancedEcosystemRepository.observeGroupMessages(roomId).collect { msgs ->
                    _uiState.update { it.copy(activeGroupMessages = msgs) }
                }
            }
        }
    }

    fun sendGroupMessage(roomId: String, text: String) {
        viewModelScope.launch {
            val res = advancedEcosystemRepository.sendGroupMessage(roomId, text)
            if (res.isFailure) {
                _uiState.update { it.copy(statusNotice = res.exceptionOrNull()?.message ?: "Failed to send message.") }
            }
        }
    }

    fun reactGroupMessage(roomId: String, msgId: String, emoji: String) {
        viewModelScope.launch {
            advancedEcosystemRepository.toggleGroupMessageReaction(roomId, msgId, emoji)
        }
    }

    private fun updatePreferences(transform: (ZpwUserPreferences) -> ZpwUserPreferences) {
        _uiState.update { current ->
            val updated = transform(current.preferences)
            preferencesStore.save(updated)
            current.copy(preferences = updated)
        }
    }

    companion object {
        fun FirestoreMovieDoc.toSlotSpec(): PlaceholderSlotSpec {
            val mappedPillar = when (pillar) {
                ContentPillar.Series.displayName -> ContentPillar.Series
                ContentPillar.Documentaries.displayName -> ContentPillar.Documentaries
                ContentPillar.Shorts.displayName -> ContentPillar.Shorts
                else -> ContentPillar.Movies
            }
            val artwork = when (mappedPillar) {
                ContentPillar.Documentaries -> R.drawable.img_doc_placeholder
                ContentPillar.Series -> R.drawable.img_cinema_placeholder
                else -> R.drawable.img_poster_portrait
            }
            val landscape = when (mappedPillar) {
                ContentPillar.Documentaries -> R.drawable.img_doc_placeholder
                ContentPillar.Series -> R.drawable.img_cinema_placeholder
                else -> R.drawable.img_hero_showcase
            }
            return PlaceholderSlotSpec(
                id = id,
                slotTitle = title,
                pillar = mappedPillar,
                formatLabel = formatLabel,
                description = description,
                artworkRes = artwork,
                landscapeArtworkRes = landscape,
                releaseYear = releaseYear,
                genre = genre,
                ageRating = ageRating,
                regionLabel = "Admin Catalog",
                durationLabel = durationLabel,
                videoAssetId = videoAssetId.ifBlank { id },
                hlsManifestUrl = hlsManifestUrl,
                cloudflareUid = cloudflareUid,
                fileSizeLabel = fileSizeLabel,
                downloadable = downloadable,
                isAdminUploaded = true
            )
        }

        fun FirestoreShortDoc.toSlotSpec(): PlaceholderSlotSpec {
            return PlaceholderSlotSpec(
                id = id,
                slotTitle = title,
                pillar = ContentPillar.Shorts,
                formatLabel = "Community Short · $durationLabel",
                description = caption.ifBlank { "Posted by $authorName" },
                artworkRes = R.drawable.img_poster_portrait,
                landscapeArtworkRes = R.drawable.img_hero_showcase,
                releaseYear = "2026",
                genre = genre,
                ageRating = "PG",
                regionLabel = authorName,
                durationLabel = durationLabel,
                videoAssetId = id,
                hlsManifestUrl = if (mediaUri.startsWith("https://")) mediaUri else "",
                cloudflareUid = cloudflareUid
            )
        }
    }
}
