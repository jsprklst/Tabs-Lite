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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.ChordShapePreferences
import com.gbros.tabslite.data.chord.ChordOptimizationMode
import com.gbros.tabslite.data.chord.ChordProfile
import com.gbros.tabslite.ui.tab.TabUiState

private enum class ShapeStyle(@StringRes val label: Int) {
    Default(R.string.chord_style_default),
    Automatic(R.string.chord_optimization_automatic),
    Standard(R.string.chord_style_standard),
    Compact(R.string.chord_style_compact),
}

private fun ChordShapePreferences.style(): ShapeStyle = if (!optimize) ShapeStyle.Default else when (mode) {
    ChordOptimizationMode.Automatic, ChordOptimizationMode.MinimalMovement -> ShapeStyle.Automatic
    ChordOptimizationMode.OpenChords, ChordOptimizationMode.BarreChords, ChordOptimizationMode.StandardChords -> ShapeStyle.Standard
    ChordOptimizationMode.Triads, ChordOptimizationMode.Funk, ChordOptimizationMode.CompactChords -> ShapeStyle.Compact
}

/** One compact entrance to the same song's playing preferences, from the header or chord selector. */
@Composable
internal fun ChordPlayabilityButton(
    state: TabUiState,
    actions: TabChordActions,
    onSimplify: (() -> Unit)?,
    shapesOnly: Boolean = false,
    showCurrent: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ShapeStyle?>(null) }
    val prefs = state.chords.shapePreferences
    val simplified = state.chords.simplify.active
    val style = prefs.style()
    val onApply: (ChordShapePreferences) -> Unit = {
        actions.onChordPlayingStyleChanged(it)
        if (!shapesOnly && simplified) actions.simplify.onLevelChange(ChordProfile.ORIGINAL_LEVEL)
    }
    Box {
        OutlinedButton(onClick = { expanded = true }, contentPadding = PaddingValues(start = 12.dp, end = 8.dp)) {
            Text(stringResource(if (shapesOnly || showCurrent) {
                if (!shapesOnly && simplified) R.string.chord_style_simplified else style.label
            } else R.string.chord_playability), maxLines = 1)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (state.chords.canOptimizeShapes) {
                StyleMenuItem(ShapeStyle.Default.label, style == ShapeStyle.Default && (shapesOnly || !simplified)) {
                    expanded = false
                    onApply(prefs.copy(optimize = false))
                }
            }
            if (!shapesOnly && onSimplify != null) {
                StyleMenuItem(R.string.chord_style_simplified, simplified) {
                    expanded = false
                    if (state.chords.canOptimizeShapes && !prefs.optimize) {
                        actions.onChordPlayingStyleChanged(prefs.copy(optimize = true, mode = ChordOptimizationMode.Automatic))
                    }
                    if (!simplified) actions.simplify.onLevelChange(ChordProfile.ORIGINAL_LEVEL - 1)
                    onSimplify()
                }
            }
            if (state.chords.canOptimizeShapes) {
                listOf(ShapeStyle.Automatic, ShapeStyle.Standard, ShapeStyle.Compact).forEach { option ->
                    StyleMenuItem(option.label, style == option && (shapesOnly || !simplified)) {
                        expanded = false
                        editing = option
                    }
                }
            }
            if (!shapesOnly && state.canToggleCapo) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.no_capo_transpose, state.tab?.capo ?: 0)) },
                    leadingIcon = { Checkbox(checked = state.capoRemoved, onCheckedChange = null) },
                    onClick = {
                        expanded = false
                        actions.onToggleCapo()
                    },
                )
            }
        }
    }
    editing?.let { option ->
        ShapeStyleDialog(option, prefs, onDismiss = { editing = null }, onApply = {
            editing = null
            onApply(it)
        })
    }
}

@Composable
private fun StyleMenuItem(@StringRes label: Int, checked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { if (checked) Icon(Icons.Default.Check, contentDescription = null) },
        onClick = onClick,
    )
}

@Composable
private fun ShapeStyleDialog(
    style: ShapeStyle,
    prefs: ChordShapePreferences,
    onDismiss: () -> Unit,
    onApply: (ChordShapePreferences) -> Unit,
) {
    // The pair is a single choice. New or previously combined styles start with
    // Open chords / Triads; an existing individual preference stays selected,
    // even if optimization was temporarily switched off.
    var secondSelected by remember(style) {
        mutableStateOf(
            (style == ShapeStyle.Standard && prefs.mode == ChordOptimizationMode.BarreChords) ||
                (style == ShapeStyle.Compact && prefs.mode == ChordOptimizationMode.Funk),
        )
    }
    var lower by remember(style) { mutableStateOf(prefs.preferLowerFrets) }
    var movement by remember(style) { mutableStateOf(prefs.minimizeMovement || prefs.mode == ChordOptimizationMode.MinimalMovement) }
    var familiar by remember(style) { mutableStateOf(prefs.preferFamiliarShapes) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(style.label)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (style == ShapeStyle.Automatic) {
                    Text(stringResource(R.string.chord_style_automatic_description), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(stringResource(R.string.chord_style_shapes), style = MaterialTheme.typography.labelLarge)
                    Column(Modifier.selectableGroup()) {
                        val firstLabel = if (style == ShapeStyle.Standard) R.string.chord_optimization_open else R.string.chord_optimization_triads
                        val secondLabel = if (style == ShapeStyle.Standard) R.string.chord_optimization_barre else R.string.chord_optimization_funk
                        StyleRadio(firstLabel, checked = !secondSelected) { secondSelected = false }
                        StyleRadio(secondLabel, checked = secondSelected) { secondSelected = true }
                    }
                }
                HorizontalDivider()
                Text(stringResource(R.string.chord_style_preferences), style = MaterialTheme.typography.labelLarge)
                StyleCheck(R.string.chord_prefer_lower_frets, lower) { lower = it }
                StyleCheck(R.string.chord_style_min_movement, movement) { movement = it }
                StyleCheck(R.string.chord_style_familiar, familiar) { familiar = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val mode = when (style) {
                        ShapeStyle.Standard -> if (secondSelected) ChordOptimizationMode.BarreChords else ChordOptimizationMode.OpenChords
                        ShapeStyle.Compact -> if (secondSelected) ChordOptimizationMode.Funk else ChordOptimizationMode.Triads
                        ShapeStyle.Automatic -> ChordOptimizationMode.Automatic
                        ShapeStyle.Default -> ChordOptimizationMode.Automatic
                    }
                    onApply(prefs.copy(optimize = true, mode = mode, preferLowerFrets = lower,
                        minimizeMovement = movement, preferFamiliarShapes = familiar))
                },
            ) { Text(stringResource(R.string.chord_style_done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

/** Each standard or compact group has exactly one selected option. */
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
