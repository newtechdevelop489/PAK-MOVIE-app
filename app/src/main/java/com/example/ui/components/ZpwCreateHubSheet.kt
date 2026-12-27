package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.ui.theme.ZpwTheme

enum class ZpwCreateTab(val label: String) {
    SHORT("Short"),
    MOVIE("Movie"),
    DOCUMENTARY("Documentary")
}

/**
 * Floating `+` Create & Upload Modal with 3 dedicated tabs:
 * - **Short:** Open to every signed-in user/creator (zero-permission Android Photo Picker).
 * - **Movie:** Publishes to Movies / TV Series catalog (locked to the single authorized Admin per Firestore security rules).
 * - **Documentary:** Publishes to Documentaries catalog (locked to the single authorized Admin per Firestore security rules).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZpwCreateHubSheet(
    isAdmin: Boolean,
    isAdminActionBusy: Boolean,
    onPublishShort: (title: String, caption: String, genre: String, durationLabel: String, mediaUri: String) -> Unit,
    onUploadMovieAsAdmin: (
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
    onOpenAdminStudio: () -> Unit,
    onOpenShortsFeed: () -> Unit,
    onOpenEcosystemHub: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ZpwTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by rememberSaveable { mutableStateOf(ZpwCreateTab.SHORT) }

    // Short composer state
    var shortTitle by rememberSaveable { mutableStateOf("") }
    var shortCaption by rememberSaveable { mutableStateOf("") }
    var shortTag by rememberSaveable { mutableStateOf("Entertainment") }
    var shortDuration by rememberSaveable { mutableStateOf("0:45") }
    var shortMediaUri by rememberSaveable { mutableStateOf("") }

    // Movie / TV Series composer state (Admin)
    var movieTitle by rememberSaveable { mutableStateOf("") }
    var movieSynopsis by rememberSaveable { mutableStateOf("") }
    var movieSubPillar by rememberSaveable { mutableStateOf("Movies") }
    var movieGenre by rememberSaveable { mutableStateOf("Drama") }
    var movieYear by rememberSaveable { mutableStateOf("2026") }
    var movieRating by rememberSaveable { mutableStateOf("PG-13") }
    var movieDuration by rememberSaveable { mutableStateOf("2h 05m") }
    var movieFormat by rememberSaveable { mutableStateOf("4K HDR") }
    var movieHlsUrl by rememberSaveable { mutableStateOf("") }
    var movieVideoLabel by rememberSaveable { mutableStateOf("") }
    var movieFeatured by rememberSaveable { mutableStateOf(false) }
    var movieDownloadable by rememberSaveable { mutableStateOf(true) }

    // Documentary composer state (Admin)
    var docTitle by rememberSaveable { mutableStateOf("") }
    var docSynopsis by rememberSaveable { mutableStateOf("") }
    var docTopic by rememberSaveable { mutableStateOf("History & Heritage") }
    var docYear by rememberSaveable { mutableStateOf("2026") }
    var docRating by rememberSaveable { mutableStateOf("PG") }
    var docDuration by rememberSaveable { mutableStateOf("54m") }
    var docFormat by rememberSaveable { mutableStateOf("4K HDR") }
    var docHlsUrl by rememberSaveable { mutableStateOf("") }
    var docVideoLabel by rememberSaveable { mutableStateOf("") }
    var docDownloadable by rememberSaveable { mutableStateOf(true) }

    val shortVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) shortMediaUri = uri.toString()
    }

    val movieVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            movieVideoLabel = uri.lastPathSegment?.take(48).orEmpty().ifBlank { "Selected Video" }
        }
    }

    val docVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            docVideoLabel = uri.lastPathSegment?.take(48).orEmpty().ifBlank { "Selected Documentary" }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.emeraldGlow,
        unfocusedBorderColor = colors.hairlineBorder,
        focusedTextColor = colors.primaryText,
        unfocusedTextColor = colors.primaryText,
        focusedContainerColor = colors.elevatedSurface,
        unfocusedContainerColor = colors.primaryBackground
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.secondarySurface,
        contentColor = colors.primaryText,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.testTag("create_hub_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.emerald,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Create",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Quick Post & Upload",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    Text(
                        text = if (isAdmin) {
                            "Publish Shorts, Movies, or Documentaries live to ZindaPakWatch"
                        } else {
                            "Post vertical Shorts directly to the feed or open Watch Rooms"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }

            // 3-Tab Switcher: Short | Movie | Documentary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZpwCreateTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val icon = when (tab) {
                        ZpwCreateTab.SHORT -> Icons.Outlined.VideoLibrary
                        ZpwCreateTab.MOVIE -> Icons.Outlined.Movie
                        ZpwCreateTab.DOCUMENTARY -> Icons.Outlined.Public
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { activeTab = tab },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.emerald.copy(alpha = 0.25f),
                            selectedLabelColor = colors.primaryText,
                            selectedLeadingIconColor = colors.emeraldGlow
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("create_hub_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when (activeTab) {
                ZpwCreateTab.SHORT -> {
                    // Community Short Composer (All Signed-In Users)
                    OutlinedTextField(
                        value = shortTitle,
                        onValueChange = { shortTitle = it },
                        label = { Text("Short Title", color = colors.secondaryText) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_hub_short_title")
                    )
                    OutlinedTextField(
                        value = shortCaption,
                        onValueChange = { shortCaption = it },
                        label = { Text("Caption & #hashtags", color = colors.secondaryText) },
                        minLines = 2,
                        maxLines = 4,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_hub_short_caption")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = shortTag,
                            onValueChange = { shortTag = it },
                            label = { Text("Category / Tag", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = shortDuration,
                            onValueChange = { shortDuration = it },
                            label = { Text("Length", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(0.65f)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            shortVideoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("create_hub_pick_short_video")
                    ) {
                        Icon(Icons.Outlined.VideoFile, contentDescription = null, tint = colors.emeraldGlow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (shortMediaUri.isBlank()) "Pick Short Video Clip (Optional)" else "Video Clip Attached",
                            color = colors.primaryText
                        )
                    }
                    Button(
                        onClick = {
                            onPublishShort(shortTitle, shortCaption, shortTag, shortDuration, shortMediaUri)
                            if (shortTitle.isNotBlank()) {
                                shortTitle = ""
                                shortCaption = ""
                                shortMediaUri = ""
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.emerald,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("create_hub_publish_short_btn")
                    ) {
                        Text("Publish Short to Feed", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }

                ZpwCreateTab.MOVIE -> {
                    if (isAdmin) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Movies", "TV Series").forEach { pillar ->
                                FilterChip(
                                    selected = movieSubPillar == pillar,
                                    onClick = { movieSubPillar = pillar },
                                    label = { Text(pillar) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.emerald.copy(alpha = 0.25f),
                                        selectedLabelColor = colors.primaryText
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("create_hub_pillar_${pillar.lowercase().replace(" ", "_")}")
                                )
                            }
                        }
                        OutlinedTextField(
                            value = movieTitle,
                            onValueChange = { movieTitle = it },
                            label = { Text("$movieSubPillar Title", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_hub_movie_title")
                        )
                        OutlinedTextField(
                            value = movieSynopsis,
                            onValueChange = { movieSynopsis = it },
                            label = { Text("Synopsis", color = colors.secondaryText) },
                            minLines = 2,
                            maxLines = 4,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_hub_movie_synopsis")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = movieGenre,
                                onValueChange = { movieGenre = it },
                                label = { Text("Genre", color = colors.secondaryText) },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = movieYear,
                                onValueChange = { movieYear = it },
                                label = { Text("Year", color = colors.secondaryText) },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(0.65f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = movieDuration,
                                onValueChange = { movieDuration = it },
                                label = { Text("Duration", color = colors.secondaryText) },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = movieFormat,
                                onValueChange = { movieFormat = it },
                                label = { Text("Format", color = colors.secondaryText) },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                        OutlinedTextField(
                            value = movieHlsUrl,
                            onValueChange = { movieHlsUrl = it },
                            label = { Text("HTTPS HLS Stream URL (.m3u8)", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_hub_movie_hls_url")
                        )
                        OutlinedButton(
                            onClick = {
                                movieVideoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("create_hub_pick_movie_video")
                        ) {
                            Icon(Icons.Outlined.VideoFile, contentDescription = null, tint = colors.emeraldGlow)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = movieVideoLabel.ifBlank { "Attach Video Reference (Optional)" },
                                color = colors.primaryText
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Allow Offline Download", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                            Switch(
                                checked = movieDownloadable,
                                onCheckedChange = { movieDownloadable = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald)
                            )
                        }
                        Button(
                            onClick = {
                                onUploadMovieAsAdmin(
                                    movieTitle,
                                    movieSynopsis,
                                    movieSubPillar,
                                    movieGenre,
                                    movieYear,
                                    movieRating,
                                    movieDuration,
                                    movieFormat,
                                    movieHlsUrl,
                                    movieVideoLabel,
                                    movieFeatured,
                                    movieDownloadable
                                )
                                if (movieTitle.isNotBlank() && movieSynopsis.isNotBlank()) {
                                    movieTitle = ""
                                    movieSynopsis = ""
                                    movieHlsUrl = ""
                                    movieVideoLabel = ""
                                    onDismiss()
                                }
                            },
                            enabled = !isAdminActionBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emerald,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("create_hub_upload_movie_btn")
                        ) {
                            Text(
                                text = if (isAdminActionBusy) "Publishing…" else "Publish $movieSubPillar to Catalog",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenAdminStudio()
                            },
                            border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("create_hub_open_admin_studio")
                        ) {
                            Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = colors.emeraldGlow)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Full Admin Movie Studio", color = colors.primaryText)
                        }
                    } else {
                        AdminLockedCatalogNotice(
                            title = "Admin-Only Movie Catalog",
                            message = "Official movie and series uploads are locked to the single authorized ZindaPakWatch Admin to protect backend security rules. You can publish Shorts anytime!",
                            onSwitchToShort = { activeTab = ZpwCreateTab.SHORT }
                        )
                    }
                }

                ZpwCreateTab.DOCUMENTARY -> {
                    if (isAdmin) {
                        OutlinedTextField(
                            value = docTitle,
                            onValueChange = { docTitle = it },
                            label = { Text("Documentary Title", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_hub_doc_title")
                        )
                        OutlinedTextField(
                            value = docSynopsis,
                            onValueChange = { docSynopsis = it },
                            label = { Text("Synopsis / Overview", color = colors.secondaryText) },
                            minLines = 2,
                            maxLines = 4,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_hub_doc_synopsis")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = docTopic,
                                onValueChange = { docTopic = it },
                                label = { Text("Topic", color = colors.secondaryText) },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = docYear,
                                onValueChange = { docYear = it },
                                label = { Text("Year", color = colors.secondaryText) },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(0.65f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = docDuration,
                                onValueChange = { docDuration = it },
                                label = { Text("Duration", color = colors.secondaryText) },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = docFormat,
                                onValueChange = { docFormat = it },
                                label = { Text("Format", color = colors.secondaryText) },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                        OutlinedTextField(
                            value = docHlsUrl,
                            onValueChange = { docHlsUrl = it },
                            label = { Text("HTTPS HLS Stream URL (.m3u8)", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_hub_doc_hls_url")
                        )
                        OutlinedButton(
                            onClick = {
                                docVideoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("create_hub_pick_doc_video")
                        ) {
                            Icon(Icons.Outlined.VideoFile, contentDescription = null, tint = colors.emeraldGlow)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = docVideoLabel.ifBlank { "Attach Documentary Clip (Optional)" },
                                color = colors.primaryText
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Allow Offline Download", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                            Switch(
                                checked = docDownloadable,
                                onCheckedChange = { docDownloadable = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald)
                            )
                        }
                        Button(
                            onClick = {
                                onUploadMovieAsAdmin(
                                    docTitle,
                                    docSynopsis,
                                    "Documentaries",
                                    docTopic,
                                    docYear,
                                    docRating,
                                    docDuration,
                                    docFormat,
                                    docHlsUrl,
                                    docVideoLabel,
                                    false,
                                    docDownloadable
                                )
                                if (docTitle.isNotBlank() && docSynopsis.isNotBlank()) {
                                    docTitle = ""
                                    docSynopsis = ""
                                    docHlsUrl = ""
                                    docVideoLabel = ""
                                    onDismiss()
                                }
                            },
                            enabled = !isAdminActionBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emerald,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("create_hub_upload_doc_btn")
                        ) {
                            Text(
                                text = if (isAdminActionBusy) "Publishing…" else "Publish Documentary to Catalog",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    } else {
                        AdminLockedCatalogNotice(
                            title = "Admin-Only Documentary Catalog",
                            message = "Official documentary uploads are locked to the single authorized ZindaPakWatch Admin. Share mini-docs or clips as Shorts directly in the feed!",
                            onSwitchToShort = { activeTab = ZpwCreateTab.SHORT }
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.hairlineBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenShortsFeed()
                    },
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("create_hub_goto_shorts")
                ) {
                    Icon(Icons.Outlined.VideoLibrary, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Shorts Feed", color = colors.primaryText, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenEcosystemHub()
                    },
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("create_hub_goto_rooms")
                ) {
                    Icon(Icons.Outlined.Groups, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rooms & Events", color = colors.primaryText, maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AdminLockedCatalogNotice(
    title: String,
    message: String,
    onSwitchToShort: () -> Unit
) {
    val colors = ZpwTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.elevatedSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "Admin only",
                    tint = colors.gold,
                    modifier = Modifier.size(24.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }
        }
        Button(
            onClick = onSwitchToShort,
            colors = ButtonDefaults.buttonColors(containerColor = colors.emerald, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("create_hub_switch_to_short_btn")
        ) {
            Text("Post a Short Instead")
        }
    }
}
