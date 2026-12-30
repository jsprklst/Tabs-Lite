package com.gbros.tabslite.ui.tab

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.LoadingState
import com.gbros.tabslite.R
import com.gbros.tabslite.data.chord.ChordOptimizationMode
import com.gbros.tabslite.data.chord.ChordNotation
import com.gbros.tabslite.data.chord.ChordTuning
import com.gbros.tabslite.data.chord.ChordVariation
import com.gbros.tabslite.data.chord.Instrument
import com.gbros.tabslite.data.chord.PianoChordVoicing
import com.gbros.tabslite.data.tab.TabContentBlock
import com.gbros.tabslite.data.tab.TabText
import com.gbros.tabslite.ui.theme.AppTheme
import com.gbros.tabslite.ui.common.ErrorCard
import com.gbros.tabslite.ui.common.currentWindowSize

/**
 * The shapes of a chord the user tapped, with the instrument and chord settings: a bottom sheet, or if [docked] a
 * panel to put at the end of the screen's row, beside the tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChordModalBottomSheet(
    title: String,
    chordVariations: List<ChordVariation>,
    pianoVoicings: List<PianoChordVoicing>,
    instrument: Instrument,
    tuning: ChordTuning?,
    isPlus: Boolean,
    useFlats: Boolean,
    loadingState: LoadingState,
    onDismiss: () -> Unit,
    onInstrumentSelected: (Instrument) -> Unit,
    onTuningSelected: (ChordTuning) -> Unit,
    onNavigateToAccount: () -> Unit,
    onUseFlatsToggled: (Boolean) -> Unit,
    notation: ChordNotation = ChordNotation.English,
    onNotationChange: (ChordNotation) -> Unit = {},
    simplify: SimplifyChordsUiState = SimplifyChordsUiState(),
    /** Null to leave simplifying chords out of the sheet's settings */
    onSimplifyClick: (() -> Unit)? = null,
    /** The instruments and tunings offered ([TabChordsUiState.instrumentOptions], [TabChordsUiState.tuningOptions]) */
    instrumentOptions: List<Instrument> = Instrument.entries,
    tuningOptions: List<ChordTuning> = ChordTuning.forInstrument(instrument),
    /** The chord [chordVariations] are shapes of when there are none for this one ([ChordDetailsUiState.simplerChord]) */
    simplerChord: String? = null,
    missingReported: Boolean = false,
    /** The two chords to switch between if the one tapped is simplified ([ChordDetailsUiState.simplified]) */
    simplified: SimplifiedChordUiState? = null,
    onOriginalChange: (showOriginal: Boolean) -> Unit = {},
    docked: Boolean = false,
    modifier: Modifier = Modifier,
    manualShapeId: String? = null,
    preferredShapeId: String? = null,
    onChordShapeSelected: ((String?) -> Unit)? = null,
    savedShapeCount: Int = 0,
    automaticallyOptimizedShapeId: String? = null,
    onResetAllChordShapes: (() -> Unit)? = null,
    optimizeShapes: Boolean = false,
    onChordOptimizationChanged: ((Boolean) -> Unit)? = null,
    optimizationMode: ChordOptimizationMode = ChordOptimizationMode.Automatic,
    onChordOptimizationModeChanged: ((ChordOptimizationMode) -> Unit)? = null,
    preferLowerFrets: Boolean = false,
    onPreferLowerFretsChanged: ((Boolean) -> Unit)? = null,
    songChords: List<String> = emptyList(),
    manuallySavedChords: Set<String> = emptySet(),
    automaticallyOptimizedChords: Set<String> = emptySet(),
    onSongChordSelected: ((String) -> Unit)? = null,
    chordPlayability: (@Composable () -> Unit)? = null,
){
    val content = @Composable { diagramHeight: Dp, headerEnd: (@Composable () -> Unit)? ->
        ChordDetailsContent(
            title = title,
            chordVariations = chordVariations,
            pianoVoicings = pianoVoicings,
            instrument = instrument,
            tuning = tuning,
            isPlus = isPlus,
            useFlats = useFlats,
            loadingState = loadingState,
            onInstrumentSelected = onInstrumentSelected,
            onTuningSelected = onTuningSelected,
            onNavigateToAccount = onNavigateToAccount,
            onUseFlatsToggled = onUseFlatsToggled,
            notation = notation,
            onNotationChange = onNotationChange,
            simplify = simplify,
            onSimplifyClick = onSimplifyClick,
            instrumentOptions = instrumentOptions,
            tuningOptions = tuningOptions,
            simplerChord = simplerChord,
            missingReported = missingReported,
            simplified = simplified,
            onOriginalChange = onOriginalChange,
            diagramHeight = diagramHeight,
            headerEnd = headerEnd,
            manualShapeId = manualShapeId,
            preferredShapeId = preferredShapeId,
            onChordShapeSelected = onChordShapeSelected,
            savedShapeCount = savedShapeCount,
            automaticallyOptimizedShapeId = automaticallyOptimizedShapeId,
            onResetAllChordShapes = onResetAllChordShapes,
            optimizeShapes = optimizeShapes,
            onChordOptimizationChanged = onChordOptimizationChanged,
            optimizationMode = optimizationMode,
            onChordOptimizationModeChanged = onChordOptimizationModeChanged,
            preferLowerFrets = preferLowerFrets,
            onPreferLowerFretsChanged = onPreferLowerFretsChanged,
            songChords = songChords,
            manuallySavedChords = manuallySavedChords,
            automaticallyOptimizedChords = automaticallyOptimizedChords,
            onSongChordSelected = onSongChordSelected,
            chordPlayability = chordPlayability,
        )
    }
    if (docked) {
        val extraHeaderHeight = (if (onSongChordSelected != null && songChords.isNotEmpty()) 48.dp else 0.dp) +
            (if (onChordOptimizationChanged != null) 48.dp else 0.dp) +
            (if (onResetAllChordShapes != null) 48.dp else 0.dp)
        ChordDetailsPanel(onDismiss = onDismiss, modifier = modifier, extraHeaderHeight = extraHeaderHeight, content = content)
        return
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val windowSize = currentWindowSize()
    val sheetWidth = minOf(windowSize.width, windowSize.height, 640.dp)
    // where the window is wide, the sheet sits at the end, so the tab stays in view beside it, but clear of the
    // navigation buttons or a cutout there
    val endPadding = WindowInsets.safeDrawing.asPaddingValues().calculateEndPadding(LocalLayoutDirection.current)
    val startPadding = if (windowSize.isWide) (windowSize.width - sheetWidth - 16.dp - endPadding).coerceAtLeast(0.dp) else 0.dp

    ModalBottomSheet(
        modifier = Modifier.padding(start = startPadding, end = endPadding),
        sheetState = sheetState,
        onDismissRequest = onDismiss,
        sheetMaxWidth = sheetWidth
    ) {
        content(DEFAULT_DIAGRAM_HEIGHT, null)
    }
}

/** The chord sheet's [content] as a full-height panel with an X to close it (Back closes it too); the diagrams take the height left. */
@Composable
private fun ChordDetailsPanel(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    extraHeaderHeight: Dp = 0.dp,
    content: @Composable (diagramHeight: Dp, headerEnd: (@Composable () -> Unit)?) -> Unit,
) {
    BackHandler(onBack = onDismiss)
    // wide enough for the instrument and tuning's names where that leaves the tab most of the window
    val width = (currentWindowSize().width * 0.36f).coerceIn(CHORD_PANEL_MIN_WIDTH, CHORD_PANEL_MAX_WIDTH)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxHeight(),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                // clear of the status bar, and of the navigation buttons or a cutout at the end
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End))
                .width(width),
        ) {
            // the header's two rows, the dots and the gaps around the diagram take this much; measured outside
            // the scrolling column, which would leave the height unbounded
            val diagramHeight = (maxHeight - 152.dp - extraHeaderHeight).coerceIn(120.dp, DEFAULT_DIAGRAM_HEIGHT)
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(top = 4.dp)) {
                content(diagramHeight) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.generic_action_close))
                    }
                }
            }
        }
    }
}

