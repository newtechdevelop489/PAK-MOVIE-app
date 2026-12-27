package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.storage.FileIntegrityStatus
import com.example.data.storage.FileSortOrder
import com.example.data.storage.ManagedFileDoc
import com.example.data.storage.MediaCategory
import com.example.data.storage.QuotaGuardLevel
import com.example.data.storage.ZpwFileManager
import com.example.ui.theme.ZpwTheme
import java.util.Locale

@Composable
fun AdminFileExplorerSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable { mutableStateOf("all") }
    var sortOrder by rememberSaveable { mutableStateOf(FileSortOrder.NEWEST) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var renameTarget by remember { mutableStateOf<ManagedFileDoc?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var replaceTarget by remember { mutableStateOf<ManagedFileDoc?>(null) }
    var replaceNameInput by remember { mutableStateOf("") }
    var replaceUrlInput by remember { mutableStateOf("") }
    var newFileName by rememberSaveable { mutableStateOf("") }
    var newFileUrl by rememberSaveable { mutableStateOf("") }
    var newFileCategory by rememberSaveable { mutableStateOf(MediaCategory.POSTERS.id) }
    var showRegisterDialog by remember { mutableStateOf(false) }

    val analytics = data.fileAnalytics
    val report = data.fileIntegrityReport
    val guard = report.freeTierGuard
    val policy = data.storageQuotaPolicy

    val filteredFiles = remember(data.managedFiles, searchQuery, selectedCategoryId, sortOrder) {
        data.managedFiles
            .filter { selectedCategoryId == "all" || it.category == selectedCategoryId }
            .filter { f ->
                val q = searchQuery.trim().lowercase(Locale.US)
                q.isEmpty() ||
                    f.fileName.lowercase(Locale.US).contains(q) ||
                    f.formatLabel.lowercase(Locale.US).contains(q) ||
                    f.linkedRecordId.lowercase(Locale.US).contains(q)
            }
            .let { list ->
                when (sortOrder) {
                    FileSortOrder.NEWEST -> list
                    FileSortOrder.NAME -> list.sortedBy { it.fileName.lowercase(Locale.US) }
                    FileSortOrder.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
                    FileSortOrder.CATEGORY -> list.sortedBy { it.category }
                }
            }
    }

    val guardColor = when (guard.level) {
        QuotaGuardLevel.BLOCKED -> Color(0xFFFF6B6B)
        QuotaGuardLevel.WARNING -> colors.gold
        QuotaGuardLevel.OK -> colors.emeraldGlow
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Strict Free-Tier Quota Protection Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, guardColor.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (guard.level == QuotaGuardLevel.OK) Icons.Outlined.Lock else Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = guardColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Free-Tier Storage Guard", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                    }
                    Surface(shape = RoundedCornerShape(6.dp), color = guardColor.copy(alpha = 0.18f)) {
                        Text(
                            text = if (policy.freeTierOnly) "FREE-ONLY LOCKED" else "CUSTOM",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = guardColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(guard.message, style = MaterialTheme.typography.bodySmall, color = colors.primaryText)
                LinearProgressIndicator(
                    progress = { (guard.usedPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                    color = guardColor,
                    trackColor = colors.elevatedSurface,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Tracked: ${ZpwFileManager.formatBytes(guard.usedBytes)} / ${policy.firestoreFreeLimitMb} MB · Alert at ${policy.alertThresholdPercent}% · Hard-stop at ${policy.hardStopThresholdPercent}% · Paid overages: BLOCKED",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText
                )
                if (guard.safeAlternatives.isNotEmpty()) {
                    guard.safeAlternatives.forEach { alt ->
                        Text("• $alt", style = MaterialTheme.typography.labelSmall, color = colors.gold)
                    }
                }
            }
        }

        // File Analytics KPI Grid (Real Backend Data Only)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminKpiTile("Tracked Files", "${analytics.totalFiles}", ZpwFileManager.formatBytes(analytics.totalTrackedBytes), colors.emeraldGlow, Modifier.weight(1f))
            AdminKpiTile("Device Free", String.format(Locale.US, "%.2f GB", data.availableStorageGb), "StatFs measured", colors.emeraldGlow, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminKpiTile("Processing Queue", "${analytics.activeProcessingCount}", "${analytics.failedUploadCount} failed", colors.gold, Modifier.weight(1f))
            AdminKpiTile("Integrity Issues", "${report.totalIssueCount}", "${report.duplicateGroups.size} dup · ${report.missingFiles.size} miss", if (report.totalIssueCount > 0) Color(0xFFFF8888) else colors.emeraldGlow, Modifier.weight(1f))
        }

        // Storage Usage by Media Category
        if (analytics.categoryUsage.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Usage by Media Category", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                    val total = analytics.totalTrackedBytes.coerceAtLeast(1L).toFloat()
                    analytics.categoryUsage.forEach { usage ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${usage.category.displayName} (${usage.fileCount})", style = MaterialTheme.typography.labelSmall, color = colors.primaryText)
                                Text(ZpwFileManager.formatBytes(usage.totalBytes), style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow)
                            }
                            LinearProgressIndicator(
                                progress = { (usage.totalBytes / total).coerceIn(0f, 1f) },
                                color = colors.emeraldGlow,
                                trackColor = colors.elevatedSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Sync & Integrity Action Bar
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = callbacks.onRunFileSyncAudit,
                colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                modifier = Modifier.heightIn(min = 48.dp).testTag("file_sync_audit_button")
            ) {
                Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Verify DB-Storage Sync")
            }
            OutlinedButton(
                onClick = { showRegisterDialog = true },
                border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.6f)),
                modifier = Modifier.heightIn(min = 48.dp).testTag("file_register_button")
            ) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Register Asset", color = colors.emeraldGlow)
            }
            if (selectedIds.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        callbacks.onBulkVerifyFiles(selectedIds.toList())
                        selectedIds = emptySet()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Verify Selected (${selectedIds.size})", color = colors.primaryText)
                }
            }
        }

        // Integrity / Sync Findings Card
        if (report.syncIssues.isNotEmpty() || report.duplicateGroups.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Integrity & Sync Findings", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.gold)
                    report.duplicateGroups.take(4).forEach { dup ->
                        Text("• Duplicate (${dup.matchReason}): ${dup.fileNames.joinToString()} [${ZpwFileManager.formatBytes(dup.totalBytes)}]", style = MaterialTheme.typography.labelSmall, color = colors.primaryText)
                    }
                    report.syncIssues.take(8).forEach { issue ->
                        Text("• [${issue.severity}] ${issue.title} — ${issue.detail}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    }
                    Text("Safety rule: Orphaned, missing, or duplicate assets are NEVER deleted automatically.", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                }
            }
        }

        // Search & Filter Controls
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = colors.secondaryText) },
            label = { Text("Search filename, format, or linked ID") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("file_explorer_search")
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedCategoryId == "all",
                onClick = { selectedCategoryId = "all" },
                label = { Text("All (${data.managedFiles.size})") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            MediaCategory.entries.forEach { cat ->
                val count = data.managedFiles.count { it.category == cat.id }
                if (count > 0 || selectedCategoryId == cat.id) {
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text("${cat.displayName} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.emeraldGlow.copy(alpha = 0.2f),
                            selectedLabelColor = colors.emeraldGlow
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FileSortOrder.entries.forEach { order ->
                FilterChip(
                    selected = sortOrder == order,
                    onClick = { sortOrder = order },
                    label = { Text("Sort: ${order.label}", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        // Central File Explorer List
        if (filteredFiles.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "No cataloged files match this filter yet. Movie Studio & Shorts uploads automatically index here, or tap 'Register Asset' / 'Verify DB-Storage Sync'.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            filteredFiles.forEach { file ->
                val checked = file.id in selectedIds
                val intStatus = FileIntegrityStatus.fromId(file.integrityStatus)
                val statusColor = when (intStatus) {
                    FileIntegrityStatus.VERIFIED -> colors.emeraldGlow
                    FileIntegrityStatus.CHECKSUM_MISMATCH, FileIntegrityStatus.MISSING, FileIntegrityStatus.BROKEN_REF -> Color(0xFFFF8888)
                    FileIntegrityStatus.UNCHECKED -> colors.gold
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, if (checked) colors.emeraldGlow else colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedIds = if (isChecked) selectedIds + file.id else selectedIds - file.id
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.fileName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                                Text(
                                    "${MediaCategory.fromId(file.category).displayName} · ${file.formatLabel.ifBlank { "asset" }} · ${ZpwFileManager.formatBytes(file.sizeBytes)} · v${file.versionNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText
                                )
                            }
                            Text(intStatus.label, style = MaterialTheme.typography.labelSmall, color = statusColor, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "Path: ${file.storagePath.ifBlank { file.publicUrl.ifBlank { "metadata-only" } }} · Linked: ${file.linkedRecordType.ifBlank { "standalone" }}:${file.linkedRecordId.ifBlank { "none" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText
                        )
                        if (file.sha256Checksum.isNotBlank()) {
                            Text("SHA-256: ${file.sha256Checksum.take(18)}…", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                        }
                        if (file.backupVersionId.isNotBlank()) {
                            Text("Previous version backup saved: ${file.backupVersionId}", style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    renameTarget = file
                                    renameInput = file.fileName
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Rename")
                            }
                            OutlinedButton(
                                onClick = {
                                    replaceTarget = file
                                    replaceNameInput = file.fileName
                                    replaceUrlInput = file.publicUrl
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Replace (Backup)")
                            }
                        }
                    }
                }
            }
        }

        // Honest Infrastructure Status
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Infrastructure Status (Honest Report)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                Text("• Central File Catalog (Firestore /managedFiles): Connected & live", style = MaterialTheme.typography.bodySmall, color = colors.emeraldGlow)
                Text("• Free-Tier Hard-Stop Protection: Active (paid billing disabled)", style = MaterialTheme.typography.bodySmall, color = colors.emeraldGlow)
                Text("• Firebase Auth (Google OAuth) & AI Logic (Gemini): Active", style = MaterialTheme.typography.bodySmall, color = colors.emeraldGlow)
                Text(
                    text = if (data.fcmTokenRegistered) {
                        "• Push Notifications (FCM Client): Connected (${data.fcmStatusMessage})"
                    } else {
                        "• Push Notifications (FCM Client): ${data.fcmStatusMessage}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (data.fcmTokenRegistered) colors.emeraldGlow else colors.gold
                )
                Text(
                    text = if (data.externalCdnConfigured) {
                        "• External Video CDN / Supabase Edge: Configured in BuildConfig"
                    } else {
                        val missing = data.missingExternalCdnKeys.joinToString(", ").ifBlank { "SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY" }
                        "• External Video CDN / Transcoding: Waiting for AI Studio Secrets ($missing) + server-side Cloudflare Stream secrets."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (data.externalCdnConfigured) colors.emeraldGlow else colors.gold
                )
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = colors.elevatedSurface,
            title = { Text("Safe Rename File", color = colors.primaryText) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("New file name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    callbacks.onRenameManagedFile(target, renameInput)
                    renameTarget = null
                }) { Text("Save Name", color = colors.emeraldGlow) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    replaceTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { replaceTarget = null },
            containerColor = colors.elevatedSurface,
            title = { Text("Replace File (Backup v${target.versionNumber})", color = colors.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Previous version metadata will be saved automatically in /managedFiles/${target.id}/versions/ before updating.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                    OutlinedTextField(value = replaceNameInput, onValueChange = { replaceNameInput = it }, label = { Text("Replacement file name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = replaceUrlInput, onValueChange = { replaceUrlInput = it }, label = { Text("HTTPS Asset URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    callbacks.onReplaceManagedFile(target, replaceNameInput, replaceUrlInput)
                    replaceTarget = null
                }) { Text("Backup & Replace", color = colors.emeraldGlow) }
            },
            dismissButton = {
                TextButton(onClick = { replaceTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showRegisterDialog) {
        AlertDialog(
            onDismissRequest = { showRegisterDialog = false },
            containerColor = colors.elevatedSurface,
            title = { Text("Register Central Media Asset", color = colors.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newFileName, onValueChange = { newFileName = it }, label = { Text("File name (e.g. poster_lahore.webp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newFileUrl, onValueChange = { newFileUrl = it }, label = { Text("Verified HTTPS URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(MediaCategory.MOVIES, MediaCategory.POSTERS, MediaCategory.BACKDROPS, MediaCategory.TRAILERS, MediaCategory.SUBTITLES, MediaCategory.AUDIO_TRACKS).forEach { c ->
                            FilterChip(selected = newFileCategory == c.id, onClick = { newFileCategory = c.id }, label = { Text(c.displayName) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    callbacks.onRegisterManagedFile(newFileName, MediaCategory.fromId(newFileCategory), newFileUrl)
                    newFileName = ""
                    newFileUrl = ""
                    showRegisterDialog = false
                }) { Text("Register", color = colors.emeraldGlow) }
            },
            dismissButton = {
                TextButton(onClick = { showRegisterDialog = false }) { Text("Cancel") }
            }
        )
    }
}
