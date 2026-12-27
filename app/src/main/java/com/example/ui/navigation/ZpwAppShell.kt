package com.example.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.runtime.key
import com.example.R
import com.example.player.ZpwTvCastManager
import com.example.ui.components.LiquidGlassBottomNav
import com.example.ui.components.ZpwCreateHubSheet
import com.example.ui.components.ZpwLogoLockup
import com.example.ui.components.ZpwStartupLoadingOverlay
import com.example.ui.player.ZpwHlsPlayerScreen
import com.example.ui.feedback.ZpwHapticType
import com.example.ui.feedback.ZpwHaptics
import com.example.ui.feedback.ZpwSoundEffect
import com.example.ui.feedback.ZpwSoundEngine
import com.example.data.firebase.AdminRole
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.AiControlCentreScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.admin.AdminDashboardCallbacks
import com.example.ui.screens.admin.AdminDashboardData
import com.example.ui.screens.admin.AdminDashboardScreen
import com.example.ui.screens.social.CommunityScreen
import com.example.ui.screens.social.MessagingScreen
import com.example.ui.screens.social.NotificationsScreen
import com.example.ui.screens.DetailsScreen
import com.example.ui.screens.DocumentariesScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.PerformanceDashboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeriesScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.state.ZpwMainViewModel
import com.example.ui.theme.LocalZpwMotion
import com.example.ui.theme.ProvideZpwMotion
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.windowClassForWidth
import kotlinx.coroutines.delay