/** The docked chord panel's width in a narrow window */
private val CHORD_PANEL_MIN_WIDTH = 264.dp

/** The docked chord panel's width in a wide window */
private val CHORD_PANEL_MAX_WIDTH = 296.dp

/**
 * The instrument and chord settings above a pager of the chord's shapes, or a spinner or error. With a [headerEnd] (the
 * panel's X), where height is short, the chord's name goes between the settings and it rather than on a row of its own.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChordDetailsContent(
    title: String,
    chordVariations: List<ChordVariation>,
    pianoVoicings: List<PianoChordVoicing>,
    instrument: Instrument,
    tuning: ChordTuning?,
    isPlus: Boolean,
    useFlats: Boolean,
    loadingState: LoadingState,
    onInstrumentSelected: (Instrument) -> Unit,
    onTuningSelected: (ChordTuning) -> Unit,
    onNavigateToAccount: () -> Unit,
    onUseFlatsToggled: (Boolean) -> Unit,
    notation: ChordNotation,
    onNotationChange: (ChordNotation) -> Unit,
    simplify: SimplifyChordsUiState,
    onSimplifyClick: (() -> Unit)?,
    instrumentOptions: List<Instrument>,
    tuningOptions: List<ChordTuning>,
    simplerChord: String?,
    missingReported: Boolean,
    simplified: SimplifiedChordUiState?,
    onOriginalChange: (showOriginal: Boolean) -> Unit,
    diagramHeight: Dp,
    headerEnd: (@Composable () -> Unit)?,
    manualShapeId: String?,
    preferredShapeId: String?,
    onChordShapeSelected: ((String?) -> Unit)?,
    savedShapeCount: Int,
    automaticallyOptimizedShapeId: String?,
    onResetAllChordShapes: (() -> Unit)?,
    optimizeShapes: Boolean,
    onChordOptimizationChanged: ((Boolean) -> Unit)?,
    optimizationMode: ChordOptimizationMode,
    onChordOptimizationModeChanged: ((ChordOptimizationMode) -> Unit)?,
    preferLowerFrets: Boolean,
    onPreferLowerFretsChanged: ((Boolean) -> Unit)?,
    songChords: List<String>,
    manuallySavedChords: Set<String>,
    automaticallyOptimizedChords: Set<String>,
    onSongChordSelected: ((String) -> Unit)?,
    chordPlayability: (@Composable () -> Unit)?,
) {
    // the English chord name, written in the chosen notation
    val shownTitle = notation.display(title)
    val shownSimplerChord = simplerChord?.let(notation::display)
    val fretted = instrument != Instrument.Piano && loadingState is LoadingState.Success
    val missingNote = if (fretted) missingChordNote(shownTitle, chordVariations.isEmpty(), shownSimplerChord, missingReported) else null
    // with nothing to draw there's room to say why; otherwise the diagram needs it
    val missingInfo = missingNote.takeIf { chordVariations.isNotEmpty() }
    // the switch already names the chord, unless the diagrams are of another one
    val titleShown = if (headerEnd == null) simplified == null || shownSimplerChord != null else simplified != null && shownSimplerChord != null
    val titleShapeAction = @Composable {
        if (!titleShown && fretted && (onChordShapeSelected != null || automaticallyOptimizedShapeId != null)) {
            ChordTitleShapeAction(manualShapeId, automaticallyOptimizedShapeId, onChordShapeSelected)
        }
    }
    val settingsButton = @Composable {
        ChordSettingsButton(
            useFlats = useFlats,
            onUseFlatsToggled = onUseFlatsToggled,
            simplify = simplify,
            onSimplifyClick = onSimplifyClick,
            notation = notation,
            onNotationChange = onNotationChange,
        )
    }
    Column {
        if (onSongChordSelected != null && songChords.isNotEmpty()) {
            ChordQuickPicker(
                chords = songChords,
                selectedChord = simplified?.simpler ?: title,
                notation = notation,
                manuallySavedChords = manuallySavedChords,
                automaticallyOptimizedChords = automaticallyOptimizedChords,
                onSelected = onSongChordSelected,
            )
        }
        if (chordPlayability != null) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp), contentAlignment = Alignment.CenterEnd) { chordPlayability() }
        } else if (onChordOptimizationChanged != null) {
            ChordOptimizationControls(
                optimized = optimizeShapes,
                mode = optimizationMode,
                onOptimizedChanged = onChordOptimizationChanged,
                onModeChanged = onChordOptimizationModeChanged,
                preferLowerFrets = preferLowerFrets,
                onPreferLowerFretsChanged = onPreferLowerFretsChanged,
            )
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            InstrumentSelector(
                instrument = instrument,
                tuning = tuning,
                isPlus = isPlus,
                onInstrumentSelected = onInstrumentSelected,
                onTuningSelected = onTuningSelected,
                onNavigateToAccount = onNavigateToAccount,
                instruments = instrumentOptions,
                tunings = tuningOptions,
            )
            if (onResetAllChordShapes != null) {
                ResetAllChordShapesButton(savedShapeCount, onResetAllChordShapes)
            }
            if (headerEnd == null) settingsButton()
        }
        if (headerEnd != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
                settingsButton()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.weight(1f)) {
                    if (simplified != null) {
                        SimplifiedChordSwitch(simplified, notation, onOriginalChange, modifier = Modifier.weight(1f), compact = true)
                    } else {
                        Text(
                            text = shownSimplerChord ?: shownTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (missingInfo != null) InfoTooltipButton(missingInfo)
                    }
                    titleShapeAction()
                }
                headerEnd()
            }
        } else if (simplified != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SimplifiedChordSwitch(simplified, notation, onOriginalChange, Modifier.weight(1f, fill = false))
                titleShapeAction()
            }
        }
        val pagerModifier = Modifier.padding(bottom = if (headerEnd == null) 8.dp else 0.dp)
        if (instrument == Instrument.Piano && pianoVoicings.isNotEmpty()) {
            // piano chords are generated locally, so there's no loading state to wait for
            PianoChordPager(
                title = shownTitle,
                voicings = pianoVoicings,
                useFlats = useFlats,
                notation = notation,
                modifier = pagerModifier,
                diagramHeight = diagramHeight,
                titleShown = simplified == null && headerEnd == null,
            )
        } else if (fretted) {
            ChordPager(
                // the chord the diagrams are of; the info icon says which one was tapped
                title = shownSimplerChord ?: shownTitle,
                chordVariations = chordVariations,
                preferredShapeId = preferredShapeId,
                manualShapeId = manualShapeId,
                automaticallyOptimizedShapeId = automaticallyOptimizedShapeId,
                onChordShapeSelected = onChordShapeSelected,
                modifier = pagerModifier,
                info = missingInfo,
                note = missingNote.takeIf { chordVariations.isEmpty() },
                diagramHeight = diagramHeight,
                titleShown = titleShown,
            )
        } else {
            Box(
                modifier = Modifier
                    // about as tall as the pager, so the sheet doesn't jump when the shapes load
                    .height(diagramHeight + if (headerEnd == null) 104.dp else 42.dp)
                    .fillMaxWidth()
                    .padding(all = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                // a piano chord with no voicings means we couldn't understand the chord name
                if (loadingState is LoadingState.Error || instrument == Instrument.Piano) {
                    ErrorCard(
                        text = String.format(
                            stringResource(id = R.string.message_chord_load_failed),
                            shownTitle
                        )
                    )
                } else {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

/** Switches between the simpler chord shown in the tab and the one the tab has, in place of the chord's name; [compact] fits it on a row of buttons */
@Composable
private fun SimplifiedChordSwitch(
    simplified: SimplifiedChordUiState,
    notation: ChordNotation,
    onOriginalChange: (showOriginal: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val options = listOf(
        Triple(false, simplified.simpler, R.string.chord_shown_simplified),
        Triple(true, simplified.original, R.string.chord_shown_original),
    )
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (original, chord, label) ->
            SegmentedButton(
                selected = simplified.showsOriginal == original,
                onClick = { onOriginalChange(original) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                // the names need the room a check mark would take, and the color says which is chosen
                icon = {},
                contentPadding = if (compact) PaddingValues(horizontal = 4.dp, vertical = 2.dp) else SegmentedButtonDefaults.ContentPadding,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = if (compact) 0.dp else 4.dp)) {
                    val typography = MaterialTheme.typography
                    Text(notation.display(chord), style = if (compact) typography.titleMedium else typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(label), style = if (compact) typography.labelSmall else typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** What to say when [chord] has no shapes or [simplerChord]'s are shown (plus that it was [reported]), or null if neither. */
@Composable
private fun missingChordNote(chord: String, noShapes: Boolean, simplerChord: String?, reported: Boolean): String? {
    val missing = when {
        simplerChord != null -> stringResource(R.string.chord_missing_simpler_shown, chord, simplerChord)
        noShapes -> stringResource(R.string.chord_missing, chord)
        else -> return null
    }
    return if (reported) missing + " " + stringResource(R.string.chord_missing_reported) else missing
}

/** Preview of the chord sheet for Am, open if [showModal]. */
@Composable
private fun ChordModalBottomSheetPreview (showModal: Boolean) {
    AppTheme {
        val testCase1 = TabText("""
        [tab]     [ch]C[/ch]                   [ch]Am[/ch] 
        That David played and it pleased the Lord[/tab]
    """.trimIndent())
        var bottomSheetTrigger by remember { mutableStateOf(showModal) }
        var chordToShow by remember { mutableStateOf("Am") }
        val blocks = listOf(TabContentBlock(testCase1, tab = true))

        if (bottomSheetTrigger) {
            ChordModalBottomSheet(
                title = chordToShow,
                chordVariations = List(3) { SampleAm },
                pianoVoicings = emptyList(),
                instrument = Instrument.Guitar,
                tuning = ChordTuning.standard(Instrument.Guitar),
                isPlus = false,
                useFlats = false,
                loadingState = LoadingState.Success,
                onDismiss = { },
                onInstrumentSelected = { },
                onTuningSelected = { },
                onNavigateToAccount = { },
                onUseFlatsToggled = { }
            )
        }
    }
}

/** Preview of the chord sheet open. */
@Preview
@Composable
private fun ChordModalBottomSheetExpandedPreview() {
    ChordModalBottomSheetPreview(true)
}

/** Preview of the chord sheet closed. */
@Preview
@Composable
private fun ChordModalBottomSheetClosedPreview() {
    ChordModalBottomSheetPreview(false)
}



/** A song-wide reset is deliberate; cancel keeps every saved shape unchanged. */
@Composable
internal fun ResetAllChordShapesButton(savedShapeCount: Int, onReset: () -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    TextButton(enabled = savedShapeCount > 0, onClick = { confirming = true }) {
        Text(stringResource(R.string.chord_reset_all_shapes), maxLines = 1)
    }
    if (confirming && savedShapeCount > 0) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.chord_reset_all_title)) },
            text = { Text(stringResource(R.string.chord_reset_all_message)) },
            confirmButton = {
                TextButton(onClick = { confirming = false; onReset() }) {
                    Text(stringResource(R.string.chord_reset_all_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) {
                    Text(stringResource(R.string.generic_action_cancel))
                }
            },
        )
    }
}

/** One compact, scrollable strip of the song's chords; selecting another keeps the sheet open. */
@Composable
internal fun ChordQuickPicker(
    chords: List<String>,
    selectedChord: String,
    notation: ChordNotation,
    manuallySavedChords: Set<String> = emptySet(),
    automaticallyOptimizedChords: Set<String> = emptySet(),
    onSelected: (String) -> Unit,
) {
    val names = chords.distinct()
    val selectedIndex = names.indexOf(selectedChord)
    val scroll = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceAtLeast(0))
    LaunchedEffect(selectedIndex, names) {
        if (selectedIndex >= 0 && scroll.layoutInfo.visibleItemsInfo.none { it.index == selectedIndex }) {
            scroll.scrollToItem(selectedIndex)
        }
    }
    LazyRow(
        state = scroll,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(names, key = { it }) { chord ->
            FilterChip(
                selected = chord == selectedChord,
                onClick = { if (chord != selectedChord) onSelected(chord) },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(notation.display(chord), maxLines = 1)
                        if (chord in manuallySavedChords) SavedShapeMarker()
                        else if (chord in automaticallyOptimizedChords) SavedShapeMarker(automaticallyOptimized = true)
                    }
                },
            )
        }
    }
}

