package com.gbros.tabslite.ui.tab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.R
import com.gbros.tabslite.data.chord.ChordNotation
import com.gbros.tabslite.data.chord.ChordVariation
import com.gbros.tabslite.data.chord.PianoChord
import com.gbros.tabslite.data.chord.PianoChordVoicing
import com.gbros.tabslite.ui.theme.AppTheme
import kotlinx.coroutines.launch

/** The chord [title] (with an info icon showing [info], if any), unless not [titleShown], and [note] above a pager of [pageCount] diagrams. */
@Composable
private fun TitledChordPager(
    title: String,
    pageCount: Int,
    modifier: Modifier = Modifier,
    info: String? = null,
    note: String? = null,
    titleShown: Boolean = true,
    shapeKey: Any? = null,
    initialPage: Int = 0,
    targetPage: Int? = null,
    onPageSettled: ((Int) -> Unit)? = null,
    titleAction: (@Composable () -> Unit)? = null,
    page: @Composable (page: Int) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (titleShown) Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = MaterialTheme.typography.headlineLarge.fontSize,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f, fill = false),
            )
            titleAction?.invoke()
            if (info != null) InfoTooltipButton(info)
        }

        if (note != null) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            )
        }

        // another chord starts at its first shape, not at the page the last one was left on
        key(title, shapeKey) {
            HorizontalIndicatorPager(
                modifier = modifier,
                pageCount = pageCount,
                pageDescription = { stringResource(R.string.chord_shape_number, it + 1, pageCount) },
                pageCounter = { stringResource(R.string.chord_shape_counter, it + 1, pageCount) },
                initialPage = initialPage,
                targetPage = targetPage,
                onPageSettled = onPageSettled,
            ) { pageIndex ->
                page(pageIndex)
            }
        }
    }
}

/** An info icon that shows [text] in a tooltip when it's tapped, until something else is */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InfoTooltipButton(text: String) {
    val tooltip = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    // the tooltip may go up to the edge of the window, under the navigation buttons in landscape
    val navigationBars = WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal).asPaddingValues()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { RichTooltip(modifier = Modifier.padding(navigationBars).padding(horizontal = 8.dp)) { Text(text) } },
        state = tooltip,
    ) {
        IconButton(onClick = { scope.launch { tooltip.show() } }) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = stringResource(R.string.chord_missing_info_description),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A saved choice needs only a reset action; the blue marker identifies automatic optimization. */
@Composable
internal fun ChordTitleShapeAction(
    manualShapeId: String?,
    automaticallyOptimizedShapeId: String?,
    onChordShapeSelected: ((String?) -> Unit)?,
) {
    // Keep the title row at the same height before and after a reset.
    val canReset = manualShapeId != null && onChordShapeSelected != null
    val showAutomatic = manualShapeId == null && automaticallyOptimizedShapeId != null
    Box(Modifier.height(40.dp).width(if (canReset || showAutomatic) 40.dp else 0.dp),
        contentAlignment = Alignment.Center) {
        if (canReset && onChordShapeSelected != null) {
            IconButton(onClick = { onChordShapeSelected(null) }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.chord_reset_shape))
            }
        } else if (showAutomatic) {
            SavedShapeMarker(automaticallyOptimized = true)
        }
    }
}

/** The height of a chord diagram where there's room for it, as in the chord sheet */
internal val DEFAULT_DIAGRAM_HEIGHT = 240.dp

/** Pager of piano keyboard diagrams of one chord's [voicings], each labelled with its inversion */
@Composable
fun PianoChordPager(
    title: String,
    voicings: List<PianoChordVoicing>,
    useFlats: Boolean,
    modifier: Modifier = Modifier,
    notation: ChordNotation = ChordNotation.English,
    diagramHeight: Dp = DEFAULT_DIAGRAM_HEIGHT,
    titleShown: Boolean = true,
) {
    TitledChordPager(title = title, pageCount = voicings.size, modifier = modifier, titleShown = titleShown) { page ->
        val voicing = voicings[page]
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(diagramHeight)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PianoKeyboard(
                voicing = voicing,
                showNoteNames = true,
                useFlats = useFlats,
                notation = notation,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            Text(
                text = if (voicing.inversion == 0) {
                    stringResource(R.string.piano_root_position)
                } else {
                    stringResource(R.string.piano_inversion, voicing.inversion)
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** Pager of fret diagrams for one chord, with [info] behind an icon beside the title and [note] under it. */
@Composable
fun ChordPager(
    title: String,
    modifier: Modifier = Modifier,
    chordVariations: List<ChordVariation>,
    info: String? = null,
    note: String? = null,
    diagramHeight: Dp = DEFAULT_DIAGRAM_HEIGHT,
    titleShown: Boolean = true,
    preferredShapeId: String? = null,
    manualShapeId: String? = null,
    automaticallyOptimizedShapeId: String? = null,
    onChordShapeSelected: ((String?) -> Unit)? = null,
) {
    // Keep the database order stable. Moving the selected grip to the front after every swipe
    // would prevent browsing adjacent variants and make the counter jump back to 1.
    val preferredPage = chordVariations.indexOfFirst { it.varId == preferredShapeId }.coerceAtLeast(0)
    TitledChordPager(
        title = title,
        pageCount = chordVariations.size,
        modifier = modifier,
        info = info,
        note = note,
        titleShown = titleShown,
        shapeKey = chordVariations.map { it.varId },
        initialPage = preferredPage,
        targetPage = preferredPage.takeIf { manualShapeId == null },
        titleAction = if (onChordShapeSelected != null || automaticallyOptimizedShapeId != null) {
            { ChordTitleShapeAction(manualShapeId, automaticallyOptimizedShapeId, onChordShapeSelected) }
        } else null,
        onPageSettled = onChordShapeSelected?.let { save ->
            { page: Int -> chordVariations.getOrNull(page)?.let { save(it.varId) } }
        },
    ) { page ->
        Box(Modifier.fillMaxWidth().height(diagramHeight)) {
            ChordDiagram(
                variation = chordVariations[page],
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/** Preview of the piano pager for G/B. */
@Preview
@Composable
fun PianoChordPagerPreview() {
    AppTheme {
        PianoChordPager(title = "G/B", voicings = PianoChord.voicings("G/B")!!, useFlats = false)
    }
}

/** Preview of the pager with ukulele shapes. */
@Preview
@Composable
fun UkulelePreview() {
    AppTheme {
        ChordPager(title = "Am", chordVariations = List(3) { SampleUkuleleAm })
    }
}

/** Preview of the pager with guitar shapes. */
@Composable @Preview
fun ChordPagerPreview() {
    AppTheme {
        ChordPager(title = "Am", chordVariations = List(3) { SampleAm })
    }
}


/** Preview of the pager with a barred guitar shape. */
@Composable @Preview
fun ChordPagerBarredChordsPreview() {
    AppTheme {
        ChordPager(title = "Am", chordVariations = listOf(SampleBarredAm, SampleAm, SampleAm))
    }
}
