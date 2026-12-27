package com.example.ui.screens.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.firebase.FirestoreMovieDoc
import com.example.ui.theme.ZpwTheme

@Composable
fun AdminMoviesSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    var showUploadForm by rememberSaveable { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var editingMovie by remember { mutableStateOf<FirestoreMovieDoc?>(null) }
    var confirmDeleteMovie by remember { mutableStateOf<FirestoreMovieDoc?>(null) }

    // Upload form fields (Movies-only: Movie, Short Film, Documentary)
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var genre by rememberSaveable { mutableStateOf("Drama") }
    var releaseYear by rememberSaveable { mutableStateOf("2026") }
    var ageRating by rememberSaveable { mutableStateOf("PG-13") }
    var durationLabel by rememberSaveable { mutableStateOf("2h 10m") }
    var formatLabel by rememberSaveable { mutableStateOf("4K HDR") }
    var hlsManifestUrl by rememberSaveable { mutableStateOf("") }
    var pickedVideoName by rememberSaveable { mutableStateOf("") }
    var featured by rememberSaveable { mutableStateOf(false) }
    var downloadable by rememberSaveable { mutableStateOf(true) }

    // Collection creator fields
    var newColTitle by rememberSaveable { mutableStateOf("") }
    var newColDesc by rememberSaveable { mutableStateOf("") }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedVideoName = uri.lastPathSegment ?: "selected_movie.mp4"
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.elevatedSurface,
        unfocusedContainerColor = colors.primaryBackground,
        focusedBorderColor = colors.emeraldGlow,
        unfocusedBorderColor = colors.hairlineBorder,
        focusedTextColor = colors.primaryText,
        unfocusedTextColor = colors.primaryText
    )

    val moviesOnly = remember(data.movies) { data.movies.filter { it.pillar.equals("Movies", ignoreCase = true) } }
    val duplicates = remember(moviesOnly) {
        moviesOnly.groupBy { it.title.trim().lowercase() }.filter { it.key.isNotEmpty() && it.value.size > 1 }.keys
    }
    val missingMetaCount = remember(moviesOnly) {
        moviesOnly.count { it.description.length < 25 || it.hlsManifestUrl.isBlank() || it.genre.isBlank() }
    }

    val filtered = remember(moviesOnly, searchQuery, filter, duplicates) {
        moviesOnly.filter { m ->
            val q = searchQuery.trim().lowercase()
            val matchesQ = q.isEmpty() || m.title.lowercase().contains(q) || m.genre.lowercase().contains(q) || m.director.lowercase().contains(q)
            val matchesF = when (filter) {
                "Published" -> m.isPublished
                "Draft" -> !m.isPublished
                "Missing Metadata" -> m.description.length < 25 || m.hlsManifestUrl.isBlank()
                "Duplicates" -> m.title.trim().lowercase() in duplicates
                else -> true
            }
            matchesQ && matchesF
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Alerts row for duplicates / missing metadata
        if (duplicates.isNotEmpty() || missingMetaCount > 0) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF332614),
                border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = colors.gold)
                    Text(
                        text = buildString {
                            if (duplicates.isNotEmpty()) append("${duplicates.size} duplicate movie title cluster(s). ")
                            if (missingMetaCount > 0) append("$missingMetaCount movie(s) have incomplete metadata or blank HLS URL.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primaryText
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { showUploadForm = !showUploadForm },
                colors = ButtonDefaults.buttonColors(containerColor = colors.emerald, contentColor = colors.primaryText),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_toggle_upload_movie")
            ) {
                Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (showUploadForm) "Hide Upload Form" else "Add New Movie")
            }
        }

        // Upload Form
        if (showUploadForm) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_upload_panel")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Publish Feature Film (Movies-Only Catalog)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    OutlinedTextField(
                        value = title, onValueChange = { title = it },
                        label = { Text("Movie Title") }, singleLine = true, colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("admin_movie_title_input")
                    )
                    OutlinedTextField(
                        value = description, onValueChange = { description = it },
                        label = { Text("Synopsis / Description") }, minLines = 2, colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("admin_movie_desc_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = releaseYear, onValueChange = { releaseYear = it }, label = { Text("Year") }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(0.65f))
                        OutlinedTextField(value = ageRating, onValueChange = { ageRating = it }, label = { Text("Age") }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(0.65f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = durationLabel, onValueChange = { durationLabel = it }, label = { Text("Runtime") }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = formatLabel, onValueChange = { formatLabel = it }, label = { Text("Format") }, singleLine = true, colors = fieldColors, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(
                        value = hlsManifestUrl, onValueChange = { hlsManifestUrl = it },
                        label = { Text("Authorised HLS (.m3u8) HTTPS URL") }, singleLine = true, colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("admin_movie_hls_input")
                    )
                    OutlinedButton(
                        onClick = { videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_pick_video_button")
                    ) {
                        Icon(Icons.Outlined.VideoFile, contentDescription = null, tint = colors.emeraldGlow)
                        Spacer(Modifier.width(6.dp))
                        Text(if (pickedVideoName.isBlank()) "Attach Local Master Video" else "Selected: $pickedVideoName", color = colors.primaryText)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Allow Offline Downloads", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                        Switch(checked = downloadable, onCheckedChange = { downloadable = it }, colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Feature on Home Hero", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                        Switch(checked = featured, onCheckedChange = { featured = it }, colors = SwitchDefaults.colors(checkedTrackColor = colors.emerald))
                    }
                    Button(
                        onClick = {
                            callbacks.onUploadMovie(
                                title, description, "Movies", genre, releaseYear, ageRating,
                                durationLabel, formatLabel, hlsManifestUrl, pickedVideoName, featured, downloadable
                            )
                            title = ""; description = ""; hlsManifestUrl = ""; pickedVideoName = ""
                            showUploadForm = false
                        },
                        enabled = !data.isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_publish_movie_button")
                    ) {
                        if (data.isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.primaryText)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Publish Movie", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Search & Filter
        OutlinedTextField(
            value = searchQuery, onValueChange = { searchQuery = it },
            label = { Text("Search movies by title, genre or director") },
            singleLine = true, colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("admin_movies_search")
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Published", "Draft", "Missing Metadata", "Duplicates").forEach { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text(f, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.emerald.copy(alpha = 0.28f), selectedLabelColor = colors.primaryText)
                )
            }
        }

        // Movie List
        if (filtered.isEmpty()) {
            Surface(shape = RoundedCornerShape(10.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
                Text("No movies match this filter.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText, modifier = Modifier.padding(18.dp))
            }
        } else {
            filtered.forEach { movie ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, if (movie.title.trim().lowercase() in duplicates) colors.gold else colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(movie.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                                Text(
                                    text = "${movie.genre} · ${movie.releaseYear} · ${movie.formatLabel} · ${if (movie.isPublished) "PUBLISHED" else "DRAFT"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (movie.isPublished) colors.emeraldGlow else colors.gold
                                )
                            }
                            Row {
                                IconButton(onClick = { editingMovie = movie }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit ${movie.title}", tint = colors.emeraldGlow)
                                }
                                IconButton(onClick = { confirmDeleteMovie = movie }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ${movie.title}", tint = Color(0xFFFF8888))
                                }
                            }
                        }
                        if (movie.language.isNotBlank() || movie.country.isNotBlank() || movie.director.isNotBlank()) {
                            Text(
                                text = listOfNotNull(
                                    movie.director.takeIf { it.isNotBlank() }?.let { "Dir: $it" },
                                    movie.language.takeIf { it.isNotBlank() },
                                    movie.country.takeIf { it.isNotBlank() }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { callbacks.onToggleMoviePublished(movie) },
                                border = BorderStroke(1.dp, colors.hairlineBorder),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (movie.isPublished) "Unpublish" else "Publish", color = colors.primaryText)
                            }
                            Text(
                                text = if (movie.hlsManifestUrl.startsWith("https://")) "HLS Verified" else "Fallback stream active",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (movie.hlsManifestUrl.startsWith("https://")) colors.emeraldGlow else colors.mutedText
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = colors.hairlineBorder)

        // Collections Manager
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.CollectionsBookmark, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                    Text("Movie Collections (${data.collections.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                }
                OutlinedTextField(value = newColTitle, onValueChange = { newColTitle = it }, label = { Text("Collection Title (e.g. Pakistani Classics)") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = newColDesc, onValueChange = { newColDesc = it }, label = { Text("Description") }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        if (newColTitle.isNotBlank()) {
                            callbacks.onCreateCollection(newColTitle, newColDesc, moviesOnly.take(10).map { it.id })
                            newColTitle = ""; newColDesc = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create Collection")
                }
                data.collections.forEach { col ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(col.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                            Text("${col.movieIds.size} movies · ${col.description}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                        IconButton(onClick = { callbacks.onDeleteCollection(col.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete collection", tint = Color(0xFFFF8888))
                        }
                    }
                }
            }
        }
    }

    // Full Edit Movie Metadata Dialog
    editingMovie?.let { original ->
        var editTitle by remember(original.id) { mutableStateOf(original.title) }
        var editDesc by remember(original.id) { mutableStateOf(original.description) }
        var editGenre by remember(original.id) { mutableStateOf(original.genre) }
        var editLang by remember(original.id) { mutableStateOf(original.language) }
        var editCountry by remember(original.id) { mutableStateOf(original.country) }
        var editDirector by remember(original.id) { mutableStateOf(original.director) }
        var editCast by remember(original.id) { mutableStateOf(original.cast) }
        var editHls by remember(original.id) { mutableStateOf(original.hlsManifestUrl) }
        var editTrailer by remember(original.id) { mutableStateOf(original.trailerUrl) }
        var editSubs by remember(original.id) { mutableStateOf(original.subtitlesLabel) }
        var editAudio by remember(original.id) { mutableStateOf(original.audioLanguagesLabel) }

        AlertDialog(
            onDismissRequest = { editingMovie = null },
            containerColor = colors.secondarySurface,
            title = { Text("Edit Movie Metadata", color = colors.primaryText) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editTitle, onValueChange = { editTitle = it }, label = { Text("Title") }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(value = editDesc, onValueChange = { editDesc = it }, label = { Text("Synopsis") }, minLines = 2, colors = fieldColors)
                    OutlinedTextField(value = editGenre, onValueChange = { editGenre = it }, label = { Text("Genre") }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(value = editLang, onValueChange = { editLang = it }, label = { Text("Language") }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(value = editCountry, onValueChange = { editCountry = it }, label = { Text("Country") }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(value = editDirector, onValueChange = { editDirector = it }, label = { Text("Director") }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(value = editCast, onValueChange = { editCast = it }, label = { Text("Cast") }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(value = editHls, onValueChange = { editHls = it }, label = { Text("HLS URL (https://)") }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(value = editTrailer, onValueChange = { editTrailer = it }, label = { Text("Trailer URL (https://)") }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(value = editSubs, onValueChange = { editSubs = it }, label = { Text("Subtitles (e.g. EN, UR)") }, singleLine = true, colors = fieldColors)
                    OutlinedTextField(value = editAudio, onValueChange = { editAudio = it }, label = { Text("Audio Languages") }, singleLine = true, colors = fieldColors)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        callbacks.onUpdateMovie(
                            original.copy(
                                title = editTitle, description = editDesc, genre = editGenre,
                                language = editLang, country = editCountry, director = editDirector,
                                cast = editCast, hlsManifestUrl = editHls, trailerUrl = editTrailer,
                                subtitlesLabel = editSubs, audioLanguagesLabel = editAudio
                            )
                        )
                        editingMovie = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald)
                ) { Text("Save Changes") }
            },
            dismissButton = { TextButton(onClick = { editingMovie = null }) { Text("Cancel", color = colors.secondaryText) } }
        )
    }

    // Confirm Delete Dialog
    confirmDeleteMovie?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteMovie = null },
            containerColor = colors.secondarySurface,
            title = { Text("Delete Movie?", color = colors.primaryText) },
            text = { Text("Permanently remove '${target.title}' from the Firestore catalog? This cannot be undone.", color = colors.secondaryText) },
            confirmButton = {
                Button(
                    onClick = {
                        callbacks.onDeleteMovie(target.id, target.title)
                        confirmDeleteMovie = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB33939))
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteMovie = null }) { Text("Cancel", color = colors.secondaryText) } }
        )
    }
}