/** Keep the switch and its preference on one line, including in the narrow docked panel. */
@Composable
internal fun ChordOptimizationControls(
    optimized: Boolean,
    mode: ChordOptimizationMode,
    onOptimizedChanged: (Boolean) -> Unit,
    onModeChanged: ((ChordOptimizationMode) -> Unit)?,
    preferLowerFrets: Boolean = false,
    onPreferLowerFretsChanged: ((Boolean) -> Unit)? = null,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        val compact = maxWidth < 320.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(if (compact && onModeChanged != null) R.string.chord_optimize_short else R.string.chord_optimize_shapes),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Switch(checked = optimized, onCheckedChange = onOptimizedChanged)
            if (onModeChanged != null) {
                ChordOptimizationModeSelector(mode, onModeChanged, Modifier.widthIn(max = 112.dp),
                    preferLowerFrets, onPreferLowerFretsChanged)
            }
        }
    }
}

@Composable
private fun compactOptimizationModeLabel(mode: ChordOptimizationMode): String = stringResource(
    when (mode) {
        ChordOptimizationMode.Automatic -> R.string.chord_optimization_automatic
        ChordOptimizationMode.OpenChords -> R.string.chord_optimization_open_short
        ChordOptimizationMode.BarreChords -> R.string.chord_optimization_barre_short
        ChordOptimizationMode.MinimalMovement -> R.string.chord_optimization_movement_short
        ChordOptimizationMode.Triads -> R.string.chord_optimization_triads_short
        ChordOptimizationMode.Funk -> R.string.chord_optimization_funk_short
        ChordOptimizationMode.StandardChords -> R.string.chord_style_standard
        ChordOptimizationMode.CompactChords -> R.string.chord_style_compact
    }
)

