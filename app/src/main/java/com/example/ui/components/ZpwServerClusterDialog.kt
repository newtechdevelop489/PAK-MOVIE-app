package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.network.ServerClusterSummary
import com.example.data.network.ServerNodeStatus
import com.example.ui.theme.ZpwTheme

@Composable
fun ZpwServerClusterDialog(
    cluster: ServerClusterSummary,
    onProbeAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ZpwTheme.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.secondarySurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Dns, contentDescription = null, tint = colors.emeraldGlow)
                Column {
                    Text(
                        text = "Streaming Server Cluster",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    Text(
                        text = "${cluster.healthyNodes}/${cluster.enabledNodes} healthy · ${cluster.availabilityPercent}% availability",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.emeraldGlow
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.emerald.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Active Primary: ${cluster.activePrimaryNodeName}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.emeraldGlow
                        )
                        val checkedLabel = if (cluster.lastProbeAtMs > 0L) {
                            val secAgo = ((System.currentTimeMillis() - cluster.lastProbeAtMs).coerceAtLeast(0L) / 1000L)
                            if (secAgo < 60L) "Checked ${secAgo}s ago" else "Checked ${secAgo / 60L}m ago"
                        } else {
                            "Awaiting live probe"
                        }
                        Text(
                            text = "Avg Latency: ${cluster.avgLatencyMs?.let { "${it} ms" } ?: "—"} · ${cluster.degradedNodes} degraded · ${cluster.offlineNodes} offline · $checkedLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(cluster.nodes, key = { it.id }) { node ->
                        val statusColor = when (node.status) {
                            ServerNodeStatus.ONLINE, ServerNodeStatus.READY -> colors.emeraldGlow
                            ServerNodeStatus.DEGRADED, ServerNodeStatus.CHECKING -> colors.gold
                            ServerNodeStatus.OFFLINE -> Color(0xFFFF7A7A)
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.elevatedSurface,
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
                                        text = "${node.region} · ${node.role.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (!node.enabled) "PAUSED" else node.status.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (!node.enabled) colors.mutedText else statusColor
                                    )
                                    Text(
                                        text = node.latencyMs?.let { "${it} ms" } ?: "${node.healthScore}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onProbeAll,
                    enabled = !cluster.isProbing,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("server_cluster_probe_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (cluster.isProbing) "Testing All Servers…" else "Test All ${cluster.totalNodes} Servers")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Close", color = colors.primaryText)
            }
        }
    )
}
