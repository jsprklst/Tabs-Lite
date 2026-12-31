package com.gbros.tabslite.ui.tab

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.VerticalDragHandle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.chord.ChordMarker
import com.gbros.tabslite.data.chord.ChordNotation
import com.gbros.tabslite.data.chord.ChordVariation
import com.gbros.tabslite.data.chord.ChordSection
import com.gbros.tabslite.data.chord.uniqueChordSections
import com.gbros.tabslite.data.chord.Instrument
import com.gbros.tabslite.data.chord.PianoChord
import com.gbros.tabslite.data.chord.PianoChordVoicing
import com.gbros.tabslite.ui.theme.AppTheme
import com.gbros.tabslite.utilities.LocalIsTv
import kotlin.math.roundToInt

/**
 * [chords]' diagrams (or [pianoChords]) in [chosenRows] rows (null for one) that scroll sideways, resized with a handle up to [maxHeight].
 * As [stuckFraction] goes from 0 to 1 it grows by the status bar's height. With [resizable], the handle stays visible at zero rows.
 */
@Composable
fun PinnedChords(
    chords: List<ChordVariation>,
    instrument: Instrument,
    modifier: Modifier = Modifier,
    stuckFraction: Float = 1f,
    pianoChords: List<PianoChordVoicing> = emptyList(),
    notation: ChordNotation = ChordNotation.English,
    chosenRows: Int? = null,
    lastExpandedRows: Int? = chosenRows,
    maxHeight: Dp = Dp.Infinity,
    onRowsChange: (Int) -> Unit = {},
    resizable: Boolean = false,
    onChordClick: (String) -> Unit = {},
    manuallySavedChords: Set<String> = emptySet(),
    automaticallyOptimizedChords: Set<String> = emptySet(),
    simplifiedChords: Set<String> = emptySet(),
    diagramScale: Float = 1f,
    onDiagramScaleChange: (Float) -> Unit = {},
    sections: List<ChordSection> = emptyList(),
    fullScreen: Boolean = false,
    onFullScreenRequested: (() -> Unit)? = null,
    onFullScreenDismissed: (() -> Unit)? = null,
    adaptiveChords: Boolean = false,
    onAdaptiveChordsChanged: ((Boolean) -> Unit)? = null,
    showStripButtons: Boolean = true,
) {
    val fraction = stuckFraction.coerceIn(0f, 1f)
    val topPadding = TabInsets.safeDrawing.asPaddingValues().calculateTopPadding() * fraction
    val stuck = fraction >= 1f
    val background = pinnedChordsColor(fraction)
    val dividerAlpha by animateFloatAsState(if (stuck) 1f else 0f, label = "pinned chords divider")
    val scrollState = rememberScrollState()
    // Preserve the live scale through recomposition; persist once at the end of the pinch.
    var liveScale by remember { mutableFloatStateOf(diagramScale.coerceIn(0.5f, 1.25f)) }
    LaunchedEffect(diagramScale) { liveScale = diagramScale.coerceIn(0.5f, 1.25f) }
    val onScaleSaved by rememberUpdatedState(onDiagramScaleChange)
    val sizeDescription = stringResource(R.string.pinned_chord_size)
    // Keep an explicitly scrolled strip at its chosen horizontal position.
    // Reordering the chords must not repeatedly jump back to the first diagram.
    val piano = instrument == Instrument.Piano
    var stripWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val fitScale by rememberUpdatedState<(Float) -> Float> { requested ->
        val available = with(density) { stripWidthPx.toDp().value } - 16f
        snapPinnedChordScale(requested, available,
            (if (piano) PIANO_CHORD_WIDTH else CHORD_DIAGRAM_WIDTH).value, RAIL_GAP.value)
    }
    val chordNames = if (piano) pianoChords.map { it.chordId } else chords.map { it.chordId }
    val chordCount = chordNames.size
    val groups = remember(sections, chordNames) {
        if (sections.isEmpty()) emptyList() else {
            val available = chordNames.toSet()
            val found = uniqueChordSections(sections.map { section -> section.copy(chords = section.chords.filter { it in available }) }
                .filter { it.chords.isNotEmpty() })
            val missing = chordNames.filterNot { name -> found.any { name in it.chords } }
            if (found.isEmpty()) emptyList()
            else found + listOfNotNull(missing.takeIf { it.isNotEmpty() }?.let { ChordSection(null, it) })
        }
    }
    val sectionScroll = rememberScrollState()
    // a TV has no touch screen to drag it on
    val showHandle = resizable && !LocalIsTv.current
    // the height while the handle is dragged, kept until the saved one catches up
    var lastNormalRows by rememberSaveable { mutableIntStateOf((lastExpandedRows ?: 1).coerceAtLeast(1)) }
    LaunchedEffect(chosenRows, fullScreen) {
        if (!fullScreen && (chosenRows ?: 1) > 0) lastNormalRows = chosenRows ?: 1
    }
    var draggedRows by remember(chosenRows, fullScreen) { mutableStateOf<Int?>(null) }
    // the chords' own height, which the title's font size changes, once they're laid out
    var measuredRowHeight by remember { mutableIntStateOf(0) }
    val baseCardWidth = if (piano) PIANO_CHORD_WIDTH else CHORD_DIAGRAM_WIDTH
    // A row that misses fitting by just a few pixels should fit, rather than wrapping
    // a whole extra chord and leaving most of a card's width empty in every row.
    val displayScale = with(density) {
        val available = (stripWidthPx - 2 * RAIL_START_PADDING.roundToPx()).coerceAtLeast(0)
        val fittedWidth = nearFitChordCardWidth(available, (baseCardWidth * liveScale).roundToPx(), RAIL_GAP.roundToPx())
        if (fittedWidth < (baseCardWidth * liveScale).roundToPx())
            (fittedWidth.toDp().value / baseCardWidth.value).coerceIn(0.5f, liveScale)
        else liveScale
    }
    val rowHeight = if (measuredRowHeight > 0) with(LocalDensity.current) { measuredRowHeight.toDp() }
        else (if (piano) PIANO_CHORD_HEIGHT else CHORD_DIAGRAM_HEIGHT) * displayScale
    val cardsAcross = with(density) {
        val cardWidth = (baseCardWidth * displayScale).roundToPx()
        val gap = RAIL_GAP.roundToPx()
        val available = (stripWidthPx - 2 * RAIL_START_PADDING.roundToPx()).coerceAtLeast(0)
        ((available + gap) / (cardWidth + gap).coerceAtLeast(1)).coerceAtLeast(1)
    }
    val rowsNeeded = ((chordCount + cardsAcross - 1) / cardsAcross).coerceAtLeast(1)
    val canExpand = showHandle && onFullScreenRequested != null
    val availableContentHeight = if (maxHeight == Dp.Infinity) maxHeight else
        (maxHeight - topPadding - (if (showHandle) ROWS_HANDLE_HEIGHT else 0.dp) - 1.dp).coerceAtLeast(1.dp)
    val tallest = if (canExpand || fullScreen) {
        // The normal strip stops when every diagram fits, regardless of the full-screen overview.
        minOf(rowsNeeded, if (availableContentHeight == Dp.Infinity) rowsNeeded else
            ((availableContentHeight.value - 8f + RAIL_GAP.value) / (rowHeight.value + RAIL_GAP.value)).toInt().coerceAtLeast(1))
    } else minOf(
        TabPageLayout.tallestPinnedChords(
            availableHeight = maxHeight.value,
            rowHeight = rowHeight.value,
            gap = RAIL_GAP.value,
            chordCount = chordCount,
        ),
        rowsNeeded,
    )
    val fullCount = tallest + 1
    val rows = (draggedRows ?: if (fullScreen) fullCount else chosenRows ?: 1)
        .coerceIn(if (showHandle) 0 else 1, if (fullScreen) fullCount else tallest)
    val expanded = fullScreen && rows == fullCount
    val grouped = expanded && groups.isNotEmpty()
    val perRow = if (expanded) cardsAcross else maxOf(cardsAcross, TabPageLayout.pinnedChordsPerRow(rows, chordCount))
    val shownRows = if (expanded || rows == 0) rows else ((chordCount + perRow - 1) / perRow).coerceAtLeast(1)
    val panelHeight = if (expanded || canExpand || fullScreen) availableContentHeight else Dp.Infinity

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { stripWidthPx = it.width }
            .background(background)
    ) {
        Spacer(Modifier.height(topPadding))
        if (rows > 0) Column(
            modifier = Modifier
                .then(if (expanded) Modifier else Modifier.fadingEdges(scrollState))
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        var pinching = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = event.changes.filter { it.pressed && it.previousPressed }
                            if (pressed.size >= 2) {
                                pinching = true
                                val factor = pressed.calculateZoom()
                                if (factor.isFinite() && factor > 0) liveScale = (liveScale * factor).coerceIn(0.5f, 1.25f)
                                event.changes.forEach { it.consume() }
                            } else if (pinching) {
                                event.changes.forEach { it.consume() }
                                if (event.changes.count { it.pressed } < 2) {
                                    pinching = false
                                    liveScale = fitScale(liveScale)
                                    onScaleSaved(liveScale)
                                }
                            }
                        }
                    }
                }
                .semantics {
                    contentDescription = sizeDescription
                    progressBarRangeInfo = ProgressBarRangeInfo(liveScale, 0.5f..1.25f)
                    setProgress { value ->
                        liveScale = fitScale(value)
                        onScaleSaved(liveScale)
                        true
                    }
                }
                .then(when {
                    expanded -> Modifier.height(panelHeight)
                    panelHeight != Dp.Infinity -> Modifier.heightIn(max = panelHeight)
                    else -> Modifier
                })
                .then(if (expanded) Modifier.fillMaxWidth().verticalScroll(sectionScroll)
                    else Modifier.horizontalScroll(scrollState))
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = if (showHandle) 0.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(RAIL_GAP),
        ) {
            val chips: List<@Composable () -> Unit> = if (piano) {
                pianoChords.map { voicing ->
                    { PianoChordChip(voicing = voicing, title = notation.display(voicing.chordId), notation = notation, scale = displayScale, manuallySaved = voicing.chordId in manuallySavedChords, automaticallyOptimized = voicing.chordId in automaticallyOptimizedChords, simplified = voicing.chordId in simplifiedChords, onClick = { onChordClick(voicing.chordId) }) }
                }
            } else {
                chords.map { chord ->
                    { ChordDiagramChip(
                        chord = chord,
                        title = notation.display(chord.chordId),
                        scale = displayScale,
                        manuallySaved = chord.chordId in manuallySavedChords,
                        automaticallyOptimized = chord.chordId in automaticallyOptimizedChords,
                        simplified = chord.chordId in simplifiedChords,
                        onClick = { onChordClick(chord.chordId) },
                    ) }
                }
            }
            if (grouped) {
                val byName = chordNames.zip(chips).toMap()
                groups.forEachIndexed { groupIndex, group ->
                    Text(group.name ?: stringResource(R.string.pinned_other_chords),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    group.chords.mapNotNull { byName[it] }.chunked(cardsAcross).forEachIndexed { index, row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(RAIL_GAP),
                            modifier = if (groupIndex == 0 && index == 0) Modifier.onSizeChanged { measuredRowHeight = it.height } else Modifier) {
                            row.forEach { it() }
                        }
                    }
                }
            } else {
                chips.chunked(perRow).forEachIndexed { index, row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(RAIL_GAP),
                        modifier = if (index == 0) Modifier.onSizeChanged { measuredRowHeight = it.height } else Modifier,
                    ) {
                        row.forEach { it() }
                    }
                }
            }
        }
        if (showHandle) {
            Box(Modifier.fillMaxWidth().height(ROWS_HANDLE_HEIGHT)) {
                ChordsResizeHandle(
                    vertical = true,
                    count = shownRows,
                    most = if (fullScreen) fullCount else tallest,
                    step = rowHeight + RAIL_GAP,
                    onDrag = { draggedRows = it?.coerceAtMost(if (fullScreen) fullCount else tallest) },
                    onCountChange = { onRowsChange(it) },
                    onTap = {
                        if (fullScreen && onFullScreenDismissed != null) onFullScreenDismissed()
                        else onRowsChange(if (fullScreen || rows == 0) lastNormalRows.coerceIn(1, tallest) else 0)
                    },
                    isFullScreen = fullScreen,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(width = HANDLE_TOUCH_HEIGHT, height = ROWS_HANDLE_HEIGHT),
                )
                if (rows > 0 && showStripButtons && !fullScreen && onAdaptiveChordsChanged != null) {
                    IconToggleButton(
                        checked = adaptiveChords,
                        onCheckedChange = onAdaptiveChordsChanged,
                        modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(ROWS_HANDLE_HEIGHT),
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ic_adaptive_chords),
                            contentDescription = stringResource(R.string.adaptive_chords),
                            modifier = Modifier.size(20.dp),
                            tint = if (adaptiveChords) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val toggle = if (fullScreen) onFullScreenDismissed else onFullScreenRequested
                if (rows > 0 && (showStripButtons || fullScreen) && toggle != null) {
                    IconButton(
                        onClick = toggle,
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).size(ROWS_HANDLE_HEIGHT),
                    ) {
                        Icon(
                            if (fullScreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            contentDescription = stringResource(if (fullScreen) R.string.pinned_chords_exit_fullscreen else R.string.pinned_chords_open_fullscreen),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = dividerAlpha))
    }
}

/** The background of [PinnedChords] at [stuckFraction]: the tab's own at 0, so the status bar's matches it all the way */
@Composable
internal fun pinnedChordsColor(stuckFraction: Float): Color =
    lerp(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceContainer, stuckFraction.coerceIn(0f, 1f))

/**
 * A scrolling column of chords down the side, [chosenColumns] across (resized with a handle, up to [maxWidth]) or, if null, as many
 * as fit them all up to [maxColumns]. It leaves [bottomClearance] below them; dragging the handle shut calls [onUnpin].
 */
@Composable
fun ChordRail(
    chords: List<ChordVariation>,
    instrument: Instrument,
    modifier: Modifier = Modifier,
    pianoChords: List<PianoChordVoicing> = emptyList(),
    notation: ChordNotation = ChordNotation.English,
    maxColumns: Int = 1,
    chosenColumns: Int? = null,
    maxWidth: Dp = Dp.Infinity,
    bottomClearance: Dp = 8.dp,
    onColumnsChange: (Int) -> Unit = {},
    onUnpin: () -> Unit = {},
    onChordClick: (String) -> Unit = {},
    manuallySavedChords: Set<String> = emptySet(),
    automaticallyOptimizedChords: Set<String> = emptySet(),
    simplifiedChords: Set<String> = emptySet(),
) {
    val insets = TabInsets.safeDrawing.asPaddingValues()
    val endPadding = 8.dp + insets.calculateEndPadding(LocalLayoutDirection.current)
    val piano = instrument == Instrument.Piano
    val chordWidth = if (piano) PIANO_CHORD_WIDTH else CHORD_DIAGRAM_WIDTH
    val widest = TabPageLayout.widestChordRail(
        availableWidth = (maxWidth - RAIL_START_PADDING - endPadding).value,
        chordWidth = chordWidth.value,
        gap = RAIL_GAP.value,
        chordCount = if (piano) pianoChords.size else chords.size,
    )
    // the width while the handle is dragged, kept until the saved one catches up
    var draggedColumns by remember(chosenColumns) { mutableStateOf<Int?>(null) }
    // how many columns are on screen, which the layout picks until the user does
    var shownColumns by remember { mutableIntStateOf(1) }
    val topPadding = insets.calculateTopPadding() + 8.dp
    val bottomPadding = insets.calculateBottomPadding() + bottomClearance
    Box(modifier = modifier.fillMaxHeight()) {
        Row(modifier = Modifier.fillMaxHeight()) {
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    // dragged shut: letting go unpins it
                    .alpha(if (draggedColumns == 0) SHUT_ALPHA else 1f)
            ) {
                val availableHeight = maxHeight - topPadding - bottomPadding
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = RAIL_START_PADDING,
                            end = endPadding,
                            top = topPadding,
                            bottom = bottomPadding,
                        ),
                ) {
                    ChordRailGrid(
                        columns = (draggedColumns ?: chosenColumns)?.coerceIn(1, widest),
                        maxColumns = maxColumns,
                        availableHeight = availableHeight,
                        onLaidOut = { shownColumns = it },
                    ) {
                        if (piano) {
                            pianoChords.forEach { voicing ->
                                PianoChordChip(
                                    voicing = voicing,
                                    title = notation.display(voicing.chordId),
                                    notation = notation,
                                    manuallySaved = voicing.chordId in manuallySavedChords,
                                    automaticallyOptimized = voicing.chordId in automaticallyOptimizedChords,
                                    simplified = voicing.chordId in simplifiedChords,
                                    onClick = { onChordClick(voicing.chordId) }
                                )
                            }
                        } else {
                            chords.forEach { chord ->
                                ChordDiagramChip(
                                    chord = chord,
                                    title = notation.display(chord.chordId),
                                    manuallySaved = chord.chordId in manuallySavedChords,
                                    automaticallyOptimized = chord.chordId in automaticallyOptimizedChords,
                                    simplified = chord.chordId in simplifiedChords,
                                    onClick = { onChordClick(chord.chordId) }
                                )
                            }
                        }
                    }
                }
            }
        }
        // a TV has no touch screen to drag it on; one chord wide, it can still be dragged shut
        if (!LocalIsTv.current) {
            ChordsResizeHandle(
                vertical = false,
                count = shownColumns,
                most = widest,
                step = chordWidth + RAIL_GAP,
                onDrag = { draggedColumns = it },
                onCountChange = { if (it == 0) onUnpin() else onColumnsChange(it) },
                // centered on the divider
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = -HANDLE_TOUCH_WIDTH / 2)
                    .size(width = HANDLE_TOUCH_WIDTH, height = HANDLE_TOUCH_HEIGHT),
            )
        }
    }
}

