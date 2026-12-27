package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ZpwFilterChipRow
import com.example.ui.components.ZpwPageHeader
import com.example.ui.components.ZpwPosterGrid
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.state.StepOnePlaceholderCatalog
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.adaptivePosterColumns
import com.example.ui.util.horizontalContentPadding

@Composable
fun DocumentariesScreen(
    windowClass: ZpwWindowClass,
    selectedFilter: String,
    onSelectFilter: (String) -> Unit,
    onPreviewSlot: (PlaceholderSlotSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val hPadding = horizontalContentPadding(windowClass)
    val filterOptions = listOf("All", "Nature", "Culture", "Investigative", "Expedition")
    val filteredSlots = if (selectedFilter == "All") {
        StepOnePlaceholderCatalog.documentarySlots
    } else {
        StepOnePlaceholderCatalog.documentarySlots.filter {
            it.genre.equals(selectedFilter, ignoreCase = true)
        }.ifEmpty { StepOnePlaceholderCatalog.documentarySlots }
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
            ZpwPageHeader(title = stringResource(R.string.docs_title))

            ZpwFilterChipRow(
                options = filterOptions,
                selectedOption = selectedFilter,
                onSelect = onSelectFilter,
                testTagPrefix = "docs_filter"
            )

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
