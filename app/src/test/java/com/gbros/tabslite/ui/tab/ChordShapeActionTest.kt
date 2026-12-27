package com.gbros.tabslite.ui.tab

import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsSelected
import com.gbros.tabslite.data.chord.ChordNotation
import com.gbros.tabslite.data.chord.ChordOptimizationMode
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import com.gbros.tabslite.data.chord.Instrument
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.gbros.tabslite.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Saving and resetting a shape share a single action row, without resizing the pager. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-w411dp-h891dp-xxhdpi")
class ChordShapeActionTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun resetReplacesSaveWithoutChangingHeight() {
        val selected = mutableStateOf<String?>(null)
        val shape = SampleAm
        val alternate = shape.copy(varId = "alternate-am")
        compose.setContent {
            AppTheme {
                ChordPager(
                    title = "Am",
                    modifier = Modifier.testTag("shapePager"),
                    chordVariations = listOf(shape, alternate),
                    manualShapeId = selected.value,
                    preferredShapeId = selected.value,
                    onChordShapeSelected = { selected.value = it },
                )
            }
        }

        val save = compose.onNodeWithText("Use this shape for this song")
        val reset = compose.onNodeWithText("Reset saved shape")
        val pager = compose.onNodeWithTag("shapePager")
        val current = compose.onNodeWithText("Current shape")
        current.assertIsDisplayed()
        current.assertIsNotEnabled()
        save.assertDoesNotExist()
        reset.assertDoesNotExist()
        val initialHeight = pager.fetchSemanticsNode().boundsInRoot.height

        pager.performTouchInput { swipeLeft() }
        save.assertIsDisplayed()
        assertEquals(initialHeight, pager.fetchSemanticsNode().boundsInRoot.height, 0.1f)
        save.performClick()
        reset.assertIsDisplayed()
        save.assertDoesNotExist()
        assertEquals(alternate.varId, selected.value)
        assertEquals(initialHeight, pager.fetchSemanticsNode().boundsInRoot.height, 0.1f)

        reset.performClick()
        current.assertIsDisplayed()
        current.assertIsNotEnabled()
        save.assertDoesNotExist()
        reset.assertDoesNotExist()
        assertNull(selected.value)
        assertEquals(initialHeight, pager.fetchSemanticsNode().boundsInRoot.height, 0.1f)
    }
    @Test
    fun counterTracksTheDisplayedShape() {
        compose.setContent {
            AppTheme {
                ChordPager(
                    title = "Am",
                    modifier = Modifier.testTag("shapePager"),
                    chordVariations = List(16) { SampleAm.copy(varId = "shape-$it") },
                )
            }
        }

        compose.onNodeWithText("1 of 16").assertIsDisplayed()
        val pager = compose.onNodeWithTag("shapePager")
        pager.performTouchInput { swipeLeft() }
        compose.onNodeWithText("2 of 16").assertIsDisplayed()
        pager.performTouchInput { swipeLeft() }
        compose.onNodeWithText("3 of 16").assertIsDisplayed()
    }


    @Test
    fun quickChordPickerSwitchesTheSelectedChord() {
        val selected = mutableStateOf("Am")
        compose.setContent {
            AppTheme {
                ChordQuickPicker(listOf("Am", "Em", "G", "Am"), selected.value, ChordNotation.English) {
                    selected.value = it
                }
            }
        }
        compose.onNodeWithText("Am").assertIsSelected()
        compose.onNodeWithText("Em").performClick()
        compose.onNodeWithText("Em").assertIsSelected()
        assertEquals("Em", selected.value)
    }

    @Test
    fun optimizationModeAndToggleLabelStayOnOneRowInNarrowPanel() {
        val mode = mutableStateOf(ChordOptimizationMode.Automatic)
        compose.setContent {
            AppTheme {
                Box(Modifier.width(264.dp)) {
                    ChordOptimizationControls(true, mode.value, {}, { mode.value = it })
                }
            }
        }
        val label = compose.onNodeWithText("Optimize")
        val automatic = compose.onNodeWithText("Automatic")
        label.assertIsDisplayed()
        automatic.assertIsDisplayed()
        assertEquals(label.fetchSemanticsNode().boundsInRoot.center.y,
            automatic.fetchSemanticsNode().boundsInRoot.center.y, 1f)
        automatic.performClick()
        compose.onNodeWithText("Funk (four strings)").performClick()
        compose.onNodeWithText("Funk").assertIsDisplayed()
        assertEquals(ChordOptimizationMode.Funk, mode.value)
    }
    @Test
    fun optimizedGripShowsCurrentAndBlueMarkerInsteadOfSave() {
        val alternate = SampleAm.copy(varId = "optimized-am")
        compose.setContent {
            AppTheme {
                ChordPager(
                    title = "Am", modifier = Modifier.testTag("shapePager"),
                    chordVariations = listOf(SampleAm, alternate),
                    preferredShapeId = alternate.varId,
                    automaticallyOptimizedShapeId = alternate.varId,
                    onChordShapeSelected = {},
                )
            }
        }
        compose.onNodeWithText("Current shape").assertIsNotEnabled()
        compose.onAllNodesWithContentDescription("Automatically optimized shape", useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithText("Use this shape for this song").assertDoesNotExist()
        compose.onNodeWithTag("shapePager").performTouchInput { swipeLeft() }
        compose.onNodeWithText("Use this shape for this song").assertIsDisplayed()
    }

    @Test
    fun resetAllRequiresConfirmationAndDisablesWhenEmpty() {
        val count = mutableStateOf(2)
        compose.setContent {
            AppTheme { ResetAllChordShapesButton(count.value) { count.value = 0 } }
        }
        val resetAll = compose.onNodeWithText("Reset all shapes")
        resetAll.performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(2, count.value)
        resetAll.performClick()
        compose.onNodeWithText("Reset").performClick()
        assertEquals(0, count.value)
        resetAll.assertIsNotEnabled()
    }

    @Test
    fun bothShapeMarkersAppearInSelectorAndPinnedChordsAndClear() {
        val saved = mutableStateOf(setOf("Am"))
        val optimized = mutableStateOf(setOf("Em"))
        compose.setContent {
            AppTheme {
                androidx.compose.foundation.layout.Column {
                    ChordQuickPicker(listOf("Am", "Em"), "Am", ChordNotation.English,
                        manuallySavedChords = saved.value, automaticallyOptimizedChords = optimized.value) {}
                    PinnedChords(
                        chords = listOf(SampleAm, SampleAm.copy(chordId = "Em", varId = "em")),
                        instrument = Instrument.Guitar,
                        manuallySavedChords = saved.value,
                        automaticallyOptimizedChords = optimized.value,
                    )
                }
            }
        }
        val gold = compose.onAllNodesWithContentDescription("Manually saved shape", useUnmergedTree = true)
        val blue = compose.onAllNodesWithContentDescription("Automatically optimized shape", useUnmergedTree = true)
        gold.assertCountEquals(2)
        blue.assertCountEquals(2)
        compose.runOnIdle { saved.value = emptySet(); optimized.value = emptySet() }
        gold.assertCountEquals(0)
        blue.assertCountEquals(0)
    }
}
