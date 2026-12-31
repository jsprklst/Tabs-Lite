package com.gbros.tabslite.ui.tab

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.chord.ChordOptimizationMode
import com.gbros.tabslite.data.chord.Instrument
import com.gbros.tabslite.data.chord.PianoVoicingOptimizer

private enum class ShapeStyle(
    @StringRes val label: Int,
    @StringRes val description: Int,
    @StringRes val buttonLabel: Int = label,
    val mode: ChordOptimizationMode? = null,
) {
    Original(R.string.chord_style_default, R.string.chord_mode_original_description),
    Simplified(R.string.chord_style_simplified, R.string.chord_mode_simplified_description),
    Automatic(R.string.chord_optimization_automatic, R.string.chord_mode_automatic_description, mode = ChordOptimizationMode.Automatic),
    Open(R.string.chord_optimization_open, R.string.chord_mode_open_description, mode = ChordOptimizationMode.OpenChords),
    Barre(R.string.chord_optimization_barre, R.string.chord_mode_barre_description, mode = ChordOptimizationMode.BarreChords),
    Triads(R.string.chord_optimization_triads_short, R.string.chord_mode_triads_description, mode = ChordOptimizationMode.Triads),
    Funk(R.string.chord_optimization_funk, R.string.chord_mode_funk_description, mode = ChordOptimizationMode.Funk),
    Power(R.string.chord_optimization_power, R.string.chord_mode_power_description, mode = ChordOptimizationMode.PowerChords),
    Root(R.string.piano_root_position, R.string.piano_mode_root_description, R.string.piano_root_short, ChordOptimizationMode.PianoRoot),
    Compact(R.string.piano_compact_voicings, R.string.piano_mode_compact_description, R.string.piano_compact_short, ChordOptimizationMode.PianoCompact),
}

private fun TabUiState.shapeStyle(): ShapeStyle = when {
    chords.simplify.active -> ShapeStyle.Simplified
    !chords.canOptimizeShapes || !chords.shapePreferences.optimize -> ShapeStyle.Original
    else -> when (chords.shapePreferences.mode) {
        ChordOptimizationMode.Automatic, ChordOptimizationMode.MinimalMovement -> ShapeStyle.Automatic
        ChordOptimizationMode.OpenChords, ChordOptimizationMode.StandardChords -> ShapeStyle.Open
        ChordOptimizationMode.BarreChords -> ShapeStyle.Barre
        ChordOptimizationMode.Triads, ChordOptimizationMode.CompactChords -> ShapeStyle.Triads
        ChordOptimizationMode.Funk -> ShapeStyle.Funk
        ChordOptimizationMode.PowerChords -> ShapeStyle.Power
        ChordOptimizationMode.PianoRoot -> ShapeStyle.Root
        ChordOptimizationMode.PianoCompact -> ShapeStyle.Compact
    }
}

