package com.gbros.tabslite.ui.tab

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.chord.ChordOptimizationMode
import com.gbros.tabslite.data.chord.ChordProfile

private enum class ShapeStyle(
    @StringRes val label: Int,
    @StringRes val buttonLabel: Int = label,
    val mode: ChordOptimizationMode? = null,
) {
    Original(R.string.chord_style_default),
    Simplified(R.string.chord_style_simplified),
    Automatic(R.string.chord_optimization_automatic, mode = ChordOptimizationMode.Automatic),
    Open(R.string.chord_optimization_open, mode = ChordOptimizationMode.OpenChords),
    Barre(R.string.chord_optimization_barre, mode = ChordOptimizationMode.BarreChords),
    Triads(R.string.chord_optimization_triads_short, mode = ChordOptimizationMode.Triads),
    Funk(R.string.chord_optimization_funk, R.string.chord_optimization_funk_short, ChordOptimizationMode.Funk),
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
    }
}

/** The same song-wide selector is used by the header and the chord sheet. */
@Composable
internal fun ChordPlayabilityButton(
    state: TabUiState,
    actions: TabChordActions,
    onSimplify: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val current = state.shapeStyle()
    OutlinedButton(onClick = { expanded = true }, contentPadding = PaddingValues(start = 12.dp, end = 8.dp)) {
        Box(contentAlignment = Alignment.Center) {
            // Reserve the widest label in the user's language and font size without exposing
            // invisible alternatives to accessibility. Switching modes does not move controls.
            ShapeStyle.entries.filter { it != current }.forEach { style ->
                Text(stringResource(style.buttonLabel), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.alpha(0f).clearAndSetSemantics { })
            }
            Text(stringResource(current.buttonLabel), maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (current == ShapeStyle.Original) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.primary)
        }
        Icon(Icons.Default.ArrowDropDown, contentDescription = null,
            tint = if (current == ShapeStyle.Original) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary)
    }
    if (!expanded) return

    val prefs = state.chords.shapePreferences
    var selected by remember { mutableStateOf(current) }
    var lower by remember { mutableStateOf(prefs.preferLowerFrets) }
    var movement by remember { mutableStateOf(prefs.minimizeMovement || prefs.mode == ChordOptimizationMode.MinimalMovement) }
    val available = ShapeStyle.entries.filter { it.mode == null || state.chords.canOptimizeShapes }
    val selection = selected.takeIf { it in available } ?: ShapeStyle.Original
    AlertDialog(
        onDismissRequest = { expanded = false },
        title = { Text(stringResource(R.string.chord_style_shapes)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Column(Modifier.selectableGroup()) {
                    available.forEach { style ->
                        StyleRadio(style.label, checked = selection == style) { selected = style }
                    }
                }
                if (selection.mode != null) {
                    HorizontalDivider()
                    Text(stringResource(R.string.chord_style_preferences), style = MaterialTheme.typography.labelLarge)
                    StyleCheck(R.string.chord_prefer_lower_frets, lower) { lower = it }
                    StyleCheck(R.string.chord_style_min_movement, movement) { movement = it }
                }
                // Keep the existing independent no-capo shortcut and its immediate behavior.
                if (state.canToggleCapo) {
                    HorizontalDivider()
                    StyleCheck(R.string.no_capo_transpose, state.capoRemoved, labelArgument = state.tab?.capo ?: 0) {
                        expanded = false
                        actions.onToggleCapo()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                expanded = false
                if (state.chords.canOptimizeShapes) {
                    // Simplified has one predictable underlying shape mode; no hidden second style.
                    // Keep the manual grip map and both optional preferences intact.
                    val mode = selection.mode ?: if (selection == ShapeStyle.Simplified) ChordOptimizationMode.Automatic else prefs.mode
                    actions.onChordPlayingStyleChanged(prefs.copy(
                        optimize = selection != ShapeStyle.Original, mode = mode,
                        preferLowerFrets = lower, minimizeMovement = movement,
                    ))
                }
                if (selection == ShapeStyle.Simplified) {
                    if (!state.chords.simplify.active) actions.simplify.onLevelChange(ChordProfile.ORIGINAL_LEVEL - 1)
                    onSimplify()
                } else if (state.chords.simplify.active) {
                    actions.simplify.onLevelChange(ChordProfile.ORIGINAL_LEVEL)
                }
            }) { Text(stringResource(R.string.chord_style_done)) }
        },
        dismissButton = { TextButton(onClick = { expanded = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun StyleRadio(@StringRes label: Int, checked: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp)
            .selectable(selected = checked, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(selected = checked, onClick = null)
        Text(stringResource(label))
    }
}

@Composable
private fun StyleCheck(@StringRes label: Int, checked: Boolean, labelArgument: Int? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(if (labelArgument == null) stringResource(label) else stringResource(label, labelArgument))
    }
}
