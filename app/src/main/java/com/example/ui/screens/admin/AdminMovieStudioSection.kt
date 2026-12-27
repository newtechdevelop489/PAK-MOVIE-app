package com.example.ui.screens.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.firebase.MovieUploadJobDoc
import com.example.data.firebase.StudioPolicyDoc
import com.example.ui.theme.ZpwTheme
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminMovieStudioSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    var activeTab by rememberSaveable { mutableStateOf("Upload") }
    var showAdvancedSettings by rememberSaveable { mutableStateOf(false) }

    var batchHlsUrl by rememberSaveable { mutableStateOf("") }
    var batchHintTitle by rememberSaveable { mutableStateOf("") }
    var batchHintLanguage by rememberSaveable { mutableStateOf("Urdu") }
    var batchFileLabels by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }

    val multiVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            batchFileLabels = uris.mapIndexed { idx, uri ->
                uri.lastPathSegment?.substringAfterLast('/') ?: "movie_batch_${idx + 1}.mp4"
            }
        }
    }

    val studioTabs = listOf("Upload", "Queue", "Published", "Failed", "Storage", "History")
    val activeQueue = data.uploadJobs.filter { it.stage in setOf("queued", "validating", "analyzing_ai", "processing_hls", "paused", "ready") }
    val failedJobs = data.uploadJobs.filter { it.stage == "failed" || it.stage == "cancelled" }
    val publishedJobs = data.uploadJobs.filter { it.stage == "auto_published" }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Header & Global Auto-Publish Toggle
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "ZINDAPAKWATCH MOVIE STUDIO",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                        Text(
                            "Admin-only batch uploads · AI analysis · Independent processing · Auto-publish",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (data.studioPolicy.autoPublishEnabled) "Auto ON" else "Manual",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (data.studioPolicy.autoPublishEnabled) colors.emeraldGlow else colors.gold
                        )
                        Switch(
                            checked = data.studioPolicy.autoPublishEnabled,
                            onCheckedChange = { enabled ->
                                callbacks.onSaveStudioPolicy(data.studioPolicy.copy(autoPublishEnabled = enabled))
                            },
                            modifier = Modifier.testTag("studio_autopublish_switch")
                        )
                    }
                }
                Text(
                    "Movies-only rule enforced: standalone feature films, short films, and documentaries only. No series, anime, or episodes.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText
                )
                val guard = data.fileIntegrityReport.freeTierGuard
                val guardColor = when (guard.level) {
                    com.example.data.storage.QuotaGuardLevel.BLOCKED -> Color(0xFFFF6B6B)
                    com.example.data.storage.QuotaGuardLevel.WARNING -> colors.gold
                    com.example.data.storage.QuotaGuardLevel.OK -> colors.emeraldGlow
                }
                Text(
                    text = "Free-Tier Guard (${guard.level.name}): ${String.format(Locale.US, "%.1f%%", guard.usedPercent)} of ${data.storageQuotaPolicy.firestoreFreeLimitMb} MB tracked · SHA-256 verification active",
                    style = MaterialTheme.typography.labelSmall,
                    color = guardColor
                )
                if (activeQueue.isNotEmpty()) {
                    val totalPct = activeQueue.map { it.progressPercent }.average().toInt().coerceIn(0, 100)
                    Text("Total Active Batch Progress: $totalPct% (${activeQueue.size} job(s))", style = MaterialTheme.typography.labelSmall, color = colors.primaryText)
                    LinearProgressIndicator(
                        progress = { totalPct / 100f },
                        color = colors.emeraldGlow,
                        trackColor = colors.elevatedSurface,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Clean Navigation Tabs
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            studioTabs.forEach { tab ->
                val badge = when (tab) {
                    "Queue" -> " (${activeQueue.size})"
                    "Failed" -> if (failedJobs.isNotEmpty()) " (${failedJobs.size})" else ""
                    "Published" -> " (${publishedJobs.size})"
                    else -> ""
                }
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text("$tab$badge") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                        selectedLabelColor = colors.emeraldGlow
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        when (activeTab) {
            "Upload" -> {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Batch Movie Upload",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                        Text(
                            "Select up to 10 movie files per batch. Each movie validates, analyzes with Gemini AI (without inventing cast/director/dates), processes HLS assets, and auto-publishes independently.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )

                        OutlinedButton(
                            onClick = {
                                multiVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("studio_pick_batch_button")
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (batchFileLabels.isEmpty()) "Select Multiple Movie Files (Zero-Permission)"
                                else "${batchFileLabels.size} File(s) Selected"
                            )
                        }

                        if (batchFileLabels.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                batchFileLabels.forEach { name ->
                                    Text("• $name", style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = batchHintTitle,
                            onValueChange = { batchHintTitle = it },
                            label = { Text("Title hint (optional for single file)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = batchHintLanguage,
                            onValueChange = { batchHintLanguage = it },
                            label = { Text("Primary audio language") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = batchHlsUrl,
                            onValueChange = { batchHlsUrl = it },
                            label = { Text("Verified HTTPS HLS Manifest URL (optional override)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                val files = if (batchFileLabels.isEmpty()) {
                                    listOf(batchHintTitle.ifBlank { "Untitled_Movie" }.replace(" ", "_") + ".mp4")
                                } else batchFileLabels
                                callbacks.onStartBatchMovieUpload(files, batchHintTitle, batchHintLanguage, batchHlsUrl)
                                batchFileLabels = emptyList()
                                batchHintTitle = ""
                                batchHlsUrl = ""
                                activeTab = "Queue"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("studio_start_batch_button")
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Start Batch Analysis & Processing")
                        }

                        // Expandable advanced controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Advanced Studio Settings", style = MaterialTheme.typography.labelLarge, color = colors.secondaryText)
                            IconButton(onClick = { showAdvancedSettings = !showAdvancedSettings }) {
                                Icon(
                                    if (showAdvancedSettings) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = "Toggle Advanced Settings",
                                    tint = colors.secondaryText
                                )
                            }
                        }
                        AnimatedVisibility(visible = showAdvancedSettings) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                StudioSettingSwitch(
                                    label = "Keep Original Uploaded File",
                                    checked = data.studioPolicy.keepOriginalFile,
                                    onCheckedChange = { callbacks.onSaveStudioPolicy(data.studioPolicy.copy(keepOriginalFile = it)) }
                                )
                                StudioSettingSwitch(
                                    label = "Require Metadata Check before Auto-Publish",
                                    checked = data.studioPolicy.requireMetadataCheck,
                                    onCheckedChange = { callbacks.onSaveStudioPolicy(data.studioPolicy.copy(requireMetadataCheck = it)) }
                                )
                                StudioSettingSwitch(
                                    label = "Require Playback Validation before Auto-Publish",
                                    checked = data.studioPolicy.requirePlaybackValidation,
                                    onCheckedChange = { callbacks.onSaveStudioPolicy(data.studioPolicy.copy(requirePlaybackValidation = it)) }
                                )
                                Text(
                                    "Configured max single file: ${data.studioPolicy.maxSingleFileGb} GB (subject to actual storage & network limits; never claimed unlimited).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText
                                )
                            }
                        }
                    }
                }
            }

            "Queue" -> UploadJobsList(
                jobs = activeQueue,
                emptyText = "No active upload or processing jobs in queue.",
                callbacks = callbacks
            )

            "Published" -> UploadJobsList(
                jobs = publishedJobs,
                emptyText = "No auto-published Movie Studio jobs yet.",
                callbacks = callbacks
            )

            "Failed" -> UploadJobsList(
                jobs = failedJobs,
                emptyText = "Zero failed uploads. Remaining batch jobs always continue independently.",
                callbacks = callbacks
            )

            "Storage" -> {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Measured Storage Availability", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                        Text(
                            "Free device storage: ${String.format(Locale.US, "%.2f", data.availableStorageGb)} GB",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.emeraldGlow
                        )
                        Text(
                            "External cloud media transcoding/CDN (e.g. Cloudflare Stream / R2 / S3) is NOT connected yet in this client. Large multi-GB raw video hosting requires configuring those credentials server-side.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                        Text(
                            "Max policy target: ${data.studioPolicy.maxSingleFileGb} GB per file · Original retention: ${if (data.studioPolicy.keepOriginalFile) "Enabled" else "Off"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                    }
                }
            }

            "History" -> UploadJobsList(
                jobs = data.uploadJobs,
                emptyText = "Processing history is empty.",
                callbacks = callbacks
            )
        }
    }
}

@Composable
private fun StudioSettingSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = ZpwTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.primaryText, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun UploadJobsList(
    jobs: List<MovieUploadJobDoc>,
    emptyText: String,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    if (jobs.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(emptyText, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, modifier = Modifier.padding(16.dp))
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        jobs.forEach { job ->
            val stageColor = when (job.stage) {
                "auto_published", "ready" -> colors.emeraldGlow
                "failed", "cancelled" -> Color(0xFFFF8888)
                "paused" -> colors.gold
                else -> colors.primaryText
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = job.title.ifBlank { job.fileName },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText
                            )
                            Text(
                                text = "${job.fileName} · ${job.stage.uppercase(Locale.US)} (${job.progressPercent}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = stageColor
                            )
                        }
                        if (job.aiMetadataGenerated) {
                            Surface(shape = RoundedCornerShape(6.dp), color = colors.emerald.copy(alpha = 0.2f)) {
                                Text(
                                    "AI Draft",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.emeraldGlow,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (job.progressPercent / 100f).coerceIn(0f, 1f) },
                        color = stageColor,
                        trackColor = colors.elevatedSurface,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (job.synopsisDraft.isNotBlank()) {
                        Text(job.synopsisDraft, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                    }
                    if (job.missingMetadataNotes.isNotBlank()) {
                        Text("Missing verified metadata: ${job.missingMetadataNotes}", style = MaterialTheme.typography.labelSmall, color = colors.gold)
                    }
                    if (job.errorMessage.isNotBlank()) {
                        Text(job.errorMessage, style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF8888))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (job.stage in setOf("queued", "validating", "analyzing_ai", "processing_hls")) {
                            IconButton(onClick = { callbacks.onPauseUploadJob(job.id) }) {
                                Icon(Icons.Outlined.Pause, contentDescription = "Pause", tint = colors.gold)
                            }
                        }
                        if (job.stage == "paused" || job.stage == "failed") {
                            IconButton(onClick = { callbacks.onRetryUploadJob(job) }) {
                                Icon(if (job.stage == "paused") Icons.Outlined.PlayArrow else Icons.Outlined.Refresh, contentDescription = "Retry/Resume", tint = colors.emeraldGlow)
                            }
                        }
                        if (job.stage != "auto_published" && job.stage != "cancelled") {
                            IconButton(onClick = { callbacks.onCancelUploadJob(job.id) }) {
                                Icon(Icons.Outlined.Cancel, contentDescription = "Cancel", tint = Color(0xFFFF8888))
                            }
                        }
                    }
                }
            }
        }
    }
}
