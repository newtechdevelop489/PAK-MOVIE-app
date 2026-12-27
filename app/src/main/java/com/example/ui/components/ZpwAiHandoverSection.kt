package com.example.ui.components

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
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.AdminAvailabilityMode
import com.example.data.ai.AdminContactPolicy
import com.example.data.ai.AiAgentId
import com.example.data.ai.AiHandoverMode
import com.example.data.ai.AiHandoverPolicyDoc
import com.example.data.ai.AiOperationsReport
import com.example.data.ai.OperationsReportPeriod
import com.example.ui.theme.ZpwTheme

@Composable
fun ZpwAiHandoverSection(
    policy: AiHandoverPolicyDoc,
    operationsReport: AiOperationsReport,
    selectedReportPeriod: OperationsReportPeriod,
    onSelectReportPeriod: (OperationsReportPeriod) -> Unit,
    onSetAvailabilityMode: (AdminAvailabilityMode) -> Unit,
    onSetHandoverMode: (AiHandoverMode) -> Unit,
    onToggleAuthorizedAgent: (AiAgentId) -> Unit,
    onSetAdminContactPolicy: (AdminContactPolicy) -> Unit,
    onConfirmActivateHandover: () -> Unit,
    onEmergencyStopAndResumeManual: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    var showConfirmDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Status Banner (never auto-activates on app close)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (policy.handoverActive) colors.emerald.copy(alpha = 0.22f) else colors.secondarySurface,
            border = BorderStroke(
                width = 1.dp,
                color = if (policy.handoverActive) colors.emeraldGlow else colors.hairlineBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_handover_banner_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (policy.handoverActive) Icons.Outlined.AutoAwesome else Icons.Outlined.Security,
                        contentDescription = null,
                        tint = if (policy.handoverActive) colors.emeraldGlow else colors.gold,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (policy.handoverActive) "AI Handover ACTIVE" else "Manual Admin Control",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (policy.handoverActive) colors.emeraldGlow else colors.primaryText
                    )
                }
                Text(
                    text = policy.bannerMessage(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primaryText
                )
                Text(
                    text = AiHandoverPolicyDoc.HONEST_FREE_TIER_EXECUTION_NOTE,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText
                )
            }
        }

        // Availability Mode Picker
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Admin Availability Status",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminAvailabilityMode.entries.forEach { mode ->
                        val selected = policy.parsedAvailability == mode
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (mode == AdminAvailabilityMode.AI_HANDOVER_ACTIVE && !policy.handoverActive) {
                                    showConfirmDialog = true
                                } else {
                                    onSetAvailabilityMode(mode)
                                }
                            },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.emeraldGlow.copy(alpha = 0.24f),
                                selectedLabelColor = colors.emeraldGlow
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_availability_${mode.id}")
                        )
                    }
                }
                Text(
                    text = policy.parsedAvailability.shortDescription,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText
                )
            }
        }

        // Mode & Activation Controls
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Handover Execution Mode",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiHandoverMode.entries.forEach { mode ->
                        val selected = policy.parsedHandoverMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onSetHandoverMode(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.emeraldGlow.copy(alpha = 0.24f),
                                selectedLabelColor = colors.emeraldGlow
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_handover_mode_${mode.id}")
                        )
                    }
                }
                Text(
                    text = policy.parsedHandoverMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!policy.handoverActive) {
                        Button(
                            onClick = { showConfirmDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emeraldGlow,
                                contentColor = colors.primaryBackground
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_handover_activate_button")
                        ) {
                            Icon(Icons.Outlined.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Activate Handover")
                        }
                    } else {
                        Button(
                            onClick = onEmergencyStopAndResumeManual,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFB3261E),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_handover_emergency_stop_button")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Emergency Stop / Resume Manual")
                        }
                    }
                }
                if (policy.handoverActive) {
                    OutlinedButton(
                        onClick = onEmergencyStopAndResumeManual,
                        border = BorderStroke(1.dp, colors.hairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ai_handover_pause_button")
                    ) {
                        Icon(Icons.Outlined.PauseCircle, contentDescription = null, tint = colors.gold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Return to Manual Control", color = colors.primaryText)
                    }
                }
            }
        }

        // Authorised Existing Agents Checklist (no duplicates)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Authorised Agents (${policy.authorizedAgentsSet.size}/${AiAgentId.entries.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                Text(
                    text = "Uses your existing 13 ZindaPakWatch agents only. No duplicate agents are created.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText
                )
                HorizontalDivider(color = colors.hairlineBorder, modifier = Modifier.padding(vertical = 4.dp))
                AiAgentId.entries.forEach { agent ->
                    val checked = agent in policy.authorizedAgentsSet
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleAuthorizedAgent(agent) },
                            colors = CheckboxDefaults.colors(checkedColor = colors.emeraldGlow),
                            modifier = Modifier.testTag("handover_agent_check_${agent.id}")
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = agent.shortTitle,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primaryText
                            )
                            Text(
                                text = agent.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText
                            )
                        }
                    }
                }
            }
        }

        // Admin-Only Contact Policy (separate from ordinary user messaging)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Admin-Only Contact Policy",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                Text(
                    text = "Controls who can message the Administrator directly. Does not restrict normal user-to-user chat.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondaryText
                )
                AdminContactPolicy.entries.forEach { cp ->
                    val selected = policy.parsedContactPolicy == cp
                    FilterChip(
                        selected = selected,
                        onClick = { onSetAdminContactPolicy(cp) },
                        label = { Text(cp.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.emeraldGlow.copy(alpha = 0.24f),
                            selectedLabelColor = colors.emeraldGlow
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_contact_policy_${cp.id}")
                    )
                }
            }
        }

        // Real-Data Daily / Weekly / Monthly Operations Report
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_operations_report_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Assessment, contentDescription = null, tint = colors.emeraldGlow)
                    Text(
                        text = "Operations Report (Live Data Only)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OperationsReportPeriod.entries.forEach { period ->
                        FilterChip(
                            selected = selectedReportPeriod == period,
                            onClick = { onSelectReportPeriod(period) },
                            label = { Text(period.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.emeraldGlow.copy(alpha = 0.24f),
                                selectedLabelColor = colors.emeraldGlow
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ops_report_period_${period.id}")
                        )
                    }
                }
                Text(
                    text = "Handover: ${operationsReport.handoverStatusLabel}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.emeraldGlow
                )
                Text(
                    text = "AI Runs: ${operationsReport.totalAgentRuns} (${operationsReport.successfulRuns} ok / ${operationsReport.failedRuns} failed) · Avg duration: ${operationsReport.avgAgentDurationMs?.let { "${it}ms" } ?: "N/A"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primaryText
                )
                Text(
                    text = "Pending Approvals: ${operationsReport.pendingApprovalsCount} · Open Reports: ${operationsReport.openModerationReportsCount} · Failed Uploads: ${operationsReport.failedUploadJobsCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
                operationsReport.highlights.forEach { line ->
                    Text(
                        text = "• $line",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText
                    )
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = colors.secondarySurface,
            title = { Text("Confirm AI Management Handover", color = colors.primaryText) },
            text = {
                Text(
                    text = "You are about to activate ${policy.parsedHandoverMode.label} for ${policy.authorizedAgentsSet.size} authorised existing AI agents.\n\nSecurity rules, single-admin lock (1/1), and billing guardrails remain strictly locked. You can stop handover immediately at any time.",
                    color = colors.secondaryText,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onConfirmActivateHandover()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.emeraldGlow,
                        contentColor = colors.primaryBackground
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_handover_confirm_button")
                ) {
                    Text("Confirm Handover")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = colors.secondaryText)
                }
            }
        )
    }
}
