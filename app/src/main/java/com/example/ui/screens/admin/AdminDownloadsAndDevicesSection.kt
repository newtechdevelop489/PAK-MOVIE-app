package com.example.ui.screens.admin

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.streaming.OfflineMovieDownloadManager
import com.example.ui.theme.ZpwTheme

fun isRunningOnAndroidTv(context: Context): Boolean = try {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
} catch (_: Exception) {
    false
}

@Composable
fun AdminDownloadsSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    val downloadableMovies = data.movies.count { it.downloadable }
    val restrictedMovies = data.movies.count { !it.downloadable }
    val usedLabel = remember(data.fileAnalytics) {
        OfflineMovieDownloadManager.formatBytes(data.fileAnalytics.totalTrackedBytes)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_downloads_overview_card")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Download, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(20.dp))
                    Text("Online Download Policy & Monitor", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                }
                Text(
                    text = "Downloadable Movies: $downloadableMovies · Restricted: $restrictedMovies · Catalog Storage Tracked: $usedLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.emeraldGlow
                )
                Text(
                    text = "Downloads require an active internet connection, use atomic .part staging with SHA-256 verification, and obey each movie's downloadable flag in Movie Management. Paid storage stays strictly OFF (free-tier only).",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Per-Movie Download Permissions (${data.movies.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                if (data.movies.isEmpty()) {
                    Text("No admin-uploaded movies in Firestore yet.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                } else {
                    data.movies.forEach { movie ->
                        HorizontalDivider(color = colors.hairlineBorder)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(movie.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                                Text(
                                    text = if (movie.downloadable) "Offline Download ALLOWED" else "Streaming ONLY (Download OFF)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (movie.downloadable) colors.emeraldGlow else colors.gold
                                )
                            }
                            Button(
                                onClick = { callbacks.onUpdateMovie(movie.copy(downloadable = !movie.downloadable)) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (movie.downloadable) colors.elevatedSurface else colors.emerald
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_toggle_download_${movie.id}")
                            ) {
                                Text(if (movie.downloadable) "Disable" else "Enable", color = colors.primaryText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminDevicesSection(
    data: AdminDashboardData
) {
    val colors = ZpwTheme.colors
    val context = LocalContext.current
    val isTv = remember(context) { isRunningOnAndroidTv(context) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_devices_session_card")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(if (isTv) Icons.Outlined.Tv else Icons.Outlined.Devices, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(20.dp))
                    Text("Current Verified Admin Device", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                }
                Text(
                    text = "Device: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primaryText
                )
                Text(
                    text = "App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Mode: ${if (isTv) "Smart TV (Read-Only Monitoring)" else "Interactive Admin"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.emeraldGlow
                )
                Text(
                    text = "FCM Push Token: ${if (data.fcmTokenRegistered) "Registered" else "Not registered"} · ${data.fcmStatusMessage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.gold, modifier = Modifier.size(18.dp))
                    Text("Multi-Device Session Policy", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                }
                Text(
                    text = "Exactly 1 Admin identity (${com.example.data.firebase.AdminPolicyDoc.LOCKED_ADMIN_EMAIL}) is enforced by Firestore Security Rules across all signed-in devices. Changes sync in real time via Firestore snapshot listeners.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
                Text(
                    text = "Registered Admin Seats: ${data.adminPolicy.seatsUsed}/1 · Tracked Users: ${data.users.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB7D6C8)
                )
                Text(
                    text = "Note: Remote per-device forced token revocation requires a privileged backend Admin SDK endpoint, which is not deployed on this free-tier setup.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText
                )
            }
        }
    }
}
