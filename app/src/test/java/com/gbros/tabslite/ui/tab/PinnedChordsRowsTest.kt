package com.gbros.tabslite.ui.tab

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.data.chord.Instrument
import com.gbros.tabslite.data.chord.ChordSection
import com.gbros.tabslite.data.chord.PianoChord
import com.gbros.tabslite.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Dragging the handle under the pinned chords in portrait, which makes them more or fewer rows tall */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-port")
class PinnedChordsRowsTest {
    /** Shows the pinned chords */
    @get:Rule
    val compose = createComposeRule()

    /** The saved height, as the settings would keep it */
    private var saved by mutableStateOf<Int?>(null)
    private var scale by mutableStateOf(1f)
    private var fullScreen by mutableStateOf(false)
    private val savedScales = mutableListOf<Float>()

    /** Every height saved, in rows, oldest first */
    private val saves = mutableListOf<Int>()
    /** The chords shown unless a test picks others */
    private val sixChords = listOf("C", "D", "E", "F", "G", "A")
    private val nineChords = sixChords + listOf("B", "Am", "Em")

    /** Shows the pinned piano [chords] across the top, at most [maxHeight] tall */
    private fun show(maxHeight: Dp = 445.dp, chords: List<String> = sixChords, sections: List<ChordSection> = emptyList(), allowFullScreen: Boolean = false) {
        compose.setContent {
            AppTheme {
                PinnedChords(
                    chords = emptyList(),
                    pianoChords = chords.mapNotNull { PianoChord.voicings(it)?.firstOrNull() },
                    instrument = Instrument.Piano,
                    chosenRows = saved,
                    diagramScale = scale,
                    onDiagramScaleChange = { savedScales += it; scale = it },
                    maxHeight = maxHeight,
                    onRowsChange = {
                        saves += it
                        saved = it
                        fullScreen = false
                    },
                    resizable = true,
                    sections = sections,
                    fullScreen = fullScreen,
                    onFullScreenDismissed = if (allowFullScreen) ({ fullScreen = false }) else null,
                    onFullScreenRequested = if (allowFullScreen) ({ fullScreen = true }) else null,
                )
            }
        }
    }

    /** The drag handle under the pinned chords */
    private fun handle() = compose.onNodeWithContentDescription("Height of the pinned chords")

    /** Drags the handle up or down in small steps, as a finger does; down (positive) makes the chords taller */
    private fun drag(distance: Dp) = handle().performTouchInput {
        down(center)
        repeat(20) { moveBy(Offset(0f, distance.toPx() / 20)) }
        up()
    }

    /** How many rows the chords are in */
    private fun rows(chords: List<String> = sixChords): Int =
        chords.map { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top }.distinct().size

    @Test
    fun theChordsStartInOneRow() {
        show()
        handle().assertIsDisplayed()
        assertEquals(1, rows())
    }

    @Test
    fun draggingDownSnapsToWholeRowsAndSavesThem() {
        show()
        drag(120.dp)
        assertEquals(2, rows())
        assertEquals(listOf(2), saves)
    }

    @Test
    fun aShortDragChangesNothing() {
        show()
        drag(20.dp)
        assertEquals(1, rows())
        assertEquals(emptyList<Int>(), saves)
    }

    @Test
    fun theTabKeepsItsHalfOfTheScreen() {
        show(maxHeight = 240.dp)
        drag(800.dp)
        assertEquals(2, rows())
        assertEquals(listOf(2), saves)
    }

    @Test
    fun draggingUpPastTheFirstRowKeepsTheHandleAndCanReopen() {
        show()
        drag((-120).dp)
        handle().assertIsDisplayed()
        compose.onNodeWithText("C").assertDoesNotExist()
        assertEquals(listOf(0), saves)
        drag(120.dp)
        assertEquals(1, rows())
        assertEquals(listOf(0, 1), saves)
    }

    @Test
    fun aSavedCollapsedStripCanBeReopenedWithAccessibility() {
        saved = 0
        show()
        handle().assertIsDisplayed()
        compose.onNodeWithText("C").assertDoesNotExist()
        handle().performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        assertEquals(1, rows())
    }

    @Test
    fun draggingUpMakesThemShorter() {
        saved = 3
        show(chords = nineChords)
        assertEquals(3, rows(nineChords))
        drag((-100).dp)
        assertEquals(2, rows(nineChords))
        assertEquals(listOf(2), saves)
    }

    @Test
    fun screenReadersCanChangeTheHeight() {
        show(chords = nineChords)
        handle().performSemanticsAction(SemanticsActions.SetProgress) { it(3f) }
        assertEquals(3, rows(nineChords))
        assertEquals(listOf(3), saves)
    }
    @Test
    fun smallerDiagramsFillTheAvailableWidthBeforeWrapping() {
        saved = 2
        scale = 0.6f
        show(chords = nineChords)
        val y = { name: String -> compose.onNodeWithText(name).getUnclippedBoundsInRoot().top }
        assertEquals(y("C"), y("G"))
        org.junit.Assert.assertTrue(y("A") > y("C"))
        assertEquals(2, rows(nineChords))
    }

    @Test
    fun tappingHandleRestoresLastNormalHeight() {
        saved = 2
        show(chords = nineChords, allowFullScreen = true)
        handle().performTouchInput { click() }
        compose.onNodeWithText("C").assertDoesNotExist()
        handle().performTouchInput { click() }
        assertEquals(2, rows(nineChords))
        assertEquals(listOf(0, 2), saves)
    }

