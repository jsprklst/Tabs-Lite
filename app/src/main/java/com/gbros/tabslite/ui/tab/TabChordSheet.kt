package com.gbros.tabslite.ui.tab

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.gbros.tabslite.data.chord.ChordOptimizationMode
import com.gbros.tabslite.data.chord.ChordNotation
import com.gbros.tabslite.data.chord.ChordTuning
import com.gbros.tabslite.data.chord.Instrument

/**
 * The sheet (or, if [docked], panel) for the chord the user tapped, if any ([TabUiState.chordDetails]), on the tab
 * screen and the remote; a null [onSimplifyClick] leaves simplifying out of its settings.
 */
@Composable
internal fun TabChordSheet(
    state: TabUiState,
    onDismiss: () -> Unit,
    onOriginalChange: (showOriginal: Boolean) -> Unit,
    onInstrumentSelected: (Instrument) -> Unit,
    onTuningSelected: (ChordTuning) -> Unit,
    onNavigateToAccount: () -> Unit,
    onUseFlatsToggled: (Boolean) -> Unit,
    onNotationChange: (ChordNotation) -> Unit,
    useFlats: Boolean = state.chords.useFlats,
    onSimplifyClick: (() -> Unit)? = null,
    docked: Boolean = false,
    modifier: Modifier = Modifier,
    onChordShapeSelected: ((String?) -> Unit)? = null,
    onResetAllChordShapes: (() -> Unit)? = null,
    onChordOptimizationChanged: ((Boolean) -> Unit)? = null,
    onChordOptimizationModeChanged: ((ChordOptimizationMode) -> Unit)? = null,
    onPreferLowerFretsChanged: ((Boolean) -> Unit)? = null,
    onSongChordSelected: ((String) -> Unit)? = null,
    chordPlayability: (@Composable () -> Unit)? = null,
) {
    val details = state.chordDetails ?: return
    // Include chords whose diagrams have not loaded yet, without repeating names.
    val songChords = (state.chordSequence.events.map { it.name } +
        state.chords.pinnedVariations.map { it.chordId } +
        listOf(details.simplified?.simpler ?: details.chord))
        .filterNot { it.equals("N.C.", ignoreCase = true) || it.equals("N.C", ignoreCase = true) }
        .distinct()
    ChordModalBottomSheet(
        songChords = songChords,
        chordPlayability = chordPlayability,
        manuallySavedChords = state.chords.manuallySavedChords,
        automaticallyOptimizedChords = state.chords.automaticallyOptimizedChords,
        onSongChordSelected = onSongChordSelected,
        title = details.chord,
        manualShapeId = details.manualShapeId,
        preferredShapeId = details.preferredShapeId,
        onChordShapeSelected = onChordShapeSelected.takeIf { details.canChooseShape },
        savedShapeCount = details.savedShapeCount ?: 0,
        automaticallyOptimizedShapeId = details.automaticallyOptimizedShapeId,
        onResetAllChordShapes = onResetAllChordShapes.takeIf { details.savedShapeCount != null },
        optimizeShapes = details.optimizeShapes,
        optimizationMode = details.optimizationMode,
        preferLowerFrets = details.preferLowerFrets,
        onPreferLowerFretsChanged = onPreferLowerFretsChanged.takeIf { details.canChooseShape && state.chords.instrument == Instrument.Guitar },
        onChordOptimizationModeChanged = onChordOptimizationModeChanged.takeIf { details.canChooseShape && state.chords.instrument == Instrument.Guitar },
        onChordOptimizationChanged = onChordOptimizationChanged.takeIf { details.canChooseShape && state.chords.instrument == Instrument.Guitar },
        chordVariations = details.variations,
        pianoVoicings = details.pianoVoicings,
        instrument = state.chords.instrument,
        tuning = state.chords.tuning,
        isPlus = state.chords.isPlus,
        instrumentOptions = state.chords.instrumentOptions,
        tuningOptions = state.chords.tuningOptions,
        useFlats = useFlats,
        loadingState = details.loadingState,
        simplerChord = details.simplerChord,
        missingReported = details.missingReported,
        onDismiss = onDismiss,
        simplified = details.simplified,
        onOriginalChange = onOriginalChange,
        onInstrumentSelected = onInstrumentSelected,
        onTuningSelected = onTuningSelected,
        onNavigateToAccount = onNavigateToAccount,
        onUseFlatsToggled = onUseFlatsToggled,
        notation = state.chords.chordNotation,
        onNotationChange = onNotationChange,
        simplify = state.chords.simplify,
        onSimplifyClick = onSimplifyClick,
        docked = docked,
        modifier = modifier,
    )
}
