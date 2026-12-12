package com.offlinemusic.player.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinemusic.player.playback.EqualizerState
import com.offlinemusic.player.ui.theme.YtmAccent
import com.offlinemusic.player.ui.theme.YtmPrimaryText
import com.offlinemusic.player.ui.theme.YtmSecondaryText
import com.offlinemusic.player.ui.theme.YtmSurface
import com.offlinemusic.player.ui.theme.YtmTertiaryText
import java.util.Locale

/**
 * Equalizer sheet: on/off, the phone's own presets or a custom curve, one slider per band
 * (dB). Changes reach the effect immediately and are stored when a drag ends. The band
 * layout comes from the device (`SoundEqualizer.state`), so nothing is assumed about it.
 */
@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun EqualizerSheet(
    state: EqualizerState,
    onEnabled: (Boolean) -> Unit,
    onBandLevel: (band: Int, levelMb: Int) -> Unit,
    onPreset: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = YtmSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Equalizer",
                        color = YtmPrimaryText,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = when {
                            !state.supported -> "Not supported on this phone"
                            !state.attached -> "Start a song to hear the changes"
                            else -> "Applies to Music only · saved automatically"
                        },
                        color = YtmTertiaryText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = state.enabled && state.supported, onCheckedChange = onEnabled, enabled = state.supported)
            }

            if (state.supported) {
                Spacer(Modifier.height(16.dp))
                PresetPicker(
                    current = state.presetName ?: "Custom",
                    presets = state.presets,
                    onPreset = onPreset
                )
                Spacer(Modifier.height(8.dp))
                state.bandFrequenciesHz.forEachIndexed { band, hz ->
                    val level = state.bandLevelsMb.getOrElse(band) { 0 }
                    val rangeMin = state.minLevelMb / 100f
                    val rangeMax = state.maxLevelMb / 100f
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = frequencyLabel(hz),
                                color = YtmSecondaryText,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.width(72.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = String.format(Locale.US, "%+.1f dB", level / 100f),
                                color = YtmPrimaryText,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Slider(
                            value = (level / 100f).coerceIn(rangeMin, rangeMax),
                            onValueChange = { onBandLevel(band, (it * 100f).toInt()) },
                            valueRange = rangeMin..rangeMax,
                            enabled = state.enabled,
                            modifier = Modifier.fillMaxWidth(),
                            colors = SliderDefaults.colors(
                                thumbColor = YtmAccent,
                                activeTrackColor = YtmAccent
                            )
                        )
                    }
                }
                if (state.presets.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Presets come from your phone's audio system; \"Custom\" keeps the sliders as you leave them.",
                        color = YtmTertiaryText,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

/** "60 Hz", "1 kHz", "12.5 kHz" from a hertz value. */
internal fun frequencyLabel(hz: Int): String = if (hz >= 1000) {
    val k = hz / 1000f
    if (k == k.toInt().toFloat()) "${k.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", k)
} else {
    "$hz Hz"
}

@Composable
private fun PresetPicker(current: String, presets: List<String>, onPreset: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) {
            Text(current, color = YtmPrimaryText, style = MaterialTheme.typography.labelLarge)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Preset", tint = YtmPrimaryText)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Custom") }, onClick = { expanded = false })
            presets.forEach { name ->
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    expanded = false
                    onPreset(name)
                })
            }
        }
    }
}
