package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ZpwTheme
import java.util.Locale

@Composable
fun AdminShortsManagementSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Published Community Shorts (${data.communityShorts.size})",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.primaryText
        )
        if (data.communityShorts.isEmpty()) {
            EmptyAdminCard("No user-uploaded Shorts yet.")
        } else {
            data.communityShorts.forEach { s ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(s.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                            Text("By ${s.authorName} · ${s.genre} · ${s.durationLabel}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            Text("Likes: ${s.likesCount} · Comments: ${s.commentsCount}", style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow)
                        }
                        IconButton(onClick = { callbacks.onDeleteShort(s.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove Short", tint = Color(0xFFFF8888))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminCreatorsManagementSection(data: AdminDashboardData) {
    val colors = ZpwTheme.colors
    val byCreator = data.communityShorts.groupBy { it.authorUid.ifBlank { it.authorName } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Active Shorts Creators (${byCreator.size})",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.primaryText
        )
        if (byCreator.isEmpty()) {
            EmptyAdminCard("Creator metrics appear automatically once users publish Shorts.")
        } else {
            byCreator.values.forEach { shorts ->
                val creatorName = shorts.firstOrNull()?.authorName.orEmpty().ifBlank { "Creator" }
                val totalLikes = shorts.sumOf { it.likesCount }
                val totalComments = shorts.sumOf { it.commentsCount }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(creatorName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                        Text("${shorts.size} Shorts · $totalLikes Likes · $totalComments Comments", style = MaterialTheme.typography.bodySmall, color = colors.emeraldGlow)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminCommunityOverviewSection(data: AdminDashboardData) {
    val colors = ZpwTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Friends & Community Snapshot", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminKpiTile("Users", "${data.users.size}", "Registered", colors.emeraldGlow, Modifier.weight(1f))
            AdminKpiTile("Follow Links", "${data.followsCount}", "Creator graph", colors.emeraldGlow, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminKpiTile("Private Accounts", "${data.users.count { it.isPrivate }}", "Approval gated", colors.gold, Modifier.weight(1f))
            AdminKpiTile("Open Reports", "${data.reports.count { it.status == "open" }}", "Needs review", Color(0xFFFF8888), Modifier.weight(1f))
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "Privacy guarantee: Private conversations and direct messages are strictly participant-only and never displayed in the public community summary.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

@Composable
fun AdminReportsModerationSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Reports & Moderation Queue (${data.reports.count { it.status == "open" }} open)",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.primaryText
        )
        if (data.reports.isEmpty()) {
            EmptyAdminCard("No user reports submitted yet.")
        } else {
            data.reports.forEach { rep ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, if (rep.status == "open") Color(0xFFFF8888).copy(alpha = 0.45f) else colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${rep.targetType.uppercase(Locale.US)} · ${rep.reason}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                            Text(rep.status.uppercase(Locale.US), style = MaterialTheme.typography.labelSmall, color = if (rep.status == "open") Color(0xFFFF8888) else colors.emeraldGlow)
                        }
                        if (rep.details.isNotBlank()) {
                            Text(rep.details, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                        Text("Target ID: ${rep.targetId}", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                        if (rep.status == "open") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { callbacks.onResolveReport(rep.id, "actioned", "Reviewed & actioned by Admin") },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Mark Actioned") }
                                OutlinedButton(
                                    onClick = { callbacks.onResolveReport(rep.id, "dismissed", "Dismissed after review") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Dismiss") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminStorageManagementSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    AdminFileExplorerSection(data = data, callbacks = callbacks)
}

@Composable
private fun EmptyAdminCard(message: String) {
    val colors = ZpwTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, colors.hairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(message, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, modifier = Modifier.padding(16.dp))
    }
}
