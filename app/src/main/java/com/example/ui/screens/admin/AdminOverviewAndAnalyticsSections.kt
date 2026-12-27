package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ZpwTheme
import java.util.Locale

@Composable
fun AdminOverviewSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks,
    isWide: Boolean,
    onJumpToSection: (AdminSection) -> Unit
) {
    val colors = ZpwTheme.colors
    val movieOnly = remember(data.movies) { data.movies.filter { it.pillar.equals("Movies", ignoreCase = true) } }
    val publishedMovies = movieOnly.count { it.isPublished }
    val activeUsers = data.users.count { it.accountStatus != "restricted" }
    val restrictedUsers = data.users.count { it.accountStatus == "restricted" }
    val alertCount = data.aiState.pendingApprovalCount + data.telemetry.errorFrequencyCount

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Quick Action Command Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = callbacks.onOpenAiControlCentre,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.emeraldGlow,
                    contentColor = colors.primaryBackground
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_overview_ai_centre_btn")
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("AI Control Centre", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
            OutlinedButton(
                onClick = callbacks.onOpenPerformanceDashboard,
                border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_overview_perf_btn")
            ) {
                Icon(Icons.Outlined.Speed, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Performance", color = colors.emeraldGlow)
            }
            OutlinedButton(
                onClick = callbacks.onPingServer,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_ping_server_button")
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = colors.primaryText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ping Server", color = colors.primaryText)
            }
        }

        // KPI Metric Grid (strictly real Firestore & runtime measurements)
        val kpis = listOf(
            Triple("Registered Users", "${data.users.size}", "$activeUsers active · $restrictedUsers restricted"),
            Triple("Movie Catalog", "${movieOnly.size}", "$publishedMovies published · ${data.collections.size} collections"),
            Triple("Server & DB", if (data.isServerOnline) "ONLINE" else "OFFLINE", data.serverLatencyMs?.let { "${it} ms ping" } ?: "Not pinged yet"),
            Triple("HLS Stream", if (data.adminPolicy.hlsStreamEnabled) "ACTIVE" else "PAUSED", if (data.adminPolicy.hlsRequireSignedTokens) "Signed tokens ON" else "Tokens optional"),
            Triple("AI Ecosystem", "${data.aiState.activeAgentsCount}/${data.aiState.agents.size} Active", "${data.aiState.pendingApprovalCount} pending approvals"),
            Triple("Playback Health", data.telemetry.avgStartupTimeMs?.let { "${it} ms start" } ?: "No samples", "${data.telemetry.bufferingEventCount} buffers · ${data.telemetry.playbackFailureCount} fails"),
            Triple("Admin Seat", "${data.adminPolicy.seatsUsed}/1", "Locked to 1 verified owner"),
            Triple("Runtime Alerts", "$alertCount", "${data.announcements.size} announcements live")
        )

        val cols = if (isWide) 4 else 2
        kpis.chunked(cols).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { (title, value, sub) ->
                    AdminKpiTile(
                        title = title,
                        value = value,
                        subtitle = sub,
                        accent = if (value == "OFFLINE" || value == "PAUSED") Color(0xFFFF8888) else colors.emeraldGlow,
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(cols - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        // Movies-Only Scope Notice + Quick Section Jump
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ZindaPakWatch Command Shortcuts",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                Text(
                    text = "Movies-only platform (feature films, short films & documentaries). Every metric above comes from live Firestore records and measured ExoPlayer/network telemetry.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        AdminSection.MOVIES to "Upload / Edit Movie",
                        AdminSection.USERS to "Review Users",
                        AdminSection.STREAMING to "Streaming Diagnostics",
                        AdminSection.NOTIFICATIONS to "Send Alert",
                        AdminSection.SECURITY to "Security Posture"
                    ).forEach { (sec, label) ->
                        OutlinedButton(
                            onClick = { onJumpToSection(sec) },
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.primaryText)
                        }
                    }
                }
            }
        }

        // Recent Admin Activity Feed
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Recent Administrative Activity (${data.auditLogs.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                if (data.auditLogs.isEmpty()) {
                    Text(
                        text = "No admin audit logs recorded yet. Actions like uploads, role changes, and HLS updates appear here automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                } else {
                    data.auditLogs.take(6).forEach { log ->
                        HorizontalDivider(color = colors.hairlineBorder)
                        Column {
                            Text(log.action, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.emeraldGlow)
                            Text(log.summary, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminAnalyticsSection(data: AdminDashboardData) {
    val colors = ZpwTheme.colors
    var period by remember { mutableStateOf("Session") }

    val genreCounts = remember(data.movies) {
        data.movies
            .filter { it.pillar.equals("Movies", ignoreCase = true) }
            .groupingBy { it.genre.ifBlank { "Unspecified" } }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)
    }

    val qualityBars = remember(data.telemetry.qualitySampleCounts) {
        listOf("360p", "480p", "720p", "1080p", "1440p", "4K")
            .map { it to (data.telemetry.qualitySampleCounts[it] ?: 0) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Reporting Window:", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
            listOf("Session", "Catalog Snapshot").forEach { option ->
                FilterChip(
                    selected = period == option,
                    onClick = { period = option },
                    label = { Text(option, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                        selectedLabelColor = colors.primaryText
                    )
                )
            }
        }

        // Honest Measured Metrics Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Real Telemetry & Reliability Summary", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                Text(
                    text = "Only live measured device/session samples and real Firestore records are charted below. Unmeasured values are shown transparently as 0 / N/A.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminKpiTile(
                        title = "Avg Startup",
                        value = data.telemetry.avgStartupTimeMs?.let { "${it} ms" } ?: "N/A",
                        subtitle = "${data.telemetry.startupSamplesMs.size} real plays",
                        accent = colors.emeraldGlow,
                        modifier = Modifier.weight(1f)
                    )
                    AdminKpiTile(
                        title = "Avg DB Latency",
                        value = data.telemetry.avgDbLatencyMs?.let { "${it} ms" } ?: "N/A",
                        subtitle = "${data.telemetry.dbLatencySamplesMs.size} pings",
                        accent = colors.emeraldGlow,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminKpiTile(
                        title = "Segment Time",
                        value = data.telemetry.avgSegmentDownloadMs?.let { "${it} ms" } ?: "N/A",
                        subtitle = "${data.telemetry.segmentDownloadSamplesMs.size} HLS chunks",
                        accent = colors.emeraldGlow,
                        modifier = Modifier.weight(1f)
                    )
                    AdminKpiTile(
                        title = "Failure Rate",
                        value = data.telemetry.playbackFailureRatePercent?.let {
                            String.format(Locale.US, "%.1f%%", it)
                        } ?: "N/A",
                        subtitle = "${data.telemetry.playbackFailureCount}/${data.telemetry.playbackAttemptCount} attempts",
                        accent = if ((data.telemetry.playbackFailureRatePercent ?: 0.0) > 5.0) Color(0xFFFF8888) else colors.emeraldGlow,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Compose Canvas Bar Chart: Quality Selection Distribution
        AdminCanvasBarChartCard(
            title = "Measured Adaptive HLS Quality Distribution",
            subtitle = "Downstream video format selections recorded during real playback",
            bars = qualityBars,
            barColor = colors.emeraldGlow
        )

        // Compose Canvas Bar Chart: Movie Library Genre Breakdown
        AdminCanvasBarChartCard(
            title = "Firestore Movie Catalog by Genre",
            subtitle = "Live count of uploaded Movies-only titles",
            bars = if (genreCounts.isEmpty()) listOf("No uploads" to 0) else genreCounts.map { it.key to it.value },
            barColor = colors.gold
        )
    }
}

@Composable
private fun AdminCanvasBarChartCard(
    title: String,
    subtitle: String,
    bars: List<Pair<String, Int>>,
    barColor: Color
) {
    val colors = ZpwTheme.colors
    val maxVal = (bars.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, colors.hairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val count = bars.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.56f).coerceAtLeast(12f)
                bars.forEachIndexed { idx, (_, value) ->
                    val ratio = value.toFloat() / maxVal.toFloat()
                    val barHeight = (size.height - 16f) * ratio
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val y = size.height - barHeight
                    // Subtle track
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.06f),
                        topLeft = Offset(x, 8f),
                        size = Size(barWidth, size.height - 8f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    if (value > 0) {
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, y.coerceAtLeast(8f)),
                            size = Size(barWidth, barHeight.coerceAtLeast(6f)),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                bars.forEach { (label, value) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text("$value", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                        Text(label.take(9), style = MaterialTheme.typography.labelSmall, color = colors.mutedText, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminKpiTile(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, colors.hairlineBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = accent, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.mutedText, maxLines = 1)
        }
    }
}
