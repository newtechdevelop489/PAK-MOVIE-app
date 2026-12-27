package com.example.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.util.TypedValue
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.example.LocalZpwPipHost
import com.example.R
import com.example.data.model.BackendResult
import com.example.data.model.PlaybackAuthorizationDto
import com.example.data.model.PlaybackProgressSyncDto
import com.example.player.SubtitleBackgroundPreset
import com.example.player.ZpwMedia3Controller
import com.example.player.ZpwTvCastManager
import com.example.ui.components.ZpwBufferingIndicator
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.theme.LocalZpwMotion
import com.example.ui.theme.ZpwTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ActivePlayerModal {
    None,
    TracksAndQuality,
    Speed,
    Equalizer,
    Episodes
}

@OptIn(UnstableApi::class)
@Composable
fun ZpwHlsPlayerScreen(
    slot: PlaceholderSlotSpec,
    isAdmin: Boolean = false,
    preferredLanguageCode: String = "en",
    preferredAudioLang: String = "",
    preferredSubtitleLang: String = "",
    subtitleDelayMs: Long = 0L,
    autoPlayNextMovie: Boolean = true,
    preferredQualityMode: String = "Auto",
    recommendedNextMovie: PlaceholderSlotSpec? = null,
    onPlayNextMovie: ((PlaceholderSlotSpec) -> Unit)? = null,
    onSetSubtitleDelayMs: (Long) -> Unit = {},
    onToggleAutoPlayNext: (Boolean) -> Unit = {},
    onAuthorizePlayback: suspend (String) -> BackendResult<PlaybackAuthorizationDto>,
    onSyncProgress: suspend (PlaybackProgressSyncDto) -> Unit,
    onClose: () -> Unit,
    onOpenAdminConsole: (() -> Unit)? = null,
    onInteractionFeedback: () -> Unit,
    onStatusNotice: (String) -> Unit = {},
    castManager: ZpwTvCastManager? = null,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pipHost = LocalZpwPipHost.current
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findActivity() }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val inPipMode = rememberIsInPictureInPictureMode(activity)

    val audioManager = remember(context) {
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxVolume = remember(audioManager) {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
    }
    var volumeRatio by remember(audioManager) {
        val current = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVolume / 2)
        mutableFloatStateOf((current.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f))
    }

    val initialBrightness = remember(activity) {
        val attr = activity?.window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (attr < 0f) 0.65f else attr.coerceIn(0.1f, 1f)
    }
    var brightness by remember { mutableFloatStateOf(initialBrightness) }

    val controller = remember {
        ZpwMedia3Controller(
            context = context,
            scope = scope,
            onSyncProgress = onSyncProgress
        )
    }
    val playerState by controller.state.collectAsStateWithLifecycle()
    val equalizerState by controller.equalizerState.collectAsStateWithLifecycle()
    val activeCastManager = remember(context, castManager) { castManager ?: ZpwTvCastManager(context) }
    val castState by activeCastManager.state.collectAsStateWithLifecycle()
    var showCastSheet by remember { mutableStateOf(false) }

    var activeVideoAssetId by remember(slot.id) { mutableStateOf(slot.videoAssetId) }
    var activeEpisodeId by remember(slot.id) { mutableStateOf<String?>(null) }
    var authTriggerTick by remember { mutableIntStateOf(0) }

    var controlsVisible by remember { mutableStateOf(true) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var activeModal by remember { mutableStateOf(ActivePlayerModal.None) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playerState.isPlaying, inPipMode) {
        pipHost?.setAutoPipEnabled(playerState.isPlaying && !inPipMode)
    }

    val focusRequester = remember { FocusRequester() }
    var doubleTapCue by remember { mutableStateOf<String?>(null) }
    var isMuted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try { focusRequester.requestFocus() } catch (_: Exception) {}
    }

    LaunchedEffect(doubleTapCue) {
        if (doubleTapCue != null) {
            delay(750L)
            doubleTapCue = null
        }
    }

    LaunchedEffect(playerState.isEnded, autoPlayNextMovie, recommendedNextMovie?.id) {
        if (playerState.isEnded && autoPlayNextMovie && recommendedNextMovie != null && onPlayNextMovie != null) {
            onPlayNextMovie(recommendedNextMovie)
        }
    }

    LaunchedEffect(preferredLanguageCode, preferredQualityMode, preferredAudioLang, preferredSubtitleLang, subtitleDelayMs) {
        controller.configurePreferences(
            languageCode = preferredLanguageCode,
            qualityMode = preferredQualityMode,
            preferredAudioLang = preferredAudioLang,
            preferredSubtitleLang = preferredSubtitleLang,
            subtitleDelayMs = subtitleDelayMs
        )
    }

    // Authorize playback via live Firebase Authorised HLS / offline copy / optional Supabase backend
    LaunchedEffect(slot.id, activeVideoAssetId, slot.hlsManifestUrl, authTriggerTick) {
        val targetAsset = activeVideoAssetId?.takeIf { it.isNotBlank() } ?: slot.id
        controller.setAuthorizationLoading(
            contentId = slot.id,
            episodeId = activeEpisodeId,
            viewingProfileId = null
        )
        when (val authResult = onAuthorizePlayback(targetAsset)) {
            is BackendResult.Success -> {
                controller.loadAuthorizedStream(
                    authorization = authResult.data,
                    contentId = slot.id,
                    episodeId = activeEpisodeId
                )
            }
            is BackendResult.NotConfigured -> {
                controller.setAuthorizationUnavailable(
                    contentId = slot.id,
                    isUnlinked = true,
                    message = "Authorised HLS fallback is temporarily unavailable. Tap Retry Playback."
                )
            }
            is BackendResult.Failure -> {
                controller.setAuthorizationUnavailable(
                    contentId = slot.id,
                    isUnlinked = false,
                    message = authResult.message
                )
            }
        }
    }

    // Auto-hide controls after inactivity when playing without open modals
    LaunchedEffect(controlsVisible, interactionTick, playerState.isPlaying, activeModal, isScrubbing) {
        if (controlsVisible && activeModal == ActivePlayerModal.None && !isScrubbing) {
            delay(3800L)
            if (playerState.isPlaying) {
                controlsVisible = false
            }
        }
    }

    // Pause cleanly on lifecycle stop unless entering PiP
    DisposableEffect(lifecycleOwner, controller, inPipMode) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !inPipMode) {
                controller.pauseForBackground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Release Media3 player & restore window brightness/orientation on exit
    DisposableEffect(activity, controller) {
        onDispose {
            pipHost?.setAutoPipEnabled(false)
            controller.release(syncFinalProgress = true)
            activity?.let { act ->
                val params = act.window.attributes
                params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                act.window.attributes = params
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    BackHandler {
        when {
            activeModal != ActivePlayerModal.None -> activeModal = ActivePlayerModal.None
            isScreenLocked -> {
                isScreenLocked = false
                controlsVisible = true
            }
            else -> onClose()
        }
    }

    val currentEpisodeIndex = remember(playerState.seriesEpisodes, activeEpisodeId) {
        playerState.seriesEpisodes.indexOfFirst { it.id == activeEpisodeId }
    }
    val prevEpisode = remember(playerState.seriesEpisodes, currentEpisodeIndex) {
        if (currentEpisodeIndex > 0) playerState.seriesEpisodes[currentEpisodeIndex - 1] else null
    }
    val nextEpisode = remember(playerState.seriesEpisodes, currentEpisodeIndex) {
        if (currentEpisodeIndex >= 0 && currentEpisodeIndex + 1 < playerState.seriesEpisodes.size) {
            playerState.seriesEpisodes[currentEpisodeIndex + 1]
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown || isScreenLocked) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.Spacebar, Key.K -> {
                        controller.togglePlayPause()
                        interactionTick++
                        true
                    }
                    Key.DirectionLeft, Key.J -> {
                        controller.seekBy(-10_000L)
                        doubleTapCue = "−10s"
                        interactionTick++
                        true
                    }
                    Key.DirectionRight, Key.L -> {
                        controller.seekBy(10_000L)
                        doubleTapCue = "+10s"
                        interactionTick++
                        true
                    }
                    Key.M -> {
                        isMuted = !isMuted
                        val targetStep = if (isMuted) 0 else (volumeRatio * maxVolume).toInt().coerceIn(1, maxVolume)
                        try { audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0) } catch (_: SecurityException) {}
                        doubleTapCue = if (isMuted) "Muted" else "Unmuted"
                        true
                    }
                    Key.F -> {
                        isFullscreen = !isFullscreen
                        activity?.requestedOrientation = if (isFullscreen) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                        true
                    }
                    else -> false
                }
            }
            .pointerInput(isScreenLocked) {
                detectTapGestures(
                    onTap = {
                        controlsVisible = !controlsVisible
                        interactionTick++
                    },
                    onDoubleTap = { offset ->
                        if (isScreenLocked) return@detectTapGestures
                        if (offset.x < size.width / 2f) {
                            controller.seekBy(-10_000L)
                            doubleTapCue = "−10s"
                        } else {
                            controller.seekBy(10_000L)
                            doubleTapCue = "+10s"
                        }
                        interactionTick++
                    }
                )
            }
            .testTag("player_preview_overlay")
    ) {
        // Real Media3 PlayerView surface when an authorised stream is active; otherwise dark artwork backdrop
        val hasStreamReady = !playerState.isUnlinkedStream && playerState.authorizationError == null
        if (hasStreamReady) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        keepScreenOn = true
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        player = controller.player
                    }
                },
                update = { view ->
                    if (view.player !== controller.player) {
                        view.player = controller.player
                    }
                    view.subtitleView?.let { subView ->
                        val appearance = playerState.subtitleAppearance
                        val bgArgb = when (appearance.backgroundPreset) {
                            SubtitleBackgroundPreset.Transparent -> Color.Transparent.toArgb()
                            SubtitleBackgroundPreset.SoftScrim -> Color.Black.copy(alpha = 0.58f).toArgb()
                            SubtitleBackgroundPreset.BlackBox -> Color.Black.toArgb()
                        }
                        subView.setStyle(
                            CaptionStyleCompat(
                                Color.White.toArgb(),
                                bgArgb,
                                Color.Transparent.toArgb(),
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                Color.Black.toArgb(),
                                null
                            )
                        )
                        subView.setFractionalTextSize(appearance.sizePreset.fraction)
                        subView.setApplyEmbeddedStyles(false)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = slot.landscapeArtworkRes),
                contentDescription = slot.slotTitle,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.35f
            )
        }

        // Subtle scrim for HUD legibility when not in PiP
        if (!inPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = if (controlsVisible) 0.78f else 0.16f),
                                Color.Black.copy(alpha = if (controlsVisible) 0.25f else 0f),
                                Color.Black.copy(alpha = if (controlsVisible) 0.86f else 0.24f)
                            )
                        )
                    )
            )
        }

        // Honest unlinked or authorisation error overlay
        if ((playerState.isUnlinkedStream || playerState.authorizationError != null || playerState.playbackError != null) && !inPipMode) {
            val isUnlinked = playerState.isUnlinkedStream
            val errTitle = when {
                playerState.playbackError != null -> "Playback Interrupted"
                isUnlinked -> stringResource(R.string.player_stream_unlinked_title)
                else -> stringResource(R.string.player_auth_error_title)
            }
            val errBody = playerState.playbackError
                ?: playerState.authorizationError
                ?: stringResource(R.string.player_stream_unlinked_body)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.secondarySurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth(if (isLandscape) 0.6f else 0.92f)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = errTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = errBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    onInteractionFeedback()
                                    if (playerState.playbackError != null) {
                                        controller.retryPlayback()
                                    } else {
                                        authTriggerTick++
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.emerald,
                                    contentColor = colors.primaryText
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.player_retry))
                            }
                            OutlinedButton(
                                onClick = onClose,
                                border = BorderStroke(1.dp, colors.hairlineBorder),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.action_close), color = colors.primaryText)
                            }
                        }
                        if (isAdmin && onOpenAdminConsole != null) {
                            Button(
                                onClick = {
                                    onInteractionFeedback()
                                    onClose()
                                    onOpenAdminConsole()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.elevatedSurface),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.admin_open_console), color = colors.emeraldGlow)
                            }
                        }
                    }
                }
            }
        }

        // Buffering spinner
        if ((playerState.isLoadingAuthorization || playerState.isBuffering) && !inPipMode) {
            Box(modifier = Modifier.align(Alignment.Center)) {
                ZpwBufferingIndicator(size = 46.dp)
            }
        }

        // Visual cue for double-tap / keyboard seek or mute
        if (doubleTapCue != null && !inPipMode) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, colors.emeraldGlow),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 120.dp)
                    .testTag("player_seek_cue_badge")
            ) {
                Text(
                    text = doubleTapCue.orEmpty(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.emeraldGlow,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }

        // Admin-configured Skip Intro / Skip Credits pills
        if (!inPipMode && !isScreenLocked && activeModal == ActivePlayerModal.None) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(
                        end = 20.dp,
                        bottom = if (controlsVisible) 144.dp else 28.dp
                    )
            ) {
                when {
                    playerState.showSkipIntro -> {
                        val targetMs = ((playerState.skipSegments?.introEndSeconds ?: 0.0) * 1000.0).toLong()
                        SkipSegmentPill(
                            label = stringResource(R.string.player_skip_intro),
                            onClick = {
                                onInteractionFeedback()
                                controller.seekTo(targetMs)
                            },
                            testTag = "player_skip_intro_button"
                        )
                    }
                    playerState.showSkipCredits && nextEpisode != null -> {
                        SkipSegmentPill(
                            label = stringResource(R.string.player_next_ep),
                            onClick = {
                                onInteractionFeedback()
                                activeEpisodeId = nextEpisode.id
                                activeVideoAssetId = nextEpisode.videoAssetId
                            },
                            testTag = "player_skip_credits_next_button"
                        )
                    }
                    playerState.showSkipCredits -> {
                        val endMs = playerState.durationMs
                        SkipSegmentPill(
                            label = stringResource(R.string.player_skip_credits),
                            onClick = {
                                onInteractionFeedback()
                                if (endMs > 0L) controller.seekTo(endMs)
                            },
                            testTag = "player_skip_credits_button"
                        )
                    }
                    recommendedNextMovie != null && onPlayNextMovie != null &&
                        playerState.durationMs > 30_000L &&
                        playerState.positionMs >= (playerState.durationMs * 0.92f).toLong() -> {
                        SkipSegmentPill(
                            label = "Next Movie: ${recommendedNextMovie.slotTitle}",
                            onClick = {
                                onInteractionFeedback()
                                onPlayNextMovie(recommendedNextMovie)
                            },
                            testTag = "player_next_movie_button"
                        )
                    }
                }
            }
        }

        // Subtle live network-aware streaming badge (shown only when HUD visible & not in PiP)
        if (!inPipMode && controlsVisible && !isScreenLocked) {
            val maxHdSnap = playerState.maxHdReport ?: remember(playerState.selectedQualityHeightPx, playerState.isBuffering) {
                com.example.player.ZpwDeviceQualityAdvisor.inspect(context)
            }
            val serverShort = playerState.activeServerLabel.substringBefore(" ·")
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.62f),
                border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.35f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 58.dp, end = 16.dp)
                    .testTag("player_network_status_badge")
            ) {
                Text(
                    text = "${maxHdSnap.transportLabel} · ${if (playerState.isMaxHdModeSelected) "Max HD ${maxHdSnap.maxHdShortBadge}" else "Cap ${maxHdSnap.maxHdShortBadge}"} · $serverShort",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.emeraldGlow,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Main HUD overlay
        if (!inPipMode && activeModal == ActivePlayerModal.None) {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(animationSpec = motion.fadeTween(160)),
                exit = fadeOut(animationSpec = motion.fadeTween(200)),
                modifier = Modifier.fillMaxSize()
            ) {
                if (isScreenLocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .padding(bottom = 28.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Surface(
                            onClick = {
                                onInteractionFeedback()
                                isScreenLocked = false
                                interactionTick++
                            },
                            shape = RoundedCornerShape(24.dp),
                            color = Color.Black.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, colors.primaryText.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("player_unlock_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LockOpen,
                                    contentDescription = stringResource(R.string.player_unlock),
                                    tint = colors.emerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.player_locked_hint),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.primaryText
                                )
                            }
                        }
                    }
                } else {
                    PlayerHudOverlayContent(
                        slot = slot,
                        state = playerState,
                        activeEpisodeTitle = playerState.seriesEpisodes
                            .firstOrNull { it.id == activeEpisodeId }
                            ?.let { "S${it.seasonNumber}:E${it.episodeNumber} · ${it.title}" },
                        isLandscape = isLandscape,
                        isFullscreen = isFullscreen,
                        brightness = brightness,
                        volumeRatio = volumeRatio,
                        isScrubbing = isScrubbing,
                        scrubPositionMs = scrubPositionMs,
                        hasPrevEpisode = prevEpisode != null,
                        hasNextEpisode = nextEpisode != null,
                        isCasting = castState.isCasting,
                        castDeviceName = castState.connectedRouteName,
                        onBack = onClose,
                        onOpenCast = {
                            onInteractionFeedback()
                            showCastSheet = true
                        },
                        onPip = {
                            onInteractionFeedback()
                            pipHost?.requestPictureInPicture()
                        },
                        onLockScreen = {
                            onInteractionFeedback()
                            isScreenLocked = true
                            interactionTick++
                        },
                        onReplay10 = {
                            onInteractionFeedback()
                            controller.seekBy(-10_000L)
                            interactionTick++
                        },
                        onTogglePlayPause = {
                            onInteractionFeedback()
                            controller.togglePlayPause()
                            interactionTick++
                        },
                        onForward10 = {
                            onInteractionFeedback()
                            controller.seekBy(10_000L)
                            interactionTick++
                        },
                        onScrubChange = { ms ->
                            isScrubbing = true
                            scrubPositionMs = ms
                            interactionTick++
                        },
                        onScrubFinished = {
                            controller.seekTo(scrubPositionMs.toLong())
                            isScrubbing = false
                            interactionTick++
                        },
                        onBrightnessChange = { v ->
                            brightness = v.coerceIn(0.1f, 1f)
                            interactionTick++
                            activity?.let { act ->
                                val lp = act.window.attributes
                                lp.screenBrightness = brightness
                                act.window.attributes = lp
                            }
                        },
                        onVolumeChange = { v ->
                            volumeRatio = v.coerceIn(0f, 1f)
                            interactionTick++
                            val targetStep = (volumeRatio * maxVolume).toInt().coerceIn(0, maxVolume)
                            try {
                                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                            } catch (_: SecurityException) {
                            }
                        },
                        onOpenSpeedModal = {
                            onInteractionFeedback()
                            activeModal = ActivePlayerModal.Speed
                        },
                        onOpenTracksModal = {
                            onInteractionFeedback()
                            activeModal = ActivePlayerModal.TracksAndQuality
                        },
                        onOpenEqualizerModal = {
                            onInteractionFeedback()
                            activeModal = ActivePlayerModal.Equalizer
                        },
                        onOpenEpisodesModal = {
                            onInteractionFeedback()
                            activeModal = ActivePlayerModal.Episodes
                        },
                        onPrevEpisode = {
                            prevEpisode?.let { ep ->
                                onInteractionFeedback()
                                activeEpisodeId = ep.id
                                activeVideoAssetId = ep.videoAssetId
                            }
                        },
                        onNextEpisode = {
                            nextEpisode?.let { ep ->
                                onInteractionFeedback()
                                activeEpisodeId = ep.id
                                activeVideoAssetId = ep.videoAssetId
                            }
                        },
                        onToggleFullscreen = {
                            onInteractionFeedback()
                            isFullscreen = !isFullscreen
                            interactionTick++
                            activity?.requestedOrientation = if (isFullscreen) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        }
                    )
                }
            }
        }

        // Settings / Quality / Audio / Subtitles / Episodes Modals
        if (!inPipMode) {
            when (activeModal) {
                ActivePlayerModal.TracksAndQuality -> {
                    ZpwTracksAndQualityModal(
                        state = playerState,
                        isLandscape = isLandscape,
                        onSelectQuality = { height -> controller.selectQuality(height) },
                        onSelectMaxHd = { controller.selectMaxHdQuality() },
                        onSelectAudio = { opt -> controller.selectAudioTrack(opt) },
                        onSelectSubtitle = { opt -> controller.selectSubtitleTrack(opt) },
                        onUpdateSubtitleAppearance = { appearance -> controller.updateSubtitleAppearance(appearance) },
                        autoPlayNextEnabled = autoPlayNextMovie,
                        onSubtitleDelayChange = { ms ->
                            controller.setSubtitleDelayMs(ms)
                            onSetSubtitleDelayMs(ms)
                        },
                        onToggleAutoPlayNext = onToggleAutoPlayNext,
                        onDismiss = { activeModal = ActivePlayerModal.None }
                    )
                }
                ActivePlayerModal.Speed -> {
                    ZpwPlaybackSpeedModal(
                        currentSpeed = playerState.playbackSpeed,
                        onSelectSpeed = { spd -> controller.setPlaybackSpeed(spd) },
                        onDismiss = { activeModal = ActivePlayerModal.None }
                    )
                }
                ActivePlayerModal.Equalizer -> {
                    ZpwEqualizerModal(
                        state = equalizerState,
                        onToggleEnabled = { enabled -> controller.setEqualizerEnabled(enabled) },
                        onSelectPreset = { preset -> controller.selectEqualizerPreset(preset) },
                        onBandLevelChange = { idx, mb -> controller.setEqualizerBandLevel(idx, mb) },
                        onBassBoostChange = { strength -> controller.setBassBoost(strength) },
                        onVirtualizerChange = { strength -> controller.setVirtualizer(strength) },
                        onReset = { controller.resetEqualizer() },
                        onDismiss = { activeModal = ActivePlayerModal.None }
                    )
                }
                ActivePlayerModal.Episodes -> {
                    ZpwEpisodesModal(
                        episodes = playerState.seriesEpisodes,
                        activeEpisodeId = activeEpisodeId,
                        onSelectEpisode = { ep ->
                            activeEpisodeId = ep.id
                            activeVideoAssetId = ep.videoAssetId
                        },
                        onDismiss = { activeModal = ActivePlayerModal.None }
                    )
                }
                ActivePlayerModal.None -> Unit
            }

            if (showCastSheet) {
                val activeStreamUrl = playerState.activeAuthorization?.hlsManifestUrl?.takeIf { it.isNotBlank() }
                    ?: slot.hlsManifestUrl
                ZpwTvCastSheet(
                    title = slot.slotTitle,
                    streamUrl = activeStreamUrl,
                    castManager = activeCastManager,
                    onFeedback = onStatusNotice,
                    onDismiss = { showCastSheet = false },
                    hasActivePlayback = hasStreamReady,
                    isPlaying = playerState.isPlaying,
                    positionMs = playerState.positionMs,
                    durationMs = playerState.durationMs,
                    volumeRatio = volumeRatio,
                    isMuted = isMuted,
                    onTogglePlayPause = {
                        onInteractionFeedback()
                        controller.togglePlayPause()
                        interactionTick++
                    },
                    onSeekBy = { deltaMs ->
                        onInteractionFeedback()
                        controller.seekBy(deltaMs)
                        interactionTick++
                    },
                    onSeekTo = { targetMs ->
                        controller.seekTo(targetMs)
                        interactionTick++
                    },
                    onVolumeChange = { value ->
                        volumeRatio = value.coerceIn(0f, 1f)
                        isMuted = volumeRatio <= 0.01f
                        val targetStep = (volumeRatio * maxVolume).toInt().coerceIn(0, maxVolume)
                        try {
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                        } catch (_: SecurityException) {
                        }
                    },
                    onToggleMute = {
                        isMuted = !isMuted
                        val targetStep = if (isMuted) 0 else (volumeRatio * maxVolume).toInt().coerceIn(1, maxVolume)
                        try {
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                        } catch (_: SecurityException) {
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SkipSegmentPill(
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = ZpwTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = Color.Black.copy(alpha = 0.82f),
        border = BorderStroke(1.2.dp, colors.emerald),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.primaryText
            )
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = null,
                tint = colors.emerald,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PlayerHudOverlayContent(
    slot: PlaceholderSlotSpec,
    state: com.example.player.PlayerPlaybackUiState,
    activeEpisodeTitle: String?,
    isLandscape: Boolean,
    isFullscreen: Boolean,
    brightness: Float,
    volumeRatio: Float,
    isScrubbing: Boolean,
    scrubPositionMs: Float,
    hasPrevEpisode: Boolean,
    hasNextEpisode: Boolean,
    isCasting: Boolean,
    castDeviceName: String?,
    onBack: () -> Unit,
    onOpenCast: () -> Unit,
    onPip: () -> Unit,
    onLockScreen: () -> Unit,
    onReplay10: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onForward10: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenSpeedModal: () -> Unit,
    onOpenTracksModal: () -> Unit,
    onOpenEqualizerModal: () -> Unit,
    onOpenEpisodesModal: () -> Unit,
    onPrevEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onToggleFullscreen: () -> Unit
) {
    val colors = ZpwTheme.colors
    val displayPosMs = if (isScrubbing) scrubPositionMs.toLong() else state.positionMs
    val totalMs = state.durationMs.coerceAtLeast(1L)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Top Header: Back arrow + Title/Episode + PiP + Quality/Settings + Close
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("player_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_navigate_back),
                        tint = colors.primaryText
                    )
                }
                Column {
                    Text(
                        text = activeEpisodeTitle ?: slot.slotTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val qualityBadge = when {
                        state.isMaxHdModeSelected -> "MAX HD ${state.maxHdReport?.maxHdShortBadge ?: "HD"}"
                        state.selectedQualityHeightPx != null -> "${state.selectedQualityHeightPx}p"
                        else -> "Auto ABR"
                    }
                    val isOffline = state.activeAuthorization?.hlsManifestUrl?.startsWith("file://") == true
                    Text(
                        text = when {
                            isOffline -> "ZINDAPAKWATCH · OFFLINE COPY"
                            state.activeAuthorization != null -> "AUTHORISED HLS · $qualityBadge"
                            else -> stringResource(R.string.player_preview_notice)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.activeAuthorization != null) colors.emeraldGlow else colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenCast,
                    modifier = Modifier.testTag("player_cast_button")
                ) {
                    Icon(
                        imageVector = if (isCasting) Icons.Outlined.CastConnected else Icons.Outlined.Cast,
                        contentDescription = if (isCasting) "Casting to ${castDeviceName ?: "TV"}" else "Cast to TV",
                        tint = if (isCasting) colors.emeraldGlow else colors.primaryText
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    IconButton(
                        onClick = onPip,
                        modifier = Modifier.testTag("player_pip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureInPictureAlt,
                            contentDescription = stringResource(R.string.player_pip),
                            tint = colors.primaryText
                        )
                    }
                }
                IconButton(
                    onClick = onOpenEqualizerModal,
                    modifier = Modifier.testTag("player_eq_header_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = stringResource(R.string.player_equalizer),
                        tint = colors.emeraldGlow
                    )
                }
                IconButton(
                    onClick = onOpenTracksModal,
                    modifier = Modifier.testTag("player_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = stringResource(R.string.player_settings),
                        tint = colors.primaryText
                    )
                }
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("player_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_player),
                        tint = colors.primaryText
                    )
                }
            }
        }

        // Center Transport Row (-10s, Play/Pause, +10s)
        if (!state.isBuffering && !state.isLoadingAuthorization && !state.isUnlinkedStream && state.authorizationError == null) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 42.dp else 28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onReplay10,
                    modifier = Modifier.testTag("player_replay_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay10,
                        contentDescription = "-10s",
                        tint = colors.primaryText,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(1.6.dp, colors.primaryText.copy(alpha = 0.92f)),
                    modifier = Modifier
                        .size(66.dp)
                        .testTag("player_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(
                                if (state.isPlaying) R.string.cd_pause_preview else R.string.cd_play_preview
                            ),
                            tint = colors.primaryText,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onForward10,
                    modifier = Modifier.testTag("player_forward_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forward10,
                        contentDescription = "+10s",
                        tint = colors.primaryText,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }

        // Bottom Controls: Brightness + Volume + Emerald Timeline + Time Readout + Action Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BrightnessMedium,
                        contentDescription = stringResource(R.string.player_brightness),
                        tint = colors.primaryText,
                        modifier = Modifier.size(16.dp)
                    )
                    Slider(
                        value = brightness,
                        onValueChange = onBrightnessChange,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.primaryText,
                            activeTrackColor = colors.primaryText,
                            inactiveTrackColor = colors.primaryText.copy(alpha = 0.24f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_brightness_slider")
                    )
                }

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = stringResource(R.string.player_volume),
                        tint = colors.primaryText,
                        modifier = Modifier.size(16.dp)
                    )
                    Slider(
                        value = volumeRatio,
                        onValueChange = onVolumeChange,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.primaryText,
                            activeTrackColor = colors.primaryText,
                            inactiveTrackColor = colors.primaryText.copy(alpha = 0.24f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_volume_slider")
                    )
                }
            }

            // Timeline scrubber + Current time / Total duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = formatDurationMs(displayPosMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primaryText
                )
                Slider(
                    value = displayPosMs.toFloat().coerceIn(0f, totalMs.toFloat()),
                    valueRange = 0f..totalMs.toFloat(),
                    onValueChange = onScrubChange,
                    onValueChangeFinished = onScrubFinished,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.emerald,
                        activeTrackColor = colors.emerald,
                        inactiveTrackColor = colors.primaryText.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_seek_slider")
                )
                Text(
                    text = formatDurationMs(state.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primaryText
                )
            }

            // Bottom Action Bar matching Netflix clean white actions + emerald accents
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudActionItem(
                    icon = Icons.Outlined.Speed,
                    label = stringResource(R.string.player_speed_format, state.playbackSpeed.toString()),
                    onClick = onOpenSpeedModal,
                    testTag = "player_speed_button"
                )
                HudActionItem(
                    icon = Icons.Outlined.Lock,
                    label = stringResource(R.string.player_lock),
                    onClick = onLockScreen,
                    testTag = "player_lock_button"
                )
                if (state.seriesEpisodes.isNotEmpty()) {
                    if (hasPrevEpisode) {
                        HudActionItem(
                            icon = Icons.Rounded.SkipPrevious,
                            label = stringResource(R.string.player_prev_ep),
                            onClick = onPrevEpisode,
                            testTag = "player_prev_ep_button"
                        )
                    }
                    HudActionItem(
                        icon = Icons.Outlined.VideoLibrary,
                        label = stringResource(R.string.player_episodes),
                        onClick = onOpenEpisodesModal,
                        testTag = "player_episodes_button"
                    )
                    if (hasNextEpisode) {
                        HudActionItem(
                            icon = Icons.Rounded.SkipNext,
                            label = stringResource(R.string.player_next_ep),
                            onClick = onNextEpisode,
                            testTag = "player_next_ep_button"
                        )
                    }
                }
                HudActionItem(
                    icon = Icons.Outlined.GraphicEq,
                    label = stringResource(R.string.player_equalizer),
                    onClick = onOpenEqualizerModal,
                    testTag = "player_equalizer_button"
                )
                HudActionItem(
                    icon = Icons.Outlined.Subtitles,
                    label = stringResource(R.string.player_audio_and_subtitles),
                    onClick = onOpenTracksModal,
                    testTag = "player_subtitle_button"
                )
                HudActionItem(
                    icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    label = stringResource(if (isFullscreen) R.string.player_exit_fullscreen else R.string.player_fullscreen),
                    onClick = onToggleFullscreen,
                    testTag = "player_fullscreen_button"
                )
            }
        }
    }
}

@Composable
private fun HudActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = ZpwTheme.colors
    Column(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.primaryText,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun rememberIsInPictureInPictureMode(activity: Activity?): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || activity !is androidx.activity.ComponentActivity) {
        return false
    }
    var inPip by remember(activity) { mutableStateOf(activity.isInPictureInPictureMode) }
    DisposableEffect(activity) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { info ->
            inPip = info.isInPictureInPictureMode
        }
        activity.addOnPictureInPictureModeChangedListener(listener)
        onDispose {
            activity.removeOnPictureInPictureModeChangedListener(listener)
        }
    }
    return inPip
}

internal fun formatDurationMs(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