    @Test
    fun draggingStopsAtAllChordsAndFullScreenUsesSeparateButton() {
        saved = 0
        show(maxHeight = 700.dp, chords = listOf("C"), allowFullScreen = true)
        drag(680.dp)
        compose.runOnIdle {
            org.junit.Assert.assertFalse(fullScreen)
            assertEquals(listOf(1), saves)
        }
        compose.onNodeWithText("C").assertIsDisplayed()
        val open = compose.onNodeWithContentDescription("Open full-screen chord overview")
        val exit = compose.onNodeWithContentDescription("Exit full-screen chord overview")
        val normalBottom = handle().getUnclippedBoundsInRoot().bottom
        open.performClick()
        compose.runOnIdle { org.junit.Assert.assertTrue(fullScreen) }
        org.junit.Assert.assertTrue(handle().getUnclippedBoundsInRoot().bottom > normalBottom)
        exit.performClick()
        assertEquals(normalBottom, handle().getUnclippedBoundsInRoot().bottom)
        compose.runOnIdle { assertEquals(listOf(1), saves) }
        handle().performTouchInput { click() }
        compose.onNodeWithText("C").assertDoesNotExist()
        open.assertDoesNotExist()
        handle().performTouchInput { click() }
        open.assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(1, 0, 1), saves) }
    }

    @Test
    fun adaptiveAndFullScreenButtonsDisappearWhenCollapsed() {
        var adaptive by mutableStateOf(false)
        compose.setContent {
            AppTheme {
                PinnedChords(
                    chords = listOf(SampleAm), instrument = Instrument.Guitar,
                    chosenRows = saved, resizable = true,
                    onRowsChange = { saved = it },
                    adaptiveChords = adaptive,
                    onAdaptiveChordsChanged = { adaptive = it },
                    onFullScreenRequested = {},
                )
            }
        }
        val filter = compose.onNodeWithContentDescription("Adaptive chords")
        val open = compose.onNodeWithContentDescription("Open full-screen chord overview")
        filter.assertIsOff()
        filter.performClick().assertIsOn()
        handle().performTouchInput { click() }
        filter.assertDoesNotExist()
        open.assertDoesNotExist()
        handle().assertIsDisplayed()
        handle().performTouchInput { click() }
        filter.assertIsOn()
        open.assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w393dp-h891dp-port")
    fun nearFittingFourGuitarCardsDoNotWrapIntoAnExtraRow() {
        val names = listOf("Am", "Em", "C", "D", "E", "F", "G", "A")
        saved = 1
        compose.setContent {
            AppTheme {
                PinnedChords(
                    chords = names.map { SampleAm.copy(chordId = it, varId = it) },
                    instrument = Instrument.Guitar, chosenRows = saved, resizable = true,
                    maxHeight = 700.dp, onFullScreenRequested = {},
                    onRowsChange = { saved = it; saves += it },
                )
            }
        }
        drag(680.dp)
        assertEquals(2, saved)
        assertEquals(2, rows(names))
        val first = compose.onNodeWithText("Am").getUnclippedBoundsInRoot().top
        assertEquals(first, compose.onNodeWithText("D").getUnclippedBoundsInRoot().top)
        assertEquals(listOf(2), saves)
    }

    @Test
    fun onlyFullScreenGroupsUniqueSectionsAndRepeatsSharedChords() {
        show(maxHeight = 700.dp, chords = listOf("C", "D", "E"), sections = listOf(
            ChordSection("Intro", listOf("C", "D", "C")),
            ChordSection("Verse 1", listOf("C", "E")),
            ChordSection("Verse 2", listOf("C", "E")),
            ChordSection("Intro", listOf("C", "D", "C")),
        ), allowFullScreen = true)
        compose.onNodeWithText("Intro").assertDoesNotExist()
        compose.onAllNodesWithText("C").assertCountEquals(1)
        handle().performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        compose.onNodeWithText("Intro").assertDoesNotExist()
        compose.onAllNodesWithText("C").assertCountEquals(1)
        compose.onNodeWithContentDescription("Open full-screen chord overview").performClick()
        compose.onNodeWithText("Intro").assertIsDisplayed()
        compose.onNodeWithText("Verse").assertExists()
        compose.onNodeWithText("Verse 2").assertDoesNotExist()
        compose.onAllNodesWithText("Intro").assertCountEquals(1)
        compose.onAllNodesWithText("C").assertCountEquals(2)
        compose.onNodeWithText("Unique chords").assertDoesNotExist()
        compose.onNodeWithText("Chord order").assertDoesNotExist()
        compose.onNodeWithContentDescription("Exit full-screen chord overview").performClick()
        compose.onNodeWithText("Intro").assertDoesNotExist()
        compose.onAllNodesWithText("C").assertCountEquals(1)
    }

    @Test
    fun chordSizeCanBeReducedWithoutChangingTheNumberOfRows() {
        show()
        val before = compose.onNodeWithText("D").getUnclippedBoundsInRoot().left
        val sizeControl = compose.onNodeWithContentDescription("Chord diagram size")
        sizeControl.performSemanticsAction(SemanticsActions.SetProgress) { it(0.6f) }
        val after = compose.onNodeWithText("D").getUnclippedBoundsInRoot().left
        org.junit.Assert.assertTrue(after < before)
        assertEquals(1, savedScales.size)
        org.junit.Assert.assertTrue(savedScales.single() in 0.5f..0.75f)
        assertEquals(1, rows())
        assertEquals(emptyList<Int>(), saves)
    }

}