/**
 * The handle that resizes the pinned chords by whole chords, down if [vertical] and across if not; [step] is one chord with its gap.
 * [onDrag] gets the [count] during a drag (null if it ends where it started), and [onCountChange] the one chosen, 0 if dragged shut.
 */
@Composable
private fun ChordsResizeHandle(
    vertical: Boolean,
    count: Int,
    most: Int,
    step: Dp,
    onDrag: (Int?) -> Unit,
    onCountChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null,
    isFullScreen: Boolean = false,
) {
    val currentCount by rememberUpdatedState(count)
    val currentMost by rememberUpdatedState(most)
    val currentStep by rememberUpdatedState(step)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnCountChange by rememberUpdatedState(onCountChange)
    val haptics = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val interactionSource = remember { MutableInteractionSource() }
    // the handle moves with the edge as it's dragged, so the drag is measured in the window
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val label = stringResource(if (vertical) R.string.pinned_chords_height_description else R.string.pinned_chords_width_description)
    val value = if (vertical && onTap != null && count == 0) stringResource(R.string.pinned_chords_collapsed)
        else if (isFullScreen && count == most)
            stringResource(R.string.pinned_chords_fullscreen)
        else pluralStringResource(if (vertical) R.plurals.pinned_chords_height_value else R.plurals.pinned_chords_width_value, count, count)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .onGloballyPositioned { coordinates = it }
            .then(if (onTap != null) Modifier.pointerInput(Unit) {
                detectTapGestures {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    currentOnTap?.invoke()
                }
            } else Modifier)
            .pointerInput(rtl, vertical) {
                fun windowPosition(position: Offset): Offset = coordinates?.takeIf { it.isAttached }?.localToWindow(position) ?: position
                fun along(position: Offset): Float = windowPosition(position).let { if (vertical) it.y else it.x }
                var start = 0f
                var startCount = 1
                var dragged = 1
                var press: DragInteraction.Start? = null
                fun finish() {
                    press?.let { interactionSource.tryEmit(DragInteraction.Stop(it)) }
                    press = null
                    if (dragged != startCount) currentOnCountChange(dragged) else currentOnDrag(null)
                }
                val onDragStart = { position: Offset ->
                    start = along(position)
                    startCount = currentCount
                    dragged = startCount
                    press = DragInteraction.Start().also { interactionSource.tryEmit(it) }
                }
                val onDragCancel = {
                    dragged = startCount
                    finish()
                }
                val onDragged = { change: PointerInputChange ->
                    change.consume()
                    val position = along(change.position)
                    val moved = position - start
                    val snapped = if (vertical) {
                        TabPageLayout.draggedPinnedChordRows(startRows = startCount, distance = moved, rowHeight = currentStep.toPx(), tallest = currentMost)
                    } else {
                        TabPageLayout.draggedChordRailColumns(
                            startColumns = startCount,
                            // the rail is at the end of the screen, so it grows towards the start
                            distance = if (rtl) moved else -moved,
                            columnWidth = currentStep.toPx(),
                            widest = currentMost,
                        )
                    }
                    if (snapped != dragged) {
                        dragged = snapped
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        currentOnDrag(snapped)
                    }
                }
                if (vertical) {
                    detectVerticalDragGestures(onDragStart, ::finish, onDragCancel) { change, _ -> onDragged(change) }
                } else {
                    detectHorizontalDragGestures(onDragStart, ::finish, onDragCancel) { change, _ -> onDragged(change) }
                }
            }
            .semantics {
                contentDescription = label
                stateDescription = value
                if (onTap != null) onClick {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onTap()
                    true
                }
                val minimum = if (vertical) 0 else 1
                val maximum = most
                progressBarRangeInfo = ProgressBarRangeInfo(count.toFloat(), minimum.toFloat()..maximum.toFloat(), steps = (maximum - minimum - 1).coerceAtLeast(0))
                setProgress { target ->
                    val chosen = target.roundToInt().coerceIn(minimum, maximum)
                    if (chosen != count) onCountChange(chosen)
                    chosen != count
                }
            },
    ) {
        if (vertical) HorizontalDragHandle(interactionSource) else VerticalDragHandle(interactionSource = interactionSource)
    }
}

