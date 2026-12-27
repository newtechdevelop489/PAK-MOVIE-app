package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import com.example.data.firebase.AdminPolicyDoc
import com.example.data.firebase.UserMoviePreferencesDoc
import com.example.data.firebase.WatchHistoryDoc
import com.example.data.model.AuthSessionDto
import com.example.data.model.BackendConnectivityReport
import com.example.data.model.ViewingProfileDto
import com.example.R
import com.example.ui.components.ZpwAudioWaveVisualizer
import com.example.ui.components.ZpwBrandFooter
import com.example.ui.components.ZpwEmeraldShockwaveOverlay
import com.example.ui.components.ZpwPageHeader
import com.example.ui.components.ZpwWordmark
import com.example.ui.feedback.ZpwSoundEffect
import com.example.ui.state.ZpwUserPreferences
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.horizontalContentPadding
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun ProfileScreen(
    windowClass: ZpwWindowClass,
    preferences: ZpwUserPreferences,
    authSession: AuthSessionDto?,
    isAdmin: Boolean = false,
    adminPolicy: AdminPolicyDoc = AdminPolicyDoc(),
    isServerOnline: Boolean = true,
    serverLatencyMs: Long? = null,
    serverCluster: com.example.data.network.ServerClusterSummary = com.example.data.network.ZpwServerClusterManager.summary.value,
    maxHdCapability: com.example.player.MaxHdCapabilityReport? = null,
    availableProfiles: List<ViewingProfileDto> = emptyList(),
    activeViewingProfile: ViewingProfileDto? = null,
    backendStatus: BackendConnectivityReport,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetSoundVolume: (Float) -> Unit,
    onSetAnimationsEnabled: (Boolean) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetWifiOnlyDownloads: (Boolean) -> Unit = {},
    onSetDataSaverMode: (Boolean) -> Unit = {},
    onSetThemeMode: (String) -> Unit = {},
    onSetLanguagePack: (String) -> Unit = {},
    onProbeServerCluster: () -> Unit = {},
    onVerifyConnectivity: () -> Unit,
    onSelectViewingProfile: (ViewingProfileDto) -> Unit = {},
    onOpenAuth: () -> Unit,
    onOpenAdminConsole: () -> Unit = {},
    onOpenAiControlCentre: () -> Unit = {},
    onOpenPerformanceDashboard: () -> Unit = {},
    onOpenCommunity: () -> Unit = {},
    onOpenMessages: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenEcosystemHub: () -> Unit = {},
    moviePreferences: UserMoviePreferencesDoc = UserMoviePreferencesDoc(),
    watchHistory: List<WatchHistoryDoc> = emptyList(),
    onSaveMoviePreferences: (UserMoviePreferencesDoc) -> Unit = {},
    onClearWatchHistory: () -> Unit = {},
    onOpenMovieById: (String) -> Unit = {},
    onClaimAdminSeat: () -> Unit = {},
    onSignOut: () -> Unit,
    onPendingFeature: () -> Unit,
    onPreviewSoundEffect: (ZpwSoundEffect) -> Unit = {},
    onUpdatePreferences: ((ZpwUserPreferences) -> ZpwUserPreferences) -> Unit = {},
    onReplayStartupIntro: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val hPadding = horizontalContentPadding(windowClass)
    val isCompact = windowClass == ZpwWindowClass.Compact
    var showLegalDialog by rememberSaveable { mutableStateOf(false) }
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showServerClusterDialog by rememberSaveable { mutableStateOf(false) }
    val currentLangPack = remember(preferences.languageCode) {
        com.example.ui.i18n.ZpwLanguageCatalog.findByCode(preferences.languageCode)
    }
    var vfxBurstKey by remember { mutableIntStateOf(0) }
    var equalizerActive by remember { mutableStateOf(false) }
    var lastPreviewedEffect by remember { mutableStateOf(ZpwSoundEffect.Startup) }

    LaunchedEffect(vfxBurstKey) {
        if (vfxBurstKey > 0) {
            equalizerActive = true
            delay(650L)
            equalizerActive = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPadding, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 800.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            ZpwPageHeader(title = stringResource(R.string.profile_title))

            // Profile card with clean Login & Registration entry point
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.emerald,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = stringResource(R.string.nav_profile),
                                    tint = colors.primaryText,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = authSession?.email ?: stringResource(R.string.profile_guest_name),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText
                            )
                            Text(
                                text = if (isAdmin) {
                                    stringResource(R.string.admin_badge)
                                } else {
                                    stringResource(R.string.viewer_badge)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isAdmin) colors.emeraldGlow else colors.secondaryText
                            )
                            Text(
                                text = buildString {
                                    append(if (isServerOnline) "Server ONLINE" else "Server Offline")
                                    serverLatencyMs?.let { append(" (${it}ms)") }
                                    append(" · ")
                                    append(if (adminPolicy.hlsStreamEnabled) "HLS ON" else "HLS Paused")
                                    append(" · Admins ${adminPolicy.seatsUsed}/1 (Locked)")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isServerOnline && adminPolicy.hlsStreamEnabled) colors.emeraldGlow else colors.secondaryText
                            )
                        }
                    }

                    if (isAdmin) {
                        Button(
                            onClick = onOpenAdminConsole,
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emerald,
                                contentColor = colors.primaryText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_open_admin_console_button")
                        ) {
                            Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.admin_open_console),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Button(
                            onClick = onOpenAiControlCentre,
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emeraldGlow,
                                contentColor = colors.primaryBackground
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_open_ai_control_button")
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "Zindapakwatch AI CONTROL CENTRE",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    } else if (authSession != null && com.example.data.firebase.AdminPolicyDoc.isAllowedAdminEmail(authSession.email)) {
                        Button(
                            onClick = onClaimAdminSeat,
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.elevatedSurface,
                                contentColor = colors.primaryText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_claim_admin_button")
                        ) {
                            Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "Verify Locked Admin Access (1/1)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenPerformanceDashboard,
                        border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_open_performance_button")
                    ) {
                        Icon(Icons.Outlined.Speed, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "Performance Dashboard (Live Metrics)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.emeraldGlow
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenCommunity,
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_open_community_button")
                        ) { Text("Community", maxLines = 1, color = colors.primaryText) }
                        OutlinedButton(
                            onClick = onOpenMessages,
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_open_messages_button")
                        ) { Text("Messages", maxLines = 1, color = colors.primaryText) }
                        OutlinedButton(
                            onClick = onOpenNotifications,
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("profile_open_notifications_button")
                        ) { Text("Alerts", maxLines = 1, color = colors.primaryText) }
                    }
                    OutlinedButton(
                        onClick = onOpenEcosystemHub,
                        border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_open_ecosystem_hub_button")
                    ) {
                        Text(
                            text = "Events, Sounds, Group Rooms & Trends",
                            maxLines = 1,
                            color = colors.emeraldGlow
                        )
                    }

                    if (availableProfiles.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.profile_whos_watching),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.secondaryText
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                availableProfiles.forEach { vp ->
                                    val selected = vp.id == activeViewingProfile?.id
                                    Surface(
                                        onClick = { onSelectViewingProfile(vp) },
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (selected) colors.emerald.copy(alpha = 0.2f) else colors.elevatedSurface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) colors.emerald else colors.hairlineBorder
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (vp.isKids) "${vp.profileName} (Kids)" else vp.profileName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) colors.primaryText else colors.secondaryText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = if (authSession != null) onSignOut else onOpenAuth,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (authSession != null) colors.elevatedSurface else colors.emerald,
                            contentColor = colors.primaryText
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_open_auth_button")
                    ) {
                        Text(
                            text = if (authSession != null) "Sign Out" else stringResource(R.string.profile_sign_in_cta),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // User Movie Preferences & Watch History
            var draftGenres by remember(moviePreferences.favoriteGenres) {
                mutableStateOf(moviePreferences.favoriteGenres.toSet())
            }
            var draftQuality by remember(moviePreferences.preferredQualityMode) {
                mutableStateOf(moviePreferences.preferredQualityMode)
            }
            var draftNewMovieAlerts by remember(moviePreferences.newMovieNotifications) {
                mutableStateOf(moviePreferences.newMovieNotifications)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Movie Preferences",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Favourite Genres (used by PAK MOVIE DISCOVERY AI)",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.secondaryText
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("Drama", "Thriller", "Mystery", "Classic", "Noir", "Action", "Documentary")) { genre ->
                                val selected = genre in draftGenres
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        draftGenres = if (selected) draftGenres - genre else draftGenres + genre
                                    },
                                    label = { Text(genre, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                                        selectedLabelColor = colors.primaryText
                                    )
                                )
                            }
                        }

                        Text(
                            text = "Streaming Quality Mode",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.secondaryText
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("Auto", "Max HD", "Best", "Data Saver")) { mode ->
                                FilterChip(
                                    selected = draftQuality == mode,
                                    onClick = { draftQuality = mode },
                                    label = { Text(mode, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                                        selectedLabelColor = colors.primaryText
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("quality_mode_chip_${mode.lowercase().replace(" ", "_")}")
                                )
                            }
                        }
                        if (maxHdCapability != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.emerald.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Max HD Ready: ${maxHdCapability.effectiveQualityBadge}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.emeraldGlow
                                    )
                                    Text(
                                        text = "${maxHdCapability.deviceHardwareLabel} · ${maxHdCapability.transportLabel}${maxHdCapability.wifiLinkMbps?.let { " (${it} Mbps)" } ?: ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.primaryText
                                    )
                                    Text(
                                        text = maxHdCapability.reasonSummary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "New Movie Notifications",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.primaryText
                            )
                            Switch(
                                checked = draftNewMovieAlerts,
                                onCheckedChange = { draftNewMovieAlerts = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald)
                            )
                        }

                        Button(
                            onClick = {
                                onSaveMoviePreferences(
                                    moviePreferences.copy(
                                        favoriteGenres = draftGenres.toList(),
                                        preferredQualityMode = draftQuality,
                                        newMovieNotifications = draftNewMovieAlerts
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emerald,
                                contentColor = colors.primaryText
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_save_movie_prefs_button")
                        ) {
                            Text("Save Movie Preferences", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Watch History (${watchHistory.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                    }
                    if (watchHistory.isNotEmpty()) {
                        TextButton(
                            onClick = onClearWatchHistory,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("profile_clear_history_button")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = colors.gold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Clear", color = colors.gold)
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    if (watchHistory.isEmpty()) {
                        Text(
                            text = "Movies you preview or watch will appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        Column {
                            watchHistory.take(8).forEachIndexed { idx, entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { onOpenMovieById(entry.contentId) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.primaryText
                                        )
                                        Text(
                                            text = "${entry.genre} · ${entry.durationLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Open ${entry.title}",
                                        tint = colors.mutedText
                                    )
                                }
                                if (idx < watchHistory.take(8).lastIndex) {
                                    HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)
                                }
                            }
                        }
                    }
                }
            }

            // Persisted Audio, Motion & Feedback Settings
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_audio_motion_heading),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column {
                        ProfileToggleRow(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = stringResource(R.string.setting_sound_title),
                            subtitle = stringResource(R.string.setting_sound_desc),
                            checked = preferences.soundEnabled && !preferences.muteAllSfx,
                            onCheckedChange = { enabled ->
                                onUpdatePreferences { it.copy(soundEnabled = enabled, muteAllSfx = if (enabled) false else it.muteAllSfx) }
                                onSetSoundEnabled(enabled)
                            },
                            testTag = "setting_sound_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        ProfileToggleRow(
                            icon = Icons.AutoMirrored.Rounded.VolumeOff,
                            title = "Mute All App SFX",
                            subtitle = "Quickly silence all interface, startup, Shorts, LIVE, and alert sounds.",
                            checked = preferences.muteAllSfx,
                            onCheckedChange = { muted -> onUpdatePreferences { it.copy(muteAllSfx = muted) } },
                            testTag = "setting_mute_all_sfx_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        val sfxActive = preferences.soundEnabled && !preferences.muteAllSfx
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.setting_volume_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (sfxActive) colors.primaryText else colors.mutedText
                                )
                                Text(
                                    text = "${(preferences.soundVolume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }
                            Slider(
                                value = preferences.soundVolume,
                                onValueChange = onSetSoundVolume,
                                enabled = sfxActive,
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.emerald,
                                    activeTrackColor = colors.emerald,
                                    inactiveTrackColor = colors.elevatedSurface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setting_sound_volume_slider")
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Cinema & Ambient SFX Volume",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (sfxActive) colors.primaryText else colors.mutedText
                                )
                                Text(
                                    text = "${(preferences.effectsVolume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }
                            Slider(
                                value = preferences.effectsVolume,
                                onValueChange = { vol -> onUpdatePreferences { it.copy(effectsVolume = vol.coerceIn(0f, 1f)) } },
                                enabled = sfxActive,
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.emerald,
                                    activeTrackColor = colors.emerald,
                                    inactiveTrackColor = colors.elevatedSurface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setting_effects_volume_slider")
                            )
                        }
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        // Per-category sound toggles
                        ProfileToggleRow(
                            icon = Icons.Outlined.PlayCircle,
                            title = "Startup Cinematic Sound",
                            subtitle = "Original dhol, rabab & bansuri opening bumper on launch.",
                            checked = preferences.startupSoundEnabled,
                            onCheckedChange = { enabled -> onUpdatePreferences { it.copy(startupSoundEnabled = enabled) } },
                            testTag = "setting_startup_sound_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)
                        ProfileToggleRow(
                            icon = Icons.Outlined.Settings,
                            title = "UI & Navigation SFX",
                            subtitle = "Subtle tabla taps, tumbi ticks, and studio dashboard pings.",
                            checked = preferences.uiSfxEnabled,
                            onCheckedChange = { enabled -> onUpdatePreferences { it.copy(uiSfxEnabled = enabled) } },
                            testTag = "setting_ui_sfx_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)
                        ProfileToggleRow(
                            icon = Icons.Outlined.VideoLibrary,
                            title = "Shorts Interaction Sounds",
                            subtitle = "Flute swipe whooshes and tumbi like chimes.",
                            checked = preferences.shortsSfxEnabled,
                            onCheckedChange = { enabled -> onUpdatePreferences { it.copy(shortsSfxEnabled = enabled) } },
                            testTag = "setting_shorts_sfx_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)
                        ProfileToggleRow(
                            icon = Icons.Outlined.Videocam,
                            title = "LIVE Broadcast Sounds",
                            subtitle = "Dhol-roll pulse cues for LIVE premieres & rooms.",
                            checked = preferences.liveSfxEnabled,
                            onCheckedChange = { enabled -> onUpdatePreferences { it.copy(liveSfxEnabled = enabled) } },
                            testTag = "setting_live_sfx_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)
                        ProfileToggleRow(
                            icon = Icons.Outlined.Notifications,
                            title = "Notification Chimes",
                            subtitle = "Original algoza-inspired alert chimes.",
                            checked = preferences.notificationSfxEnabled,
                            onCheckedChange = { enabled -> onUpdatePreferences { it.copy(notificationSfxEnabled = enabled) } },
                            testTag = "setting_notification_sfx_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)
                        ProfileToggleRow(
                            icon = Icons.Outlined.PlayCircle,
                            title = "Skip Startup Intro Automatically",
                            subtitle = "Jump straight into ZindaPakWatch without the opening animation.",
                            checked = preferences.skipStartupIntro,
                            onCheckedChange = { skip -> onUpdatePreferences { it.copy(skipStartupIntro = skip) } },
                            testTag = "setting_skip_startup_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        Box(modifier = Modifier.fillMaxWidth()) {
                            ZpwEmeraldShockwaveOverlay(
                                triggerKey = vfxBurstKey,
                                modifier = Modifier.matchParentSize()
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val lastMeta = remember(lastPreviewedEffect) {
                                    com.example.ui.feedback.ZpwSoundRegistry.metadataFor(lastPreviewedEffect)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Pakistani Sound Library Preview (${com.example.ui.feedback.ZpwSoundEffect.entries.size} SFX)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.primaryText
                                        )
                                        Text(
                                            text = "${lastMeta.category.displayName} · ${lastMeta.inspiration} · ${lastMeta.durationMs}ms",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                    ZpwAudioWaveVisualizer(active = equalizerActive && sfxActive)
                                }

                                val previewEffects = remember {
                                    listOf(
                                        ZpwSoundEffect.Startup,
                                        ZpwSoundEffect.PlayStart,
                                        ZpwSoundEffect.ShortsLike,
                                        ZpwSoundEffect.LiveStart,
                                        ZpwSoundEffect.CreatorPublish,
                                        ZpwSoundEffect.NotificationChime,
                                        ZpwSoundEffect.AiPulse,
                                        ZpwSoundEffect.AdminAlert,
                                        ZpwSoundEffect.MenuOpen,
                                        ZpwSoundEffect.SwipeWhoosh,
                                        ZpwSoundEffect.NavSelect,
                                        ZpwSoundEffect.Success,
                                        ZpwSoundEffect.WarningTone,
                                        ZpwSoundEffect.ErrorShake
                                    )
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(previewEffects, key = { it.name }) { effect ->
                                        val isSelected = lastPreviewedEffect == effect
                                        Surface(
                                            onClick = {
                                                lastPreviewedEffect = effect
                                                vfxBurstKey += 1
                                                onPreviewSoundEffect(effect)
                                            },
                                            shape = RoundedCornerShape(18.dp),
                                            color = if (isSelected) colors.emerald.copy(alpha = 0.22f) else colors.elevatedSurface,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSelected) colors.emeraldGlow else colors.emerald.copy(alpha = 0.42f)
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("sfx_preview_${effect.name.lowercase()}")
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = effect.displayLabel,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = colors.primaryText
                                                )
                                            }
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Original procedural audio · Zero copyrighted samples",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = onReplayStartupIntro,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("replay_startup_intro_btn")
                                    ) {
                                        Text("Replay Intro", color = colors.emeraldGlow)
                                    }
                                }
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        // Animation Level selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Animation Level",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryText
                            )
                            Text(
                                text = "Controls transitions, shockwaves, and particle intensity.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(com.example.ui.theme.ZpwAnimationLevel.entries) { level ->
                                    FilterChip(
                                        selected = preferences.animationLevel.equals(level.id, ignoreCase = true),
                                        onClick = {
                                            onUpdatePreferences {
                                                it.copy(
                                                    animationLevel = level.id,
                                                    animationsEnabled = level.id != "off",
                                                    reducedMotion = level.id == "off"
                                                )
                                            }
                                            onSetAnimationsEnabled(level.id != "off")
                                            onSetReducedMotion(level.id == "off")
                                        },
                                        label = { Text(level.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                                            selectedLabelColor = colors.primaryText
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("setting_anim_level_${level.id}")
                                    )
                                }
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        ProfileToggleRow(
                            icon = Icons.Outlined.Animation,
                            title = "Decorative VFX & Particles",
                            subtitle = "Subtle emerald particles, geometric lattice drift, and specular sweeps.",
                            checked = preferences.decorativeVfxEnabled,
                            onCheckedChange = { enabled -> onUpdatePreferences { it.copy(decorativeVfxEnabled = enabled) } },
                            testTag = "setting_decorative_vfx_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        ProfileToggleRow(
                            icon = Icons.Outlined.BatterySaver,
                            title = "Battery-Saving Effects Mode",
                            subtitle = "Pauses background VFX automatically (enabled by default on low-RAM devices).",
                            checked = preferences.batterySaverEffects,
                            onCheckedChange = { enabled -> onUpdatePreferences { it.copy(batterySaverEffects = enabled) } },
                            testTag = "setting_battery_saver_vfx_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        ProfileToggleRow(
                            icon = Icons.Outlined.Animation,
                            title = stringResource(R.string.setting_animations_title),
                            subtitle = stringResource(R.string.setting_animations_desc),
                            checked = preferences.animationsEnabled,
                            onCheckedChange = onSetAnimationsEnabled,
                            testTag = "setting_animations_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        ProfileToggleRow(
                            icon = Icons.Outlined.AccessibilityNew,
                            title = stringResource(R.string.setting_reduced_motion_title),
                            subtitle = stringResource(R.string.setting_reduced_motion_desc),
                            checked = preferences.reducedMotion,
                            onCheckedChange = onSetReducedMotion,
                            testTag = "setting_reduced_motion_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        ProfileToggleRow(
                            icon = Icons.Outlined.Vibration,
                            title = stringResource(R.string.setting_haptics_title),
                            subtitle = stringResource(R.string.setting_haptics_desc),
                            checked = preferences.hapticsEnabled,
                            onCheckedChange = onSetHapticsEnabled,
                            testTag = "setting_haptics_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        ProfileToggleRow(
                            icon = Icons.Outlined.Speed,
                            title = "Data-Saving Mode",
                            subtitle = "Caps streaming resolution to conserve mobile data and reduce buffering.",
                            checked = preferences.dataSaverMode,
                            onCheckedChange = onSetDataSaverMode,
                            testTag = "setting_data_saver_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        ProfileToggleRow(
                            icon = Icons.Outlined.Language,
                            title = "Wi-Fi-Only Downloads",
                            subtitle = "Require unmetered Wi-Fi before downloading movies offline.",
                            checked = preferences.wifiOnlyDownloads,
                            onCheckedChange = onSetWifiOnlyDownloads,
                            testTag = "setting_wifi_only_toggle"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Appearance Theme",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryText
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("dark" to "Dark", "light" to "Light", "system" to "System").forEach { (id, label) ->
                                    FilterChip(
                                        selected = preferences.themeMode == id,
                                        onClick = { onSetThemeMode(id) },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                                            selectedLabelColor = colors.primaryText
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("setting_theme_$id")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Playback, Account & About & Legal Settings
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.profile_settings_heading),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column {
                        ProfileSettingRow(
                            icon = Icons.Outlined.PlayCircle,
                            title = "Max HD & Playback Preferences",
                            subtitle = "${draftQuality} · ${maxHdCapability?.effectiveQualityBadge ?: "Auto Device & Wi-Fi"}",
                            onClick = {
                                val next = if (draftQuality == "Max HD") "Auto" else "Max HD"
                                draftQuality = next
                                onSaveMoviePreferences(moviePreferences.copy(preferredQualityMode = next))
                            },
                            testTag = "profile_setting_0"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)
                        ProfileSettingRow(
                            icon = Icons.Outlined.Language,
                            title = currentLangPack.strings.settingLanguageTitle,
                            subtitle = "${currentLangPack.flagEmoji} ${currentLangPack.displayLabel} · Main: English (${com.example.ui.i18n.ZpwLanguageCatalog.allPacks.size} packs)",
                            onClick = { showLanguageDialog = true },
                            testTag = "profile_setting_1"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)
                        ProfileSettingRow(
                            icon = Icons.Outlined.Settings,
                            title = stringResource(R.string.setting_account_title),
                            subtitle = stringResource(R.string.setting_account_desc),
                            onClick = onOpenAuth,
                            testTag = "profile_setting_2"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)
                        ProfileSettingRow(
                            icon = Icons.Outlined.Info,
                            title = "Streaming Server Cluster (${serverCluster.healthyNodes}/${serverCluster.enabledNodes} Healthy)",
                            subtitle = "${serverCluster.availabilityPercent}% uptime · ${serverCluster.avgLatencyMs?.let { "${it} ms avg" } ?: "Tap to test all ${serverCluster.totalNodes} servers"}",
                            onClick = {
                                showServerClusterDialog = true
                                onVerifyConnectivity()
                            },
                            testTag = "profile_setting_backend_status"
                        )
                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)
                        ProfileSettingRow(
                            icon = Icons.Outlined.Gavel,
                            title = stringResource(R.string.about_legal_heading),
                            subtitle = stringResource(R.string.about_legal_subtitle),
                            onClick = { showLegalDialog = true },
                            testTag = "profile_setting_about_legal"
                        )
                    }
                }
            }

            if (showLanguageDialog) {
                com.example.ui.components.ZpwLanguagePackDialog(
                    selectedLanguageCode = preferences.languageCode,
                    onSelectLanguage = onSetLanguagePack,
                    onDismiss = { showLanguageDialog = false }
                )
            }

            if (showServerClusterDialog) {
                com.example.ui.components.ZpwServerClusterDialog(
                    cluster = serverCluster,
                    onProbeAll = onProbeServerCluster,
                    onDismiss = { showServerClusterDialog = false }
                )
            }

            // Official About ZINDAPAKWATCH & Ownership Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.about_zpw_heading),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_about_zpw_card"),
                    shape = RoundedCornerShape(8.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.primaryBackground,
                                border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.4f)),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_brand_crest),
                                    contentDescription = stringResource(R.string.cd_brand_logo),
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                ZpwWordmark(fontSize = 17.sp, compact = false)
                                Text(
                                    text = stringResource(R.string.brand_tagline),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

                        AboutDetailLine(
                            label = stringResource(R.string.about_official_app_label),
                            value = stringResource(R.string.brand_wordmark)
                        )
                        AboutDetailLine(
                            label = stringResource(R.string.about_creator_label),
                            value = stringResource(R.string.brand_creator_credit)
                        )
                        AboutDetailLine(
                            label = stringResource(R.string.about_powered_label),
                            value = stringResource(R.string.brand_powered_by),
                            accentValue = true
                        )
                        AboutDetailLine(
                            label = stringResource(R.string.about_copyright_label),
                            value = stringResource(R.string.brand_copyright_full)
                        )
                    }
                }
            }

            ZpwBrandFooter()

            Spacer(modifier = Modifier.height(if (isCompact) 88.dp else 16.dp))
        }
    }

    if (showLegalDialog) {
        AlertDialog(
            onDismissRequest = { showLegalDialog = false },
            containerColor = colors.secondarySurface,
            titleContentColor = colors.primaryText,
            textContentColor = colors.secondaryText,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = colors.emerald
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.about_legal_heading),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZpwWordmark(fontSize = 18.sp, compact = false)
                    Text(
                        text = stringResource(R.string.brand_creator_credit),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.primaryText
                    )
                    Text(
                        text = stringResource(R.string.brand_powered_by),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.emerald
                    )
                    Text(
                        text = stringResource(R.string.brand_copyright_full),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showLegalDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_close),
                        color = colors.emerald
                    )
                }
            }
        )
    }
}

@Composable
private fun AboutDetailLine(
    label: String,
    value: String,
    accentValue: Boolean = false
) {
    val colors = ZpwTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (accentValue) colors.emerald else colors.primaryText
        )
    }
}

@Composable
private fun ProfileToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val colors = ZpwTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.secondaryText,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primaryText
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.primaryText,
                checkedTrackColor = colors.emerald,
                uncheckedThumbColor = colors.secondaryText,
                uncheckedTrackColor = colors.elevatedSurface
            )
        )
    }
}

@Composable
private fun ProfileSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = ZpwTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.secondaryText,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primaryText
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.mutedText,
            modifier = Modifier.size(20.dp)
        )
    }
}