@Composable
private fun optimizationModeLabel(mode: ChordOptimizationMode): String = stringResource(
    when (mode) {
        ChordOptimizationMode.Automatic -> R.string.chord_optimization_automatic
        ChordOptimizationMode.OpenChords -> R.string.chord_optimization_open
        ChordOptimizationMode.BarreChords -> R.string.chord_optimization_barre
        ChordOptimizationMode.MinimalMovement -> R.string.chord_optimization_movement
        ChordOptimizationMode.Triads -> R.string.chord_optimization_triads
        ChordOptimizationMode.Funk -> R.string.chord_optimization_funk
        ChordOptimizationMode.StandardChords -> R.string.chord_style_standard
        ChordOptimizationMode.CompactChords -> R.string.chord_style_compact
    }
)

@Composable
private fun ChordOptimizationModeSelector(
    mode: ChordOptimizationMode,
    onModeChanged: (ChordOptimizationMode) -> Unit,
    modifier: Modifier = Modifier,
    preferLowerFrets: Boolean = false,
    onPreferLowerFretsChanged: ((Boolean) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        TextButton(onClick = { expanded = true }, contentPadding = PaddingValues(0.dp)) {
            Text(compactOptimizationModeLabel(mode), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false))
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ChordOptimizationMode.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optimizationModeLabel(option)) },
                    onClick = {
                        expanded = false
                        onModeChanged(option)
                    },
                )
            }
            if (onPreferLowerFretsChanged != null) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.chord_prefer_lower_frets)) },
                    leadingIcon = { Checkbox(checked = preferLowerFrets, onCheckedChange = null) },
                    onClick = { onPreferLowerFretsChanged(!preferLowerFrets) },
                )
            }
        }
    }
}
