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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Speed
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.data.ai.AiAgentId
import com.example.ui.state.VerifiedFreeHlsStreams
import com.example.ui.theme.ZpwTheme
import java.util.Locale

@Composable
fun AdminAiAgentsSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = callbacks.onRunFullAudit,
                enabled = !data.aiState.isEcosystemAuditRunning,
                colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldGlow, contentColor = colors.primaryBackground),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (data.aiState.isEcosystemAuditRunning) "Auditing..." else "Run Ecosystem Audit", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = callbacks.onOpenAiControlCentre,
                border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.6f)),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Full Console", color = colors.emeraldGlow)
            }
        }

        AiAgentId.entries.forEach { agent ->
            val st = data.aiState.agents[agent]
            val enabled = st?.enabled ?: true
            val paused = st?.paused ?: false
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(agent.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                            Text("${agent.category} · ${st?.health?.name ?: "READY"}", style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow)
                        }
                        Switch(checked = enabled, onCheckedChange = { callbacks.onToggleAiAgentEnabled(agent, it) }, colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald))
                    }
                    Text(st?.lastError ?: st?.lastSummary ?: agent.roleSummary, style = MaterialTheme.typography.bodySmall, color = if (st?.lastError != null) Color(0xFFFF8888) else colors.secondaryText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { callbacks.onRunAiAgent(agent) }, enabled = enabled && !paused, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.emeraldGlow)
                            Spacer(Modifier.width(4.dp))
                            Text("Run", color = colors.emeraldGlow)
                        }
                        OutlinedButton(onClick = { callbacks.onToggleAiAgentPaused(agent, !paused) }, enabled = enabled, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.primaryText)
                            Spacer(Modifier.width(4.dp))
                            Text(if (paused) "Resume" else "Pause", color = colors.primaryText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminStreamingSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    var globalHlsUrl by rememberSaveable(data.adminPolicy.hlsDefaultStreamUrl) {
        mutableStateOf(data.adminPolicy.hlsDefaultStreamUrl)
    }
    val brokenMovies = data.movies.filter { it.hlsManifestUrl.isNotBlank() && !it.hlsManifestUrl.startsWith("https://") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminKpiTile("Startup Avg", data.telemetry.avgStartupTimeMs?.let { "${it} ms" } ?: "N/A", "Live measured", colors.emeraldGlow, Modifier.weight(1f))
            AdminKpiTile("Segment Avg", data.telemetry.avgSegmentDownloadMs?.let { "${it} ms" } ?: "N/A", "${data.telemetry.measuredBandwidthSamplesKbps.lastOrNull() ?: 0} kbps", colors.emeraldGlow, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminKpiTile("Buffering", "${data.telemetry.bufferingEventCount}", "${data.telemetry.totalRebufferDurationMs} ms total", colors.gold, Modifier.weight(1f))
            AdminKpiTile("Network Cap", data.network.recommendedQualityLabel, "${data.network.transportLabel} · metered=${data.network.isMetered}", colors.emeraldGlow, Modifier.weight(1f))
        }

        Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Authorised HLS Stream Control", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Master HLS Stream Switch", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                    Switch(
                        checked = data.adminPolicy.hlsStreamEnabled,
                        onCheckedChange = { callbacks.onSaveHlsConfig(it, data.adminPolicy.hlsRequireSignedTokens, globalHlsUrl) },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald),
                        modifier = Modifier.testTag("admin_hls_master_switch")
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Signed Token Enforcement", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                    Switch(
                        checked = data.adminPolicy.hlsRequireSignedTokens,
                        onCheckedChange = callbacks.onToggleHlsSecurity,
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald),
                        modifier = Modifier.testTag("admin_hls_signed_switch")
                    )
                }
                OutlinedTextField(
                    value = globalHlsUrl,
                    onValueChange = { globalHlsUrl = it },
                    label = { Text("Global Authorised HLS URL (.m3u8)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.emeraldGlow, unfocusedBorderColor = colors.hairlineBorder, focusedTextColor = colors.primaryText, unfocusedTextColor = colors.primaryText),
                    modifier = Modifier.fillMaxWidth().testTag("admin_global_hls_url_input")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Tears of Steel" to VerifiedFreeHlsStreams.TEARS_OF_STEEL,
                        "Sintel" to VerifiedFreeHlsStreams.SINTEL,
                        "Big Buck" to VerifiedFreeHlsStreams.BIG_BUCK_BUNNY
                    ).forEach { (label, url) ->
                        OutlinedButton(onClick = { globalHlsUrl = url }, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.primaryText)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { callbacks.onSaveHlsConfig(true, data.adminPolicy.hlsRequireSignedTokens, globalHlsUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_save_hls_button")
                    ) { Text("Save & Enable HLS") }
                    OutlinedButton(onClick = callbacks.onOpenPerformanceDashboard, border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.6f)), modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Outlined.Speed, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Metrics", color = colors.emeraldGlow)
                    }
                }
            }
        }

        if (brokenMovies.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF331B1B), border = BorderStroke(1.dp, Color(0xFFFF7A7A)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Broken / Non-HTTPS Sources (${brokenMovies.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFFFF8888))
                    brokenMovies.forEach { Text("• ${it.title}: ${it.hlsManifestUrl}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText) }
                }
            }
        }
    }
}

