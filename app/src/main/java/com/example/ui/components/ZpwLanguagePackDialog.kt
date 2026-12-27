package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.ZpwLanguageCatalog
import com.example.ui.theme.ZpwTheme

@Composable
fun ZpwLanguagePackDialog(
    selectedLanguageCode: String,
    onSelectLanguage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ZpwTheme.colors
    var query by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf("All") }

    val filtered = remember(query, selectedRegion) {
        ZpwLanguageCatalog.filterPacks(query, selectedRegion)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.secondarySurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Language, contentDescription = null, tint = colors.emeraldGlow)
                Column {
                    Text(
                        text = "Language Packs (${ZpwLanguageCatalog.allPacks.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    Text(
                        text = "Main Language: English (Default & Fallback)",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.emeraldGlow
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search language (e.g. Urdu, Arabic, Spanish)…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.secondaryText) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.emeraldGlow,
                        unfocusedBorderColor = colors.hairlineBorder,
                        focusedTextColor = colors.primaryText,
                        unfocusedTextColor = colors.primaryText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("language_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ZpwLanguageCatalog.regions.forEach { region ->
                        FilterChip(
                            selected = selectedRegion == region,
                            onClick = { selectedRegion = region },
                            label = { Text(region, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                                selectedLabelColor = colors.primaryText
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.code }) { pack ->
                        val isSelected = pack.code.equals(selectedLanguageCode, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) colors.emerald.copy(alpha = 0.18f) else colors.elevatedSurface,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) colors.emeraldGlow else colors.hairlineBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    onSelectLanguage(pack.code)
                                    onDismiss()
                                }
                                .testTag("lang_pack_${pack.code}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(text = pack.flagEmoji, style = MaterialTheme.typography.titleMedium)
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = pack.displayLabel,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isSelected || pack.isPrimaryDefault) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = colors.primaryText
                                            )
                                            if (pack.isPrimaryDefault) {
                                                Text(
                                                    text = "MAIN",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.emeraldGlow
                                                )
                                            }
                                        }
                                        Text(
                                            text = buildString {
                                                append(pack.regionGroup)
                                                append(" · ")
                                                append(pack.code.uppercase())
                                                if (pack.isRtl) append(" · RTL")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = colors.emeraldGlow,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (!selectedLanguageCode.equals("en", ignoreCase = true)) {
                TextButton(
                    onClick = {
                        onSelectLanguage("en")
                        onDismiss()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("lang_reset_english_button")
                ) {
                    Text("Reset to English", color = colors.emeraldGlow)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Spacer(modifier = Modifier.size(2.dp))
                Text("Close", color = colors.primaryText)
            }
        }
    )
}
