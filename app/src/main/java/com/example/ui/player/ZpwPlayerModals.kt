package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SeriesEpisodeDto
import com.example.player.PlayerPlaybackUiState
import com.example.player.PlayerRenditionOption
import com.example.player.PlayerTrackOption
import com.example.player.SubtitleAppearanceSettings
import com.example.player.SubtitleBackgroundPreset
import com.example.player.SubtitleSizePreset
import com.example.ui.theme.ZpwTheme

@Composable
fun ZpwTracksAndQualityModal(
    state: PlayerPlaybackUiState,
    isLandscape: Boolean,
    onSelectQuality: (Int?) -> Unit,
    onSelectMaxHd: () -> Unit = {},
    onSelectAudio: (PlayerTrackOption) -> Unit,
    onSelectSubtitle: (PlayerTrackOption?) -> Unit,
    onUpdateSubtitleAppearance: (SubtitleAppearanceSettings) -> Unit,
    autoPlayNextEnabled: Boolean = true,
    onSubtitleDelayChange: (Long) -> Unit = {},
    onToggleAutoPlayNext: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val colors = ZpwTheme.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("player_tracks_modal")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.player_audio_and_subtitles),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryText
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("player_modal_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = colors.primaryText
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    QualityColumn(
                        qualities = state.availableQualities,
                        selectedHeight = state.selectedQualityHeightPx,
                        isMaxHdSelected = state.isMaxHdModeSelected,
                        maxHdReport = state.maxHdReport,
                        onSelectQuality = onSelectQuality,
                        onSelectMaxHd = onSelectMaxHd,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    )
                    AudioColumn(
                        tracks = state.availableAudioTracks,
                        onSelectAudio = onSelectAudio,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    )
                    SubtitleColumn(
                        tracks = state.availableSubtitleTracks,
                        appearance = state.subtitleAppearance,
                        subtitleDelayMs = state.subtitleDelayMs,
                        autoPlayNextEnabled = autoPlayNextEnabled,
                        onSelectSubtitle = onSelectSubtitle,
                        onUpdateAppearance = onUpdateSubtitleAppearance,
                        onSubtitleDelayChange = onSubtitleDelayChange,
                        onToggleAutoPlayNext = onToggleAutoPlayNext,
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    QualityColumn(
                        qualities = state.availableQualities,
                        selectedHeight = state.selectedQualityHeightPx,
                        isMaxHdSelected = state.isMaxHdModeSelected,
                        maxHdReport = state.maxHdReport,
                        onSelectQuality = onSelectQuality,
                        onSelectMaxHd = onSelectMaxHd,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AudioColumn(
                        tracks = state.availableAudioTracks,
                        onSelectAudio = onSelectAudio,
                        modifier = Modifier.fillMaxWidth()
                    )
                    SubtitleColumn(
                        tracks = state.availableSubtitleTracks,
                        appearance = state.subtitleAppearance,
                        subtitleDelayMs = state.subtitleDelayMs,
                        autoPlayNextEnabled = autoPlayNextEnabled,
                        onSelectSubtitle = onSelectSubtitle,
                        onUpdateAppearance = onUpdateSubtitleAppearance,
                        onSubtitleDelayChange = onSubtitleDelayChange,
                        onToggleAutoPlayNext = onToggleAutoPlayNext,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun QualityColumn(
    qualities: List<PlayerRenditionOption>,
    selectedHeight: Int?,
    isMaxHdSelected: Boolean,
    maxHdReport: com.example.player.MaxHdCapabilityReport?,
    onSelectQuality: (Int?) -> Unit,
    onSelectMaxHd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ModalColumnHeader(title = stringResource(R.string.player_quality))
        if (maxHdReport != null) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colors.emerald.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_max_hd_capability_card")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Max HD Ready: ${maxHdReport.effectiveQualityBadge}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.emeraldGlow
                    )
                    Text(
                        text = "${maxHdReport.deviceHardwareLabel} · ${maxHdReport.transportLabel}${maxHdReport.wifiLinkMbps?.let { " (${it} Mbps)" } ?: ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primaryText
                    )
                    Text(
                        text = maxHdReport.reasonSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText
                    )
                }
            }
        }
        val hasMaxHdEntry = qualities.any { it.isMaxHd }
        if (!hasMaxHdEntry) {
            val badge = maxHdReport?.maxHdShortBadge ?: "HD"
            EmeraldCheckOptionRow(
                label = "Max HD · $badge (Device & Wi-Fi)",
                selected = isMaxHdSelected,
                onClick = onSelectMaxHd,
                testTag = "quality_option_max_hd"
            )
        }
        qualities.forEach { option ->
            val selected = when {
                option.isMaxHd -> isMaxHdSelected
                option.isAuto -> !isMaxHdSelected && selectedHeight == null
                else -> !isMaxHdSelected && selectedHeight == option.heightPx
            }
            EmeraldCheckOptionRow(
                label = option.label,
                selected = selected,
                onClick = { if (option.isMaxHd) onSelectMaxHd() else onSelectQuality(option.heightPx) },
                testTag = when {
                    option.isMaxHd -> "quality_option_max_hd"
                    else -> "quality_option_${option.heightPx ?: "auto"}"
                }
            )
        }
    }
}

