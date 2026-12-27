package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.telemetry.NetworkSnapshot
import com.example.data.telemetry.PerformanceTelemetrySnapshot
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.horizontalContentPadding
import java.util.Locale

@Composable
fun PerformanceDashboardScreen(
    windowClass: ZpwWindowClass,
    telemetry: PerformanceTelemetrySnapshot,
    network: NetworkSnapshot,
    isServerOnline: Boolean,
    serverLatencyMs: Long?,
    onBackClick: () -> Unit,
    onRunBenchmark: () -> Unit,
    onResetMeasurements: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val hPadding = horizontalContentPadding(windowClass)
    BackHandler(onBack = onBackClick)

    val totalQualitySamples = telemetry.qualitySampleCounts.values.sum().coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.primaryBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPadding, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("perf_dashboard_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.primaryText
                    )
                }
                Column {
                    Text(
                        text = "Performance Dashboard",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryText,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Live Measured Metrics Only · Zero Fabricated Data",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.emeraldGlow
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRunBenchmark,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.emeraldGlow,
                        contentColor = colors.primaryBackground
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("perf_run_benchmark_button")
                ) {
                    Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Measure DB & Network")
                }
                OutlinedButton(
                    onClick = onResetMeasurements,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, tint = colors.primaryText, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Clear", color = colors.primaryText)
                }
            }

            // Streaming Metrics
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PerfMetricTile(
                        label = "Avg Startup Time",
                        value = telemetry.avgStartupTimeMs?.let { "${it} ms" } ?: "—",
                        detail = if (telemetry.startupSamplesMs.isEmpty()) "Play a movie to measure" else "${telemetry.startupSamplesMs.size} samples",
                        accent = colors.emeraldGlow,
                        modifier = Modifier.weight(1f)
                    )
                    PerfMetricTile(
                        label = "Buffering Frequency",
                        value = telemetry.bufferingFrequencyPerSession?.let { String.format(Locale.US, "%.2f / session", it) } ?: "—",
                        detail = "${telemetry.bufferingEventCount} events · ${telemetry.totalRebufferDurationMs}ms",
                        accent = if (telemetry.bufferingEventCount > 2) Color(0xFFFFB74D) else colors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PerfMetricTile(
                        label = "Playback Failure Rate",
                        value = telemetry.playbackFailureRatePercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—",
                        detail = "${telemetry.playbackFailureCount} failures · ${telemetry.failoverRecoveryCount} recoveries",
                        accent = if (telemetry.playbackFailureCount > 0) Color(0xFFCF6679) else colors.emeraldGlow,
                        modifier = Modifier.weight(1f)
                    )
                    PerfMetricTile(
                        label = "Avg Segment Load",
                        value = telemetry.avgSegmentDownloadMs?.let { "${it} ms" } ?: "—",
                        detail = telemetry.avgBandwidthMbps?.let { String.format(Locale.US, "%.2f Mbps est.", it) } ?: "No segments loaded yet",
                        accent = colors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PerfMetricTile(
                        label = "API / AI Response Time",
                        value = telemetry.avgApiLatencyMs?.let { "${it} ms" } ?: "—",
                        detail = "${telemetry.apiLatencySamplesMs.size} calls measured",
                        accent = colors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                    PerfMetricTile(
                        label = "Database Response Time",
                        value = telemetry.avgDbLatencyMs?.let { "${it} ms" } ?: (serverLatencyMs?.let { "${it} ms" } ?: "—"),
                        detail = if (isServerOnline) "Firestore Online" else "Firestore Unreachable",
                        accent = if (isServerOnline) colors.emeraldGlow else Color(0xFFCF6679),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PerfMetricTile(
                        label = "Active Sessions",
                        value = "${telemetry.activeSessionsCount}",
                        detail = "${telemetry.playbackAttemptCount} total attempts",
                        accent = colors.emeraldGlow,
                        modifier = Modifier.weight(1f)
                    )
                    PerfMetricTile(
                        label = "Error Frequency",
                        value = "${telemetry.errorFrequencyCount}",
                        detail = "${telemetry.droppedFramesTotal} dropped frames",
                        accent = if (telemetry.errorFrequencyCount > 0) Color(0xFFFFB74D) else colors.emeraldGlow,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Network-Aware ABR Guardrail Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Speed, contentDescription = null, tint = colors.emeraldGlow)
                        Text("PAK STREAM AI · Network-Aware ABR Guardrail", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                    }
                    Text(
                        text = "Transport: ${network.transportLabel} · Metered: ${if (network.isMetered) "Yes" else "No"} · Link est.: ${if (network.downstreamKbps > 0) "${network.downstreamKbps / 1000} Mbps" else "Pending"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                    Text(
                        text = "Safe Auto Cap: ${network.recommendedQualityLabel} (never forces 4K on weak or metered connections).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.emeraldGlow
                    )
                    Text(
                        text = "Honesty Note: External ISP congestion or device cellular signal limits cannot be altered by app-side AI. Adaptive bitrate and multi-CDN failover minimize their impact.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText
                    )
                }
            }

            // Video Quality Distribution
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Storage, contentDescription = null, tint = colors.emeraldGlow)
                        Text("Video Quality Distribution", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                    }
                    if (telemetry.qualitySampleCounts.isEmpty()) {
                        Text(
                            text = "No HLS video track switches sampled yet. Start streaming any movie to populate real rendition counts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    } else {
                        val order = listOf("360p", "480p", "720p", "1080p", "1440p", "4K")
                        order.filter { (telemetry.qualitySampleCounts[it] ?: 0) > 0 }.forEach { label ->
                            val count = telemetry.qualitySampleCounts[label] ?: 0
                            val fraction = count.toFloat() / totalQualitySamples.toFloat()
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
                                    Text("$count samples (${(fraction * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                }
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = colors.emeraldGlow,
                                    trackColor = colors.elevatedSurface
                                )
                            }
                        }
                    }
                }
            }

            // App Resource Consumption
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Memory, contentDescription = null, tint = colors.emeraldGlow)
                        Text("Resource Consumption (JVM Heap)", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                    }
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.1f MB used / %.1f MB max (%.0f%%)",
                            telemetry.heapUsedMb,
                            telemetry.heapMaxMb,
                            telemetry.memoryUsagePercent
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primaryText
                    )
                    LinearProgressIndicator(
                        progress = { (telemetry.memoryUsagePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (telemetry.memoryUsagePercent > 80.0) Color(0xFFFFB74D) else colors.emeraldGlow,
                        trackColor = colors.elevatedSurface
                    )
                }
            }

            // Recent Error Log
            if (telemetry.errorEvents.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Recent Runtime & Streaming Events", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                        telemetry.errorEvents.takeLast(8).reversed().forEach { ev ->
                            HorizontalDivider(color = colors.hairlineBorder)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ev.category, style = MaterialTheme.typography.labelSmall, color = if (ev.recovered) colors.emeraldGlow else Color(0xFFFFB4AB))
                                Text(if (ev.recovered) "RECOVERED" else "RECORDED", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            }
                            Text(ev.detail, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@Composable
private fun PerfMetricTile(
    label: String,
    value: String,
    detail: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, colors.hairlineBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
            Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        }
    }
}