/** A short bar across, like a bottom sheet's, that widens while it's dragged */
@Composable
private fun HorizontalDragHandle(interactionSource: MutableInteractionSource) {
    val dragged by interactionSource.collectIsDraggedAsState()
    val width by animateDpAsState(if (dragged) 48.dp else 32.dp, label = "pinned chords handle")
    Box(
        Modifier
            .size(width = width, height = 4.dp)
            .background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
    )
}

/**
 * Lays chords out across then down in [columns] columns or, if null, as many up to [maxColumns] as fit them in
 * [availableHeight]; [onLaidOut] gets the number of columns.
 */
@Composable
private fun ChordRailGrid(
    columns: Int?,
    maxColumns: Int,
    availableHeight: Dp,
    onLaidOut: (columns: Int) -> Unit,
    content: @Composable () -> Unit,
) {
    Layout(content = content) { measurables, _ ->
        val gap = RAIL_GAP.roundToPx()
        val placeables = measurables.map { it.measure(Constraints()) }
        val columnCount = columns ?: TabPageLayout.chordRailColumns(
            maxColumns = maxColumns,
            oneColumnHeight = placeables.sumOf { it.height } + gap * (placeables.size - 1).coerceAtLeast(0),
            availableHeight = availableHeight.roundToPx(),
        )
        onLaidOut(columnCount)
        val cellWidth = placeables.maxOfOrNull { it.width } ?: 0
        val rows = placeables.chunked(columnCount)
        val rowHeights = rows.map { row -> row.maxOf { it.height } }
        val width = cellWidth * columnCount + gap * (columnCount - 1)
        val height = rowHeights.sum() + gap * (rows.size - 1).coerceAtLeast(0)
        layout(width, height) {
            var y = 0
            rows.forEachIndexed { rowIndex, row ->
                row.forEachIndexed { column, placeable ->
                    placeable.placeRelative(column * (cellWidth + gap) + (cellWidth - placeable.width) / 2, y)
                }
                y += rowHeights[rowIndex] + gap
            }
        }
    }
}