@Composable
private fun AudioColumn(
    tracks: List<PlayerTrackOption>,
    onSelectAudio: (PlayerTrackOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ModalColumnHeader(title = stringResource(R.string.player_audio))
        if (tracks.isEmpty()) {
            Text(
                text = "Default stream audio",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryText,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            tracks.forEach { track ->
                EmeraldCheckOptionRow(
                    label = track.label,
                    selected = track.isSelected,
                    onClick = { onSelectAudio(track) },
                    testTag = "audio_option_${track.languageCode}_${track.trackIndex}"
                )
            }
        }
    }
}

@Composable
private fun SubtitleColumn(
    tracks: List<PlayerTrackOption>,
    appearance: SubtitleAppearanceSettings,
    subtitleDelayMs: Long,
    autoPlayNextEnabled: Boolean,
    onSelectSubtitle: (PlayerTrackOption?) -> Unit,
    onUpdateAppearance: (SubtitleAppearanceSettings) -> Unit,
    onSubtitleDelayChange: (Long) -> Unit,
    onToggleAutoPlayNext: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val noneSelected = tracks.none { it.isSelected }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ModalColumnHeader(title = stringResource(R.string.player_subtitles))
        EmeraldCheckOptionRow(
            label = stringResource(R.string.player_subtitle_off),
            selected = noneSelected,
            onClick = { onSelectSubtitle(null) },
            testTag = "subtitle_option_off"
        )
        tracks.forEach { track ->
            EmeraldCheckOptionRow(
                label = track.label,
                selected = track.isSelected,
                onClick = { onSelectSubtitle(track) },
                testTag = "subtitle_option_${track.languageCode}_${track.trackIndex}"
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.player_subtitle_style),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = colors.secondaryText
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SubtitleSizePreset.entries) { sizePreset ->
                val active = appearance.sizePreset == sizePreset
                StyleChoiceChip(
                    label = sizePreset.label,
                    selected = active,
                    onClick = { onUpdateAppearance(appearance.copy(sizePreset = sizePreset)) }
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SubtitleBackgroundPreset.entries) { bgPreset ->
                val active = appearance.backgroundPreset == bgPreset
                StyleChoiceChip(
                    label = bgPreset.label,
                    selected = active,
                    onClick = { onUpdateAppearance(appearance.copy(backgroundPreset = bgPreset)) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Subtitle Sync Delay",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.secondaryText
            )
            Text(
                text = String.format(java.util.Locale.US, "%+.1fs", subtitleDelayMs / 1000f),
                style = MaterialTheme.typography.labelMedium,
                color = colors.emeraldGlow
            )
        }
        androidx.compose.material3.Slider(
            value = subtitleDelayMs.toFloat(),
            onValueChange = { onSubtitleDelayChange((it / 100f).toLong() * 100L) },
            valueRange = -2000f..2000f,
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = colors.emeraldGlow,
                activeTrackColor = colors.emeraldGlow
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("subtitle_sync_delay_slider")
        )
        EmeraldCheckOptionRow(
            label = "Auto-Play Next Recommended Movie",
            selected = autoPlayNextEnabled,
            onClick = { onToggleAutoPlayNext(!autoPlayNextEnabled) },
            testTag = "player_autoplay_next_toggle"
        )
    }
}

@Composable
private fun ModalColumnHeader(title: String) {
    val colors = ZpwTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.primaryText
        )
        HorizontalDivider(color = colors.primaryText.copy(alpha = 0.22f), thickness = 1.dp)
    }
}

