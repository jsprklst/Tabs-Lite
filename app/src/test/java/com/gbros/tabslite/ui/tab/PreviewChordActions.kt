package com.gbros.tabslite.ui.tab

import com.gbros.tabslite.data.ChordShapePreferences
import com.gbros.tabslite.data.chord.ChordOptimizationMode

internal fun TabChordActions(
    onTransposeUp: () -> Unit = {},
    onChordModeSelected: (ChordOptimizationMode?, Boolean) -> Unit = { _, _ -> },
    onChordPlayingStyleChanged: (ChordShapePreferences) -> Unit = {},
): TabChordActions {
    val selectMode = onChordModeSelected
    val changeStyle = onChordPlayingStyleChanged
    return object : TabChordActions {
    override fun onTransposeUpClick() = onTransposeUp()
    override fun onChordModeSelected(mode: ChordOptimizationMode?, simplified: Boolean) = selectMode(mode, simplified)
    override fun onChordPlayingStyleChanged(prefs: ChordShapePreferences) = changeStyle(prefs)
}
}
