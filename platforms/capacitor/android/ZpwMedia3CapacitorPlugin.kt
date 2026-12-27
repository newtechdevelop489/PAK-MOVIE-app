package com.example.capacitor

import com.example.data.model.PlaybackAuthorizationDto
import com.example.data.model.ResumeSessionDto
import com.example.data.model.SubtitleTrackDto
import com.example.player.PlayerTrackOption
import com.example.player.ZpwMedia3Controller
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Capacitor Native Android Bridge for ZINDAPAKWATCH.
 * Delegates all HLS streaming, ABR track switching, WebVTT subtitles, and progress sync
 * to the native AndroidX Media3 [ZpwMedia3Controller].
 *
 * Host requirement: include `@capacitor/android` in a Capacitor-wrapped Android build.
 */
@CapacitorPlugin(name = "ZpwMedia3Player")
class ZpwMedia3CapacitorPlugin : Plugin() {
    private val pluginScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var controller: ZpwMedia3Controller? = null

    override fun load() {
        val ctrl = ZpwMedia3Controller(
            context = context,
            scope = pluginScope,
            onSyncProgress = { sync ->
                val data = JSObject().apply {
                    put("videoAssetId", sync.videoAssetId)
                    put("positionSeconds", sync.positionSeconds)
                    put("durationSeconds", sync.durationSeconds)
                }
                notifyListeners("progressSync", data)
            }
        )
        controller = ctrl

        pluginScope.launch {
            ctrl.state.collectLatest { state ->
                val payload = JSObject().apply {
                    put("isPlaying", state.isPlaying)
                    put("isBuffering", state.isBuffering)
                    put("positionMs", state.positionMs)
                    put("durationMs", state.durationMs)
                    put("playbackError", state.playbackError)
                }
                notifyListeners("playbackStateChanged", payload)
            }
        }
    }

    @PluginMethod
    fun loadStream(call: PluginCall) {
        val manifestUrl = call.getString("hlsManifestUrl").orEmpty()
        val videoAssetId = call.getString("videoAssetId").orEmpty()
        val contentId = call.getString("contentId") ?: videoAssetId
        val resumeSec = call.getDouble("resumePositionSeconds") ?: 0.0

        val subsArray = call.getArray("subtitles")
        val subs = buildList {
            if (subsArray != null) {
                for (i in 0 until subsArray.length()) {
                    val obj = subsArray.optJSONObject(i) ?: continue
                    add(
                        SubtitleTrackDto(
                            id = obj.optString("id"),
                            languageCode = obj.optString("languageCode"),
                            label = obj.optString("label"),
                            vttUrl = obj.optString("vttUrl"),
                            isDefault = obj.optBoolean("isDefault", false)
                        )
                    )
                }
            }
        }

        val auth = PlaybackAuthorizationDto(
            videoAssetId = videoAssetId,
            hlsManifestUrl = manifestUrl,
            playbackTokenExpiresInSeconds = 3600,
            thumbnailUrl = null,
            durationSeconds = 0.0,
            subtitles = subs,
            audioTracks = emptyList(),
            resumeSession = if (resumeSec > 0) ResumeSessionDto(resumeSec, 0f) else null
        )

        pluginScope.launch {
            controller?.loadAuthorizedStream(auth, contentId = contentId)
            call.resolve()
        }
    }

    @PluginMethod
    fun play(call: PluginCall) {
        pluginScope.launch {
            if (controller?.state?.value?.isPlaying == false) {
                controller?.togglePlayPause()
            }
            call.resolve()
        }
    }

    @PluginMethod
    fun pause(call: PluginCall) {
        pluginScope.launch {
            controller?.pauseForBackground()
            call.resolve()
        }
    }

    @PluginMethod
    fun seekTo(call: PluginCall) {
        val posMs = call.getLong("positionMs") ?: 0L
        pluginScope.launch {
            controller?.seekTo(posMs)
            call.resolve()
        }
    }

    @PluginMethod
    fun setPlaybackSpeed(call: PluginCall) {
        val speed = call.getFloat("speed") ?: 1.0f
        pluginScope.launch {
            controller?.setPlaybackSpeed(speed)
            call.resolve()
        }
    }

    @PluginMethod
    fun selectQuality(call: PluginCall) {
        val heightPx = call.getInt("heightPx")
        pluginScope.launch {
            controller?.selectQuality(heightPx)
            call.resolve()
        }
    }

    @PluginMethod
    fun selectAudioTrack(call: PluginCall) {
        val groupIdx = call.getInt("groupIndex") ?: 0
        val trackIdx = call.getInt("trackIndex") ?: 0
        pluginScope.launch {
            controller?.selectAudioTrack(PlayerTrackOption(groupIdx, trackIdx, "", "", false))
            call.resolve()
        }
    }

    @PluginMethod
    fun selectSubtitleTrack(call: PluginCall) {
        val groupIdx = call.getInt("groupIndex")
        val trackIdx = call.getInt("trackIndex")
        pluginScope.launch {
            if (groupIdx == null || trackIdx == null) {
                controller?.selectSubtitleTrack(null)
            } else {
                controller?.selectSubtitleTrack(PlayerTrackOption(groupIdx, trackIdx, "", "", false))
            }
            call.resolve()
        }
    }

    @PluginMethod
    fun release(call: PluginCall) {
        pluginScope.launch {
            controller?.release(syncFinalProgress = true)
            controller = null
            call.resolve()
        }
    }
}