/** The space between pinned chords */
private val RAIL_GAP = 8.dp

/** The space between the edge of [ChordRail] and its chords */
private val RAIL_START_PADDING = 8.dp

/** How wide the [ChordRail] is with one chord across, clear of the system's bars */
internal fun narrowestChordRail(instrument: Instrument): Dp =
    1.dp + RAIL_START_PADDING + (if (instrument == Instrument.Piano) PIANO_CHORD_WIDTH else CHORD_DIAGRAM_WIDTH) + 8.dp

/** The width of a pinned chord diagram's card */
private val CHORD_DIAGRAM_WIDTH = 90.dp
/** The width of a pinned piano chord's card */
private val PIANO_CHORD_WIDTH = 114.dp
/** About the height of a pinned chord diagram's card, until one is laid out */
private val CHORD_DIAGRAM_HEIGHT = 122.dp
/** About the height of a pinned piano chord's card, until one is laid out */
private val PIANO_CHORD_HEIGHT = 84.dp

/** The height of the drag handle under [PinnedChords], which is all it adds to their height */
private val ROWS_HANDLE_HEIGHT = 24.dp

/** The width of the drag handle on [ChordRail]'s edge, which reaches over the tab and the chords, so it's only as big as a finger needs */
private val HANDLE_TOUCH_WIDTH = 32.dp

