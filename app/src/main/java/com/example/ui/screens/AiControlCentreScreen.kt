package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.AgentControlState
import com.example.data.ai.AgentHealthStatus
import com.example.data.ai.AgentRunReport
import com.example.data.ai.AiAgentId
import com.example.data.ai.AiControlCentreUiState
import com.example.data.ai.PendingApprovalItem
import com.example.data.firebase.AdminAuditLogDoc
import com.example.data.telemetry.PerformanceTelemetrySnapshot
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.horizontalContentPadding
import androidx.compose.material.icons.outlined.RestartAlt
import com.example.data.ai.AgentPriority
import com.example.data.ai.AgentToolId
import com.example.data.ai.AiTaskState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiControlCentreScreen(
    windowClass: ZpwWindowClass,
    isAdmin: Boolean,
    isServerOnline: Boolean,
    serverLatencyMs: Long?,
    telemetry: PerformanceTelemetrySnapshot,
    aiState: AiControlCentreUiState,
    auditLogs: List<AdminAuditLogDoc>,
    onBackClick: () -> Unit,
    onOpenPerformanceDashboard: () -> Unit,
    onToggleAgentEnabled: (AiAgentId, Boolean) -> Unit,
    onToggleAgentPaused: (AiAgentId, Boolean) -> Unit,
    onSetAgentInterval: (AiAgentId, Int) -> Unit,
    onRunAgent: (AiAgentId) -> Unit,
    onRunFullAudit: () -> Unit,
    onSelectReport: (AgentRunReport?) -> Unit,
    onDecideApproval: (PendingApprovalItem, Boolean) -> Unit,
    onRestartAgent: (AiAgentId) -> Unit = {},
    onSetAgentPriority: (AiAgentId, AgentPriority) -> Unit = { _, _ -> },
    onSetAgentRetries: (AiAgentId, Int) -> Unit = { _, _ -> },
    onSetAgentTimeoutMs: (AiAgentId, Long) -> Unit = { _, _ -> },
    onToggleAgentTool: (AiAgentId, AgentToolId) -> Unit = { _, _ -> },
    onRunSystemSelfTest: () -> Unit = {},
    handoverPolicy: com.example.data.ai.AiHandoverPolicyDoc = com.example.data.ai.AiHandoverPolicyDoc(),
    operationsReport: com.example.data.ai.AiOperationsReport? = null,
    selectedReportPeriod: com.example.data.ai.OperationsReportPeriod = com.example.data.ai.OperationsReportPeriod.DAILY,
    onSelectReportPeriod: (com.example.data.ai.OperationsReportPeriod) -> Unit = {},
    onSetAvailabilityMode: (com.example.data.ai.AdminAvailabilityMode) -> Unit = {},
    onSetHandoverMode: (com.example.data.ai.AiHandoverMode) -> Unit = {},
    onToggleHandoverAgent: (AiAgentId) -> Unit = {},
    onSetAdminContactPolicy: (com.example.data.ai.AdminContactPolicy) -> Unit = {},
    onConfirmActivateHandover: () -> Unit = {},
    onEmergencyStopHandover: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val hPadding = horizontalContentPadding(windowClass)
    var categoryFilter by remember { mutableStateOf("All") }
    var activeConsoleTab by remember { mutableStateOf("Agents") }
    BackHandler(onBack = onBackClick)

    if (!isAdmin) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.primaryBackground)
                .statusBarsPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.widthIn(max = 420.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colors.emeraldGlow,
                        modifier = Modifier.size(38.dp)
                    )
                    Text(
                        text = "AI Control Centre Restricted",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryText
                    )
                    Text(
                        text = "Only the single locked ZINDAPAKWATCH Administrator (ddgo4763@gmail.com) can manage agents, run platform diagnostics, or approve sensitive AI actions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryText
                    )
                    Button(
                        onClick = onBackClick,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldGlow, contentColor = colors.primaryBackground),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Go Back")
                    }
                }
            }
        }
        return
    }

    val categories = listOf("All", "Maintenance", "Streaming", "Movies", "Safety", "Security", "Database")
    val visibleAgents = remember(aiState.agents, categoryFilter) {
        AiAgentId.entries
            .filter { categoryFilter == "All" || it.category == categoryFilter }
            .mapNotNull { aiState.agents[it] }
    }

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
                .widthIn(max = 1200.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("ai_control_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.primaryText
                        )
                    }
                    Column {
                        Text(
                            text = "Zindapakwatch AI CONTROL CENTRE",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryText,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Movies-Only Multi-Agent Orchestrator · Firebase AI Logic + App Check",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.emeraldGlow
                        )
                    }
                }
            }

            // Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRunFullAudit,
                    enabled = !aiState.isEcosystemAuditRunning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.emeraldGlow,
                        contentColor = colors.primaryBackground
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_run_full_audit_button")
                ) {
                    if (aiState.isEcosystemAuditRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.primaryBackground
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Running Agents…")
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Run Ecosystem Audit")
                    }
                }
                OutlinedButton(
                    onClick = onRunSystemSelfTest,
                    border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_run_system_test_button")
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test All", color = colors.primaryText)
                }
                OutlinedButton(
                    onClick = onOpenPerformanceDashboard,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_open_perf_dashboard_button")
                ) {
                    Icon(Icons.Outlined.Speed, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Perf", color = colors.primaryText)
                }
            }

            // Live 10-Point System Self-Test Scorecard
            aiState.lastSelfTestReport?.let { testReport ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("ai_system_test_card")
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
                                text = "System & AI Self-Test Scorecard",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText
                            )
                            Text(
                                text = "${testReport.overallScorePercent}% · ${testReport.passedCount}P / ${testReport.warningCount}W / ${testReport.failedCount}F",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (testReport.failedCount == 0) colors.emeraldGlow else Color(0xFFFF8888)
                            )
                        }
                        testReport.items.forEach { item ->
                            val badgeColor = when (item.status) {
                                "PASS" -> colors.emeraldGlow
                                "WARN" -> colors.gold
                                else -> Color(0xFFFF7A7A)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primaryText
                                    )
                                    Text(
                                        text = item.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText
                                    )
                                }
                                Text(
                                    text = item.status,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = badgeColor,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Live Error Banner if any
            if (!aiState.lastGlobalError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF2B1316),
                    border = BorderStroke(1.dp, Color(0xFFCF6679)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = aiState.lastGlobalError,
                        color = Color(0xFFFFB4AB),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Live Streaming Output Banner
            if (aiState.activeStreamingAgentId != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.elevatedSurface,
                    border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = colors.emeraldGlow)
                            Text(
                                text = "${aiState.activeStreamingAgentId.displayName} analysing live telemetry…",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.emeraldGlow
                            )
                        }
                        if (aiState.liveStreamingText.isNotBlank()) {
                            Text(
                                text = aiState.liveStreamingText.takeLast(240),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                    }
                }
            }

            // Executive Health Metrics Grid (Strictly Real Measured Data)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlMetricCard(
                        title = "Platform Health",
                        value = if (isServerOnline) "ONLINE" else "OFFLINE",
                        subtitle = serverLatencyMs?.let { "${it}ms ping" } ?: "No ping yet",
                        accent = if (isServerOnline) colors.emeraldGlow else Color(0xFFCF6679),
                        modifier = Modifier.weight(1f)
                    )
                    ControlMetricCard(
                        title = "Streaming Startup",
                        value = telemetry.avgStartupTimeMs?.let { "${it}ms" } ?: "Not measured",
                        subtitle = "${telemetry.bufferingEventCount} rebuffers",
                        accent = colors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlMetricCard(
                        title = "Database Health",
                        value = telemetry.avgDbLatencyMs?.let { "${it}ms avg" } ?: "Not measured",
                        subtitle = "${telemetry.dbLatencySamplesMs.size} real queries",
                        accent = colors.emeraldGlow,
                        modifier = Modifier.weight(1f)
                    )
                    ControlMetricCard(
                        title = "API & Errors",
                        value = "${telemetry.failedRequestCount}/${telemetry.totalRequestCount}",
                        subtitle = "${telemetry.errorFrequencyCount} alerts logged",
                        accent = if (telemetry.failedRequestCount > 0) Color(0xFFFFB74D) else colors.emeraldGlow,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlMetricCard(
                        title = "AI Agents Active",
                        value = "${aiState.activeAgentsCount} / ${AiAgentId.entries.size}",
                        subtitle = "${aiState.runHistory.size} runs recorded",
                        accent = colors.emeraldGlow,
                        modifier = Modifier.weight(1f)
                    )
                    ControlMetricCard(
                        title = "Pending Approvals",
                        value = "${aiState.pendingApprovalCount}",
                        subtitle = "${aiState.warningAgentsCount} flagged",
                        accent = if (aiState.pendingApprovalCount > 0) Color(0xFFFFB74D) else colors.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Human Approval Queue
            if (aiState.pendingApprovals.any { it.status == "pending" }) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, Color(0xFFFFB74D).copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Security, contentDescription = null, tint = Color(0xFFFFB74D))
                            Text(
                                text = "Human Approval Queue",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryText,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        aiState.pendingApprovals.filter { it.status == "pending" }.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.elevatedSurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.agentId.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.emeraldGlow
                                        )
                                        Text(
                                            text = item.riskLevel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.riskLevel == "HIGH") Color(0xFFCF6679) else Color(0xFFFFB74D)
                                        )
                                    }
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                    Text(item.rationale, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onDecideApproval(item, true) },
                                            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldGlow, contentColor = colors.primaryBackground),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Approve")
                                        }
                                        OutlinedButton(
                                            onClick = { onDecideApproval(item, false) },
                                            border = BorderStroke(1.dp, colors.hairlineBorder),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.primaryText)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Reject", color = colors.primaryText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Console Section Tabs (No duplicate control centre — single unified hub)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Agents" to "Agents (${AiAgentId.entries.size})",
                    "Handover" to if (handoverPolicy.handoverActive) "Handover (ON)" else "Handover & Reports",
                    "Tasks" to "Tasks & Handoffs (${aiState.tasks.size})",
                    "Inventory" to "Audit Inventory"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = activeConsoleTab == key,
                        onClick = { activeConsoleTab = key },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.emeraldGlow.copy(alpha = 0.24f),
                            selectedLabelColor = colors.emeraldGlow
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("ai_console_tab_${key.lowercase(Locale.US)}")
                    )
                }
            }

            when (activeConsoleTab) {
                "Handover" -> {
                    val report = operationsReport ?: com.example.data.ai.buildLiveOperationsReport(
                        period = selectedReportPeriod,
                        nowMs = System.currentTimeMillis(),
                        handoverPolicy = handoverPolicy,
                        runHistory = aiState.runHistory,
                        pendingApprovalsCount = aiState.pendingApprovalCount,
                        openModerationReportsCount = 0,
                        publishedMoviesCount = 0,
                        publishedShortsCount = 0,
                        activeEventsCount = 0,
                        activeGroupRoomsCount = 0,
                        soundsCount = 0,
                        failedUploadJobsCount = 0
                    )
                    com.example.ui.components.ZpwAiHandoverSection(
                        policy = handoverPolicy,
                        operationsReport = report,
                        selectedReportPeriod = selectedReportPeriod,
                        onSelectReportPeriod = onSelectReportPeriod,
                        onSetAvailabilityMode = onSetAvailabilityMode,
                        onSetHandoverMode = onSetHandoverMode,
                        onToggleAuthorizedAgent = onToggleHandoverAgent,
                        onSetAdminContactPolicy = onSetAdminContactPolicy,
                        onConfirmActivateHandover = onConfirmActivateHandover,
                        onEmergencyStopAndResumeManual = onEmergencyStopHandover
                    )
                }

                "Agents" -> {
                    val allCategories = listOf("All", "Maintenance", "Streaming", "Movies", "Safety", "Security", "Database", "Notifications", "Community", "Shorts", "Studio")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allCategories.forEach { cat ->
                            FilterChip(
                                selected = categoryFilter == cat,
                                onClick = { categoryFilter = cat },
                                label = { Text(cat) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.emeraldGlow.copy(alpha = 0.22f),
                                    selectedLabelColor = colors.emeraldGlow
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    visibleAgents.forEach { state ->
                        val latestReport = aiState.runHistory.firstOrNull { it.agentId == state.agentId }
                        AgentControlCard(
                            state = state,
                            latestReport = latestReport,
                            isRunningNow = aiState.activeStreamingAgentId == state.agentId,
                            onToggleEnabled = { onToggleAgentEnabled(state.agentId, it) },
                            onTogglePaused = { onToggleAgentPaused(state.agentId, it) },
                            onSetInterval = { onSetAgentInterval(state.agentId, it) },
                            onRunNow = { onRunAgent(state.agentId) },
                            onRestart = { onRestartAgent(state.agentId) },
                            onSetPriority = { onSetAgentPriority(state.agentId, it) },
                            onSetRetries = { onSetAgentRetries(state.agentId, it) },
                            onSetTimeoutMs = { onSetAgentTimeoutMs(state.agentId, it) },
                            onToggleTool = { onToggleAgentTool(state.agentId, it) },
                            onViewReport = { if (latestReport != null) onSelectReport(latestReport) }
                        )
                    }
                }

                "Tasks" -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.secondarySurface,
                        border = BorderStroke(1.dp, colors.hairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Multi-Agent Task Lifecycle (${aiState.tasks.size})", style = MaterialTheme.typography.titleMedium, color = colors.primaryText, fontWeight = FontWeight.SemiBold)
                            if (aiState.tasks.isEmpty()) {
                                Text("No orchestrated tasks recorded yet. Run any agent or the ecosystem audit to trace PLANNING → EXECUTING → VERIFYING → COMPLETED/ESCALATED.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            } else {
                                aiState.tasks.take(20).forEach { task ->
                                    HorizontalDivider(color = colors.hairlineBorder)
                                    val stColor = when (task.state) {
                                        AiTaskState.COMPLETED -> colors.emeraldGlow
                                        AiTaskState.ESCALATED, AiTaskState.DELEGATED -> Color(0xFFFFB74D)
                                        AiTaskState.FAILED, AiTaskState.TIMED_OUT -> Color(0xFFCF6679)
                                        else -> colors.primaryText
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${task.ownerAgentId.shortTitle} · ${task.taskId}", style = MaterialTheme.typography.labelLarge, color = colors.primaryText)
                                            Text(task.state.name, style = MaterialTheme.typography.labelSmall, color = stColor, fontWeight = FontWeight.Bold)
                                        }
                                        Text(
                                            "Confidence: ${task.confidencePercent}% · Retries: ${task.retryCount}/${task.maxRetries} · Hops: ${task.hopCount}${if (task.escalatedToAdmin) " · Escalated" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.secondaryText
                                        )
                                        if (task.summary.isNotBlank()) {
                                            Text(task.summary, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                        }
                                        if (!task.errorDetail.isNullOrBlank()) {
                                            Text(task.errorDetail, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFB4AB))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.secondarySurface,
                        border = BorderStroke(1.dp, colors.hairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Inter-Agent Handoffs & Loop Guard (${aiState.handoffs.size})", style = MaterialTheme.typography.titleMedium, color = colors.primaryText, fontWeight = FontWeight.SemiBold)
                            if (aiState.handoffs.isEmpty()) {
                                Text("No structured agent-to-agent handoffs yet. Loop guard enforces max 2 hops and automatic deduplication.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            } else {
                                aiState.handoffs.take(20).forEach { h ->
                                    HorizontalDivider(color = colors.hairlineBorder)
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${h.fromAgentId.shortTitle} → ${h.toAgentId.shortTitle}", style = MaterialTheme.typography.labelLarge, color = colors.primaryText)
                                            Text("${h.status} (hop ${h.hopCount})", style = MaterialTheme.typography.labelSmall, color = if (h.status == "ACCEPTED" || h.status == "COMPLETED") colors.emeraldGlow else Color(0xFFFFB74D))
                                        }
                                        Text(h.reason, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                    }
                                }
                            }
                        }
                    }
                }

                "Inventory" -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.secondarySurface,
                        border = BorderStroke(1.dp, colors.hairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Registered AI Agent Audit Inventory (${AiAgentId.entries.size} Existing Agents)", style = MaterialTheme.typography.titleMedium, color = colors.primaryText, fontWeight = FontWeight.SemiBold)
                            Text("No duplicate agents created. Honest provider, tool, DB scope, and limitation audit for each existing agent:", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            val rows = aiState.auditInventory
                            if (rows.isEmpty()) {
                                AiAgentId.entries.forEach { id ->
                                    val st = aiState.agents[id] ?: AgentControlState(id)
                                    HorizontalDivider(color = colors.hairlineBorder)
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${id.displayName} (${id.id})", style = MaterialTheme.typography.labelLarge, color = colors.emeraldGlow)
                                        Text("Provider: ${st.providerStatus}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                        Text("Tools: ${st.authorizedTools.joinToString { it.label }}", style = MaterialTheme.typography.labelSmall, color = colors.primaryText)
                                        Text("Runs: ${st.runCount} (OK=${st.successCount}, Fail=${st.failureCount}) · Status: ${st.health.name}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                    }
                                }
                            } else {
                                rows.forEach { item ->
                                    HorizontalDivider(color = colors.hairlineBorder)
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${item.agentId.displayName} (${item.agentId.id})", style = MaterialTheme.typography.labelLarge, color = colors.emeraldGlow)
                                            Text(item.connectionStatus, style = MaterialTheme.typography.labelSmall, color = colors.primaryText)
                                        }
                                        Text("Model: ${item.providerModel}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                        Text("DB Scope: ${item.databaseAccess}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                        Text("Tools: ${item.authorizedTools.joinToString()}", style = MaterialTheme.typography.labelSmall, color = colors.primaryText)
                                        Text("Limitations: ${item.limitations}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFB74D))
                                        Text("Stats: ${item.runCount} runs · ${item.successCount} ok · ${item.failureCount} failed", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Execution History
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Assessment, contentDescription = null, tint = colors.emeraldGlow)
                        Text(
                            text = "Agent Execution History",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText
                        )
                    }
                    if (aiState.runHistory.isEmpty()) {
                        Text(
                            text = "No agent executions yet. Tap any agent's 'Run Now' or 'Run Ecosystem Audit' to invoke real Gemini analysis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    } else {
                        aiState.runHistory.take(12).forEach { run ->
                            HorizontalDivider(color = colors.hairlineBorder)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${run.agentId.displayName} · ${run.healthScoreLabel}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.primaryText
                                    )
                                    Text(
                                        text = "${run.modelUsed} · ${run.durationMs}ms · ${formatTimestamp(run.executedAtMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText
                                    )
                                    Text(
                                        text = run.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText
                                    )
                                }
                                TextButton(onClick = { onSelectReport(run) }) {
                                    Text("Report", color = colors.emeraldGlow)
                                }
                            }
                        }
                    }
                }
            }

            // Recent Audit Trail
            if (auditLogs.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Storage, contentDescription = null, tint = colors.emeraldGlow)
                            Text("Admin Repair & Approval Audit Log", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                        }
                        auditLogs.take(8).forEach { log ->
                            HorizontalDivider(color = colors.hairlineBorder)
                            Column {
                                Text(log.action, style = MaterialTheme.typography.labelMedium, color = colors.emeraldGlow)
                                Text(log.summary, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }

    // Report Detail Dialog
    aiState.selectedReport?.let { report ->
        AlertDialog(
            onDismissRequest = { onSelectReport(null) },
            containerColor = colors.elevatedSurface,
            title = {
                Column {
                    Text(report.agentId.displayName, color = colors.primaryText, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${report.healthScoreLabel} · ${report.modelUsed} · ${report.durationMs}ms",
                        color = colors.emeraldGlow,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(report.summary, color = colors.primaryText, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Task: ${report.taskId} · Confidence: ${report.confidencePercent}%${report.delegatedToAgentId?.let { " · Delegated → ${it.shortTitle}" } ?: ""}",
                        color = colors.emeraldGlow,
                        style = MaterialTheme.typography.labelSmall
                    )
                    if (report.uncertaintyNotes.isNotBlank()) {
                        Text("Uncertainty: ${report.uncertaintyNotes}", color = Color(0xFFFFB74D), style = MaterialTheme.typography.bodySmall)
                    }
                    if (report.planSteps.isNotEmpty()) {
                        Text("Execution Plan", color = colors.emeraldGlow, style = MaterialTheme.typography.labelLarge)
                        report.planSteps.forEachIndexed { i, step ->
                            Text("${i + 1}. $step", color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (report.toolInvocations.isNotEmpty()) {
                        Text("Tools Used: ${report.toolInvocations.joinToString()}", color = colors.secondaryText, style = MaterialTheme.typography.labelSmall)
                    }
                    if (report.findings.isNotEmpty()) {
                        Text("Findings", color = colors.emeraldGlow, style = MaterialTheme.typography.labelLarge)
                        report.findings.forEach { f ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.secondarySurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("[${f.severity}] ${f.title}", color = colors.primaryText, style = MaterialTheme.typography.labelMedium)
                                    Text(f.detail, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                                    Text("Fix: ${f.recommendation}", color = colors.emeraldGlow, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    if (report.recommendations.isNotEmpty()) {
                        Text("Recommendations", color = colors.emeraldGlow, style = MaterialTheme.typography.labelLarge)
                        report.recommendations.forEach { rec ->
                            Text("• $rec", color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    HorizontalDivider(color = colors.hairlineBorder)
                    Text("Measured Local Pre-Check", color = colors.secondaryText, style = MaterialTheme.typography.labelSmall)
                    Text(report.localChecksSummary, color = colors.secondaryText, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { onSelectReport(null) }) {
                    Text("Close", color = colors.emeraldGlow)
                }
            }
        )
    }
}

@Composable
private fun ControlMetricCard(
    title: String,
    value: String,
    subtitle: String,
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
            Text(title, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
            Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        }
    }
}

@Composable
private fun AgentControlCard(
    state: AgentControlState,
    latestReport: AgentRunReport?,
    isRunningNow: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onTogglePaused: (Boolean) -> Unit,
    onSetInterval: (Int) -> Unit,
    onRunNow: () -> Unit,
    onRestart: () -> Unit,
    onSetPriority: (AgentPriority) -> Unit,
    onSetRetries: (Int) -> Unit,
    onSetTimeoutMs: (Long) -> Unit,
    onToggleTool: (AgentToolId) -> Unit,
    onViewReport: () -> Unit
) {
    val colors = ZpwTheme.colors
    var showConfig by remember { mutableStateOf(false) }
    val dotColor = when {
        isRunningNow -> colors.emeraldGlow
        !state.enabled -> Color(0xFF666666)
        state.paused -> Color(0xFFFFB74D)
        state.health == AgentHealthStatus.ERROR -> Color(0xFFCF6679)
        state.health == AgentHealthStatus.WARNING -> Color(0xFFFFB74D)
        state.health == AgentHealthStatus.HEALTHY -> colors.emeraldGlow
        else -> colors.secondaryText
    }
    val intervals = listOf(15, 30, 60, 300)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, if (isRunningNow) colors.emeraldGlow else colors.hairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Column {
                        Text(
                            text = state.agentId.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primaryText,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${state.agentId.category} · ${state.priority.label} · ${if (isRunningNow) "RUNNING" else state.health.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = dotColor
                        )
                    }
                }
                Switch(
                    checked = state.enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = colors.emeraldGlow,
                        checkedThumbColor = colors.primaryBackground
                    )
                )
            }

            Text(state.agentId.roleSummary, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)

            // Real Operational Telemetry Row
            Text(
                text = "Runs: ${state.runCount} (OK ${state.successCount} / Fail ${state.failureCount}) · Avg: ${state.avgResponseMs?.let { "${it}ms" } ?: "N/A"} · Conf: ${state.lastConfidencePercent?.let { "${it}%" } ?: "N/A"} · Last OK: ${state.lastSuccessAtMs?.let { formatTimestamp(it) } ?: "Never"}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.emeraldGlow
            )

            // Permissions & Tools summary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.agentId.permittedActions.forEach { perm ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.elevatedSurface
                    ) {
                        Text(
                            text = perm.label,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText
                        )
                    }
                }
            }

            Text(
                text = state.lastError ?: state.lastSummary,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.lastError != null) Color(0xFFFFB4AB) else colors.primaryText
            )

            if (showConfig) {
                HorizontalDivider(color = colors.hairlineBorder)
                Text("Priority", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AgentPriority.entries.forEach { pr ->
                        FilterChip(
                            selected = state.priority == pr,
                            onClick = { onSetPriority(pr) },
                            label = { Text(pr.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Text("Interval", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    intervals.forEach { sec ->
                        val label = if (sec >= 60) "${sec / 60}m" else "${sec}s"
                        FilterChip(
                            selected = state.intervalSeconds == sec,
                            onClick = { onSetInterval(sec) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Max Retries: ${state.maxRetries}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(0, 1, 2, 3).forEach { r ->
                                FilterChip(
                                    selected = state.maxRetries == r,
                                    onClick = { onSetRetries(r) },
                                    label = { Text("$r", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Timeout: ${state.timeoutMs / 1000L}s", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(15_000L, 25_000L, 35_000L).forEach { ms ->
                                FilterChip(
                                    selected = state.timeoutMs == ms,
                                    onClick = { onSetTimeoutMs(ms) },
                                    label = { Text("${ms / 1000L}s", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
                Text("Authorized Tool Permissions", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AgentToolId.entries.forEach { tool ->
                        val active = tool in state.authorizedTools
                        FilterChip(
                            selected = active,
                            onClick = { onToggleTool(tool) },
                            label = { Text(tool.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.emeraldGlow.copy(alpha = 0.2f),
                                selectedLabelColor = colors.emeraldGlow
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            // Action Controls
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRunNow,
                    enabled = state.enabled && !state.paused && !isRunningNow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.emeraldGlow,
                        contentColor = colors.primaryBackground
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_run_${state.agentId.id}")
                ) {
                    if (isRunningNow) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.primaryBackground)
                    } else {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Run")
                }
                OutlinedButton(
                    onClick = { onTogglePaused(!state.paused) },
                    enabled = state.enabled,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = if (state.paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                        contentDescription = null,
                        tint = colors.primaryText,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (state.paused) "Resume" else "Pause", color = colors.primaryText)
                }
                OutlinedButton(
                    onClick = onRestart,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("ai_restart_${state.agentId.id}")
                ) {
                    Icon(Icons.Outlined.RestartAlt, contentDescription = "Restart agent", tint = colors.emeraldGlow, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Restart", color = colors.primaryText)
                }
                OutlinedButton(
                    onClick = { showConfig = !showConfig },
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (showConfig) "Hide Config" else "Config", color = colors.secondaryText)
                }
                if (latestReport != null) {
                    OutlinedButton(
                        onClick = onViewReport,
                        border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.5f)),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Report", color = colors.emeraldGlow)
                    }
                }
            }
        }
    }
}

private fun formatTimestamp(ms: Long): String {
    return try {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(ms))
    } catch (_: Exception) {
        ""
    }
}