@Composable
fun ZpwAppShell(
    viewModel: ZpwMainViewModel = viewModel(),
    pendingDeepLink: String? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val performanceTelemetry by viewModel.performanceTelemetry.collectAsStateWithLifecycle()

    val activeLangPack = remember(uiState.preferences.languageCode) {
        com.example.ui.i18n.ZpwLanguageCatalog.findByCode(uiState.preferences.languageCode)
    }
    val activeLayoutDirection = if (activeLangPack.isRtl) {
        androidx.compose.ui.unit.LayoutDirection.Rtl
    } else {
        androidx.compose.ui.unit.LayoutDirection.Ltr
    }

    com.example.ui.theme.ZindapakwatchTheme(themeMode = uiState.preferences.themeMode) {
    ProvideZpwMotion(
        animationsEnabled = uiState.preferences.animationsEnabled,
        reducedMotion = uiState.preferences.reducedMotion,
        animationLevel = com.example.ui.theme.ZpwAnimationLevel.fromId(uiState.preferences.animationLevel),
        batterySaverEffects = uiState.preferences.batterySaverEffects,
        decorativeVfxEnabled = uiState.preferences.decorativeVfxEnabled
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            com.example.ui.i18n.LocalZpwLanguagePack provides activeLangPack,
            androidx.compose.ui.platform.LocalLayoutDirection provides activeLayoutDirection
        ) {
        val colors = ZpwTheme.colors
        val motion = LocalZpwMotion.current
        val context = LocalContext.current
        val view = LocalView.current

        val soundEngine = remember(context) { ZpwSoundEngine(context) }
        val haptics = remember { ZpwHaptics() }
        val tvCastManager = remember(context) { ZpwTvCastManager(context) }
        var showCreateHub by remember { mutableStateOf(false) }

        LaunchedEffect(uiState.preferences) {
            val prefs = uiState.preferences
            soundEngine.preferences = com.example.ui.feedback.ZpwSoundPreferencesConfig(
                masterEnabled = prefs.soundEnabled,
                muteAll = prefs.muteAllSfx,
                masterVolume = prefs.soundVolume,
                effectsVolume = prefs.effectsVolume,
                startupSoundEnabled = prefs.startupSoundEnabled,
                uiSfxEnabled = prefs.uiSfxEnabled,
                shortsSfxEnabled = prefs.shortsSfxEnabled,
                liveSfxEnabled = prefs.liveSfxEnabled,
                notificationSfxEnabled = prefs.notificationSfxEnabled
            )
            if (!prefs.soundEnabled || prefs.muteAllSfx) {
                soundEngine.stopAll()
            }
            haptics.enabled = prefs.hapticsEnabled
        }

        DisposableEffect(soundEngine) {
            onDispose {
                soundEngine.release()
            }
        }

        var showStartupLoading by remember { mutableStateOf(!uiState.preferences.skipStartupIntro) }
        var replayIntroKey by remember { mutableStateOf(0) }
        LaunchedEffect(Unit) {
            androidx.compose.runtime.withFrameNanos { }
            val prefs = uiState.preferences
            soundEngine.preferences = com.example.ui.feedback.ZpwSoundPreferencesConfig(
                masterEnabled = prefs.soundEnabled,
                muteAll = prefs.muteAllSfx,
                masterVolume = prefs.soundVolume,
                effectsVolume = prefs.effectsVolume,
                startupSoundEnabled = prefs.startupSoundEnabled,
                uiSfxEnabled = prefs.uiSfxEnabled,
                shortsSfxEnabled = prefs.shortsSfxEnabled,
                liveSfxEnabled = prefs.liveSfxEnabled,
                notificationSfxEnabled = prefs.notificationSfxEnabled
            )
            if (!prefs.skipStartupIntro && prefs.startupSoundEnabled && !prefs.muteAllSfx && prefs.soundEnabled) {
                soundEngine.play(ZpwSoundEffect.Startup)
            }
            viewModel.attemptStartupAutoSignIn(context)
            if (showStartupLoading) {
                delay(if (motion.isMotionActive) 1150L else 180L)
                showStartupLoading = false
            }
            viewModel.refreshLocalStorageStats()
            viewModel.probeServerCluster(showNotice = false)
            viewModel.verifyBackendConnectivity(showNotice = false)
        }
        LaunchedEffect(replayIntroKey) {
            if (replayIntroKey > 0) {
                showStartupLoading = true
                if (uiState.preferences.startupSoundEnabled && !uiState.preferences.muteAllSfx && uiState.preferences.soundEnabled) {
                    soundEngine.play(ZpwSoundEffect.Startup)
                }
                delay(if (motion.isMotionActive) 1350L else 350L)
                showStartupLoading = false
            }
        }

        val snackbarHostState = remember { SnackbarHostState() }
        val watchlistUnavailableMsg = stringResource(R.string.msg_watchlist_unavailable)
        val pendingFeatureMsg = stringResource(R.string.msg_feature_pending)

        LaunchedEffect(uiState.statusNotice) {
            val message = uiState.statusNotice
            if (message != null) {
                val lower = message.lowercase()
                when {
                    lower.contains("failed") || lower.contains("invalid") || lower.contains("error") || lower.contains("fill in") -> {
                        soundEngine.play(ZpwSoundEffect.ErrorShake)
                        haptics.perform(view, ZpwHapticType.Reject)
                    }
                    lower.contains("warning") || lower.contains("offline") || lower.contains("interrupted") || lower.contains("required") -> {
                        soundEngine.play(ZpwSoundEffect.WarningTone)
                        haptics.perform(view, ZpwHapticType.Reject)
                    }
                    lower.contains("notification") || lower.contains("alert") -> {
                        soundEngine.play(ZpwSoundEffect.NotificationChime)
                    }
                }
                snackbarHostState.showSnackbar(
                    message = message,
                    duration = SnackbarDuration.Short
                )
                viewModel.dismissNotice()
            }
        }

        val triggerNavFeedback = {
            soundEngine.play(ZpwSoundEffect.NavSelect)
            haptics.perform(view, ZpwHapticType.NavChange)
        }
        val triggerTapFeedback = {
            soundEngine.play(ZpwSoundEffect.ButtonPress)
            haptics.perform(view, ZpwHapticType.ButtonTap)
        }
        val triggerFilterFeedback = {
            soundEngine.play(ZpwSoundEffect.ChipFilter)
            haptics.perform(view, ZpwHapticType.ButtonTap)
        }
        val triggerSwipeFeedback = {
            soundEngine.play(ZpwSoundEffect.SwipeWhoosh)
            haptics.perform(view, ZpwHapticType.NavChange)
        }
        val triggerCardSelectFeedback = {
            soundEngine.play(ZpwSoundEffect.CardSelect)
            haptics.perform(view, ZpwHapticType.ButtonTap)
        }
        val triggerToggleFeedback: (Boolean) -> Unit = { enabled ->
            soundEngine.play(if (enabled) ZpwSoundEffect.ToggleOn else ZpwSoundEffect.ToggleOff)
            haptics.perform(view, ZpwHapticType.ButtonTap)
        }
        val triggerSuccessNotice: (String) -> Unit = { message ->
            soundEngine.play(ZpwSoundEffect.Success)
            haptics.perform(view, ZpwHapticType.Success)
            viewModel.showPlaceholderNotice(message)
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.primaryBackground)
        ) {
            val windowClass = windowClassForWidth(maxWidth)

            if (!uiState.isSignedIn) {
                // Immediate Login Gate as soon as app opens (Google OAuth, Apple Sign-In & Single Locked Admin)
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = colors.primaryBackground,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = colors.elevatedSurface,
                                contentColor = colors.primaryText
                            )
                        }
                    }
                ) { innerPadding ->
                    AuthScreen(
                        windowClass = windowClass,
                        isBusy = uiState.isAuthBusy,
                        isSignedIn = false,
                        isAdmin = false,
                        currentUserEmail = "",
                        adminPolicy = uiState.adminPolicy,
                        canNavigateBack = false,
                        onBackClick = {},
                        onGoogleSignIn = { asAdmin ->
                            triggerTapFeedback()
                            viewModel.signInWithGoogle(context, asAdminAttempt = asAdmin)
                        },
                        onAppleSignIn = {
                            triggerTapFeedback()
                            viewModel.signInWithApple(context)
                        },
                        onClaimAdminSeat = {},
                        onOpenAdminConsole = {},
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            } else {
                key(uiState.currentUserUid) {
                    val navController = rememberNavController()
                    val backStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = backStackEntry?.destination?.route
                    val currentDestination = ZpwDestination.fromRoute(currentRoute)
                    val isDetailsRoute = currentRoute == ZpwDestination.ROUTE_DETAILS
                    val isAuthRoute = currentRoute == ZpwDestination.ROUTE_AUTH
                    val isAdminRoute = currentRoute == ZpwDestination.ROUTE_ADMIN
                    val isAiControlRoute = currentRoute == ZpwDestination.ROUTE_AI_CONTROL
                    val isPerformanceRoute = currentRoute == ZpwDestination.ROUTE_PERFORMANCE
                    val isFullOverlayRoute = isDetailsRoute || isAuthRoute || isAdminRoute || isAiControlRoute || isPerformanceRoute
                    val isHomeRoute = currentRoute == ZpwDestination.Home.route || currentRoute == null
                    val showFloatingBottomBar =
                        windowClass == ZpwWindowClass.Compact &&
                            !isFullOverlayRoute &&
                            uiState.activePlayerSlot == null

                    val navigateTo: (ZpwDestination) -> Unit = { destination ->
                        triggerNavFeedback()
                        navController.navigateToDestination(destination)
                    }

                    val openDetails: (PlaceholderSlotSpec) -> Unit = { slot ->
                        triggerCardSelectFeedback()
                        viewModel.recordMovieViewed(slot)
                        navController.navigate(ZpwDestination.detailsRoute(slot.id)) {
                            launchSingleTop = true
                        }
                    }

                    LaunchedEffect(pendingDeepLink) {
                        val raw = pendingDeepLink ?: return@LaunchedEffect
                        val uri = runCatching { android.net.Uri.parse(raw) }.getOrNull()
                        if (uri != null && uri.scheme.equals("zindapakwatch", ignoreCase = true)) {
                            val host = uri.host?.lowercase().orEmpty()
                            val firstSeg = uri.pathSegments.firstOrNull().orEmpty()
                            when (host) {
                                "shorts" -> navigateTo(ZpwDestination.Shorts)
                                "downloads", "mylist", "my_list" -> navigateTo(ZpwDestination.MyList)
                                "events", "live", "rooms", "sounds", "trends" -> {
                                    navController.navigate(ZpwDestination.ROUTE_ECOSYSTEM_HUB) {
                                        launchSingleTop = true
                                    }
                                }
                                "profile" -> navigateTo(ZpwDestination.Profile)
                                "search" -> navigateTo(ZpwDestination.Search)
                                "movie", "details" -> {
                                    if (firstSeg.isNotBlank()) {
                                        openDetails(viewModel.findSlotById(firstSeg))
                                    } else {
                                        navigateTo(ZpwDestination.Movies)
                                    }
                                }
                                else -> navigateTo(ZpwDestination.Home)
                            }
                        }
                        onDeepLinkConsumed()
                    }

                    val openPlayerPreview: (PlaceholderSlotSpec) -> Unit = { slot ->
                        soundEngine.play(ZpwSoundEffect.PlayStart)
                        haptics.perform(view, ZpwHapticType.Impact)
                        viewModel.recordMovieViewed(slot)
                        viewModel.openPlayerPreview(slot)
                    }

                    val closePlayerPreview = {
                        soundEngine.play(ZpwSoundEffect.MenuClose)
                        haptics.perform(view, ZpwHapticType.ButtonTap)
                        viewModel.closePlayerPreview()
                    }

                    val openAdminConsole = {
                        if (uiState.isAdmin) {
                            triggerNavFeedback()
                            navController.navigate(ZpwDestination.ROUTE_ADMIN) {
                                launchSingleTop = true
                            }
                        } else {
                            viewModel.showPlaceholderNotice("Admin Console is restricted to the authorized Admin account.")
                        }
                    }

                    val openAiControlCentre = {
                        if (uiState.isAdmin) {
                            triggerNavFeedback()
                            navController.navigate(ZpwDestination.ROUTE_AI_CONTROL) {
                                launchSingleTop = true
                            }
                        } else {
                            viewModel.showPlaceholderNotice("AI Control Centre is restricted to registered Admins.")
                        }
                    }

                    val openPerformanceDashboard = {
                        triggerNavFeedback()
                        navController.navigate(ZpwDestination.ROUTE_PERFORMANCE) {
                            launchSingleTop = true
                        }
                    }

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = colors.primaryBackground,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        topBar = {
                            if (!isFullOverlayRoute && !isHomeRoute) {
                                ZpwTopHeaderBar(
                                    windowClass = windowClass,
                                    currentDestination = currentDestination,
                                    isTranslucentOverlay = false,
                                    activeProfileName = uiState.activeViewingProfile?.profileName,
                                    onNavigate = navigateTo,
                                    onCreateClick = {
                                        triggerTapFeedback()
                                        showCreateHub = true
                                    }
                                )
                            }
                        },
                        floatingActionButton = {
                            if (!isFullOverlayRoute && uiState.activePlayerSlot == null) {
                                FloatingActionButton(
                                    onClick = {
                                        triggerTapFeedback()
                                        showCreateHub = true
                                    },
                                    shape = CircleShape,
                                    containerColor = colors.emerald,
                                    contentColor = Color.White,
                                    elevation = FloatingActionButtonDefaults.elevation(
                                        defaultElevation = 8.dp,
                                        pressedElevation = 12.dp
                                    ),
                                    modifier = Modifier
                                        .then(
                                            if (showFloatingBottomBar) {
                                                Modifier.padding(bottom = 86.dp)
                                            } else {
                                                Modifier.navigationBarsPadding()
                                            }
                                        )
                                        .size(56.dp)
                                        .testTag("feed_fab_create_plus")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Quick post Short, Movie, or Documentary",
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        },
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier.padding(
                                    bottom = if (showFloatingBottomBar) 88.dp else 8.dp
                                )
                            ) { data ->
                                Snackbar(
                                    snackbarData = data,
                                    containerColor = colors.elevatedSurface,
                                    contentColor = colors.primaryText,
                                    actionColor = colors.primaryText
                                )
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (windowClass == ZpwWindowClass.Medium && !isFullOverlayRoute) {
                                ZpwMediumNavRail(
                                    currentDestination = currentDestination,
                                    onNavigate = navigateTo,
                                    onCreateClick = {
                                        triggerTapFeedback()
                                        showCreateHub = true
                                    }
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                NavHost(
                                    navController = navController,
                                    startDestination = ZpwDestination.Home.route,
                                    enterTransition = {
                                        if (motion.isMotionActive) {
                                            fadeIn(animationSpec = motion.fadeTween(220)) +
                                                slideInVertically(animationSpec = motion.intOffsetTransition()) { it / 28 } +
                                                scaleIn(initialScale = 0.985f, animationSpec = motion.floatSpring())
                                        } else {
                                            EnterTransition.None
                                        }
                                    },
                                    exitTransition = {
                                        if (motion.isMotionActive) {
                                            fadeOut(animationSpec = motion.fadeTween(150)) +
                                                scaleOut(targetScale = 0.99f, animationSpec = motion.floatSpring())
                                        } else {
                                            ExitTransition.None
                                        }
                                    }
                                ) {
                                    composable(ZpwDestination.Home.route) {
                                        HomeScreen(
                                            windowClass = windowClass,
                                            firestoreMovies = uiState.firestoreMovies,
                                            watchProgressMap = uiState.watchProgressMap,
                                            onNavigate = navigateTo,
                                            onOpenDetails = openDetails,
                                            onPlayFeatured = openPlayerPreview,
                                            onCarouselScroll = triggerSwipeFeedback
                                        )
                                    }
                                    composable(ZpwDestination.Explore.route) {
                                        ExploreScreen(
                                            windowClass = windowClass,
                                            onNavigate = navigateTo,
                                            onOpenDetails = openDetails
                                        )
                                    }
                                    composable(ZpwDestination.Movies.route) {
                                        MoviesScreen(
                                            windowClass = windowClass,
                                            selectedFilter = uiState.selectedMovieFilter,
                                            firestoreMovies = uiState.firestoreMovies,
                                            movieCollections = uiState.movieCollections,
                                            recommendations = uiState.aiState.recommendations,
                                            recommendationsSummary = uiState.aiState.recommendationsSummary,
                                            isLoadingRecommendations = uiState.aiState.isLoadingRecommendations,
                                            recommendationsError = uiState.aiState.recommendationsError,
                                            newMovieAlertsEnabled = uiState.moviePreferences.newMovieNotifications,
                                            onRefreshRecommendations = {
                                                triggerTapFeedback()
                                                viewModel.refreshAiMovieRecommendations()
                                            },
                                            onSelectFilter = { filter ->
                                                triggerFilterFeedback()
                                                viewModel.selectMovieFilter(filter)
                                            },
                                            onPreviewSlot = openDetails
                                        )
                                    }
                                    composable(ZpwDestination.Series.route) {
                                        SeriesScreen(
                                            windowClass = windowClass,
                                            selectedFilter = uiState.selectedSeriesFilter,
                                            onSelectFilter = { filter ->
                                                triggerFilterFeedback()
                                                viewModel.selectSeriesFilter(filter)
                                            },
                                            onPreviewSlot = openDetails
                                        )
                                    }
                                    composable(ZpwDestination.Shorts.route) {
                                        ShortsScreen(
                                            windowClass = windowClass,
                                            selectedSlotIndex = uiState.selectedShortSlotIndex,
                                            currentUserUid = uiState.currentUserUid,
                                            isAdmin = uiState.isAdmin,
                                            communityShorts = uiState.communityShorts,
                                            activeCommentShortId = uiState.activeCommentShortId,
                                            activeShortComments = uiState.activeShortComments,
                                            onSelectSlotIndex = { idx ->
                                                triggerSwipeFeedback()
                                                viewModel.selectShortSlot(idx)
                                            },
                                            onPlayPreview = openPlayerPreview,
                                            onPreviewSlot = openDetails,
                                            onPublishShort = { t, c, g, d, uri ->
                                                triggerTapFeedback()
                                                viewModel.publishCommunityShort(t, c, g, d, uri)
                                            },
                                            onLikeShort = { sid ->
                                                triggerTapFeedback()
                                                viewModel.likeCommunityShort(sid)
                                            },
                                            followingUids = uiState.follows.filter { it.followerUid == uiState.currentUserUid }.map { it.targetUid }.toSet(),
                                            savedShortIds = uiState.savedShorts.map { it.shortId }.toSet(),
                                            blockedUids = uiState.blockedUsers.map { it.blockedUid }.toSet(),
                                            onToggleSaveShort = { doc, saved ->
                                                triggerTapFeedback()
                                                viewModel.toggleSaveShort(doc, saved)
                                            },
                                            onFollowCreator = { uid, name, following ->
                                                triggerTapFeedback()
                                                viewModel.followUser(uid, name, following)
                                            },
                                            onReportShort = { sid, reason ->
                                                triggerTapFeedback()
                                                viewModel.submitContentReport("short", sid, reason)
                                            },
                                            onBlockCreator = { uid, name ->
                                                triggerTapFeedback()
                                                viewModel.blockUser(uid, name)
                                            },
                                            onOpenComments = { sid ->
                                                triggerTapFeedback()
                                                viewModel.openShortComments(sid)
                                            },
                                            onCloseComments = {
                                                viewModel.closeShortComments()
                                            },
                                            onPostComment = { sid, txt ->
                                                triggerTapFeedback()
                                                viewModel.postShortComment(sid, txt)
                                            },
                                            onPostReply = { sid, cid, txt ->
                                                triggerTapFeedback()
                                                viewModel.postShortCommentReply(sid, cid, txt)
                                            },
                                            onDeleteShort = { sid ->
                                                triggerTapFeedback()
                                                viewModel.deleteShort(sid)
                                            },
                                            onOpenCommunity = {
                                                triggerTapFeedback()
                                                navController.navigate(ZpwDestination.ROUTE_COMMUNITY) { launchSingleTop = true }
                                            }
                                        )
                                    }
                                    composable(ZpwDestination.Documentaries.route) {
                                        DocumentariesScreen(
                                            windowClass = windowClass,
                                            selectedFilter = uiState.selectedDocFilter,
                                            onSelectFilter = { filter ->
                                                triggerFilterFeedback()
                                                viewModel.selectDocFilter(filter)
                                            },
                                            onPreviewSlot = openDetails
                                        )
                                    }
                                    composable(ZpwDestination.MyList.route) {
                                        LaunchedEffect(Unit) {
                                            viewModel.refreshLocalStorageStats()
                                        }
                                        MyListScreen(
                                            windowClass = windowClass,
                                            offlineDownloads = uiState.offlineDownloads,
                                            watchlistItems = uiState.watchlistItems,
                                            downloadTasks = uiState.downloadTasks,
                                            localDownloadUsedBytes = uiState.localDownloadUsedBytes,
                                            deviceFreeStorageBytes = uiState.deviceFreeStorageBytes,
                                            wifiOnlyDownloads = uiState.preferences.wifiOnlyDownloads,
                                            onToggleWifiOnlyDownloads = { enabled ->
                                                triggerToggleFeedback(enabled)
                                                viewModel.setWifiOnlyDownloads(enabled)
                                            },
                                            onPauseDownload = { movieId ->
                                                triggerTapFeedback()
                                                viewModel.pauseMovieDownload(movieId)
                                            },
                                            onCancelDownload = { movieId ->
                                                triggerTapFeedback()
                                                viewModel.cancelMovieDownload(movieId)
                                            },
                                            onResumeOrRetryDownload = { task ->
                                                triggerTapFeedback()
                                                viewModel.resumeOrRetryDownload(task)
                                            },
                                            onClearCompletedDownloads = {
                                                triggerTapFeedback()
                                                viewModel.clearCompletedDownloads()
                                            },
                                            onPlayOfflineMovie = { movieId ->
                                                openPlayerPreview(viewModel.findSlotById(movieId))
                                            },
                                            onRemoveOfflineDownload = { movieId, title ->
                                                triggerTapFeedback()
                                                viewModel.removeOfflineDownload(movieId, title)
                                            },
                                            onRemoveWatchlistItem = { contentId ->
                                                triggerTapFeedback()
                                                viewModel.toggleWatchlistItem(viewModel.findSlotById(contentId))
                                            },
                                            onNavigate = navigateTo
                                        )
                                    }
                                    composable(ZpwDestination.Search.route) {
                                        SearchScreen(
                                            windowClass = windowClass,
                                            query = uiState.searchQuery,
                                            selectedPillar = uiState.selectedSearchPillar,
                                            communityShorts = uiState.communityShorts,
                                            userResults = uiState.userSearchResults,
                                            onQueryChange = viewModel::updateSearchQuery,
                                            onSelectPillar = { pillar ->
                                                triggerFilterFeedback()
                                                viewModel.selectSearchPillar(pillar)
                                            },
                                            onSearchUsers = viewModel::searchCommunityUsers,
                                            onOpenCommunity = {
                                                triggerTapFeedback()
                                                navController.navigate(ZpwDestination.ROUTE_COMMUNITY) { launchSingleTop = true }
                                            },
                                            onPreviewSlot = openDetails
                                        )
                                    }
                                    composable(ZpwDestination.Profile.route) {
                                        ProfileScreen(
                                            windowClass = windowClass,
                                            preferences = uiState.preferences,
                                            authSession = uiState.authSession,
                                            isAdmin = uiState.isAdmin,
                                            adminPolicy = uiState.adminPolicy,
                                            isServerOnline = uiState.isServerOnline,
                                            serverLatencyMs = uiState.serverLatencyMs,
                                            serverCluster = uiState.serverCluster,
                                            maxHdCapability = uiState.maxHdCapability,
                                            availableProfiles = uiState.availableProfiles,
                                            activeViewingProfile = uiState.activeViewingProfile,
                                            backendStatus = uiState.backendStatus,
                                            onSetSoundEnabled = { enabled ->
                                                viewModel.setSoundEnabled(enabled)
                                                haptics.perform(view, ZpwHapticType.ButtonTap)
                                                if (enabled) soundEngine.play(ZpwSoundEffect.ToggleOn)
                                            },
                                            onSetSoundVolume = { vol ->
                                                viewModel.setSoundVolume(vol)
                                            },
                                            onSetAnimationsEnabled = { enabled ->
                                                triggerToggleFeedback(enabled)
                                                viewModel.setAnimationsEnabled(enabled)
                                            },
                                            onSetReducedMotion = { enabled ->
                                                triggerToggleFeedback(enabled)
                                                viewModel.setReducedMotion(enabled)
                                            },
                                            onSetHapticsEnabled = { enabled ->
                                                soundEngine.play(if (enabled) ZpwSoundEffect.ToggleOn else ZpwSoundEffect.ToggleOff)
                                                viewModel.setHapticsEnabled(enabled)
                                                if (enabled) haptics.perform(view, ZpwHapticType.Success)
                                            },
                                            onSetWifiOnlyDownloads = { enabled ->
                                                triggerToggleFeedback(enabled)
                                                viewModel.setWifiOnlyDownloads(enabled)
                                            },
                                            onSetDataSaverMode = { enabled ->
                                                triggerToggleFeedback(enabled)
                                                viewModel.setDataSaverMode(enabled)
                                            },
                                            onSetThemeMode = { mode ->
                                                triggerTapFeedback()
                                                viewModel.setThemeMode(mode)
                                            },
                                            onSetLanguagePack = { code ->
                                                triggerTapFeedback()
                                                viewModel.setLanguagePack(code)
                                            },
                                            onProbeServerCluster = {
                                                triggerTapFeedback()
                                                viewModel.probeServerCluster(showNotice = true)
                                            },
                                            onVerifyConnectivity = {
                                                triggerTapFeedback()
                                                viewModel.verifyBackendConnectivity()
                                            },
                                            onSelectViewingProfile = { vp ->
                                                soundEngine.play(ZpwSoundEffect.CardSelect)
                                                haptics.perform(view, ZpwHapticType.ButtonTap)
                                                viewModel.selectViewingProfile(vp)
                                            },
                                            onOpenAuth = {
                                                soundEngine.play(ZpwSoundEffect.MenuOpen)
                                                haptics.perform(view, ZpwHapticType.ButtonTap)
                                                navController.navigate(ZpwDestination.ROUTE_AUTH) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onOpenAdminConsole = openAdminConsole,
                                            onOpenAiControlCentre = openAiControlCentre,
                                            onOpenPerformanceDashboard = openPerformanceDashboard,
                                            onOpenCommunity = {
                                                triggerTapFeedback()
                                                navController.navigate(ZpwDestination.ROUTE_COMMUNITY) { launchSingleTop = true }
                                            },
                                            onOpenMessages = {
                                                triggerTapFeedback()
                                                navController.navigate(ZpwDestination.ROUTE_MESSAGES) { launchSingleTop = true }
                                            },
                                            onOpenNotifications = {
                                                triggerTapFeedback()
                                                navController.navigate(ZpwDestination.ROUTE_NOTIFICATIONS) { launchSingleTop = true }
                                            },
                                            onOpenEcosystemHub = {
                                                triggerTapFeedback()
                                                navController.navigate(ZpwDestination.ROUTE_ECOSYSTEM_HUB) { launchSingleTop = true }
                                            },
                                            moviePreferences = uiState.moviePreferences,
                                            watchHistory = uiState.watchHistory,
                                            onSaveMoviePreferences = { prefs ->
                                                triggerTapFeedback()
                                                viewModel.saveUserMoviePreferences(prefs)
                                            },
                                            onClearWatchHistory = {
                                                triggerTapFeedback()
                                                viewModel.clearWatchHistory()
                                            },
                                            onOpenMovieById = { contentId ->
                                                openDetails(viewModel.findSlotById(contentId))
                                            },
                                            onClaimAdminSeat = {
                                                triggerTapFeedback()
                                                viewModel.claimAdminSeatForSignedInUser {
                                                    openAdminConsole()
                                                }
                                            },
                                            onSignOut = {
                                                soundEngine.play(ZpwSoundEffect.MenuClose)
                                                haptics.perform(view, ZpwHapticType.ButtonTap)
                                                viewModel.signOut(context)
                                            },
                                            onPendingFeature = {
                                                triggerTapFeedback()
                                                viewModel.showPlaceholderNotice(pendingFeatureMsg)
                                            },
                                            onPreviewSoundEffect = { effect ->
                                                soundEngine.play(effect)
                                                haptics.perform(view, ZpwHapticType.ButtonTap)
                                            },
                                            onUpdatePreferences = { transform ->
                                                viewModel.updateUserPreferences(transform)
                                            },
                                            onReplayStartupIntro = {
                                                replayIntroKey += 1
                                            }
                                        )
                                    }
                                    composable(ZpwDestination.ROUTE_AUTH) {
                                        AuthScreen(
                                            windowClass = windowClass,
                                            isBusy = uiState.isAuthBusy,
                                            isSignedIn = uiState.isSignedIn,
                                            isAdmin = uiState.isAdmin,
                                            currentUserEmail = uiState.currentUserEmail,
                                            adminPolicy = uiState.adminPolicy,
                                            canNavigateBack = true,
                                            onBackClick = {
                                                triggerTapFeedback()
                                                navController.popBackStack()
                                            },
                                            onGoogleSignIn = { asAdmin ->
                                                triggerTapFeedback()
                                                viewModel.signInWithGoogle(context, asAdminAttempt = asAdmin) { becameAdmin ->
                                                    if (becameAdmin) {
                                                        openAdminConsole()
                                                    } else {
                                                        navController.popBackStack()
                                                    }
                                                }
                                            },
                                            onAppleSignIn = {
                                                triggerTapFeedback()
                                                viewModel.signInWithApple(context)
                                            },
                                            onClaimAdminSeat = {
                                                triggerTapFeedback()
                                                viewModel.claimAdminSeatForSignedInUser {
                                                    openAdminConsole()
                                                }
                                            },
                                            onOpenAdminConsole = openAdminConsole
                                        )
                                    }
                                    composable(ZpwDestination.ROUTE_ADMIN) {
                                        val mySeatRole = uiState.adminSeats
                                            .firstOrNull { it.uid == uiState.currentUserUid }
                                            ?.adminRole
                                            .let { AdminRole.fromId(it) }
                                        AdminDashboardScreen(
                                            windowClass = windowClass,
                                            data = AdminDashboardData(
                                                isAdmin = uiState.isAdmin,
                                                isBusy = uiState.isAdminActionBusy,
                                                currentUserUid = uiState.currentUserUid,
                                                activeRole = mySeatRole,
                                                isServerOnline = uiState.isServerOnline,
                                                serverLatencyMs = uiState.serverLatencyMs,
                                                adminPolicy = uiState.adminPolicy,
                                                adminSeats = uiState.adminSeats,
                                                movies = uiState.firestoreMovies,
                                                collections = uiState.movieCollections,
                                                users = uiState.allUsers,
                                                announcements = uiState.announcements,
                                                communityShorts = uiState.communityShorts,
                                                auditLogs = uiState.adminAuditLogs,
                                                aiRunDocs = uiState.aiRunDocs,
                                                uploadJobs = uiState.movieUploadJobs,
                                                studioPolicy = uiState.studioPolicy,
                                                reports = uiState.reports,
                                                followsCount = uiState.follows.size,
                                                availableStorageGb = uiState.availableStorageGb,
                                                managedFiles = uiState.managedFiles,
                                                storageQuotaPolicy = uiState.storageQuotaPolicy,
                                                fileIntegrityReport = uiState.fileIntegrityReport,
                                                fileAnalytics = uiState.fileAnalytics,
                                                fcmTokenRegistered = uiState.fcmTokenRegistered,
                                                fcmStatusMessage = uiState.fcmStatusMessage,
                                                externalCdnConfigured = uiState.backendStatus.supabaseConfigured,
                                                missingExternalCdnKeys = uiState.backendStatus.missingClientKeys,
                                                socialPages = uiState.socialPages,
                                                socialAiPosts = uiState.socialAiPosts,
                                                isSocialAiBusy = uiState.isSocialAiBusy,
                                                aiState = uiState.aiState,
                                                telemetry = performanceTelemetry,
                                                network = viewModel.currentNetworkSnapshot(),
                                                serverCluster = uiState.serverCluster
                                            ),
                                            callbacks = AdminDashboardCallbacks(
                                                onBackClick = {
                                                    triggerTapFeedback()
                                                    navController.popBackStack()
                                                },
                                                onOpenAiControlCentre = openAiControlCentre,
                                                onOpenPerformanceDashboard = openPerformanceDashboard,
                                                onPingServer = {
                                                    triggerTapFeedback()
                                                    viewModel.verifyBackendConnectivity(showNotice = true)
                                                },
                                                onProbeServerCluster = {
                                                    triggerTapFeedback()
                                                    viewModel.probeServerCluster(showNotice = true)
                                                },
                                                onAddCustomServerNode = { name, region, url ->
                                                    triggerTapFeedback()
                                                    viewModel.addCustomServerNode(name, region, url)
                                                },
                                                onToggleServerNode = { nodeId, enabled ->
                                                    triggerToggleFeedback(enabled)
                                                    viewModel.toggleServerNode(nodeId, enabled)
                                                },
                                                onUploadMovie = { t, desc, pil, g, y, rating, dur, fmt, url, fileLabel, feat, dl ->
                                                    triggerTapFeedback()
                                                    viewModel.uploadMovieAsAdmin(
                                                        title = t,
                                                        description = desc,
                                                        pillar = pil,
                                                        genre = g,
                                                        releaseYear = y,
                                                        ageRating = rating,
                                                        durationLabel = dur,
                                                        formatLabel = fmt,
                                                        hlsManifestUrl = url,
                                                        selectedVideoLabel = fileLabel,
                                                        featured = feat,
                                                        downloadable = dl
                                                    )
                                                },
                                                onUpdateMovie = { updated ->
                                                    triggerTapFeedback()
                                                    viewModel.updateMovieAsAdmin(updated)
                                                },
                                                onToggleMoviePublished = { movie ->
                                                    triggerToggleFeedback(!movie.isPublished)
                                                    viewModel.toggleMoviePublished(movie)
                                                },
                                                onDeleteMovie = { id, t ->
                                                    triggerTapFeedback()
                                                    viewModel.deleteMovieAsAdmin(id, t)
                                                },
                                                onCreateCollection = { title, desc, ids ->
                                                    triggerTapFeedback()
                                                    viewModel.createMovieCollection(title, desc, ids)
                                                },
                                                onDeleteCollection = { colId ->
                                                    triggerTapFeedback()
                                                    viewModel.deleteMovieCollection(colId)
                                                },
                                                onDeleteShort = { sid ->
                                                    triggerTapFeedback()
                                                    viewModel.deleteShort(sid)
                                                },
                                                onUpdateUserStatus = { targetUid, restrict ->
                                                    triggerTapFeedback()
                                                    viewModel.updateUserAccountStatus(targetUid, restrict)
                                                },
                                                onUpdateAdminRole = { seatUid, role ->
                                                    triggerTapFeedback()
                                                    viewModel.updateAdminSeatRole(seatUid, role)
                                                },
                                                onToggleHlsSecurity = { enabled ->
                                                    triggerToggleFeedback(enabled)
                                                    viewModel.toggleAdminHlsTokenEnforcement(enabled)
                                                },
                                                onSaveHlsConfig = { enabled, signed, masterUrl ->
                                                    triggerToggleFeedback(enabled)
                                                    viewModel.saveAdminHlsSettings(
                                                        hlsStreamEnabled = enabled,
                                                        hlsRequireSignedTokens = signed,
                                                        hlsDefaultStreamUrl = masterUrl
                                                    )
                                                },
                                                onPublishAnnouncement = { title, msg, cat, sev, aud ->
                                                    triggerTapFeedback()
                                                    viewModel.publishAnnouncement(title, msg, cat, sev, aud)
                                                },
                                                onDeleteAnnouncement = { id ->
                                                    triggerTapFeedback()
                                                    viewModel.deleteAnnouncement(id)
                                                },
                                                onSaveStudioPolicy = { policy ->
                                                    triggerToggleFeedback(policy.autoPublishEnabled)
                                                    viewModel.saveStudioPolicy(policy)
                                                },
                                                onStartBatchMovieUpload = { files, titleHint, langHint, hlsUrl ->
                                                    triggerTapFeedback()
                                                    viewModel.startBatchMovieUpload(files, titleHint, langHint, hlsUrl)
                                                },
                                                onPauseUploadJob = viewModel::pauseUploadJob,
                                                onRetryUploadJob = viewModel::retryUploadJob,
                                                onCancelUploadJob = viewModel::cancelUploadJob,
                                                onResolveReport = viewModel::resolveReport,
                                                onToggleAiAgentEnabled = { id, enabled ->
                                                    triggerToggleFeedback(enabled)
                                                    viewModel.toggleAiAgentEnabled(id, enabled)
                                                },
                                                onToggleAiAgentPaused = { id, paused ->
                                                    triggerToggleFeedback(!paused)
                                                    viewModel.toggleAiAgentPaused(id, paused)
                                                },
                                                onRunAiAgent = { id ->
                                                    triggerTapFeedback()
                                                    viewModel.runAiAgent(id)
                                                },
                                                onRunFullAudit = {
                                                    triggerTapFeedback()
                                                    viewModel.runFullAiEcosystemAudit()
                                                },
                                                onRunFileSyncAudit = {
                                                    triggerTapFeedback()
                                                    viewModel.runFileSyncAudit()
                                                },
                                                onBulkVerifyFiles = viewModel::bulkVerifyFiles,
                                                onRenameManagedFile = viewModel::renameManagedFile,
                                                onReplaceManagedFile = viewModel::replaceManagedFileWithBackup,
                                                onRegisterManagedFile = viewModel::registerManagedFile,
                                                onSaveSocialPage = viewModel::saveSocialPage,
                                                onToggleSocialPageAutoPublish = viewModel::toggleSocialPageAutoPublish,
                                                onDeleteSocialPage = viewModel::deleteSocialPage,
                                                onGenerateSocialAiPost = { page -> viewModel.generateAndPublishSocialPost(page) },
                                                onApproveSocialAiPost = viewModel::approveSocialAiPost,
                                                onRejectSocialAiPost = viewModel::rejectSocialAiPost,
                                                onDeleteSocialAiPost = viewModel::deleteSocialAiPost
                                            )
                                        )
                                    }
                                    composable(ZpwDestination.ROUTE_COMMUNITY) {
                                        CommunityScreen(
                                            currentUserUid = uiState.currentUserUid,
                                            currentUserName = uiState.currentUserName,
                                            myUsername = uiState.myUsername,
                                            myBio = uiState.myBio,
                                            myIsPrivate = uiState.myIsPrivate,
                                            myMessagingPrivacy = uiState.myMessagingPrivacy,
                                            searchResults = uiState.userSearchResults,
                                            friendRequests = uiState.friendRequests,
                                            friendships = uiState.friendships,
                                            follows = uiState.follows,
                                            blockedUsers = uiState.blockedUsers,
                                            officialPages = uiState.socialPages,
                                            officialAiPosts = uiState.socialAiPosts,
                                            onBackClick = { navController.popBackStack() },
                                            onSearchUsers = viewModel::searchCommunityUsers,
                                            onSendFriendRequest = viewModel::sendFriendRequest,
                                            onRespondFriendRequest = viewModel::respondFriendRequest,
                                            onCancelOrRemoveFriend = viewModel::cancelOrRemoveFriend,
                                            onFollowUser = { uid, name -> viewModel.followUser(uid, name, false) },
                                            onUnfollowUser = { uid -> viewModel.followUser(uid, "", true) },
                                            onApproveFollow = viewModel::approveFollowRequest,
                                            onOpenChat = { peerUid, peerName ->
                                                viewModel.openConversationWith(peerUid, peerName) {
                                                    navController.navigate(ZpwDestination.ROUTE_MESSAGES) { launchSingleTop = true }
                                                }
                                            },
                                            onBlockUser = viewModel::blockUser,
                                            onUnblockUser = viewModel::unblockUser,
                                            onReportUser = { uid, reason -> viewModel.submitContentReport("user", uid, reason) },
                                            onSaveProfile = viewModel::saveSocialProfile,
                                            onOpenMessages = { navController.navigate(ZpwDestination.ROUTE_MESSAGES) { launchSingleTop = true } },
                                            onOpenNotifications = { navController.navigate(ZpwDestination.ROUTE_NOTIFICATIONS) { launchSingleTop = true } }
                                        )
                                    }
                                    composable(ZpwDestination.ROUTE_MESSAGES) {
                                        MessagingScreen(
                                            currentUserUid = uiState.currentUserUid,
                                            conversations = uiState.conversations,
                                            activeConversationId = uiState.activeConversationId,
                                            activeMessages = uiState.activeMessages,
                                            blockedUids = uiState.blockedUsers.map { it.blockedUid }.toSet(),
                                            onBackClick = { navController.popBackStack() },
                                            onSelectConversation = viewModel::selectConversation,
                                            onSendMessage = viewModel::sendPrivateMessage,
                                            isAdmin = uiState.isAdmin,
                                            adminContactPolicyLabel = uiState.handoverPolicy.parsedContactPolicy.label,
                                            onOpenEcosystemRooms = {
                                                navController.navigate(ZpwDestination.ROUTE_ECOSYSTEM_HUB) { launchSingleTop = true }
                                            }
                                        )
                                    }
                                    composable(ZpwDestination.ROUTE_ECOSYSTEM_HUB) {
                                        val trends = remember(uiState.communityShorts) {
                                            com.example.data.firebase.ZpwDiscoveryAndCreatorEngine.computeTrendingHashtags(uiState.communityShorts)
                                        }
                                        val achievements = remember(uiState.currentUserUid, uiState.communityShorts, uiState.shortsSounds, uiState.friendships.size) {
                                            com.example.data.firebase.ZpwDiscoveryAndCreatorEngine.computeCreatorAchievements(
                                                userUid = uiState.currentUserUid,
                                                allShorts = uiState.communityShorts,
                                                allSounds = uiState.shortsSounds,
                                                friendshipsCount = uiState.friendships.size
                                            )
                                        }
                                        com.example.ui.screens.social.ZpwEcosystemHubScreen(
                                            currentUserUid = uiState.currentUserUid,
                                            isAdmin = uiState.isAdmin,
                                            events = uiState.platformEvents,
                                            eventReminderIds = uiState.eventReminders.map { it.eventId }.toSet(),
                                            sounds = uiState.shortsSounds,
                                            favoriteSoundIds = uiState.favoriteSoundIds,
                                            groupRooms = uiState.groupRooms,
                                            activeGroupRoomId = uiState.activeGroupRoomId,
                                            activeGroupMessages = uiState.activeGroupMessages,
                                            trendingHashtags = trends,
                                            creatorAchievements = achievements,
                                            onBackClick = { navController.popBackStack() },
                                            onCreateEvent = viewModel::createPlatformEvent,
                                            onDeleteEvent = viewModel::deletePlatformEvent,
                                            onToggleEventReminder = viewModel::toggleEventReminder,
                                            onPlayEventStream = { evt ->
                                                if (evt.hasPlayableHttpsStream) {
                                                    openPlayerPreview(
                                                        com.example.ui.state.PlaceholderSlotSpec(
                                                            id = evt.id,
                                                            slotTitle = evt.title,
                                                            pillar = com.example.ui.state.ContentPillar.Movies,
                                                            formatLabel = evt.parsedType.label,
                                                            description = evt.description,
                                                            artworkRes = com.example.R.drawable.img_hero_showcase,
                                                            landscapeArtworkRes = com.example.R.drawable.img_hero_showcase,
                                                            videoAssetId = evt.id,
                                                            hlsManifestUrl = evt.streamUrl
                                                        )
                                                    )
                                                }
                                            },
                                            onAddSound = viewModel::addShortsSound,
                                            onToggleFavoriteSound = viewModel::toggleFavoriteSound,
                                            onCreateGroupRoom = viewModel::createGroupRoom,
                                            onJoinGroupRoom = viewModel::joinGroupRoom,
                                            onLeaveGroupRoom = viewModel::leaveGroupRoom,
                                            onDeleteGroupRoom = viewModel::deleteGroupRoom,
                                            onSelectGroupRoom = viewModel::selectGroupRoom,
                                            onSendGroupMessage = viewModel::sendGroupMessage,
                                            onReactGroupMessage = viewModel::reactGroupMessage,
                                            onReportGroupRoom = { roomId ->
                                                viewModel.submitContentReport("user", roomId, "Group room report")
                                            }
                                        )
                                    }
                                    composable(ZpwDestination.ROUTE_NOTIFICATIONS) {
                                        NotificationsScreen(
                                            notifications = uiState.notifications,
                                            announcements = uiState.announcements,
                                            onBackClick = { navController.popBackStack() },
                                            onMarkRead = viewModel::markNotificationRead,
                                            fcmTokenRegistered = uiState.fcmTokenRegistered,
                                            fcmTokenPreview = uiState.fcmTokenPreview,
                                            fcmPermissionGranted = uiState.fcmPermissionGranted,
                                            fcmStatusMessage = uiState.fcmStatusMessage,
                                            onSyncPushToken = { viewModel.refreshFcmRegistration(showNotice = true) }
                                        )
                                    }
                                    composable(ZpwDestination.ROUTE_AI_CONTROL) {
                                        AiControlCentreScreen(
                                            windowClass = windowClass,
                                            isAdmin = uiState.isAdmin,
                                            isServerOnline = uiState.isServerOnline,
                                            serverLatencyMs = uiState.serverLatencyMs,
                                            telemetry = performanceTelemetry,
                                            aiState = uiState.aiState,
                                            auditLogs = uiState.adminAuditLogs,
                                            onBackClick = {
                                                triggerTapFeedback()
                                                navController.popBackStack()
                                            },
                                            onOpenPerformanceDashboard = openPerformanceDashboard,
                                            onToggleAgentEnabled = { id, enabled ->
                                                triggerToggleFeedback(enabled)
                                                viewModel.toggleAiAgentEnabled(id, enabled)
                                            },
                                            onToggleAgentPaused = { id, paused ->
                                                triggerToggleFeedback(!paused)
                                                viewModel.toggleAiAgentPaused(id, paused)
                                            },
                                            onSetAgentInterval = { id, sec ->
                                                triggerFilterFeedback()
                                                viewModel.setAiAgentInterval(id, sec)
                                            },
                                            onRunAgent = { id ->
                                                triggerTapFeedback()
                                                viewModel.runAiAgent(id)
                                            },
                                            onRunFullAudit = {
                                                triggerTapFeedback()
                                                viewModel.runFullAiEcosystemAudit()
                                            },
                                            onRunSystemSelfTest = {
                                                triggerTapFeedback()
                                                viewModel.runSystemSelfTest()
                                            },
                                            onSelectReport = viewModel::selectAiReport,
                                            onDecideApproval = { item, approved ->
                                                triggerTapFeedback()
                                                viewModel.decideAiApproval(item, approved)
                                            },
                                            onRestartAgent = { id ->
                                                triggerTapFeedback()
                                                viewModel.restartAiAgent(id)
                                            },
                                            onSetAgentPriority = viewModel::setAiAgentPriority,
                                            onSetAgentRetries = viewModel::setAiAgentRetries,
                                            onSetAgentTimeoutMs = viewModel::setAiAgentTimeoutMs,
                                            onToggleAgentTool = viewModel::toggleAiAgentTool,
                                            handoverPolicy = uiState.handoverPolicy,
                                            operationsReport = viewModel.currentOperationsReport(),
                                            selectedReportPeriod = uiState.selectedReportPeriod,
                                            onSelectReportPeriod = viewModel::selectOperationsReportPeriod,
                                            onSetAvailabilityMode = viewModel::setAdminAvailabilityMode,
                                            onSetHandoverMode = viewModel::setAiHandoverMode,
                                            onToggleHandoverAgent = viewModel::toggleHandoverAuthorizedAgent,
                                            onSetAdminContactPolicy = viewModel::setAdminContactPolicy,
                                            onConfirmActivateHandover = viewModel::confirmActivateAiHandover,
                                            onEmergencyStopHandover = viewModel::emergencyStopAiHandover
                                        )
                                    }
                                    composable(ZpwDestination.ROUTE_PERFORMANCE) {
                                        PerformanceDashboardScreen(
                                            windowClass = windowClass,
                                            telemetry = performanceTelemetry,
                                            network = viewModel.currentNetworkSnapshot(),
                                            isServerOnline = uiState.isServerOnline,
                                            serverLatencyMs = uiState.serverLatencyMs,
                                            onBackClick = {
                                                triggerTapFeedback()
                                                navController.popBackStack()
                                            },
                                            onRunBenchmark = {
                                                triggerTapFeedback()
                                                viewModel.verifyBackendConnectivity(showNotice = true)
                                            },
                                            onResetMeasurements = {
                                                triggerTapFeedback()
                                                viewModel.resetTelemetryMeasurements()
                                            }
                                        )
                                    }
                                    composable(
                                        route = ZpwDestination.ROUTE_DETAILS,
                                        arguments = listOf(navArgument("itemId") { type = NavType.StringType })
                                    ) { entry ->
                                        val itemId = entry.arguments?.getString("itemId")
                                        val slot = viewModel.findSlotById(itemId)
                                        val isDownloaded = viewModel.isMovieDownloadedOffline(slot.id)
                                        val isDownloading = slot.id in uiState.downloadingMovieIds
                                        Box(modifier = Modifier.statusBarsPadding()) {
                                            DetailsScreen(
                                                slot = slot,
                                                windowClass = windowClass,
                                                isDownloadedOffline = isDownloaded,
                                                isDownloading = isDownloading,
                                                isInMyList = uiState.isInMyList(slot.id),
                                                currentUserUid = uiState.currentUserUid,
                                                isAdmin = uiState.isAdmin,
                                                movieReviews = uiState.movieReviewsMap[slot.id].orEmpty(),
                                                onObserveReviews = viewModel::observeReviewsForMovie,
                                                onSubmitReview = { mid, rating, comment ->
                                                    triggerTapFeedback()
                                                    viewModel.submitMovieReview(mid, rating, comment)
                                                },
                                                onDeleteReview = { rid ->
                                                    triggerTapFeedback()
                                                    viewModel.deleteMovieReview(rid)
                                                },
                                                onBackClick = {
                                                    triggerTapFeedback()
                                                    navController.popBackStack()
                                                },
                                                onPlayPreview = openPlayerPreview,
                                                onDownloadOffline = { target ->
                                                    triggerTapFeedback()
                                                    viewModel.downloadMovieForOffline(target)
                                                },
                                                onRemoveOffline = { target ->
                                                    triggerTapFeedback()
                                                    viewModel.removeOfflineDownload(target.id, target.slotTitle)
                                                },
                                                onToggleMyList = { target ->
                                                    triggerTapFeedback()
                                                    viewModel.toggleWatchlistItem(target)
                                                },
                                                onWatchlistUnavailable = {
                                                    triggerSuccessNotice(watchlistUnavailableMsg)
                                                },
                                                onPendingFeature = {
                                                    triggerTapFeedback()
                                                    viewModel.showPlaceholderNotice(pendingFeatureMsg)
                                                },
                                                onOpenDetails = openDetails,
                                                onStatusNotice = { msg -> viewModel.showPlaceholderNotice(msg) },
                                                castManager = tvCastManager
                                            )
                                        }
                                    }
                                }

                                if (isHomeRoute) {
                                    ZpwTopHeaderBar(
                                        windowClass = windowClass,
                                        currentDestination = currentDestination,
                                        isTranslucentOverlay = true,
                                        activeProfileName = uiState.activeViewingProfile?.profileName,
                                        onNavigate = navigateTo,
                                        onCreateClick = {
                                            triggerTapFeedback()
                                            showCreateHub = true
                                        }
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showFloatingBottomBar,
                        enter = if (motion.isMotionActive) {
                            slideInVertically(animationSpec = motion.intOffsetTransition()) { it } + fadeIn(motion.fadeTween(180))
                        } else {
                            EnterTransition.None
                        },
                        exit = if (motion.isMotionActive) {
                            slideOutVertically(animationSpec = motion.intOffsetTransition()) { it } + fadeOut(motion.fadeTween(140))
                        } else {
                            ExitTransition.None
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        LiquidGlassBottomNav(
                            destinations = ZpwDestination.mobileBottomBarDestinations,
                            currentDestination = currentDestination,
                            onSelect = navigateTo,
                            onCreateClick = {
                                triggerTapFeedback()
                                showCreateHub = true
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = uiState.activePlayerSlot != null,
                        enter = if (motion.isMotionActive) {
                            fadeIn(motion.fadeTween(200)) + scaleIn(initialScale = 0.96f, animationSpec = motion.floatSpring())
                        } else {
                            EnterTransition.None
                        },
                        exit = if (motion.isMotionActive) {
                            fadeOut(motion.fadeTween(180)) + scaleOut(targetScale = 0.96f, animationSpec = motion.floatSpring())
                        } else {
                            ExitTransition.None
                        }
                    ) {
                        uiState.activePlayerSlot?.let { playerSlot ->
                            val nextMovie = remember(playerSlot.id, uiState.firestoreMovies) {
                                com.example.ui.state.StepOnePlaceholderCatalog.relatedFor(playerSlot)
                                    .firstOrNull { it.pillar == com.example.ui.state.ContentPillar.Movies && it.id != playerSlot.id }
                            }
                            ZpwHlsPlayerScreen(
                                slot = playerSlot,
                                isAdmin = uiState.isAdmin,
                                preferredLanguageCode = uiState.preferences.languageCode,
                                preferredAudioLang = uiState.preferences.preferredAudioLang,
                                preferredSubtitleLang = uiState.preferences.preferredSubtitleLang,
                                subtitleDelayMs = uiState.preferences.subtitleDelayMs,
                                autoPlayNextMovie = uiState.preferences.autoPlayNextMovie,
                                preferredQualityMode = uiState.moviePreferences.preferredQualityMode.ifBlank { uiState.preferences.preferredQualityMode },
                                recommendedNextMovie = nextMovie,
                                onPlayNextMovie = { next -> openPlayerPreview(next) },
                                onSetSubtitleDelayMs = viewModel::setSubtitleDelayMs,
                                onToggleAutoPlayNext = viewModel::setAutoPlayNextMovie,
                                onAuthorizePlayback = { assetId ->
                                    viewModel.authorizeVideoPlayback(playerSlot, assetId)
                                },
                                onSyncProgress = viewModel::syncPlaybackProgress,
                                onClose = closePlayerPreview,
                                onOpenAdminConsole = if (uiState.isAdmin) openAdminConsole else null,
                                onInteractionFeedback = triggerTapFeedback,
                                onStatusNotice = { msg -> viewModel.showPlaceholderNotice(msg) },
                                castManager = tvCastManager
                            )
                        }
                    }

                    if (showCreateHub) {
                        ZpwCreateHubSheet(
                            isAdmin = uiState.isAdmin,
                            isAdminActionBusy = uiState.isAdminActionBusy,
                            onPublishShort = { title, caption, genre, duration, mediaUri ->
                                soundEngine.play(ZpwSoundEffect.CreatorPublish)
                                viewModel.publishCommunityShort(title, caption, genre, duration, mediaUri) {
                                    navigateTo(ZpwDestination.Shorts)
                                }
                            },
                            onUploadMovieAsAdmin = { title, desc, pillar, genre, year, rating, dur, fmt, hls, vidLabel, feat, dl ->
                                soundEngine.play(ZpwSoundEffect.CreatorPublish)
                                viewModel.uploadMovieAsAdmin(
                                    title = title,
                                    description = desc,
                                    pillar = pillar,
                                    genre = genre,
                                    releaseYear = year,
                                    ageRating = rating,
                                    durationLabel = dur,
                                    formatLabel = fmt,
                                    hlsManifestUrl = hls,
                                    selectedVideoLabel = vidLabel,
                                    featured = feat,
                                    downloadable = dl
                                )
                            },
                            onOpenAdminStudio = openAdminConsole,
                            onOpenShortsFeed = { navigateTo(ZpwDestination.Shorts) },
                            onOpenEcosystemHub = {
                                triggerTapFeedback()
                                navController.navigate(ZpwDestination.ROUTE_ECOSYSTEM_HUB) {
                                    launchSingleTop = true
                                }
                            },
                            onDismiss = { showCreateHub = false }
                        )
                    }
                }
            }

            // Branded ZINDAPAKWATCH startup loading screen (skippable)
            ZpwStartupLoadingOverlay(
                visible = showStartupLoading,
                onSkip = {
                    soundEngine.stopAll()
                    showStartupLoading = false
                }
            )
        }
        }
    }
    }
}

@Composable
private fun ZpwTopHeaderBar(
    windowClass: ZpwWindowClass,
    currentDestination: ZpwDestination,
    isTranslucentOverlay: Boolean,
    activeProfileName: String?,
    onNavigate: (ZpwDestination) -> Unit,
    onCreateClick: () -> Unit = {}
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val isCompact = windowClass == ZpwWindowClass.Compact
    val isExpanded = windowClass == ZpwWindowClass.Expanded

    val bgModifier = if (isTranslucentOverlay) {
        Modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    colors.primaryBackground.copy(alpha = 0.90f),
                    colors.primaryBackground.copy(alpha = 0.48f),
                    Color.Transparent
                )
            )
        )
    } else {
        Modifier.background(colors.primaryBackground.copy(alpha = 0.96f))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(bgModifier)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (isExpanded) 60.dp else 52.dp)
                .padding(horizontal = if (isCompact) 12.dp else 24.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isExpanded) 24.dp else 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            role = Role.Button,
                            onClick = { onNavigate(ZpwDestination.Home) }
                        )
                        .padding(horizontal = 4.dp)
                        .testTag("topbar_brand_home"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    ZpwLogoLockup(
                        markSize = if (isCompact) 26.dp else 30.dp,
                        fontSize = if (isCompact) 14.sp else 16.sp,
                        compact = isCompact
                    )
                }

                if (isExpanded) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ZpwDestination.desktopHorizontalDestinations.forEach { dest ->
                            val selected = currentDestination == dest
                            val interactionSource = remember { MutableInteractionSource() }
                            val isHovered by interactionSource.collectIsHoveredAsState()
                            val labelColor by animateColorAsState(
                                targetValue = when {
                                    selected -> colors.primaryText
                                    isHovered -> colors.primaryText.copy(alpha = 0.9f)
                                    else -> colors.secondaryText
                                },
                                animationSpec = motion.standardSpring(),
                                label = "desktop_nav_color_${dest.route}"
                            )
                            val pillBg by animateColorAsState(
                                targetValue = when {
                                    selected -> colors.emerald.copy(alpha = 0.14f)
                                    isHovered -> colors.elevatedSurface.copy(alpha = 0.72f)
                                    else -> Color.Transparent
                                },
                                animationSpec = motion.standardSpring(),
                                label = "desktop_nav_bg_${dest.route}"
                            )

                            Column(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pillBg)
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        role = Role.Tab,
                                        onClick = { onNavigate(dest) }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("desktop_nav_${dest.route}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = com.example.ui.i18n.LocalZpwLanguagePack.current.labelForRoute(
                                        dest.route,
                                        stringResource(dest.labelRes)
                                    ),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = labelColor,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .width(if (selected) 20.dp else 0.dp)
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (selected) colors.emeraldGlow else Color.Transparent)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isExpanded) 10.dp else 2.dp)
            ) {
                Surface(
                    onClick = onCreateClick,
                    shape = RoundedCornerShape(20.dp),
                    color = colors.emerald,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("topbar_create_plus_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (isCompact) 12.dp else 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Create post or upload",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        if (!isCompact) {
                            Text(
                                text = "Create",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
                val searchSelected = currentDestination == ZpwDestination.Search
                if (isExpanded) {
                    Surface(
                        onClick = { onNavigate(ZpwDestination.Search) },
                        shape = RoundedCornerShape(24.dp),
                        color = if (searchSelected) colors.emerald.copy(alpha = 0.16f) else colors.secondarySurface.copy(alpha = 0.85f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (searchSelected) colors.emeraldGlow else colors.hairlineBorder
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("topbar_search_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (searchSelected) {
                                    ZpwDestination.Search.selectedIcon
                                } else {
                                    ZpwDestination.Search.unselectedIcon
                                },
                                contentDescription = stringResource(R.string.cd_open_search),
                                tint = if (searchSelected) colors.emeraldGlow else colors.primaryText,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(ZpwDestination.Search.labelRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (searchSelected) colors.primaryText else colors.secondaryText,
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = { onNavigate(ZpwDestination.Search) },
                        modifier = Modifier.testTag("topbar_search_button")
                    ) {
                        Icon(
                            imageVector = if (searchSelected) {
                                ZpwDestination.Search.selectedIcon
                            } else {
                                ZpwDestination.Search.unselectedIcon
                            },
                            contentDescription = stringResource(R.string.cd_open_search),
                            tint = if (searchSelected) colors.emeraldGlow else colors.primaryText
                        )
                    }
                }

                if (!isCompact) {
                    val profileSelected = currentDestination == ZpwDestination.Profile
                    val profileInitial = activeProfileName?.trim()?.firstOrNull()?.uppercaseChar()?.toString()
                    val openProfileCd = stringResource(R.string.cd_open_profile)
                    Surface(
                        onClick = { onNavigate(ZpwDestination.Profile) },
                        shape = RoundedCornerShape(24.dp),
                        color = if (profileSelected) colors.emerald.copy(alpha = 0.16f) else Color.Transparent,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (profileSelected) colors.emeraldGlow else colors.hairlineBorder
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = openProfileCd }
                            .testTag("topbar_profile_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = if (isExpanded) 10.dp else 8.dp,
                                vertical = 6.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (profileSelected) colors.emerald else colors.elevatedSurface,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (profileInitial != null) {
                                        Text(
                                            text = profileInitial,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = colors.primaryText
                                        )
                                    } else {
                                        Icon(
                                            imageVector = ZpwDestination.Profile.selectedIcon,
                                            contentDescription = stringResource(R.string.cd_open_profile),
                                            tint = colors.primaryText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            if (isExpanded) {
                                Text(
                                    text = activeProfileName ?: stringResource(ZpwDestination.Profile.labelRes),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (profileSelected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (profileSelected) colors.primaryText else colors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!isTranslucentOverlay) {
            HorizontalDivider(color = colors.hairlineBorder)
        }
    }
}

@Composable
private fun ZpwMediumNavRail(
    currentDestination: ZpwDestination,
    onNavigate: (ZpwDestination) -> Unit,
    onCreateClick: () -> Unit = {}
) {
    val colors = ZpwTheme.colors
    Row(modifier = Modifier.fillMaxHeight()) {
        NavigationRail(
            modifier = Modifier.navigationBarsPadding(),
            containerColor = colors.bottomBarBackground,
            contentColor = colors.primaryText
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    onClick = onCreateClick,
                    shape = RoundedCornerShape(14.dp),
                    color = colors.emerald,
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.78f)),
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .size(48.dp)
                        .testTag("rail_create_plus_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Create post or upload",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                ZpwDestination.tabletRailDestinations.forEach { dest ->
                    val selected = currentDestination == dest
                    val label = stringResource(dest.compactLabelRes)
                    NavigationRailItem(
                        selected = selected,
                        onClick = { onNavigate(dest) },
                        modifier = Modifier.testTag("rail_nav_${dest.route}"),
                        icon = {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = label
                            )
                        },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = colors.emeraldGlow,
                            selectedTextColor = colors.primaryText,
                            indicatorColor = colors.emerald.copy(alpha = 0.16f),
                            unselectedIconColor = colors.mutedText,
                            unselectedTextColor = colors.mutedText
                        )
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(colors.hairlineBorder)
        )
    }
}

private fun NavHostController.navigateToDestination(destination: ZpwDestination) {
    if (currentBackStackEntry?.destination?.route == destination.route) {
        return
    }
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