@Composable
fun AdminDatabaseHealthSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    val memPct = (data.telemetry.memoryUsagePercent / 100.0).toFloat().coerceIn(0f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AdminKpiTile("Firestore Status", if (data.isServerOnline) "ONLINE" else "OFFLINE", data.serverLatencyMs?.let { "${it} ms ping" } ?: "Tap Ping", colors.emeraldGlow, Modifier.weight(1f))
            AdminKpiTile("Avg DB Latency", data.telemetry.avgDbLatencyMs?.let { "${it} ms" } ?: "N/A", "${data.telemetry.failedRequestCount} failed reqs", colors.emeraldGlow, Modifier.weight(1f))
        }
        Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Runtime Memory (JVM Heap)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                Text(String.format(Locale.US, "%.1f MB / %.1f MB (%.0f%%)", data.telemetry.heapUsedMb, data.telemetry.heapMaxMb, data.telemetry.memoryUsagePercent), style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                LinearProgressIndicator(progress = { memPct }, color = colors.emeraldGlow, trackColor = colors.elevatedSurface, modifier = Modifier.fillMaxWidth())
                HorizontalDivider(color = colors.hairlineBorder)
                Text("Live Collection Counts", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                Text("• movies: ${data.movies.size}\n• users: ${data.users.size}\n• movieCollections: ${data.collections.size}\n• platformAnnouncements: ${data.announcements.size}\n• aiAgentRuns: ${data.aiRunDocs.size}\n• adminAuditLogs: ${data.auditLogs.size}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                Button(onClick = callbacks.onPingServer, colors = ButtonDefaults.buttonColors(containerColor = colors.emerald), modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Run Live DB Health Ping")
                }
            }
        }

        val cluster = data.serverCluster
        var newServerName by rememberSaveable { mutableStateOf("") }
        var newServerRegion by rememberSaveable { mutableStateOf("") }
        var newServerUrl by rememberSaveable { mutableStateOf("https://") }
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.emeraldGlow,
            unfocusedBorderColor = colors.hairlineBorder,
            focusedTextColor = colors.primaryText,
            unfocusedTextColor = colors.primaryText
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_server_cluster_card")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Multi-Server Failover Cluster (${cluster.healthyNodes}/${cluster.enabledNodes} Healthy)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.emeraldGlow
                )
                Text(
                    text = "Primary: ${cluster.activePrimaryNodeName} · Availability: ${cluster.availabilityPercent}% · Avg Latency: ${cluster.avgLatencyMs?.let { "${it} ms" } ?: "Not probed yet"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
                Button(
                    onClick = callbacks.onProbeServerCluster,
                    enabled = !cluster.isProbing,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_probe_all_servers_button")
                ) {
                    Text(if (cluster.isProbing) "Testing All ${cluster.totalNodes} Servers…" else "Test All ${cluster.totalNodes} Servers (Parallel Probe)")
                }

                cluster.nodes.forEach { node ->
                    val statusColor = when (node.status) {
                        com.example.data.network.ServerNodeStatus.ONLINE, com.example.data.network.ServerNodeStatus.READY -> colors.emeraldGlow
                        com.example.data.network.ServerNodeStatus.DEGRADED, com.example.data.network.ServerNodeStatus.CHECKING -> colors.gold
                        com.example.data.network.ServerNodeStatus.OFFLINE -> Color(0xFFFF7A7A)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.elevatedSurface,
                        border = BorderStroke(1.dp, colors.hairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = node.name,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primaryText
                                )
                                Text(
                                    text = "${node.region} · ${node.latencyMs?.let { "${it} ms" } ?: "${node.healthScore}%"} · ${node.status.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor
                                )
                            }
                            Switch(
                                checked = node.enabled,
                                onCheckedChange = { callbacks.onToggleServerNode(node.id, it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald)
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.hairlineBorder)
                Text(
                    text = "Add Extra HTTPS Edge / Mirror Server",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                OutlinedTextField(
                    value = newServerName,
                    onValueChange = { newServerName = it },
                    label = { Text("Server Name (e.g. ZPW Edge PK-ISB)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("admin_new_server_name_input")
                )
                OutlinedTextField(
                    value = newServerRegion,
                    onValueChange = { newServerRegion = it },
                    label = { Text("Region (e.g. PK-ISB / EU-FRA)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("admin_new_server_region_input")
                )
                OutlinedTextField(
                    value = newServerUrl,
                    onValueChange = { newServerUrl = it },
                    label = { Text("HTTPS HLS Mirror URL") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("admin_new_server_url_input")
                )
                Button(
                    onClick = {
                        callbacks.onAddCustomServerNode(newServerName, newServerRegion, newServerUrl)
                        newServerName = ""
                        newServerRegion = ""
                        newServerUrl = "https://"
                    },
                    enabled = newServerUrl.startsWith("https://") && newServerUrl.length > 10,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldGlow, contentColor = colors.primaryBackground),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_add_server_node_button")
                ) {
                    Text("Add Server Node to Cluster")
                }
            }
        }
    }
}

@Composable
fun AdminNotificationsSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    var title by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("new_movie") }
    var severity by rememberSaveable { mutableStateOf("INFO") }
    var audience by rememberSaveable { mutableStateOf("all") }

    val fieldColors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.emeraldGlow, unfocusedBorderColor = colors.hairlineBorder, focusedTextColor = colors.primaryText, unfocusedTextColor = colors.primaryText)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = colors.emeraldGlow)
                    Text("Broadcast Platform Notification", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Headline") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Message") }, minLines = 2, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("new_movie", "announcement", "system", "playback", "security").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, style = MaterialTheme.typography.labelSmall) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.emerald.copy(alpha = 0.28f), selectedLabelColor = colors.primaryText))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("INFO", "WARNING", "CRITICAL").forEach { s ->
                        FilterChip(selected = severity == s, onClick = { severity = s }, label = { Text(s, style = MaterialTheme.typography.labelSmall) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.emerald.copy(alpha = 0.28f), selectedLabelColor = colors.primaryText))
                    }
                    Spacer(Modifier.width(4.dp))
                    listOf("all", "admins").forEach { a ->
                        FilterChip(selected = audience == a, onClick = { audience = a }, label = { Text(a, style = MaterialTheme.typography.labelSmall) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.emerald.copy(alpha = 0.28f), selectedLabelColor = colors.primaryText))
                    }
                }
                Button(
                    onClick = {
                        callbacks.onPublishAnnouncement(title, message, category, severity, audience)
                        title = ""; message = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Publish Notification") }
            }
        }

        if (data.announcements.isEmpty()) {
            Text("No notifications published yet.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        } else {
            data.announcements.forEach { ann ->
                Surface(shape = RoundedCornerShape(10.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${ann.severity} · ${ann.category.uppercase()} · ${ann.targetAudience.uppercase()}", style = MaterialTheme.typography.labelSmall, color = if (ann.severity == "CRITICAL") Color(0xFFFF8888) else colors.emeraldGlow)
                            Text(ann.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                            Text(ann.message, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                        IconButton(onClick = { callbacks.onDeleteAnnouncement(ann.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete alert", tint = Color(0xFFFF8888))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSettingsSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Platform Configuration (Backend-Backed)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
            Text("• Brand: ZindaPakWatch (Movies, Short Films & Documentaries Only)\n• Storage Provider: ${data.adminPolicy.storageProvider}\n• Max Admin Seats: ${data.adminPolicy.maxAdmins} (locked to ${com.example.data.firebase.AdminPolicyDoc.LOCKED_ADMIN_EMAIL})\n• AI Engine: Firebase AI Logic (Gemini) + App Check reCAPTCHA\n• Authentication: Google OAuth via Jetpack Credential Manager", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            HorizontalDivider(color = colors.hairlineBorder)
            Text("External Credentials Notice", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.gold)
            Text("Private Cloudflare Stream / Supabase signed token URLs and external metadata APIs are optional and require credentials in AI Studio Secrets when connected. All Firebase Auth, Firestore, and AI Logic features run live with zero API keys.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            Button(onClick = callbacks.onPingServer, colors = ButtonDefaults.buttonColors(containerColor = colors.emerald), modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Verify Backend Health")
            }
        }
    }
}
