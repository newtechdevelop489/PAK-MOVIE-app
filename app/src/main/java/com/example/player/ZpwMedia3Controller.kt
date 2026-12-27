package com.example.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import com.example.data.model.PlaybackAuthorizationDto
import com.example.data.telemetry.ZpwPerformanceTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(UnstableApi::class)
class ZpwMedia3Controller(
    context: Context,
    private val scope: CoroutineScope,
    private val onSyncProgress: suspend (com.example.data.model.PlaybackProgressSyncDto) -> Unit
) {
    private val appContext = context.applicationContext
    private val syncCoordinator = ProgressSyncCoordinator()
    private val bandwidthMeter = DefaultBandwidthMeter.Builder(appContext)
        .setResetOnNetworkTypeChange(true)
        .build()

    private val initialNetwork = ZpwPerformanceTelemetry.inspectNetwork(appContext)

    private val trackSelector = DefaultTrackSelector(appContext).apply {
        setParameters(
            buildUponParameters()
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setMaxVideoSize(Int.MAX_VALUE, initialNetwork.recommendedMaxHeightPx)
                .setAudioOffloadPreferences(
                    TrackSelectionParameters.AudioOffloadPreferences.Builder()
                        .setAudioOffloadMode(TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED)
                        .build()
                )
        )
    }

    private val isLowRamDevice = (appContext.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager)
        ?.isLowRamDevice == true

    private val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs = */ if (isLowRamDevice) 12_000 else 18_000,
            /* maxBufferMs = */ if (isLowRamDevice) 30_000 else 45_000,
            /* bufferForPlaybackMs = */ 1_200,
            /* bufferForPlaybackAfterRebufferMs = */ 3_000
        )
        .setTargetBufferBytes(if (isLowRamDevice) 24 * 1024 * 1024 else 48 * 1024 * 1024)
        .setBackBuffer(if (isLowRamDevice) 5_000 else 8_000, /* retainBackBufferFromKeyframe = */ true)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    private val renderersFactory = androidx.media3.exoplayer.DefaultRenderersFactory(appContext)
        .setEnableDecoderFallback(true)

    private val httpDataSourceFactory = DefaultHttpDataSource.Factory()
        .setUserAgent("ZINDAPAKWATCH-Android/1.0")
        .setConnectTimeoutMs(8_000)
        .setReadTimeoutMs(12_000)
        .setAllowCrossProtocolRedirects(true)
        .setTransferListener(bandwidthMeter)

    private val initialMaxHd = ZpwDeviceQualityAdvisor.inspect(appContext)
    private var preferredLanguageCode: String = "en"
    private var preferredQualityMode: String = "Auto"
    private var activeStreamUrl: String = ""
    private var triedStreamUrls = mutableSetOf<String>()
    private var currentAuthorization: PlaybackAuthorizationDto? = null
    private var currentContentId: String = ""
    private var currentEpisodeId: String? = null
    private var currentViewingProfileId: String? = null
    private var streamPrepareStartMs: Long = 0L
    private var startupRecordedForCurrent: Boolean = false
    private var rebufferStartMs: Long = 0L

    private val hlsMediaSourceFactory = HlsMediaSource.Factory(httpDataSourceFactory)
        .setAllowChunklessPreparation(true)

    val player: ExoPlayer = ExoPlayer.Builder(appContext, renderersFactory)
        .setTrackSelector(trackSelector)
        .setLoadControl(loadControl)
        .setBandwidthMeter(bandwidthMeter)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            /* handleAudioFocus = */ true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _state = MutableStateFlow(
        PlayerPlaybackUiState(
            maxHdReport = initialMaxHd,
            activeServerLabel = com.example.data.network.ZpwServerClusterManager.summary.value.activePrimaryNodeName
        )
    )
    val state: StateFlow<PlayerPlaybackUiState> = _state.asStateFlow()

    private val equalizerEngine = ZpwAudioEqualizerEngine(appContext)
    val equalizerState: StateFlow<ZpwEqualizerUiState> = equalizerEngine.state

    private var positionTickerJob: Job? = null
    private var lastKnownTracks: Tracks = Tracks.EMPTY
    private var pendingResumePositionMs: Long = 0L

    private val analyticsListener = object : AnalyticsListener {
        override fun onLoadCompleted(
            eventTime: AnalyticsListener.EventTime,
            loadEventInfo: LoadEventInfo,
            mediaLoadData: MediaLoadData
        ) {
            if (mediaLoadData.dataType == C.DATA_TYPE_MEDIA) {
                val estKbps = (bandwidthMeter.bitrateEstimate / 1000L).takeIf { it > 0L }
                ZpwPerformanceTelemetry.recordSegmentLoad(
                    durationMs = loadEventInfo.loadDurationMs,
                    bitrateKbps = estKbps
                )
            }
        }

        override fun onDroppedVideoFrames(
            eventTime: AnalyticsListener.EventTime,
            droppedFrames: Int,
            elapsedMs: Long
        ) {
            ZpwPerformanceTelemetry.recordDroppedFrames(droppedFrames)
        }

        override fun onDownstreamFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            mediaLoadData: MediaLoadData
        ) {
            val h = mediaLoadData.trackFormat?.height ?: 0
            if (h > 0) {
                ZpwPerformanceTelemetry.recordQualityBucket(h)
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            ZpwPerformanceTelemetry.setActiveSessions(if (isPlaying) 1 else 0)
            if (!isPlaying && player.playbackState == Player.STATE_READY) {
                triggerProgressSync(forceImmediate = true)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            if (buffering && startupRecordedForCurrent && rebufferStartMs == 0L) {
                rebufferStartMs = System.currentTimeMillis()
            } else if (playbackState == Player.STATE_READY) {
                if (!startupRecordedForCurrent && streamPrepareStartMs > 0L) {
                    val startupMs = System.currentTimeMillis() - streamPrepareStartMs
                    ZpwPerformanceTelemetry.recordStartupTime(startupMs)
                    if (activeStreamUrl.startsWith("https://")) {
                        com.example.data.network.ZpwServerClusterManager.recordPlaybackSuccess(
                            url = activeStreamUrl,
                            latencyMs = startupMs
                        )
                    }
                    startupRecordedForCurrent = true
                }
                if (rebufferStartMs > 0L) {
                    ZpwPerformanceTelemetry.recordRebuffer(System.currentTimeMillis() - rebufferStartMs)
                    rebufferStartMs = 0L
                }
            }
            _state.update { current ->
                current.copy(
                    isBuffering = buffering,
                    isEnded = playbackState == Player.STATE_ENDED,
                    durationMs = player.duration.coerceAtLeast(0L)
                )
            }
            if (playbackState == Player.STATE_ENDED) {
                ZpwPerformanceTelemetry.setActiveSessions(0)
                triggerProgressSync(forceImmediate = true)
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            lastKnownTracks = tracks
            rebuildAvailableTracks(tracks)
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            equalizerEngine.attachToSession(audioSessionId)
        }

        override fun onPlayerError(error: PlaybackException) {
            pendingResumePositionMs = player.currentPosition.coerceAtLeast(pendingResumePositionMs)
            if (activeStreamUrl.startsWith("https://")) {
                com.example.data.network.ZpwServerClusterManager.recordPlaybackFailure(activeStreamUrl)
            }
            val currentAuth = currentAuthorization
            val nextFallback = if (currentAuth != null && currentAuth.hlsManifestUrl.startsWith("https://")) {
                com.example.data.network.ZpwServerClusterManager
                    .getRankedFailoverUrls(excludeUrls = triedStreamUrls)
                    .firstOrNull()
            } else {
                null
            }
            if (nextFallback != null && currentAuth != null) {
                triedStreamUrls.add(nextFallback)
                ZpwPerformanceTelemetry.recordFailoverRecovery(
                    contentId = currentContentId,
                    reason = error.errorCodeName
                )
                loadAuthorizedStreamInternal(
                    authorization = currentAuth.copy(hlsManifestUrl = nextFallback),
                    contentId = currentContentId,
                    episodeId = currentEpisodeId,
                    viewingProfileId = currentViewingProfileId,
                    resetFailover = false
                )
                return
            }
            val friendlyMessage = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                    "Stream server returned an HTTP error. Tap Retry Playback to reconnect."
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                    "Network connection interrupted while streaming HLS segments."
                else ->
                    error.localizedMessage ?: "HLS playback error (${error.errorCodeName})"
            }
            ZpwPerformanceTelemetry.recordPlaybackFailure(
                contentId = currentContentId,
                category = error.errorCodeName,
                detail = friendlyMessage
            )
            ZpwPerformanceTelemetry.setActiveSessions(0)
            _state.update { it.copy(playbackError = friendlyMessage, isBuffering = false, isPlaying = false) }
        }
    }

    init {
        player.addListener(playerListener)
        player.addAnalyticsListener(analyticsListener)
        syncAudioOffloadForEqualizer(equalizerEngine.state.value.enabled)
        if (player.audioSessionId > 0) {
            equalizerEngine.attachToSession(player.audioSessionId)
        }
        startPositionTicker()
    }

    fun setAuthorizationLoading(
        contentId: String,
        episodeId: String?,
        viewingProfileId: String?
    ) {
        _state.update {
            it.copy(
                contentId = contentId,
                episodeId = episodeId,
                viewingProfileId = viewingProfileId,
                isLoadingAuthorization = true,
                authorizationError = null,
                isUnlinkedStream = false,
                playbackError = null
            )
        }
    }

    fun setAuthorizationUnavailable(
        contentId: String,
        isUnlinked: Boolean,
        message: String?
    ) {
        _state.update {
            it.copy(
                contentId = contentId,
                isLoadingAuthorization = false,
                isUnlinkedStream = isUnlinked,
                authorizationError = if (isUnlinked) null else message,
                isBuffering = false,
                isPlaying = false
            )
        }
    }

    fun loadAuthorizedStream(
        authorization: PlaybackAuthorizationDto,
        contentId: String,
        episodeId: String? = null,
        viewingProfileId: String? = null
    ) {
        loadAuthorizedStreamInternal(
            authorization = authorization,
            contentId = contentId,
            episodeId = episodeId,
            viewingProfileId = viewingProfileId,
            resetFailover = true
        )
    }

    private fun loadAuthorizedStreamInternal(
        authorization: PlaybackAuthorizationDto,
        contentId: String,
        episodeId: String?,
        viewingProfileId: String?,
        resetFailover: Boolean
    ) {
        val cleanUrl = authorization.hlsManifestUrl.trim()
        val isLocalOffline = cleanUrl.startsWith("file://") || cleanUrl.startsWith("content://")
        val isHttpsStream = cleanUrl.startsWith("https://")
        if (!isLocalOffline && !isHttpsStream) {
            _state.update {
                it.copy(
                    isLoadingAuthorization = false,
                    authorizationError = "Authorised HTTPS stream or local video file required."
                )
            }
            return
        }

        if (resetFailover) {
            triedStreamUrls.clear()
        }
        triedStreamUrls.add(cleanUrl)
        activeStreamUrl = cleanUrl
        currentAuthorization = authorization
        currentContentId = contentId
        val activeNodeName = com.example.data.network.ZpwServerClusterManager.summary.value.nodes
            .firstOrNull { it.url == cleanUrl }?.name
            ?: com.example.data.network.ZpwServerClusterManager.summary.value.activePrimaryNodeName
        val refreshedMaxHd = ZpwDeviceQualityAdvisor.inspect(appContext)
        currentEpisodeId = episodeId
        currentViewingProfileId = viewingProfileId

        val subtitleConfigs = authorization.subtitles.mapNotNull { sub ->
            val subUrl = sub.vttUrl.trim()
            if (!subUrl.startsWith("https://")) return@mapNotNull null
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUrl))
                .setId(sub.id)
                .setMimeType(MimeTypes.TEXT_VTT)
                .setLanguage(sub.languageCode)
                .setLabel(sub.label)
                .setSelectionFlags(if (sub.isDefault) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }

        val isHls = cleanUrl.contains(".m3u8", ignoreCase = true)
        val mediaItemBuilder = MediaItem.Builder()
            .setMediaId(authorization.videoAssetId)
            .setUri(cleanUrl)
            .setSubtitleConfigurations(subtitleConfigs)
        if (isHls) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        val mediaItem = mediaItemBuilder.build()

        val resumeMs = if (resetFailover) {
            ((authorization.resumeSession?.positionSeconds ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L)
        } else {
            pendingResumePositionMs
        }
        pendingResumePositionMs = resumeMs

        val prefAudioLang = authorization.resumeSession?.selectedAudioLang?.takeIf { it.isNotBlank() }
            ?: preferredLanguageCode.takeIf { it.isNotBlank() }
        val prefSubLang = authorization.resumeSession?.selectedSubtitleLang?.takeIf { it.isNotBlank() }
        trackSelector.parameters = trackSelector.buildUponParameters()
            .apply {
                if (!prefAudioLang.isNullOrBlank()) setPreferredAudioLanguage(prefAudioLang)
                if (!prefSubLang.isNullOrBlank()) {
                    setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    setPreferredTextLanguage(prefSubLang)
                }
            }
            .build()

        _state.update {
            it.copy(
                videoAssetId = authorization.videoAssetId,
                contentId = contentId,
                episodeId = episodeId,
                viewingProfileId = viewingProfileId,
                isLoadingAuthorization = false,
                authorizationError = null,
                isUnlinkedStream = false,
                playbackError = null,
                isBuffering = true,
                maxHdReport = refreshedMaxHd,
                activeServerLabel = activeNodeName,
                durationMs = (authorization.durationSeconds * 1000.0).toLong().coerceAtLeast(0L),
                skipSegments = authorization.skipSegments,
                seriesEpisodes = authorization.seriesEpisodes,
                activeAuthorization = authorization
            )
        }

        val dataSourceFactory = if (isLocalOffline) {
            androidx.media3.datasource.DefaultDataSource.Factory(appContext)
        } else {
            httpDataSourceFactory
        }
        val mediaSource = if (isHls) {
            HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(mediaItem)
        } else {
            androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(mediaItem)
        }
        streamPrepareStartMs = System.currentTimeMillis()
        startupRecordedForCurrent = false
        rebufferStartMs = 0L
        if (resetFailover) {
            ZpwPerformanceTelemetry.recordPlaybackAttempt()
        }
        val net = ZpwPerformanceTelemetry.inspectNetwork(appContext)
        if (_state.value.selectedQualityHeightPx == null) {
            val targetCap = when {
                _state.value.isMaxHdModeSelected || preferredQualityMode.equals("Max HD", ignoreCase = true) || preferredQualityMode.equals("Best", ignoreCase = true) ->
                    refreshedMaxHd.effectiveMaxHeightPx
                preferredQualityMode.equals("Data Saver", ignoreCase = true) -> 480
                else -> net.recommendedMaxHeightPx
            }
            trackSelector.setParameters(
                trackSelector.buildUponParameters()
                    .clearVideoSizeConstraints()
                    .setMaxVideoSize(Int.MAX_VALUE, targetCap)
            )
            if (preferredQualityMode.equals("Max HD", ignoreCase = true)) {
                _state.update { it.copy(isMaxHdModeSelected = true) }
            }
        }
        player.setMediaSource(mediaSource)
        if (resumeMs > 0L) {
            player.seekTo(resumeMs)
        }
        player.prepare()
        player.playWhenReady = true
    }

    fun togglePlayPause() {
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val maxDuration = player.duration.coerceAtLeast(0L)
        val clamped = if (maxDuration > 0L) positionMs.coerceIn(0L, maxDuration) else positionMs.coerceAtLeast(0L)
        pendingResumePositionMs = clamped
        player.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
        triggerProgressSync(forceImmediate = true)
    }

    fun seekBy(deltaMs: Long) {
        seekTo(player.currentPosition + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        player.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun configurePreferences(
        languageCode: String,
        qualityMode: String,
        preferredAudioLang: String = "",
        preferredSubtitleLang: String = "",
        subtitleDelayMs: Long = 0L
    ) {
        preferredLanguageCode = preferredAudioLang.ifBlank { languageCode.ifBlank { "en" } }
        preferredQualityMode = qualityMode.ifBlank { "Auto" }
        val report = ZpwDeviceQualityAdvisor.inspect(appContext)
        _state.update {
            it.copy(
                maxHdReport = report,
                subtitleDelayMs = subtitleDelayMs.coerceIn(-2000L, 2000L),
                isMaxHdModeSelected = preferredQualityMode.equals("Max HD", ignoreCase = true)
            )
        }
        val params = trackSelector.buildUponParameters()
            .setPreferredAudioLanguage(preferredLanguageCode)
        if (preferredSubtitleLang.isNotBlank()) {
            params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            params.setPreferredTextLanguage(preferredSubtitleLang)
        }
        trackSelector.setParameters(params)
    }

    fun setSubtitleDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-2000L, 2000L)
        _state.update { it.copy(subtitleDelayMs = clamped) }
    }

    fun selectMaxHdQuality() {
        val report = ZpwDeviceQualityAdvisor.inspect(appContext)
        val cap = report.effectiveMaxHeightPx.coerceAtLeast(360)
        trackSelector.setParameters(
            trackSelector.buildUponParameters()
                .clearVideoSizeConstraints()
                .setMinVideoSize(0, 0)
                .setMaxVideoSize(Int.MAX_VALUE, cap)
                .setForceHighestSupportedBitrate(report.isWifiConnected && !report.isMetered)
        )
        _state.update {
            it.copy(
                selectedQualityHeightPx = null,
                isMaxHdModeSelected = true,
                maxHdReport = report
            )
        }
    }

    fun selectQuality(heightPx: Int?) {
        val report = ZpwDeviceQualityAdvisor.inspect(appContext)
        val builder = trackSelector.buildUponParameters()
        if (heightPx == null) {
            val net = ZpwPerformanceTelemetry.inspectNetwork(appContext)
            builder.clearVideoSizeConstraints()
                .setMinVideoSize(0, 0)
                .setForceHighestSupportedBitrate(false)
                .setMaxVideoSize(Int.MAX_VALUE, net.recommendedMaxHeightPx)
        } else {
            builder.setForceHighestSupportedBitrate(false)
                .setMaxVideoSize(Int.MAX_VALUE, heightPx)
                .setMinVideoSize(0, heightPx)
        }
        trackSelector.setParameters(builder)
        _state.update {
            it.copy(
                selectedQualityHeightPx = heightPx,
                isMaxHdModeSelected = false,
                maxHdReport = report
            )
        }
    }

    fun selectAudioTrack(option: PlayerTrackOption) {
        val audioGroups = lastKnownTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        val targetGroup = audioGroups.getOrNull(option.groupIndex) ?: return
        val params = trackSelector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(targetGroup.mediaTrackGroup, option.trackIndex))
            .build()
        trackSelector.setParameters(params)
    }

    fun selectSubtitleTrack(option: PlayerTrackOption?) {
        val builder = trackSelector.buildUponParameters()
        if (option == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val textGroups = lastKnownTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
            val targetGroup = textGroups.getOrNull(option.groupIndex) ?: return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(targetGroup.mediaTrackGroup, option.trackIndex))
        }
        trackSelector.setParameters(builder)
    }

    fun updateSubtitleAppearance(appearance: SubtitleAppearanceSettings) {
        _state.update { it.copy(subtitleAppearance = appearance) }
    }

    private fun syncAudioOffloadForEqualizer(eqEnabled: Boolean) {
        val offloadMode = if (eqEnabled) {
            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
        } else {
            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
        }
        trackSelector.setParameters(
            trackSelector.buildUponParameters()
                .setAudioOffloadPreferences(
                    TrackSelectionParameters.AudioOffloadPreferences.Builder()
                        .setAudioOffloadMode(offloadMode)
                        .build()
                )
        )
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        syncAudioOffloadForEqualizer(enabled)
        if (player.audioSessionId > 0) {
            equalizerEngine.attachToSession(player.audioSessionId)
        }
        equalizerEngine.setEnabled(enabled)
    }

    fun selectEqualizerPreset(preset: ZpwEqPreset) {
        syncAudioOffloadForEqualizer(true)
        if (player.audioSessionId > 0) {
            equalizerEngine.attachToSession(player.audioSessionId)
        }
        equalizerEngine.selectPreset(preset)
    }

    fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) {
        syncAudioOffloadForEqualizer(true)
        equalizerEngine.setBandLevel(bandIndex, levelMb)
    }

    fun setBassBoost(strength: Int) {
        syncAudioOffloadForEqualizer(true)
        equalizerEngine.setBassBoost(strength)
    }

    fun setVirtualizer(strength: Int) {
        syncAudioOffloadForEqualizer(true)
        equalizerEngine.setVirtualizer(strength)
    }

    fun resetEqualizer() {
        equalizerEngine.resetToFlat()
    }

    fun retryPlayback() {
        _state.update { it.copy(playbackError = null, isBuffering = true) }
        if (pendingResumePositionMs > 0L) {
            player.seekTo(pendingResumePositionMs)
        }
        player.prepare()
        player.play()
    }

    fun pauseForBackground() {
        if (player.isPlaying) {
            player.pause()
        }
        triggerProgressSync(forceImmediate = true)
    }

    fun release(syncFinalProgress: Boolean = true) {
        if (syncFinalProgress) {
            triggerProgressSync(forceImmediate = true)
        }
        ZpwPerformanceTelemetry.setActiveSessions(0)
        positionTickerJob?.cancel()
        equalizerEngine.release()
        player.removeAnalyticsListener(analyticsListener)
        player.removeListener(playerListener)
        player.release()
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                if (player.playbackState != Player.STATE_IDLE) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val buf = player.bufferedPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(_state.value.durationMs)
                    pendingResumePositionMs = pos
                    _state.update {
                        it.copy(
                            positionMs = pos,
                            bufferedPositionMs = buf,
                            durationMs = dur
                        )
                    }
                    if (player.isPlaying) {
                        triggerProgressSync(forceImmediate = false)
                    }
                }
                delay(500L)
            }
        }
    }

    private fun triggerProgressSync(forceImmediate: Boolean) {
        val currentState = _state.value
        val assetId = currentState.videoAssetId ?: return
        val nowMs = System.currentTimeMillis()
        if (!syncCoordinator.shouldSync(assetId, currentState.positionSeconds, nowMs, forceImmediate)) {
            return
        }
        val payload = syncCoordinator.buildPayload(currentState) ?: return
        syncCoordinator.markSynced(assetId, payload.positionSeconds, nowMs)
        scope.launch {
            onSyncProgress(payload)
        }
    }

    private fun rebuildAvailableTracks(tracks: Tracks) {
        val videoQualities = linkedMapOf<Int, PlayerRenditionOption>()
        tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }.forEach { group ->
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                val format = group.getTrackFormat(i)
                if (format.height > 0) {
                    val existing = videoQualities[format.height]
                    val bitrate = format.bitrate.takeIf { it > 0 }
                    if (existing == null || (bitrate != null && (existing.bitrateBps ?: 0) < bitrate)) {
                        val suffix = if (bitrate != null) " · ${String.format(Locale.US, "%.1f", bitrate / 1_000_000f)} Mbps" else ""
                        videoQualities[format.height] = PlayerRenditionOption(
                            isAuto = false,
                            label = "${format.height}p$suffix",
                            heightPx = format.height,
                            bitrateBps = bitrate
                        )
                    }
                }
            }
        }

        val maxHdSnap = ZpwDeviceQualityAdvisor.inspect(appContext)
        val sortedQualities = buildList {
            add(
                PlayerRenditionOption(
                    isAuto = false,
                    isMaxHd = true,
                    label = "Max HD · ${maxHdSnap.maxHdShortBadge} (Device & Wi-Fi)",
                    heightPx = null
                )
            )
            add(PlayerRenditionOption(isAuto = true, label = "Auto (Balanced)"))
            addAll(videoQualities.values.sortedByDescending { it.heightPx ?: 0 })
        }

        val audioOptions = buildList {
            val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
            audioGroups.forEachIndexed { groupIdx, group ->
                for (i in 0 until group.length) {
                    if (!group.isTrackSupported(i)) continue
                    val fmt = group.getTrackFormat(i)
                    val lang = fmt.language?.ifBlank { null } ?: "und"
                    add(
                        PlayerTrackOption(
                            groupIndex = groupIdx,
                            trackIndex = i,
                            languageCode = lang,
                            label = formatLanguageLabel(fmt),
                            isSelected = group.isTrackSelected(i)
                        )
                    )
                }
            }
        }

        val subtitleOptions = buildList {
            val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
            textGroups.forEachIndexed { groupIdx, group ->
                for (i in 0 until group.length) {
                    if (!group.isTrackSupported(i)) continue
                    val fmt = group.getTrackFormat(i)
                    val lang = fmt.language?.ifBlank { null } ?: "und"
                    add(
                        PlayerTrackOption(
                            groupIndex = groupIdx,
                            trackIndex = i,
                            languageCode = lang,
                            label = formatLanguageLabel(fmt),
                            isSelected = group.isTrackSelected(i)
                        )
                    )
                }
            }
        }

        _state.update {
            it.copy(
                availableQualities = sortedQualities,
                availableAudioTracks = audioOptions,
                availableSubtitleTracks = subtitleOptions
            )
        }
    }

    private fun formatLanguageLabel(format: Format): String {
        val explicitLabel = format.label?.trim()?.takeIf { it.isNotEmpty() }
        val langCode = format.language?.trim()?.takeIf { it.isNotEmpty() && it != "und" }
        val displayLang = langCode?.let { Locale.forLanguageTag(it).displayLanguage.replaceFirstChar(Char::uppercase) }
        return when {
            explicitLabel != null && displayLang != null && !explicitLabel.contains(displayLang, ignoreCase = true) ->
                "$displayLang ($explicitLabel)"
            explicitLabel != null -> explicitLabel
            displayLang != null -> displayLang
            else -> "Track"
        }
    }
}
