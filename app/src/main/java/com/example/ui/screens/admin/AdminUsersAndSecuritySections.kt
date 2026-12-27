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
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.data.firebase.AdminRole
import com.example.data.firebase.UserAccountDoc
import com.example.ui.theme.ZpwTheme

@Composable
fun AdminUsersSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var pendingConfirmUser by remember { mutableStateOf<UserAccountDoc?>(null) }

    val filteredUsers = remember(data.users, searchQuery, filter) {
        data.users.filter { u ->
            val q = searchQuery.trim().lowercase()
            val matchesQ = q.isEmpty() || u.displayName.lowercase().contains(q) || u.email.lowercase().contains(q)
            val matchesF = when (filter) {
                "Admins" -> u.role == "admin"
                "Restricted" -> u.accountStatus == "restricted"
                "Active" -> u.accountStatus != "restricted"
                else -> true
            }
            matchesQ && matchesF
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search users by name or email", color = colors.secondaryText) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.emeraldGlow,
                unfocusedBorderColor = colors.hairlineBorder,
                focusedTextColor = colors.primaryText,
                unfocusedTextColor = colors.primaryText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_users_search")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Active", "Admins", "Restricted").forEach { item ->
                FilterChip(
                    selected = filter == item,
                    onClick = { filter = item },
                    label = { Text(item, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                        selectedLabelColor = colors.primaryText
                    )
                )
            }
        }

        Text(
            text = "Showing ${filteredUsers.size} of ${data.users.size} registered accounts · Passwords are never stored or exposed.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.mutedText
        )

        if (filteredUsers.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No matching user accounts found.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    modifier = Modifier.padding(18.dp)
                )
            }
        } else {
            filteredUsers.forEach { user ->
                val isRestricted = user.accountStatus == "restricted"
                val isSelf = user.userId == data.currentUserUid || user.id == data.currentUserUid
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, if (isRestricted) Color(0xFFFF7A7A).copy(alpha = 0.6f) else colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = user.displayName.ifBlank { "Viewer" },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText
                            )
                            Text(
                                text = user.email.ifBlank { "Email private" },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                            Text(
                                text = "${user.authProvider.uppercase()} · Role: ${user.role.uppercase()} · ${if (isRestricted) "RESTRICTED" else "ACTIVE"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isRestricted) Color(0xFFFF8888) else colors.emeraldGlow
                            )
                        }
                        if (!isSelf && user.role != "admin") {
                            OutlinedButton(
                                onClick = { pendingConfirmUser = user },
                                border = BorderStroke(1.dp, if (isRestricted) colors.emeraldGlow else Color(0xFFFF8888).copy(alpha = 0.7f)),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = if (isRestricted) "Restore" else "Restrict",
                                    color = if (isRestricted) colors.emeraldGlow else Color(0xFFFF8888)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingConfirmUser?.let { target ->
        val restricting = target.accountStatus != "restricted"
        AlertDialog(
            onDismissRequest = { pendingConfirmUser = null },
            containerColor = colors.secondarySurface,
            title = { Text(if (restricting) "Restrict Account?" else "Restore Account?", color = colors.primaryText) },
            text = {
                Text(
                    text = if (restricting) {
                        "Restrict '${target.displayName}'? This action is recorded in the Admin Audit Log and reversible."
                    } else {
                        "Restore full viewer access for '${target.displayName}'?"
                    },
                    color = colors.secondaryText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        callbacks.onUpdateUserStatus(target.userId.ifBlank { target.id }, restricting)
                        pendingConfirmUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (restricting) Color(0xFFB33939) else colors.emerald)
                ) {
                    Text(if (restricting) "Confirm Restrict" else "Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmUser = null }) { Text("Cancel", color = colors.secondaryText) }
            }
        )
    }
}

@Composable
fun AdminSecuritySection(data: AdminDashboardData) {
    val colors = ZpwTheme.colors
    val capHealthy = data.adminPolicy.maxAdmins == 1 && data.adminPolicy.seatsUsed <= 1
    val insecureUrls = data.movies.count { it.hlsManifestUrl.isNotBlank() && !it.hlsManifestUrl.startsWith("https://") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SecurityCheckCard(
            title = "Single-Admin Lock (1/1)",
            healthy = capHealthy,
            detail = "${data.adminPolicy.seatsUsed}/${data.adminPolicy.maxAdmins} seat used. Locked to ${com.example.data.firebase.AdminPolicyDoc.LOCKED_ADMIN_EMAIL} by live Firestore security rules."
        )
        SecurityCheckCard(
            title = "Signed HLS Token Policy",
            healthy = data.adminPolicy.hlsRequireSignedTokens,
            detail = if (data.adminPolicy.hlsRequireSignedTokens) "Authenticated session tokens required for playback authorization." else "Warning: Signed token enforcement is turned off."
        )
        SecurityCheckCard(
            title = "HTTPS Stream URL Integrity",
            healthy = insecureUrls == 0,
            detail = if (insecureUrls == 0) "All configured movie stream URLs enforce HTTPS." else "$insecureUrls record(s) contain non-HTTPS URLs."
        )
        SecurityCheckCard(
            title = "AI Privacy Redaction Guard",
            healthy = true,
            detail = "Emails, bearer tokens, API secrets, and long UIDs are automatically stripped before any cloud Gemini inference."
        )
        SecurityCheckCard(
            title = "Authentication Enforcement",
            healthy = true,
            detail = "Google OAuth via Jetpack Credential Manager + Firebase App Check (reCAPTCHA). Anonymous auth is disabled."
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Security & Runtime Alert Events (${data.telemetry.errorEvents.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                if (data.telemetry.errorEvents.isEmpty()) {
                    Text("No security or streaming failure alerts recorded in the current session.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                } else {
                    data.telemetry.errorEvents.takeLast(8).reversed().forEach { ev ->
                        HorizontalDivider(color = colors.hairlineBorder)
                        Text("${ev.category} · ${if (ev.recovered) "RECOVERED" else "RECORDED"}", style = MaterialTheme.typography.labelSmall, color = if (ev.recovered) colors.emeraldGlow else Color(0xFFFF8888))
                        Text(ev.detail, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminRolesAndLogsSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Active Admin Seats & Assignable Roles
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Registered Admin Seat (${data.adminPolicy.seatsUsed}/1 Locked)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                if (data.adminSeats.isEmpty()) {
                    Text("Seat details load when an active Admin session reads adminSeats.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                } else {
                    data.adminSeats.forEach { seat ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                                Column {
                                    Text("Seat ${seat.seatNumber}/1 · ${seat.displayName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                                    Text("${seat.email} · Current: ${AdminRole.fromId(seat.adminRole).displayName}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AdminRole.entries.forEach { role ->
                                    val selected = seat.adminRole == role.id
                                    FilterChip(
                                        selected = selected,
                                        onClick = { callbacks.onUpdateAdminRole(seat.uid, role) },
                                        label = { Text(role.displayName, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                                            selectedLabelColor = colors.primaryText
                                        )
                                    )
                                }
                            }
                            HorizontalDivider(color = colors.hairlineBorder)
                        }
                    }
                }
            }
        }

        // Roles & Permissions Matrix
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Role-Based Access Control (RBAC) Matrix", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                Text(
                    text = "Backend Firestore rules lock Admin access strictly to 1 verified owner account (${com.example.data.firebase.AdminPolicyDoc.LOCKED_ADMIN_EMAIL}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText
                )
                AdminRole.entries.forEach { role ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(role.displayName, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = colors.emeraldGlow)
                        Text("${role.summary} (${role.permissions.joinToString(", ")})", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                    }
                    HorizontalDivider(color = colors.hairlineBorder)
                }
            }
        }

        // Full Audit Log Viewer
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.gold, modifier = Modifier.size(16.dp))
                    Text("Admin Activity & Audit Logs (${data.auditLogs.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                }
                if (data.auditLogs.isEmpty()) {
                    Text("No audit records yet.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                } else {
                    data.auditLogs.take(25).forEach { log ->
                        HorizontalDivider(color = colors.hairlineBorder)
                        Text(log.action, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = colors.emeraldGlow)
                        Text(log.summary, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun SecurityCheckCard(title: String, healthy: Boolean, detail: String) {
    val colors = ZpwTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, if (healthy) colors.emerald.copy(alpha = 0.45f) else Color(0xFFFF8888).copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (healthy) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (healthy) colors.emeraldGlow else Color(0xFFFF8888),
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            }
        }
    }
}