@Composable
private fun EmeraldCheckOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = ZpwTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (selected) colors.emerald.copy(alpha = 0.16f) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(
                    width = 1.6.dp,
                    color = if (selected) colors.emerald else colors.primaryText.copy(alpha = 0.55f)
                ),
                modifier = Modifier.size(24.dp)
            ) {
                if (selected) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.emerald,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) colors.primaryText else colors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StyleChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = ZpwTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) colors.emerald.copy(alpha = 0.2f) else colors.elevatedSurface,
        border = BorderStroke(1.dp, if (selected) colors.emerald else colors.hairlineBorder),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.primaryText else colors.secondaryText
            )
        }
    }
}

@Composable
fun ZpwPlaybackSpeedModal(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ZpwTheme.colors
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
            .clickable(onClick = onDismiss)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .clickable(enabled = false, onClick = {})
                .padding(4.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Playback Speed",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = colors.primaryText
                        )
                    }
                }
                speeds.forEach { spd ->
                    val active = kotlin.math.abs(currentSpeed - spd) < 0.01f
                    EmeraldCheckOptionRow(
                        label = "${spd}x" + if (spd == 1.0f) " (Normal)" else "",
                        selected = active,
                        onClick = {
                            onSelectSpeed(spd)
                            onDismiss()
                        },
                        testTag = "speed_option_$spd"
                    )
                }
            }
        }
    }
}

@Composable
fun ZpwEpisodesModal(
    episodes: List<SeriesEpisodeDto>,
    activeEpisodeId: String?,
    onSelectEpisode: (SeriesEpisodeDto) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ZpwTheme.colors
    val seasons = remember(episodes) { episodes.map { it.seasonNumber }.distinct().sorted() }
    val initialSeason = remember(episodes, activeEpisodeId) {
        episodes.firstOrNull { it.id == activeEpisodeId }?.seasonNumber ?: seasons.firstOrNull() ?: 1
    }
    var selectedSeason by remember { mutableIntStateOf(initialSeason) }
    val filtered = remember(episodes, selectedSeason) {
        episodes.filter { it.seasonNumber == selectedSeason }.sortedBy { it.episodeNumber }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("player_episodes_modal")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.player_episodes),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = colors.primaryText
                    )
                }
            }

            if (seasons.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    items(seasons) { sNum ->
                        StyleChoiceChip(
                            label = "Season $sNum",
                            selected = selectedSeason == sNum,
                            onClick = { selectedSeason = sNum }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { ep ->
                    val isCurrent = ep.id == activeEpisodeId
                    Surface(
                        onClick = {
                            onSelectEpisode(ep)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCurrent) colors.emerald.copy(alpha = 0.16f) else colors.secondarySurface,
                        border = BorderStroke(1.dp, if (isCurrent) colors.emerald else colors.hairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "S${ep.seasonNumber}:E${ep.episodeNumber} · ${ep.title}",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val mins = (ep.durationSeconds / 60.0).toInt()
                                if (mins > 0) {
                                    Text(
                                        text = "${mins}m",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.action_play),
                                tint = if (isCurrent) colors.emerald else colors.primaryText
                            )
                        }
                    }
                }
            }
        }
    }
}
