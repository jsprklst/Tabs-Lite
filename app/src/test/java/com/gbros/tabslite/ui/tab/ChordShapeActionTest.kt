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
        compose.setContent {
            AppTheme {
                ChordPager(
                    title = "Am",
                    modifier = Modifier.testTag("shapePager"),
                    chordVariations = listOf(shape),
                    manualShapeId = selected.value,
                    preferredShapeId = selected.value,
                    onChordShapeSelected = { selected.value = it },
                )
            }
        }

        val save = compose.onNodeWithText("Use this shape for this song")
        val reset = compose.onNodeWithText("Reset saved shape")
        val pager = compose.onNodeWithTag("shapePager")
        save.assertIsDisplayed()
        reset.assertDoesNotExist()
        val initialHeight = pager.fetchSemanticsNode().boundsInRoot.height

        save.performClick()
        reset.assertIsDisplayed()
        save.assertDoesNotExist()
        assertEquals(shape.varId, selected.value)
        assertEquals(initialHeight, pager.fetchSemanticsNode().boundsInRoot.height, 0.1f)

        reset.performClick()
        save.assertIsDisplayed()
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
}
