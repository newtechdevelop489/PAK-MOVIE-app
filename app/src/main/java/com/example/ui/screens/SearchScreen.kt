package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.FirestoreShortDoc
import com.example.data.firebase.PublicUserProfileSummary
import com.example.ui.components.ZpwPageHeader
import com.example.ui.components.ZpwPosterGrid
import com.example.ui.state.ContentPillar
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.state.StepOnePlaceholderCatalog
import com.example.ui.state.ZpwMainViewModel.Companion.toSlotSpec
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.adaptivePosterColumns
import com.example.ui.util.horizontalContentPadding

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    windowClass: ZpwWindowClass,
    query: String,
    selectedPillar: ContentPillar?,
    communityShorts: List<FirestoreShortDoc> = emptyList(),
    userResults: List<PublicUserProfileSummary> = emptyList(),
    onQueryChange: (String) -> Unit,
    onSelectPillar: (ContentPillar?) -> Unit,
    onSearchUsers: (String) -> Unit = {},
    onOpenCommunity: () -> Unit = {},
    onPreviewSlot: (PlaceholderSlotSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val hPadding = horizontalContentPadding(windowClass)
    var activeTab by rememberSaveable { mutableStateOf("Movies") }
    var selectedGenre by rememberSaveable { mutableStateOf("All") }

    val movieResults = StepOnePlaceholderCatalog.movieSlots.filter { slot ->
        val trimmed = query.trim()
        val matchesQuery = trimmed.isEmpty() ||
            slot.slotTitle.contains(trimmed, ignoreCase = true) ||
            slot.genre.contains(trimmed, ignoreCase = true) ||
            slot.releaseYear.contains(trimmed, ignoreCase = true) ||
            slot.regionLabel.contains(trimmed, ignoreCase = true)
        val matchesGenre = selectedGenre == "All" || slot.genre.equals(selectedGenre, ignoreCase = true)
        matchesQuery && matchesGenre
    }
    val shortResults = (communityShorts.map { it.toSlotSpec() } + StepOnePlaceholderCatalog.shortSlots).filter { slot ->
        val trimmed = query.trim()
        trimmed.isEmpty() ||
            slot.slotTitle.contains(trimmed, ignoreCase = true) ||
            slot.genre.contains(trimmed, ignoreCase = true) ||
            slot.regionLabel.contains(trimmed, ignoreCase = true)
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ZpwPageHeader(title = stringResource(R.string.search_title))

            OutlinedTextField(
                value = query,
                onValueChange = {
                    onQueryChange(it)
                    if (activeTab == "Users") onSearchUsers(it)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("search_input"),
                placeholder = {
                    Text(
                        text = when (activeTab) {
                            "Users" -> "Search @username or display name…"
                            "Shorts" -> "Search Shorts & creators…"
                            else -> "Search movies, genres, year, country…"
                        },
                        color = colors.secondaryText
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.nav_search),
                        tint = colors.secondaryText
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.testTag("search_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = colors.secondaryText
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(6.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.elevatedSurface,
                    unfocusedContainerColor = colors.secondarySurface,
                    focusedBorderColor = colors.primaryText.copy(alpha = 0.45f),
                    unfocusedBorderColor = colors.hairlineBorder,
                    focusedTextColor = colors.primaryText,
                    unfocusedTextColor = colors.primaryText,
                    cursorColor = colors.primaryText
                )
            )

            // Unified Search Category Tabs: Movies / Shorts / Users
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Movies", "Shorts", "Users").forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = {
                            activeTab = tab
                            if (tab == "Users" && query.isNotBlank()) onSearchUsers(query)
                        },
                        label = { Text(tab) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.emerald.copy(alpha = 0.25f),
                            selectedLabelColor = colors.emeraldGlow
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("search_tab_${tab.lowercase()}")
                    )
                }
            }

            when (activeTab) {
                "Movies" -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("All", "Drama", "Thriller", "Mystery", "Classic", "Noir").forEach { genre ->
                            FilterChip(
                                selected = selectedGenre == genre,
                                onClick = { selectedGenre = genre },
                                label = { Text(genre) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    ZpwPosterGrid(
                        slots = movieResults,
                        columns = adaptivePosterColumns(windowClass),
                        onSlotClick = onPreviewSlot
                    )
                }

                "Shorts" -> {
                    ZpwPosterGrid(
                        slots = shortResults,
                        columns = adaptivePosterColumns(windowClass),
                        onSlotClick = onPreviewSlot
                    )
                }

                "Users" -> {
                    if (userResults.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.secondarySurface,
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Type a @username to find public profiles. Private accounts are protected.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                                OutlinedButton(onClick = onOpenCommunity, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("Open Community Hub")
                                }
                            }
                        }
                    } else {
                        userResults.forEach { user ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.secondarySurface,
                                border = BorderStroke(1.dp, colors.hairlineBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(user.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                                        Text("@${user.username}", style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow)
                                    }
                                    OutlinedButton(onClick = onOpenCommunity, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text("View")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