/** A flat root or bass note in a chord's (English) name */
private val FLAT_NOTE = Regex("[A-G]b")

/** How opaque the pinned chords are while dragged shut, about to be unpinned */
private const val SHUT_ALPHA = 0.4f
/** The height of the drag handle on [ChordRail]'s edge, and the width of the one under [PinnedChords] */
private val HANDLE_TOUCH_HEIGHT = 72.dp

/** How wide [fadingEdges] fades each edge */
private val FADE_WIDTH = 24.dp

/** Fades out the start or end of a scrolling row while there's more to scroll to that way, so it's clear the chords go on */
private fun Modifier.fadingEdges(scrollState: ScrollState): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fade = FADE_WIDTH.toPx()
        if (scrollState.canScrollBackward) {
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = fade),
                blendMode = BlendMode.DstIn,
            )
        }
        if (scrollState.canScrollForward) {
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - fade, endX = size.width),
                blendMode = BlendMode.DstIn,
            )
        }
    }

/** The rounded card a pinned chord is drawn on, with its [title] above */
@Composable
private fun ChordCard(
    title: String,
    width: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    manuallySaved: Boolean = false,
    automaticallyOptimized: Boolean = false,
    simplified: Boolean = false,
    scale: Float = 1f,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier.width(width),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 3.dp * scale, horizontal = 4.dp * scale),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp * scale.coerceAtLeast(0.8f),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (manuallySaved) SavedShapeMarker()
                else if (simplified) SavedShapeMarker(simplified = true)
                else if (automaticallyOptimized) SavedShapeMarker(automaticallyOptimized = true)
            }
            content()
        }
    }
}

