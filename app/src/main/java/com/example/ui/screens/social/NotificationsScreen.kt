package com.example.ui.screens.social

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Sync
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.firebase.PlatformAnnouncementDoc
import com.example.data.firebase.UserNotificationDoc
import com.example.ui.theme.ZpwTheme

@Composable
fun NotificationsScreen(
    notifications: List<UserNotificationDoc>,
    announcements: List<PlatformAnnouncementDoc>,
    onBackClick: () -> Unit,
    onMarkRead: (String) -> Unit,
    fcmTokenRegistered: Boolean = false,
    fcmTokenPreview: String = "",
    fcmPermissionGranted: Boolean = false,
    fcmStatusMessage: String = "Checking push status...",
    onSyncPushToken: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    BackHandler(onBack = onBackClick)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onSyncPushToken()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.primaryBackground)
            .statusBarsPadding()
    ) {
        Surface(color = colors.secondarySurface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                }
                Column {
                    Text("Notifications", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                    Text("${notifications.count { !it.isRead }} unread · ${announcements.size} announcements", style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, if (fcmTokenRegistered && fcmPermissionGranted) colors.emeraldGlow.copy(alpha = 0.5f) else colors.gold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = if (fcmTokenRegistered && fcmPermissionGranted) colors.emeraldGlow else colors.gold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (fcmTokenRegistered) "Push Notifications (FCM Connected)" else "Push Notifications (FCM)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                    }
                    Text(fcmStatusMessage, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                    if (fcmTokenPreview.isNotBlank()) {
                        Text("Device token: $fcmTokenPreview", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!fcmPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(
                                onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("enable_push_permission_button")
                            ) {
                                Text("Enable Push")
                            }
                        }
                        OutlinedButton(
                            onClick = onSyncPushToken,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("sync_push_token_button")
                        ) {
                            Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Device")
                        }
                    }
                }
            }

            if (announcements.isNotEmpty()) {
                Text("Platform Announcements", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.emeraldGlow)
                announcements.forEach { a ->
                    Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.35f)), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(a.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                            Text(a.message, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                    }
                }
            }

            Text("Activity & Social Inbox", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
            if (notifications.isEmpty()) {
                Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
                    Text("All caught up. Friend requests, followers, replies, messages, and movie alerts appear here.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, modifier = Modifier.padding(16.dp))
                }
            } else {
                notifications.forEach { n ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (n.isRead) colors.secondarySurface else colors.emerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, if (n.isRead) colors.hairlineBorder else colors.emeraldGlow.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (!n.isRead) onMarkRead(n.id) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                            Text(n.body, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            Text(n.type.replace('_', ' '), style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                        }
                    }
                }
            }
        }
    }
}
