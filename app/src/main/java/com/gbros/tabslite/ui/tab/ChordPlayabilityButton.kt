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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.chord.ChordOptimizationMode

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
    Funk(R.string.chord_optimization_funk, R.string.chord_mode_funk_description, R.string.chord_optimization_funk_short, ChordOptimizationMode.Funk),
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

/** Song-wide chord mode selector on the tab header. */
@Composable
internal fun ChordPlayabilityButton(
    state: TabUiState,
    actions: TabChordActions,
    onSimplify: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val current = state.shapeStyle()
    Box {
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
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ShapeStyle.entries.filter { it.mode == null || state.chords.canOptimizeShapes }.forEach { style ->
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
                    onClick = {
                        expanded = false
                        if (style != current) actions.onChordModeSelected(style.mode, style == ShapeStyle.Simplified)
                    },
                )
            }
            if (current != ShapeStyle.Original) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_section_settings)) },
                    leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    onClick = {
                        expanded = false
                        if (current == ShapeStyle.Simplified) onSimplify() else editing = true
                    },
                )
            }
        }
    }
    if (!editing) return

    val prefs = state.chords.shapePreferences
    var lower by remember { mutableStateOf(prefs.preferLowerFrets) }
    var movement by remember { mutableStateOf(prefs.minimizeMovement) }
    AlertDialog(
        onDismissRequest = { editing = false },
        title = { Text(stringResource(current.buttonLabel)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (current == ShapeStyle.Automatic) {
                    Text(stringResource(R.string.chord_optimization_result, state.chords.automaticallyOptimizedChords.size))
                }
                Text(stringResource(R.string.chord_style_preferences), style = MaterialTheme.typography.labelLarge)
                StyleCheck(R.string.chord_prefer_lower_frets, lower) { lower = it }
                StyleCheck(R.string.chord_style_min_movement, movement) { movement = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                editing = false
                actions.onChordPlayingStyleChanged(prefs.copy(preferLowerFrets = lower, minimizeMovement = movement))
            }) { Text(stringResource(R.string.chord_style_done)) }
        },
        dismissButton = { TextButton(onClick = { editing = false }) { Text(stringResource(android.R.string.cancel)) } },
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