/** A pinned piano chord: [voicing] on a small keyboard */
@Composable
private fun PianoChordChip(
    voicing: PianoChordVoicing,
    title: String,
    notation: ChordNotation,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    scale: Float = 1f,
    simplified: Boolean = false,
    manuallySaved: Boolean = false,
    automaticallyOptimized: Boolean = false,
) {
    ChordCard(title = title, width = PIANO_CHORD_WIDTH * scale, onClick = onClick, modifier = modifier, scale = scale, simplified = simplified, manuallySaved = manuallySaved, automaticallyOptimized = automaticallyOptimized) {
        PianoKeyboard(
            voicing = voicing,
            // the names are only read out, spelled as the chord's is
            useFlats = FLAT_NOTE.containsMatchIn(voicing.chordId),
            notation = notation,
            modifier = Modifier
                .width(106.dp * scale)
                .height(60.dp * scale)
        )
    }
}

/** A pinned chord's small fretboard diagram, without finger numbers or string labels */
@Composable
private fun ChordDiagramChip(
    chord: ChordVariation,
    title: String,
    modifier: Modifier = Modifier,
    manuallySaved: Boolean = false,
    automaticallyOptimized: Boolean = false,
    simplified: Boolean = false,
    onClick: () -> Unit = {},
    scale: Float = 1f,
) {
    ChordCard(title = title, width = CHORD_DIAGRAM_WIDTH * scale, onClick = onClick, modifier = modifier, scale = scale,
        manuallySaved = manuallySaved, automaticallyOptimized = automaticallyOptimized, simplified = simplified) {
        ChordDiagram(
            variation = chord,
            modifier = Modifier
                .width(80.dp * scale)
                .height(96.dp * scale),
            showFingerNumbers = false,
            showStringLabels = false,
            mutedStringText = "x",
            openStringText = "",
            labelTextSize = 10.sp * scale.coerceAtLeast(0.8f),
        )
    }
}


