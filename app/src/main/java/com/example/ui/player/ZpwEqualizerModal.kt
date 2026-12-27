package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.player.ZpwEqPreset
import com.example.player.ZpwEqualizerUiState
import com.example.ui.theme.ZpwTheme

@Composable
fun ZpwEqualizerModal(
    state: ZpwEqualizerUiState,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (ZpwEqPreset) -> Unit,
    onBandLevelChange: (bandIndex: Int, levelMb: Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ZpwTheme.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.92f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("player_equalizer_modal"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = colors.emeraldGlow,
                            modifier = Modifier.size(24.dp)
                        )
                        Column {
                            Text(
                                text = "Cinema Audio Equalizer",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText
                            )
                            Text(
                                text = state.statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.enabled && state.isHardwareSupported) colors.emeraldGlow else colors.secondaryText
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("eq_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Equalizer", tint = colors.primaryText)
                    }
                }

                // Master ON/OFF switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.enabled) "Equalizer Enabled" else "Equalizer Bypassed",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primaryText
                        )
                        Text(
                            text = state.preset.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                    }
                    Switch(
                        checked = state.enabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.primaryBackground,
                            checkedTrackColor = colors.emeraldGlow
                        ),
                        modifier = Modifier.testTag("eq_master_switch")
                    )
                }

                // Presets row
                Text(
                    text = "Movie Presets",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.secondaryText
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ZpwEqPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = state.preset == preset,
                            onClick = { onSelectPreset(preset) },
                            label = { Text(preset.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.emerald.copy(alpha = 0.28f),
                                selectedLabelColor = colors.emeraldGlow
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("eq_preset_${preset.id}")
                        )
                    }
                }

                HorizontalDivider(color = colors.hairlineBorder)

                // Frequency Band Sliders
                Text(
                    text = "Frequency Bands",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.secondaryText
                )
                state.bands.forEach { band ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = band.labelHz,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText
                            )
                            Text(
                                text = ZpwEqPreset.formatGainDb(band.levelMb),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (band.levelMb != 0) colors.emeraldGlow else colors.mutedText
                            )
                        }
                        Slider(
                            value = band.levelMb.toFloat(),
                            valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                            onValueChange = { onBandLevelChange(band.index, it.toInt()) },
                            enabled = state.enabled,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.emeraldGlow,
                                activeTrackColor = colors.emerald,
                                inactiveTrackColor = colors.hairlineBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("eq_band_slider_${band.index}")
                        )
                    }
                }

                HorizontalDivider(color = colors.hairlineBorder)

                // Bass Boost & Surround Virtualizer
                Text(
                    text = "Theater Enhancements",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.secondaryText
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Bass Boost", style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
                        Text("${state.bassBoostStrength / 10}%", style = MaterialTheme.typography.labelMedium, color = colors.emeraldGlow)
                    }
                    Slider(
                        value = state.bassBoostStrength.toFloat(),
                        valueRange = 0f..1000f,
                        onValueChange = { onBassBoostChange(it.toInt()) },
                        enabled = state.enabled,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.emeraldGlow,
                            activeTrackColor = colors.emerald,
                            inactiveTrackColor = colors.hairlineBorder
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("eq_bass_slider")
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Surround / Virtualizer", style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
                        Text("${state.virtualizerStrength / 10}%", style = MaterialTheme.typography.labelMedium, color = colors.emeraldGlow)
                    }
                    Slider(
                        value = state.virtualizerStrength.toFloat(),
                        valueRange = 0f..1000f,
                        onValueChange = { onVirtualizerChange(it.toInt()) },
                        enabled = state.enabled,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.emeraldGlow,
                            activeTrackColor = colors.emerald,
                            inactiveTrackColor = colors.hairlineBorder
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("eq_virtualizer_slider")
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReset,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("eq_reset_button")
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Flat")
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("eq_done_button")
                    ) {
                        Text("Apply & Close")
                    }
                }
            }
        }
    }
}