/** Song-wide chord mode selector on the tab header. */
@Composable
internal fun ChordPlayabilityButton(
    state: TabUiState,
    actions: TabChordActions,
    onSimplify: () -> Unit,
) {
    val piano = state.chords.instrument == Instrument.Piano
    val offered = ShapeStyle.entries.filter { style ->
        style.mode == null || (state.chords.canOptimizeShapes &&
            if (piano) style.mode in PianoVoicingOptimizer.modes
            else style.mode !in setOf(ChordOptimizationMode.PianoRoot, ChordOptimizationMode.PianoCompact))
    }
    var expanded by remember(piano) { mutableStateOf(false) }
    var pendingSettings by remember(state.tab?.tabId, piano) { mutableStateOf<ShapeStyle?>(null) }
    var editing by remember(state.tab?.tabId, piano) { mutableStateOf<ShapeStyle?>(null) }
    val current = state.shapeStyle().takeIf { it in offered } ?: ShapeStyle.Original
    // Selecting a mode persists asynchronously. Only open its settings after the
    // selected mode reaches the UI, so the dialog never edits the previous mode.
    LaunchedEffect(current, pendingSettings) {
        if (pendingSettings == current) {
            pendingSettings = null
            if (current == ShapeStyle.Simplified) onSimplify()
            else if (current != ShapeStyle.Original) editing = current
        }
    }
    Box {
        OutlinedButton(onClick = { pendingSettings = null; expanded = true }, contentPadding = PaddingValues(start = 7.dp, end = 4.dp)) {
            Box(contentAlignment = Alignment.Center) {
                // Reserve the widest label in the user's language and font size without exposing
                // invisible alternatives to accessibility. Switching modes does not move controls.
                offered.filter { it != current }.forEach { style ->
                    Text(stringResource(style.buttonLabel), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alpha(0f).clearAndSetSemantics { })
                }
                Text(stringResource(current.buttonLabel), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (current == ShapeStyle.Original) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.primary)
            }
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp),
                tint = if (current == ShapeStyle.Original) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            offered.forEach { style ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(stringResource(style.label), color = if (style == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            val description = when {
                                style == current && style == ShapeStyle.Automatic ->
                                    stringResource(R.string.chord_optimization_result, state.chords.automaticallyOptimizedChords.size)
                                style == current && style == ShapeStyle.Simplified ->
                                    stringResource(R.string.chord_simplification_result,
                                        state.content.flatMap { block -> block.content.chords.mapNotNull { it.original } }.distinct().size)
                                else -> stringResource(style.description)
                            }
                            Text(description, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    modifier = Modifier.semantics { selected = style == current },
                    leadingIcon = { if (style == current) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    trailingIcon = {
                        if (style != ShapeStyle.Original) IconButton(onClick = {
                            expanded = false
                            pendingSettings = style
                            if (style != current) actions.onChordModeSelected(style.mode, style == ShapeStyle.Simplified)
                        }) {
                            Icon(Icons.Default.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.chord_mode_settings, stringResource(style.label)))
                        }
                    },
                    onClick = {
                        expanded = false
                        pendingSettings = null
                        if (style != current) actions.onChordModeSelected(style.mode, style == ShapeStyle.Simplified)
                    },
                )
            }
        }
    }
    if (editing != current) return

    val prefs = state.chords.shapePreferences
    var lower by remember(editing) { mutableStateOf(prefs.preferLowerFrets) }
    var movement by remember(editing) { mutableStateOf(prefs.minimizeMovement) }
    var leftBass by remember(editing) { mutableStateOf(prefs.pianoLeftBass) }
    AlertDialog(
        onDismissRequest = { editing = null },
        title = { Text(stringResource(current.buttonLabel)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (current == ShapeStyle.Automatic) {
                    Text(stringResource(R.string.chord_optimization_result, state.chords.automaticallyOptimizedChords.size))
                }
                Text(
                    stringResource(R.string.chord_style_preferences),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = if (current == ShapeStyle.Automatic) 12.dp else 0.dp),
                )
                if (piano) StyleCheck(R.string.piano_left_hand_bass, leftBass) { leftBass = it }
                else StyleCheck(R.string.chord_prefer_lower_frets, lower) { lower = it }
                StyleCheck(R.string.chord_style_min_movement, movement) { movement = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                editing = null
                actions.onChordPlayingStyleChanged(prefs.copy(preferLowerFrets = lower, minimizeMovement = movement, pianoLeftBass = leftBass))
            }) { Text(stringResource(R.string.generic_action_done)) }
        },
        dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun StyleCheck(@StringRes label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(stringResource(label))
    }
}

/** Direct instrument choice in the song header without opening the chord sheet. */
@Composable
internal fun TabInstrumentButton(state: TabUiState, onSelected: (Instrument) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    fun label(instrument: Instrument): Int = when (instrument) {
        Instrument.Guitar -> R.string.instrument_title_guitar
        Instrument.SevenStringGuitar -> R.string.instrument_title_guitar_7
        Instrument.Bass -> R.string.instrument_title_bass
        Instrument.Ukulele -> R.string.instrument_title_ukulele
        Instrument.Banjo -> R.string.instrument_title_banjo
        Instrument.TenorBanjo -> R.string.instrument_title_tenor_banjo
        Instrument.Piano -> R.string.instrument_title_piano
    }
    Box {
        TextButton(onClick = { expanded = true }, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Text(stringResource(label(state.chords.instrument)), maxLines = 1)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            state.chords.instrumentOptions.filter { !it.isPlus || state.chords.isPlus }.forEach { instrument ->
                DropdownMenuItem(
                    text = { Text(stringResource(label(instrument))) },
                    leadingIcon = if (instrument == state.chords.instrument) {{ Icon(Icons.Default.Check, contentDescription = null) }} else null,
                    modifier = Modifier.semantics { selected = instrument == state.chords.instrument },
                    onClick = { expanded = false; if (instrument != state.chords.instrument) onSelected(instrument) },
                )
            }
        }
    }
}