/** Preview of pinned guitar chords. */
@Preview
@Composable
private fun PinnedChordsPreview() {
    val chords = listOf(
        ChordVariation("Am_1", "Am", arrayListOf(
            ChordMarker.Note(fret = 1, string = 2),
            ChordMarker.Note(fret = 2, string = 3),
            ChordMarker.Note(fret = 2, string = 4)
        ), arrayListOf(
            ChordMarker.Open(string = 1)
        ), arrayListOf(
            ChordMarker.Muted(string = 6)
        ), arrayListOf(), Instrument.Guitar, "E A D G B E"),
        ChordVariation("G_1", "G", arrayListOf(
            ChordMarker.Note(fret = 3, string = 1),
            ChordMarker.Note(fret = 2, string = 5),
            ChordMarker.Note(fret = 3, string = 6)
        ), arrayListOf(
            ChordMarker.Open(string = 2),
            ChordMarker.Open(string = 3),
            ChordMarker.Open(string = 4)
        ), arrayListOf(), arrayListOf(), Instrument.Guitar, "E A D G B E"),
        ChordVariation("C_1", "C", arrayListOf(
            ChordMarker.Note(fret = 1, string = 2),
            ChordMarker.Note(fret = 2, string = 4),
            ChordMarker.Note(fret = 3, string = 5)
        ), arrayListOf(
            ChordMarker.Open(string = 1),
            ChordMarker.Open(string = 3)
        ), arrayListOf(
            ChordMarker.Muted(string = 6)
        ), arrayListOf(), Instrument.Guitar, "E A D G B E"),
        ChordVariation(
            "F_1",
            "F",
            arrayListOf(
                ChordMarker.Note(fret = 2, string = 3),
                ChordMarker.Note(fret = 3, string = 4),
                ChordMarker.Note(fret = 3, string = 5)
            ),
            arrayListOf(),
            arrayListOf(),
            arrayListOf(ChordMarker.Bar(fret = 1, startString = 1, endString = 6),),
            Instrument.Guitar,
            "E A D G B E"
        )
    )

    AppTheme {
        PinnedChords(chords = chords, instrument = Instrument.Guitar)
    }
}

