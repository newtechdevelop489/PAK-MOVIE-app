package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.OfflineDownloadDoc
import com.example.data.firebase.WatchlistItemDoc
import com.example.data.streaming.DownloadTaskState
import com.example.data.streaming.DownloadTaskStatus
import com.example.data.streaming.OfflineMovieDownloadManager
import com.example.ui.components.ZpwPageHeader
import com.example.ui.navigation.ZpwDestination
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.horizontalContentPadding

@Composable
fun MyListScreen(
    windowClass: ZpwWindowClass,
    offlineDownloads: List<OfflineDownloadDoc> = emptyList(),
    watchlistItems: List<WatchlistItemDoc> = emptyList(),
    downloadTasks: Map<String, DownloadTaskState> = emptyMap(),
    localDownloadUsedBytes: Long = 0L,
    deviceFreeStorageBytes: Long = 0L,
    wifiOnlyDownloads: Boolean = false,
    onToggleWifiOnlyDownloads: (Boolean) -> Unit = {},
    onPauseDownload: (movieId: String) -> Unit = {},
    onCancelDownload: (movieId: String) -> Unit = {},
    onResumeOrRetryDownload: (DownloadTaskState) -> Unit = {},
    onClearCompletedDownloads: () -> Unit = {},
    onPlayOfflineMovie: (movieId: String) -> Unit = {},
    onRemoveOfflineDownload: (movieId: String, title: String) -> Unit = { _, _ -> },
    onRemoveWatchlistItem: (contentId: String) -> Unit = {},
    onNavigate: (ZpwDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val hPadding = horizontalContentPadding(windowClass)
    var activeFilter by rememberSaveable { mutableStateOf("All") }
    var sortByNewest by rememberSaveable { mutableStateOf(true) }

    val queueTasks = remember(downloadTasks, sortByNewest) {
        val list = downloadTasks.values.filter { it.status != DownloadTaskStatus.COMPLETED }
        if (sortByNewest) list.sortedByDescending { it.updatedAtMs } else list.sortedBy { it.title }
    }
    val completedList = remember(offlineDownloads, sortByNewest) {
        if (sortByNewest) offlineDownloads.sortedByDescending { it.downloadedAt?.seconds ?: 0L }
        else offlineDownloads.sortedBy { it.title }
    }

    val filteredQueue = remember(queueTasks, activeFilter) {
        when (activeFilter) {
            "Active" -> queueTasks.filter { it.status == DownloadTaskStatus.ACTIVE || it.status == DownloadTaskStatus.QUEUED }
            "Paused" -> queueTasks.filter { it.status == DownloadTaskStatus.PAUSED }
            "Failed" -> queueTasks.filter { it.status == DownloadTaskStatus.FAILED }
            "Completed", "Watchlist" -> emptyList()
            else -> queueTasks
        }
    }
    val showCompleted = activeFilter == "All" || activeFilter == "Completed"
    val showWatchlist = activeFilter == "All" || activeFilter == "Watchlist"
    val hasAnyContent = queueTasks.isNotEmpty() || completedList.isNotEmpty() || watchlistItems.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPadding, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1200.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            ZpwPageHeader(title = stringResource(R.string.mylist_title))

            // Downloads Manager Header Card: Storage + Wi-Fi-Only Toggle + Clear Completed
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("downloads_manager_summary_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.SdStorage, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(20.dp))
                            Column {
                                Text(
                                    text = "Downloads Manager",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.primaryText
                                )
                                val freeLabel = if (deviceFreeStorageBytes > 0L) {
                                    OfflineMovieDownloadManager.formatBytes(deviceFreeStorageBytes)
                                } else "Checking..."
                                Text(
                                    text = "Used: ${OfflineMovieDownloadManager.formatBytes(localDownloadUsedBytes)} · Free: $freeLabel · Online required to download",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText
                                )
                            }
                        }
                        if (completedList.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onClearCompletedDownloads,
                                border = BorderStroke(1.dp, Color(0xFFFF8888).copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("downloads_clear_completed_button")
                            ) {
                                Text("Clear All", color = Color(0xFFFF8888), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    HorizontalDivider(color = colors.hairlineBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Wifi, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Wi-Fi-only downloads",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.primaryText
                            )
                        }
                        Switch(
                            checked = wifiOnlyDownloads,
                            onCheckedChange = onToggleWifiOnlyDownloads,
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald),
                            modifier = Modifier.testTag("downloads_wifi_only_switch")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("All", "Active", "Paused", "Failed", "Completed", "Watchlist").forEach { chip ->
                            FilterChip(
                                selected = activeFilter == chip,
                                onClick = { activeFilter = chip },
                                label = { Text(chip, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                                    selectedLabelColor = colors.primaryText
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("downloads_filter_${chip.lowercase()}")
                            )
                        }
                        FilterChip(
                            selected = !sortByNewest,
                            onClick = { sortByNewest = !sortByNewest },
                            label = { Text(if (sortByNewest) "Sort: Newest" else "Sort: Name", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("downloads_sort_toggle")
                        )
                    }
                }
            }

            // Active / Paused / Failed Queue
            if (filteredQueue.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Download Queue (${filteredQueue.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    filteredQueue.forEach { task ->
                        DownloadQueueCard(
                            task = task,
                            onPause = { onPauseDownload(task.movieId) },
                            onResumeOrRetry = { onResumeOrRetryDownload(task) },
                            onCancel = { onCancelDownload(task.movieId) }
                        )
                    }
                }
            }

            // Completed Offline Downloads
            if (showCompleted && completedList.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "${stringResource(R.string.mylist_offline_heading)} (${completedList.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    completedList.forEach { dl ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.secondarySurface,
                            border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offline_download_item_${dl.movieId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudDone,
                                        contentDescription = null,
                                        tint = colors.emeraldGlow
                                    )
                                    Column {
                                        Text(
                                            text = dl.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.primaryText
                                        )
                                        Text(
                                            text = "${dl.qualityLabel} · ${OfflineMovieDownloadManager.formatBytes(dl.sizeBytes)} · Local verified",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Button(
                                        onClick = { onPlayOfflineMovie(dl.movieId) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Play")
                                    }
                                    IconButton(
                                        onClick = { onRemoveOfflineDownload(dl.movieId, dl.title) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.action_remove_download),
                                            tint = Color(0xFFFF8888)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Saved Watchlist
            if (showWatchlist && watchlistItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "${stringResource(R.string.mylist_saved_heading)} (${watchlistItems.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    watchlistItems.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.secondarySurface,
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("watchlist_item_${item.contentId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkAdded,
                                        contentDescription = null,
                                        tint = colors.emeraldGlow
                                    )
                                    Column {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.primaryText
                                        )
                                        Text(
                                            text = "${item.pillar} · ${item.genre} · ${item.formatLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Button(
                                        onClick = { onPlayOfflineMovie(item.contentId) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Watch")
                                    }
                                    IconButton(
                                        onClick = { onRemoveWatchlistItem(item.contentId) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Remove from My List",
                                            tint = Color(0xFFFF8888)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!hasAnyContent) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkBorder,
                        contentDescription = stringResource(R.string.nav_my_list),
                        tint = colors.secondaryText,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = stringResource(R.string.mylist_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryText,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.mylist_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 380.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = { onNavigate(ZpwDestination.Explore) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("mylist_explore_button"),
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primaryText,
                            contentColor = colors.primaryBackground
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.action_explore_titles),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (windowClass == ZpwWindowClass.Compact) 96.dp else 16.dp))
        }
    }
}

@Composable
private fun DownloadQueueCard(
    task: DownloadTaskState,
    onPause: () -> Unit,
    onResumeOrRetry: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = ZpwTheme.colors
    val statusColor = when (task.status) {
        DownloadTaskStatus.ACTIVE -> colors.emeraldGlow
        DownloadTaskStatus.PAUSED -> colors.gold
        DownloadTaskStatus.FAILED -> Color(0xFFFF8888)
        else -> colors.secondaryText
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("download_queue_item_${task.movieId}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(task.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                    val speedStr = if (task.speedBytesPerSec > 0L) "${OfflineMovieDownloadManager.formatBytes(task.speedBytesPerSec)}/s" else ""
                    val etaStr = OfflineMovieDownloadManager.formatEta(task.etaSeconds)
                    val sizeStr = if (task.totalBytes > 0L) {
                        "${OfflineMovieDownloadManager.formatBytes(task.downloadedBytes)} / ${OfflineMovieDownloadManager.formatBytes(task.totalBytes)}"
                    } else if (task.downloadedBytes > 0L) {
                        OfflineMovieDownloadManager.formatBytes(task.downloadedBytes)
                    } else "Preparing..."
                    Text(
                        text = listOf(task.status.label, task.qualityLabel, sizeStr, speedStr, etaStr).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }
                Row {
                    if (task.status == DownloadTaskStatus.ACTIVE) {
                        IconButton(onClick = onPause, modifier = Modifier.testTag("download_pause_${task.movieId}")) {
                            Icon(Icons.Outlined.Pause, contentDescription = "Pause download", tint = colors.gold)
                        }
                    } else if (task.status == DownloadTaskStatus.PAUSED || task.status == DownloadTaskStatus.FAILED) {
                        IconButton(onClick = onResumeOrRetry, modifier = Modifier.testTag("download_retry_${task.movieId}")) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Resume or retry download", tint = colors.emeraldGlow)
                        }
                    }
                    IconButton(onClick = onCancel, modifier = Modifier.testTag("download_cancel_${task.movieId}")) {
                        Icon(Icons.Outlined.Cancel, contentDescription = "Cancel download", tint = Color(0xFFFF8888))
                    }
                }
            }
            if (task.status == DownloadTaskStatus.ACTIVE && task.totalBytes > 0L) {
                LinearProgressIndicator(
                    progress = { task.progressFraction },
                    color = colors.emeraldGlow,
                    trackColor = colors.hairlineBorder,
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (task.status == DownloadTaskStatus.ACTIVE) {
                LinearProgressIndicator(
                    color = colors.emeraldGlow,
                    trackColor = colors.hairlineBorder,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            task.errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFB4B4))
            }
        }
    }
}
