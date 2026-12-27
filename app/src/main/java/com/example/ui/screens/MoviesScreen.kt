package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.MovieRecommendationResult
import com.example.data.firebase.FirestoreMovieDoc
import com.example.data.firebase.MovieCollectionDoc
import com.example.ui.components.ZpwFilterChipRow
import com.example.ui.components.ZpwPageHeader
import com.example.ui.components.ZpwPosterGrid
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.state.StepOnePlaceholderCatalog
import com.example.ui.state.ZpwMainViewModel
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.adaptivePosterColumns
import com.example.ui.util.horizontalContentPadding

@Composable
fun MoviesScreen(
    windowClass: ZpwWindowClass,
    selectedFilter: String,
    firestoreMovies: List<FirestoreMovieDoc> = emptyList(),
    movieCollections: List<MovieCollectionDoc> = emptyList(),
    recommendations: List<MovieRecommendationResult> = emptyList(),
    recommendationsSummary: String = "",
    isLoadingRecommendations: Boolean = false,
    recommendationsError: String? = null,
    newMovieAlertsEnabled: Boolean = true,
    onRefreshRecommendations: () -> Unit = {},
    onSelectFilter: (String) -> Unit,
    onPreviewSlot: (PlaceholderSlotSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val hPadding = horizontalContentPadding(windowClass)
    val filterOptions = listOf("All", "Drama", "Thriller", "Mystery", "Classic", "Noir", "Action")

    var selectedYear by rememberSaveable { mutableStateOf("All") }
    var selectedFormat by rememberSaveable { mutableStateOf("All") }
    var sortBy by rememberSaveable { mutableStateOf("Featured") }
    var selectedCollectionId by rememberSaveable { mutableStateOf<String?>(null) }

    val allMovies = remember(firestoreMovies) {
        val dynamic = firestoreMovies
            .filter { it.pillar == "Movies" }
            .map { with(ZpwMainViewModel.Companion) { it.toSlotSpec() } }
        (dynamic + StepOnePlaceholderCatalog.movieSlots).distinctBy { it.id }
    }

    val availableYears = remember(allMovies) {
        listOf("All") + allMovies.map { it.releaseYear }.filter { it.isNotBlank() }.distinct().sortedDescending()
    }
    val formatOptions = listOf("All", "4K", "HD")
    val sortOptions = listOf("Featured", "Newest", "Title A–Z")

    val curatedCollections = remember(movieCollections, allMovies) {
        if (movieCollections.isNotEmpty()) {
            movieCollections
        } else {
            listOf(
                MovieCollectionDoc(
                    id = "col_4k_cinema",
                    title = "4K Cinema Vault",
                    description = "Adaptive HLS masters ready in ultra-crisp 4K / HDR.",
                    movieIds = allMovies.filter { it.formatLabel.contains("4K", ignoreCase = true) }.map { it.id }
                ),
                MovieCollectionDoc(
                    id = "col_offline_ready",
                    title = "Download & Watch Offline",
                    description = "Movies enabled for internet download & offline playback.",
                    movieIds = allMovies.filter { it.downloadable }.map { it.id }
                ),
                MovieCollectionDoc(
                    id = "col_pakistani_spotlight",
                    title = "Pakistani Spotlight",
                    description = "Regional feature films and acclaimed stories.",
                    movieIds = allMovies.filter { it.regionLabel.contains("Pak", ignoreCase = true) }.map { it.id }
                )
            ).filter { it.movieIds.isNotEmpty() }
        }
    }

    val filteredSlots = remember(allMovies, selectedFilter, selectedYear, selectedFormat, sortBy, selectedCollectionId, curatedCollections) {
        var list = allMovies
        if (selectedCollectionId != null) {
            val col = curatedCollections.firstOrNull { it.id == selectedCollectionId }
            if (col != null) {
                val ids = col.movieIds.toSet()
                list = list.filter { it.id in ids }
            }
        }
        if (selectedFilter != "All") {
            val byGenre = list.filter { it.genre.equals(selectedFilter, ignoreCase = true) }
            if (byGenre.isNotEmpty()) list = byGenre
        }
        if (selectedYear != "All") {
            val byYear = list.filter { it.releaseYear == selectedYear }
            if (byYear.isNotEmpty()) list = byYear
        }
        if (selectedFormat != "All") {
            val byFmt = list.filter { it.formatLabel.contains(selectedFormat, ignoreCase = true) }
            if (byFmt.isNotEmpty()) list = byFmt
        }
        when (sortBy) {
            "Newest" -> list.sortedByDescending { it.releaseYear.toIntOrNull() ?: 0 }
            "Title A–Z" -> list.sortedBy { it.slotTitle.lowercase() }
            else -> list
        }
    }

    val latestAdminMovie = remember(firestoreMovies) {
        firestoreMovies.firstOrNull { it.pillar == "Movies" }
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
                .widthIn(max = 1200.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ZpwPageHeader(title = stringResource(R.string.movies_title))

            // New Movie Notification Banner (only when real admin movie exists & alerts enabled)
            if (newMovieAlertsEnabled && latestAdminMovie != null) {
                Surface(
                    onClick = { onPreviewSlot(with(ZpwMainViewModel.Companion) { latestAdminMovie.toSlotSpec() }) },
                    shape = RoundedCornerShape(10.dp),
                    color = colors.emerald.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("movies_new_release_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = colors.emeraldGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "New Movie Added: ${latestAdminMovie.title}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText
                            )
                            Text(
                                text = "${latestAdminMovie.genre} · ${latestAdminMovie.formatLabel} · HLS Stream Ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                    }
                }
            }

            // Availability Summary Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val hlsReadyCount = allMovies.count { it.hlsManifestUrl.startsWith("https://") }
                val offlineReadyCount = allMovies.count { it.downloadable }
                AvailabilityBadge("${allMovies.size} Movies Available")
                AvailabilityBadge("$hlsReadyCount HLS Ready")
                AvailabilityBadge("$offlineReadyCount Offline Enabled")
            }

            // PAK MOVIE DISCOVERY AI — Real Gemini Movie Recommendations
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("movies_ai_discovery_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = colors.emeraldGlow,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "For You · PAK MOVIE DISCOVERY AI",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.primaryText
                                )
                                Text(
                                    text = "Personalised movie picks powered by Gemini",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onRefreshRecommendations,
                            enabled = !isLoadingRecommendations,
                            border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("movies_ai_refresh_button")
                        ) {
                            if (isLoadingRecommendations) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = colors.emeraldGlow,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Refresh AI Picks",
                                    tint = colors.emeraldGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (recommendations.isEmpty()) "Get Picks" else "Refresh",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.emeraldGlow
                                )
                            }
                        }
                    }

                    if (recommendationsError != null) {
                        Text(
                            text = "AI Discovery error: $recommendationsError",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.gold
                        )
                    } else if (recommendations.isNotEmpty()) {
                        if (recommendationsSummary.isNotBlank()) {
                            Text(
                                text = recommendationsSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            recommendations.forEach { rec ->
                                val matchedSlot = allMovies.firstOrNull {
                                    it.id == rec.movieId || it.slotTitle.equals(rec.title, ignoreCase = true)
                                }
                                Surface(
                                    onClick = { if (matchedSlot != null) onPreviewSlot(matchedSlot) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.elevatedSurface,
                                    border = BorderStroke(1.dp, colors.hairlineBorder),
                                    modifier = Modifier
                                        .widthIn(min = 210.dp, max = 260.dp)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = rec.matchTag,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.emeraldGlow
                                        )
                                        Text(
                                            text = rec.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.primaryText
                                        )
                                        Text(
                                            text = rec.reason,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText,
                                            maxLines = 3
                                        )
                                    }
                                }
                            }
                        }
                    } else if (!isLoadingRecommendations) {
                        Text(
                            text = "Tap 'Get Picks' to generate real Gemini recommendations tailored to your favourite genres and watch history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText
                        )
                    }
                }
            }

            // Movie Collections Row
            if (curatedCollections.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CollectionsBookmark,
                            contentDescription = null,
                            tint = colors.emeraldGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Movie Collections",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        curatedCollections.forEach { col ->
                            val isSelected = selectedCollectionId == col.id
                            Surface(
                                onClick = {
                                    selectedCollectionId = if (isSelected) null else col.id
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) colors.emerald.copy(alpha = 0.22f) else colors.secondarySurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) colors.emeraldGlow else colors.hairlineBorder
                                ),
                                modifier = Modifier
                                    .widthIn(min = 185.dp, max = 230.dp)
                                    .heightIn(min = 48.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = col.title,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = colors.primaryText
                                    )
                                    Text(
                                        text = "${col.movieIds.size} movies · ${col.description}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Primary Genre Filter Row
            ZpwFilterChipRow(
                options = filterOptions,
                selectedOption = selectedFilter,
                onSelect = onSelectFilter,
                testTagPrefix = "movies_filter"
            )

            // Advanced Movie Filters: Year, Format & Sort
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Year:",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText
                )
                availableYears.forEach { yr ->
                    FilterChip(
                        selected = selectedYear == yr,
                        onClick = { selectedYear = yr },
                        label = { Text(yr, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                            selectedLabelColor = colors.primaryText
                        )
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Format:",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText
                )
                formatOptions.forEach { fmt ->
                    FilterChip(
                        selected = selectedFormat == fmt,
                        onClick = { selectedFormat = fmt },
                        label = { Text(fmt, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                            selectedLabelColor = colors.primaryText
                        )
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Sort:",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText
                )
                sortOptions.forEach { opt ->
                    FilterChip(
                        selected = sortBy == opt,
                        onClick = { sortBy = opt },
                        label = { Text(opt, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                            selectedLabelColor = colors.primaryText
                        )
                    )
                }
            }

            if (selectedCollectionId != null || selectedYear != "All" || selectedFormat != "All" || sortBy != "Featured") {
                Button(
                    onClick = {
                        selectedCollectionId = null
                        selectedYear = "All"
                        selectedFormat = "All"
                        sortBy = "Featured"
                        onSelectFilter("All")
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.elevatedSurface,
                        contentColor = colors.primaryText
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Reset Advanced Filters", style = MaterialTheme.typography.labelMedium)
                }
            }

            ZpwPosterGrid(
                slots = filteredSlots,
                columns = adaptivePosterColumns(windowClass),
                showSubtitle = true,
                onSlotClick = onPreviewSlot
            )

            Spacer(modifier = Modifier.height(if (windowClass == ZpwWindowClass.Compact) 96.dp else 16.dp))
        }
    }
}

@Composable
private fun AvailabilityBadge(label: String) {
    val colors = ZpwTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, colors.hairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudDone,
                contentDescription = null,
                tint = colors.emeraldGlow,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText
            )
        }
    }
}