/** Preview of pinned 7-string guitar chords. */
@Preview
@Composable
private fun PinnedSevenStringChordsPreview() {
    // frets string 1 (high e) first, the low B last; -1 is muted
    val shapes = mapOf(
        "C" to listOf(0, 1, 0, 2, 3, -1, -1),
        "E" to listOf(0, 0, 1, 2, 2, 0, -1),
        "G" to listOf(3, 0, 0, 0, 2, 3, -1),
        "Bb" to listOf(1, 3, 3, 3, 1, -1, -1),
    )
    val chords = shapes.map { (name, frets) ->
        ChordVariation(
            "${name}_1",
            name,
            frets.withIndex().filter { it.value > 0 }.mapTo(ArrayList()) { ChordMarker.Note(fret = it.value, string = it.index + 1) },
            frets.withIndex().filter { it.value == 0 }.mapTo(ArrayList()) { ChordMarker.Open(string = it.index + 1) },
            frets.withIndex().filter { it.value < 0 }.mapTo(ArrayList()) { ChordMarker.Muted(string = it.index + 1) },
            arrayListOf(),
            Instrument.SevenStringGuitar,
            "B E A D G B E",
        )
    }

    AppTheme {
        PinnedChords(chords = chords, instrument = Instrument.SevenStringGuitar)
    }
}

/** Preview of pinned piano chords. */
@Preview
@Composable
private fun PinnedPianoChordsPreview() {
    val pianoChords = listOf("Am", "G/B", "C", "Fmaj7").mapNotNull { PianoChord.voicings(it)?.firstOrNull() }

    AppTheme {
        PinnedChords(chords = emptyList(), pianoChords = pianoChords, instrument = Instrument.Piano)
    }
}

