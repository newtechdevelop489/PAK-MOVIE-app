package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Airplay
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.player.CastProtocol
import com.example.player.ZpwTvCastHelpers
import com.example.player.ZpwTvCastManager
import com.example.ui.theme.ZpwTheme
import kotlin.math.roundToInt

/**
 * Interactive TV Casting bottom sheet wired to real Android [ZpwTvCastManager]:
 * - Live discovery of nearby Chromecast / Google TV (`_googlecast._tcp.`),
 *   Apple AirPlay / Apple TV (`_airplay._tcp.`), UPnP/DLNA Smart TVs (SSDP),
 *   Miracast / Wireless Displays (MediaRouter), and HDMI external displays.
 * - Zero fake/simulated devices.
 * - Interactive playback controls (Play/Pause, Seek -10s/+10s, progress slider,
 *   Mute/Unmute, Volume slider, Disconnect) synced with active playback and
 *   real UPnP/DLNA AVTransport SOAP commands when available.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZpwTvCastSheet(
    title: String,
    streamUrl: String,
    castManager: ZpwTvCastManager,
    onFeedback: (String) -> Unit,
    onDismiss: () -> Unit,
    hasActivePlayback: Boolean = false,
    isPlaying: Boolean = false,
    positionMs: Long = 0L,
    durationMs: Long = 0L,
    volumeRatio: Float = 0.7f,
    isMuted: Boolean = false,
    onTogglePlayPause: (() -> Unit)? = null,
    onSeekBy: ((Long) -> Unit)? = null,
    onSeekTo: ((Long) -> Unit)? = null,
    onVolumeChange: ((Float) -> Unit)? = null,
    onToggleMute: (() -> Unit)? = null
) {
    val colors = ZpwTheme.colors
    val context = LocalContext.current
    val castState = castManager.state.collectAsStateWithLifecycle().value
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hasValidStreamUrl = ZpwTvCastHelpers.validHttpsStreamUrlOrNull(streamUrl) != null

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubMs by remember { mutableFloatStateOf(positionMs.toFloat()) }
    var localVolume by remember(volumeRatio) { mutableFloatStateOf(volumeRatio.coerceIn(0f, 1f)) }
    val showPlaybackControls = (hasActivePlayback && onTogglePlayPause != null) || castState.hasDirectDlnaControl

    DisposableEffect(castManager) {
        castManager.startScanning()
        onDispose { castManager.stopScanning() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.secondarySurface,
        contentColor = colors.primaryText,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.testTag("tv_cast_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.emerald.copy(alpha = 0.2f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (castState.isCasting) Icons.Outlined.CastConnected else Icons.Outlined.Cast,
                                contentDescription = "Cast to TV",
                                tint = colors.emeraldGlow,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (castState.isCasting) "Connected to TV" else "Cast to Smart TV",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { castManager.refreshRoutes() },
                    modifier = Modifier.testTag("tv_cast_rescan_btn")
                ) {
                    if (castState.isLanScanning) {
                        CircularProgressIndicator(
                            color = colors.emeraldGlow,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Rescan TV devices",
                            tint = colors.emeraldGlow
                        )
                    }
                }
            }

            // Supported Protocols Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Chromecast", "AirPlay", "DLNA", "Miracast").forEach { proto ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.elevatedSurface,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Text(
                            text = proto,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Connected Device Banner
            if (castState.isCasting) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.emerald.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = castState.connectedRouteName.orEmpty(),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.emeraldGlow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${castState.connectedProtocol?.label ?: "TV"} · ${
                                    if (castState.hasDirectDlnaControl) "Direct remote active" else "Active cast target"
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { onFeedback(castManager.disconnect()) },
                            border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tv_cast_disconnect_btn")
                        ) {
                            Text("Disconnect", color = colors.primaryText)
                        }
                    }
                }
            }

            // Interactive Cast Playback Controls
            if (showPlaybackControls) {
                val safeDuration = durationMs.coerceAtLeast(1L)
                val shownPos = if (isScrubbing) scrubMs.toLong() else positionMs.coerceIn(0L, safeDuration)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.elevatedSurface,
                    border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tv_cast_controls_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (castState.isCasting) "TV Remote Controls" else "Playback Controls",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primaryText
                            )
                            Text(
                                text = "${ZpwTvCastHelpers.formatCastTimeMs(shownPos)} / ${ZpwTvCastHelpers.formatCastTimeMs(durationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.emeraldGlow
                            )
                        }

                        if (durationMs > 0L) {
                            Slider(
                                value = shownPos.toFloat().coerceIn(0f, safeDuration.toFloat()),
                                onValueChange = {
                                    isScrubbing = true
                                    scrubMs = it
                                },
                                onValueChangeFinished = {
                                    val target = scrubMs.toLong().coerceIn(0L, safeDuration)
                                    onSeekTo?.invoke(target)
                                    if (castState.hasDirectDlnaControl) {
                                        castManager.dispatchDlnaSeekTo(target)
                                    }
                                    isScrubbing = false
                                },
                                valueRange = 0f..safeDuration.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.emeraldGlow,
                                    activeTrackColor = colors.emerald,
                                    inactiveTrackColor = colors.hairlineBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tv_cast_progress_slider")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    val target = (positionMs - 10_000L).coerceAtLeast(0L)
                                    onSeekBy?.invoke(-10_000L)
                                    if (castState.hasDirectDlnaControl) {
                                        castManager.dispatchDlnaSeekTo(target)
                                    }
                                },
                                modifier = Modifier.testTag("tv_cast_seek_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay10,
                                    contentDescription = "Rewind 10 seconds",
                                    tint = colors.primaryText,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Surface(
                                onClick = {
                                    if (castState.hasDirectDlnaControl) {
                                        if (isPlaying) castManager.dispatchDlnaPause() else castManager.dispatchDlnaPlay()
                                    }
                                    onTogglePlayPause?.invoke()
                                },
                                shape = CircleShape,
                                color = colors.emerald,
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("tv_cast_play_pause_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            IconButton(
                                onClick = {
                                    val target = if (durationMs > 0L) {
                                        (positionMs + 10_000L).coerceAtMost(durationMs)
                                    } else {
                                        positionMs + 10_000L
                                    }
                                    onSeekBy?.invoke(10_000L)
                                    if (castState.hasDirectDlnaControl) {
                                        castManager.dispatchDlnaSeekTo(target)
                                    }
                                },
                                modifier = Modifier.testTag("tv_cast_seek_forward_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward10,
                                    contentDescription = "Forward 10 seconds",
                                    tint = colors.primaryText,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        // Volume Slider + Mute Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    onToggleMute?.invoke()
                                    if (castState.hasDirectDlnaControl) {
                                        castManager.dispatchDlnaVolume(if (isMuted) localVolume else 0f)
                                    }
                                },
                                modifier = Modifier.testTag("tv_cast_mute_btn")
                            ) {
                                Icon(
                                    imageVector = if (isMuted || localVolume <= 0.01f) {
                                        Icons.AutoMirrored.Rounded.VolumeOff
                                    } else {
                                        Icons.AutoMirrored.Rounded.VolumeUp
                                    },
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = if (isMuted) colors.gold else colors.emeraldGlow
                                )
                            }
                            Slider(
                                value = if (isMuted) 0f else localVolume,
                                onValueChange = { value ->
                                    localVolume = value.coerceIn(0f, 1f)
                                    onVolumeChange?.invoke(localVolume)
                                },
                                onValueChangeFinished = {
                                    if (castState.hasDirectDlnaControl) {
                                        castManager.dispatchDlnaVolume(localVolume)
                                    }
                                },
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.emeraldGlow,
                                    activeTrackColor = colors.emerald,
                                    inactiveTrackColor = colors.hairlineBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tv_cast_volume_slider")
                            )
                            Text(
                                text = "${((if (isMuted) 0f else localVolume) * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText,
                                modifier = Modifier.width(38.dp)
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.elevatedSurface.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tip: Start playback to unlock live TV remote controls (Play/Pause, Seek ±10s, Volume & Mute) inside this sheet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Discovered Devices Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Nearby Smart TVs & Displays",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryText
                )
                if (castState.isLanScanning) {
                    Text(
                        text = "Scanning Wi-Fi…",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.emeraldGlow
                    )
                }
            }

            if (castState.routes.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.elevatedSurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (castState.isLanScanning) {
                                "Searching Wi-Fi for Chromecast, AirPlay & DLNA…"
                            } else {
                                "No nearby Smart TVs detected yet"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primaryText
                        )
                        Text(
                            text = "Connect your phone and TV (Chromecast, Google TV, Apple AirPlay, Samsung/LG/Sony DLNA, Fire TV, or Roku) to the same Wi-Fi, then tap Rescan or use the options below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                }
            } else {
                castState.routes.forEach { route ->
                    val routeIcon = when (route.protocol) {
                        CastProtocol.AIRPLAY -> Icons.Outlined.Airplay
                        CastProtocol.HDMI, CastProtocol.DLNA -> Icons.Outlined.Tv
                        else -> Icons.Outlined.Cast
                    }
                    Surface(
                        onClick = {
                            if (route.isSelected) {
                                onFeedback(castManager.disconnect())
                            } else {
                                castManager.connectRoute(
                                    routeId = route.id,
                                    title = title,
                                    streamUrl = streamUrl,
                                    onResult = onFeedback
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (route.isSelected) colors.emerald.copy(alpha = 0.16f) else colors.elevatedSurface,
                        border = BorderStroke(
                            1.dp,
                            if (route.isSelected) colors.emeraldGlow else colors.hairlineBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("tv_cast_route_${route.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = routeIcon,
                                contentDescription = route.protocol.label,
                                tint = if (route.isSelected) colors.emeraldGlow else colors.primaryText,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = route.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = colors.emerald.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = route.protocol.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.emeraldGlow,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = route.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = if (route.isSelected) "Connected" else "Cast",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (route.isSelected) colors.emeraldGlow else colors.primaryText
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.hairlineBorder)

            // Universal device casting options
            Button(
                onClick = {
                    val ok = castManager.openSystemCastSettings(context)
                    onFeedback(
                        if (ok) "Select your TV in Android Wireless Display / Cast Settings."
                        else "System Cast settings are unavailable on this device."
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.emerald,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("tv_cast_system_settings_btn")
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("System Cast & Wireless Display", style = MaterialTheme.typography.labelLarge)
            }

            if (hasValidStreamUrl) {
                OutlinedButton(
                    onClick = {
                        val ok = castManager.castViaExternalApp(context, title, streamUrl)
                        if (!ok) {
                            onFeedback("No external Cast/DLNA player app found. Try System Cast Settings.")
                        }
                    },
                    border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("tv_cast_external_app_btn")
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cast via External App (DLNA / Chromecast / AirPlay)", color = colors.primaryText)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val copied = castManager.copyStreamUrl(title, streamUrl)
                            onFeedback(
                                if (copied) "Stream URL copied for Smart TV browsers & Cast apps."
                                else "Unable to copy stream URL."
                            )
                        },
                        border = BorderStroke(1.dp, colors.hairlineBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tv_cast_copy_url_btn")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = colors.primaryText, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy URL", color = colors.primaryText)
                    }
                    OutlinedButton(
                        onClick = { castManager.shareTitleToTv(context, title, streamUrl) },
                        border = BorderStroke(1.dp, colors.hairlineBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tv_cast_share_btn")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, tint = colors.primaryText, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share", color = colors.primaryText)
                    }
                }
            }

            castState.lastError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.gold
                )
            }
            castState.lastMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.emeraldGlow
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
