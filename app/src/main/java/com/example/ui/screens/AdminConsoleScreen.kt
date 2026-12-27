package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.AdminAuditLogDoc
import com.example.data.firebase.AdminPolicyDoc
import com.example.data.firebase.AdminSeatDoc
import com.example.data.firebase.FirestoreMovieDoc
import com.example.data.firebase.FirestoreShortDoc
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.horizontalContentPadding

@Composable
fun AdminConsoleScreen(
    windowClass: ZpwWindowClass,
    isAdmin: Boolean,
    isBusy: Boolean,
    isServerOnline: Boolean = true,
    serverLatencyMs: Long? = null,
    adminPolicy: AdminPolicyDoc,
    adminSeats: List<AdminSeatDoc>,
    movies: List<FirestoreMovieDoc>,
    communityShorts: List<FirestoreShortDoc>,
    auditLogs: List<AdminAuditLogDoc>,
    onBackClick: () -> Unit,
    onOpenAiControlCentre: () -> Unit = {},
    onOpenPerformanceDashboard: () -> Unit = {},
    onPingServer: () -> Unit = {},
    onUploadMovie: (
        title: String,
        description: String,
        pillar: String,
        genre: String,
        releaseYear: String,
        ageRating: String,
        durationLabel: String,
        formatLabel: String,
        hlsManifestUrl: String,
        selectedVideoLabel: String,
        featured: Boolean,
        downloadable: Boolean
    ) -> Unit,
    onDeleteMovie: (movieId: String, title: String) -> Unit,
    onDeleteShort: (shortId: String) -> Unit,
    onToggleHlsSecurity: (Boolean) -> Unit,
    onSaveHlsConfig: (
        hlsStreamEnabled: Boolean,
        hlsRequireSignedTokens: Boolean,
        hlsDefaultStreamUrl: String
    ) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val hPadding = horizontalContentPadding(windowClass)
    BackHandler(onBack = onBackClick)

    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var pillar by rememberSaveable { mutableStateOf("Movies") }
    var genre by rememberSaveable { mutableStateOf("Drama") }
    var releaseYear by rememberSaveable { mutableStateOf("2026") }
    var ageRating by rememberSaveable { mutableStateOf("PG-13") }
    var durationLabel by rememberSaveable { mutableStateOf("2h 10m") }
    var formatLabel by rememberSaveable { mutableStateOf("4K HDR") }
    var hlsManifestUrl by rememberSaveable { mutableStateOf("") }
    var pickedVideoName by rememberSaveable { mutableStateOf("") }
    var featured by rememberSaveable { mutableStateOf(false) }
    var downloadable by rememberSaveable { mutableStateOf(true) }
    var globalHlsUrl by rememberSaveable(adminPolicy.hlsDefaultStreamUrl) {
        mutableStateOf(adminPolicy.hlsDefaultStreamUrl)
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedVideoName = uri.lastPathSegment ?: "selected_movie.mp4"
        }
    }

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
                shape = RoundedCornerShape(12.dp),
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
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = Color(0xFFFF7A7A),
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "Admin Access Denied",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    Text(
                        text = "Only the authorized ZINDAPAKWATCH Admin can upload movies or manage the platform.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                    Button(
                        onClick = onBackClick,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Return")
                    }
                }
            }
        }
        return
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.elevatedSurface,
        unfocusedContainerColor = colors.secondarySurface,
        focusedBorderColor = colors.emerald,
        unfocusedBorderColor = colors.hairlineBorder,
        focusedTextColor = colors.primaryText,
        unfocusedTextColor = colors.primaryText,
        cursorColor = colors.emerald
    )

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
                .widthIn(max = 960.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("admin_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                            tint = colors.primaryText
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.admin_console_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                        Text(
                            text = stringResource(R.string.admin_badge),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.emeraldGlow
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.emerald.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "${adminPolicy.seatsUsed}/1 Admin",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Unlimited Cloud Storage & HLS Telemetry Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AdminMetricCard(
                    icon = Icons.Outlined.Storage,
                    title = "Unlimited Storage",
                    value = "Cloudflare R2 + Stream",
                    subtitle = "No storage cap · Automatic ABR HLS",
                    modifier = Modifier.weight(1f)
                )
                AdminMetricCard(
                    icon = Icons.Outlined.Security,
                    title = "Catalog Assets",
                    value = "${movies.size} Titles",
                    subtitle = "${communityShorts.size} Community Shorts",
                    modifier = Modifier.weight(1f)
                )
            }

            // Direct Intelligence & Diagnostics Shortcuts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenAiControlCentre,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.emeraldGlow,
                        contentColor = colors.primaryBackground
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_open_ai_control_button")
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AI Control Centre", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
                OutlinedButton(
                    onClick = onOpenPerformanceDashboard,
                    border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_open_performance_button")
                ) {
                    Icon(Icons.Outlined.Speed, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Performance", style = MaterialTheme.typography.labelLarge, color = colors.emeraldGlow)
                }
            }

            // 1. Movie Upload Studio (Admin Only)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_upload_panel")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            tint = colors.emeraldGlow
                        )
                        Text(
                            text = stringResource(R.string.admin_upload_movie_heading),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                    }

                    // Category selector pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Movies", "TV Series", "Documentaries").forEach { item ->
                            val selected = pillar == item
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) colors.emerald else colors.elevatedSurface)
                                    .clickable { pillar = item }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primaryText
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title", color = colors.secondaryText) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_movie_title_input")
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Synopsis / Description", color = colors.secondaryText) },
                        minLines = 2,
                        maxLines = 4,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_movie_desc_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = genre,
                            onValueChange = { genre = it },
                            label = { Text("Genre", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = releaseYear,
                            onValueChange = { releaseYear = it },
                            label = { Text("Year", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(0.65f)
                        )
                        OutlinedTextField(
                            value = ageRating,
                            onValueChange = { ageRating = it },
                            label = { Text("Rating", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(0.65f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = durationLabel,
                            onValueChange = { durationLabel = it },
                            label = { Text("Duration", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = formatLabel,
                            onValueChange = { formatLabel = it },
                            label = { Text("Quality Format", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = hlsManifestUrl,
                        onValueChange = { hlsManifestUrl = it },
                        label = { Text("Authorised HLS (.m3u8) or MP4 HTTPS URL", color = colors.secondaryText) },
                        placeholder = { Text("https://.../manifest/video.m3u8", color = colors.mutedText) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_movie_hls_input")
                    )

                    OutlinedButton(
                        onClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_pick_video_button")
                    ) {
                        Icon(Icons.Outlined.VideoFile, contentDescription = null, tint = colors.emeraldGlow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (pickedVideoName.isBlank()) {
                                stringResource(R.string.admin_pick_video_cta)
                            } else {
                                "Selected: $pickedVideoName"
                            },
                            color = colors.primaryText
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Allow Offline Downloads (Requires Internet)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.primaryText
                        )
                        Switch(
                            checked = downloadable,
                            onCheckedChange = { downloadable = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Feature in Home Hero Banner",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.primaryText
                        )
                        Switch(
                            checked = featured,
                            onCheckedChange = { featured = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald)
                        )
                    }

                    Button(
                        onClick = {
                            onUploadMovie(
                                title,
                                description,
                                pillar,
                                genre,
                                releaseYear,
                                ageRating,
                                durationLabel,
                                formatLabel,
                                hlsManifestUrl,
                                pickedVideoName,
                                featured,
                                downloadable
                            )
                            title = ""
                            description = ""
                            hlsManifestUrl = ""
                            pickedVideoName = ""
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("admin_publish_movie_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = colors.primaryText,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = stringResource(R.string.admin_publish_movie_cta),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            // 2. Two-Admin Roster & HLS Security Control
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.admin_seats_heading),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    if (adminSeats.isEmpty()) {
                        Text(
                            text = "Locked to 1 verified Admin UID (${adminPolicy.seatsUsed}/1 active).",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    } else {
                        adminSeats.forEach { seat ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.emeraldGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Seat ${seat.seatNumber}/2 · ${seat.displayName}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.primaryText
                                        )
                                        Text(
                                            text = seat.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = colors.emerald
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colors.hairlineBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.admin_storage_heading),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText
                            )
                            Text(
                                text = buildString {
                                    append(if (isServerOnline) "Server ONLINE" else "Server Offline")
                                    serverLatencyMs?.let { append(" (${it}ms)") }
                                    append(" · ")
                                    append(if (adminPolicy.hlsStreamEnabled) "Authorised HLS ACTIVE" else "Authorised HLS PAUSED")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (adminPolicy.hlsStreamEnabled && isServerOnline) colors.emeraldGlow else colors.secondaryText
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (adminPolicy.hlsStreamEnabled) colors.emerald.copy(alpha = 0.22f) else Color(0xFF442222),
                            border = BorderStroke(
                                1.dp,
                                if (adminPolicy.hlsStreamEnabled) colors.emeraldGlow else Color(0xFFFF7A7A)
                            )
                        ) {
                            Text(
                                text = if (adminPolicy.hlsStreamEnabled) "ON" else "OFF",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Authorised HLS Stream Master Switch",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primaryText
                            )
                            Text(
                                text = "Turn live adaptive HLS video playback ON or OFF across all apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Switch(
                            checked = adminPolicy.hlsStreamEnabled,
                            onCheckedChange = { enabled ->
                                onSaveHlsConfig(enabled, adminPolicy.hlsRequireSignedTokens, globalHlsUrl)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald),
                            modifier = Modifier.testTag("admin_hls_master_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Signed Token Authorization",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primaryText
                            )
                            Text(
                                text = "Require authenticated session tokens for HLS streams",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Switch(
                            checked = adminPolicy.hlsRequireSignedTokens,
                            onCheckedChange = onToggleHlsSecurity,
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald),
                            modifier = Modifier.testTag("admin_hls_signed_switch")
                        )
                    }

                    OutlinedTextField(
                        value = globalHlsUrl,
                        onValueChange = { globalHlsUrl = it },
                        label = { Text("Global Authorised HLS URL (.m3u8) Override") },
                        placeholder = { Text("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_global_hls_url_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "Tears of Steel" to com.example.ui.state.VerifiedFreeHlsStreams.TEARS_OF_STEEL,
                            "Sintel" to com.example.ui.state.VerifiedFreeHlsStreams.SINTEL,
                            "Big Buck" to com.example.ui.state.VerifiedFreeHlsStreams.BIG_BUCK_BUNNY
                        ).forEach { (label, url) ->
                            OutlinedButton(
                                onClick = { globalHlsUrl = url },
                                border = BorderStroke(1.dp, colors.hairlineBorder),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = colors.primaryText)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveHlsConfig(true, adminPolicy.hlsRequireSignedTokens, globalHlsUrl)
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_save_hls_button")
                        ) {
                            Text(
                                text = stringResource(R.string.admin_hls_save_cta),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        OutlinedButton(
                            onClick = onPingServer,
                            border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_ping_server_button")
                        ) {
                            Text(
                                text = stringResource(R.string.admin_ping_server_cta),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.emeraldGlow
                            )
                        }
                    }
                }
            }

            // 3. Manage Published Movies & Community Moderation
            if (movies.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Published Catalog Control (${movies.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                        movies.forEach { movie ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = movie.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primaryText
                                    )
                                    Text(
                                        text = "${movie.pillar} · ${movie.genre} · ${movie.formatLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText
                                    )
                                }
                                IconButton(onClick = { onDeleteMovie(movie.id, movie.title) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete ${movie.title}",
                                        tint = Color(0xFFFF8888)
                                    )
                                }
                            }
                            HorizontalDivider(color = colors.hairlineBorder)
                        }
                    }
                }
            }

            if (communityShorts.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Community Shorts Moderation (${communityShorts.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                        communityShorts.forEach { shortItem ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = shortItem.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primaryText
                                    )
                                    Text(
                                        text = "By ${shortItem.authorName} · ${shortItem.commentsCount} comments",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText
                                    )
                                }
                                IconButton(onClick = { onDeleteShort(shortItem.id) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Remove ${shortItem.title}",
                                        tint = Color(0xFFFF8888)
                                    )
                                }
                            }
                            HorizontalDivider(color = colors.hairlineBorder)
                        }
                    }
                }
            }

            if (auditLogs.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.admin_audit_heading),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                        auditLogs.take(10).forEach { log ->
                            Column {
                                Text(
                                    text = log.action,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.emeraldGlow
                                )
                                Text(
                                    text = log.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}

@Composable
private fun AdminMetricCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, colors.hairlineBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(20.dp))
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
            Text(text = value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        }
    }
}
