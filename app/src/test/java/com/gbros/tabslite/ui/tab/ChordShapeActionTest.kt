package com.gbros.tabslite.ui.tab

import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import com.gbros.tabslite.data.ChordShapePreferences
import com.gbros.tabslite.data.chord.ChordProfile
import androidx.compose.ui.test.assertIsNotSelected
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
import androidx.compose.ui.test.onNodeWithContentDescription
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

/** Settled manual swipes save grips, and a title reset never resizes the pager. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-w411dp-h891dp-xxhdpi")
class ChordShapeActionTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun swipeSavesImmediatelyAndResetDoesNotResizeOrSaveAgain() {
        val selected = mutableStateOf<String?>(null)
        val writes = mutableListOf<String?>()
        val shape = SampleAm
        val alternate = shape.copy(varId = "alternate-am")
        val third = shape.copy(varId = "third-am")
        compose.setContent {
            AppTheme {
                ChordPager(
                    title = "Am",
                    modifier = Modifier.testTag("shapePager"),
                    chordVariations = listOf(shape, alternate, third),
                    manualShapeId = selected.value,
                    preferredShapeId = selected.value,
                    onChordShapeSelected = { writes += it; selected.value = it },
                )
            }
        }
        val pager = compose.onNodeWithTag("shapePager")
        val reset = compose.onNodeWithContentDescription("Reset saved shape")
        compose.onNodeWithText("Current shape").assertDoesNotExist()
        compose.onNodeWithText("Use this shape for this song").assertDoesNotExist()
        reset.assertDoesNotExist()
        compose.runOnIdle { assertEquals(emptyList<String?>(), writes) }
        val initialHeight = pager.fetchSemanticsNode().boundsInRoot.height
        pager.performTouchInput { swipeLeft() }
        reset.assertIsDisplayed()
        val title = compose.onNodeWithText("Am").fetchSemanticsNode().boundsInRoot
        val resetBounds = reset.fetchSemanticsNode().boundsInRoot
        assertEquals(title.center.y, resetBounds.center.y, 1f)
        org.junit.Assert.assertTrue(resetBounds.center.x > title.center.x)
        compose.onAllNodesWithContentDescription("Manually saved shape", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("2 of 3").assertIsDisplayed()
        compose.runOnIdle { assertEquals(alternate.varId, selected.value) }
        assertEquals(initialHeight, pager.fetchSemanticsNode().boundsInRoot.height, 0.1f)
        pager.performTouchInput { swipeLeft() }
        compose.onNodeWithText("3 of 3").assertIsDisplayed()
        compose.runOnIdle { assertEquals(third.varId, selected.value) }
        reset.performClick()
        compose.onNodeWithText("1 of 3").assertIsDisplayed()
        reset.assertDoesNotExist()
        compose.runOnIdle {
            assertNull(selected.value)
            assertEquals(listOf(alternate.varId, third.varId, null), writes)
        }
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

    private fun radio(label: String) = compose.onNode(hasText(label) and
        SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))

    private fun modeButton(label: String) = compose.onNode(hasText(label) and hasClickAction())

    @Test
    fun activeModeLabelDoesNotResizeTheSelectorInNarrowPanel() {
        val prefs = mutableStateOf(ChordShapePreferences())
        compose.setContent {
            AppTheme {
                Box(Modifier.width(264.dp)) {
                    ChordPlayabilityButton(
                        TabUiState(chords = TabChordsUiState(canOptimizeShapes = true, shapePreferences = prefs.value)),
                        TabChordActions(onChordPlayingStyleChanged = { prefs.value = it }),
                        onSimplify = {},
                    )
                }
            }
        }
        val original = modeButton("Original chords")
        val before = original.fetchSemanticsNode().boundsInRoot
        original.performClick()
        radio("Funk (four strings)").performClick()
        compose.onNodeWithText("Done").performClick()
        val funk = modeButton("Funk")
        funk.assertIsDisplayed()
        assertEquals(before, funk.fetchSemanticsNode().boundsInRoot)
        compose.runOnIdle { assertEquals(ChordOptimizationMode.Funk, prefs.value.mode) }
    }

    @Test
    fun optimizedGripShowsBlueMarkerWithoutAutomaticallySaving() {
        val alternate = SampleAm.copy(varId = "optimized-am")
        val automatic = mutableStateOf(alternate.varId)
        val selected = mutableStateOf<String?>(null)
        val writes = mutableListOf<String?>()
        compose.setContent {
            AppTheme {
                ChordPager(
                    title = "Am",
                    modifier = Modifier.testTag("shapePager"),
                    chordVariations = listOf(SampleAm, alternate),
                    preferredShapeId = selected.value ?: automatic.value,
                    manualShapeId = selected.value,
                    automaticallyOptimizedShapeId = automatic.value.takeIf { selected.value == null },
                    onChordShapeSelected = { writes += it; selected.value = it },
                )
            }
        }
        compose.onNodeWithText("2 of 2").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Automatically optimized shape", useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithContentDescription("Reset saved shape").assertDoesNotExist()
        compose.runOnIdle { assertEquals(emptyList<String?>(), writes); automatic.value = SampleAm.varId }
        compose.onNodeWithText("1 of 2").assertIsDisplayed()
        compose.runOnIdle { assertEquals(emptyList<String?>(), writes) }
        compose.onNodeWithTag("shapePager").performTouchInput { swipeLeft() }
        compose.onNodeWithContentDescription("Reset saved shape").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(alternate.varId), writes) }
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

    @Test
    fun directModesAreExclusiveAndPreferencesAreRetainedAcrossModes() {
        val prefs = mutableStateOf(ChordShapePreferences(manual = mapOf("Am" to "my-am")))
        compose.setContent {
            AppTheme {
                ChordPlayabilityButton(
                    state = TabUiState(chords = TabChordsUiState(canOptimizeShapes = true, shapePreferences = prefs.value)),
                    actions = TabChordActions(onChordPlayingStyleChanged = { prefs.value = it }),
                    onSimplify = {},
                )
            }
        }
        modeButton("Original chords").performClick()
        radio("Original chords").assertIsSelected()
        compose.onNodeWithText("Prefer lower frets").assertDoesNotExist()
        compose.onNodeWithText("Standard chords").assertDoesNotExist()
        compose.onNodeWithText("Compact chords").assertDoesNotExist()
        radio("Automatic").performClick()
        radio("Original chords").assertIsNotSelected()
        compose.onNodeWithText("Optimization preferences (optional)").assertIsDisplayed()
        compose.onNodeWithText("Prefer lower frets").performClick()
        compose.onNodeWithText("Prioritize minimal movement").performClick()
        compose.onNodeWithText("Prefer common chord shapes").assertDoesNotExist()
        radio("Funk (four strings)").performClick()
        radio("Automatic").assertIsNotSelected()
        radio("Funk (four strings)").assertIsSelected()
        compose.onNodeWithText("Done").performClick()
        compose.runOnIdle {
            assertEquals(ChordOptimizationMode.Funk, prefs.value.mode)
            assertEquals(true, prefs.value.optimize)
            assertEquals(true, prefs.value.preferLowerFrets)
            assertEquals(true, prefs.value.minimizeMovement)
            assertEquals(mapOf("Am" to "my-am"), prefs.value.manual)
        }
        modeButton("Funk").performClick()
        radio("Funk (four strings)").assertIsSelected()
        compose.onNodeWithText("Prefer lower frets").assertIsOn()
        radio("Barré chords").performClick()
        radio("Funk (four strings)").assertIsNotSelected()
        compose.onNodeWithText("Done").performClick()
        modeButton("Barré chords").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(ChordOptimizationMode.BarreChords, prefs.value.mode)
            assertEquals(true, prefs.value.preferLowerFrets)
        }
        modeButton("Barré chords").performClick()
        radio("Original chords").performClick()
        compose.onNodeWithText("Done").performClick()
        modeButton("Original chords").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(false, prefs.value.optimize)
            assertEquals(mapOf("Am" to "my-am"), prefs.value.manual)
        }
    }

    @Test
    fun automaticNeedsNoExtraPreferenceAndCancelDoesNotApply() {
        val prefs = mutableStateOf(ChordShapePreferences())
        compose.setContent {
            AppTheme {
                ChordPlayabilityButton(
                    TabUiState(chords = TabChordsUiState(canOptimizeShapes = true, shapePreferences = prefs.value)),
                    TabChordActions(onChordPlayingStyleChanged = { prefs.value = it }),
                    onSimplify = {},
                )
            }
        }
        modeButton("Original chords").performClick()
        radio("Automatic").performClick()
        compose.onNodeWithText("Prefer lower frets").assertIsOff()
        compose.onNodeWithText("Prioritize minimal movement").assertIsOff()
        compose.onNodeWithText("Done").performClick()
        modeButton("Automatic").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(ChordOptimizationMode.Automatic, prefs.value.mode)
            assertEquals(true, prefs.value.optimize)
            assertEquals(false, prefs.value.preferLowerFrets)
            assertEquals(false, prefs.value.minimizeMovement)
        }
        modeButton("Automatic").performClick()
        radio("Open chords").performClick()
        compose.onNodeWithText("Prefer lower frets").performClick()
        compose.onNodeWithText("Cancel").performClick()
        modeButton("Automatic").assertIsDisplayed()
        compose.runOnIdle { assertEquals(false, prefs.value.preferLowerFrets) }
    }

    @Test
    fun simplifiedOpensExistingSettingsAndSwitchingModeRestoresOriginalHarmony() {
        val prefs = mutableStateOf(ChordShapePreferences(optimize = true, mode = ChordOptimizationMode.Funk))
        val level = mutableStateOf(ChordProfile.ORIGINAL_LEVEL)
        var opened = 0
        compose.setContent {
            AppTheme {
                ChordPlayabilityButton(
                    TabUiState(chords = TabChordsUiState(canOptimizeShapes = true, shapePreferences = prefs.value,
                        simplify = SimplifyChordsUiState(level = level.value))),
                    TabChordActions(onChordPlayingStyleChanged = { prefs.value = it },
                        simplify = SimplifyChordsActions(onLevelChange = { level.value = it })),
                    onSimplify = { opened++ },
                )
            }
        }
        modeButton("Funk").performClick()
        radio("Simplified").performClick()
        compose.onNodeWithText("Optimization preferences (optional)").assertDoesNotExist()
        compose.onNodeWithText("Done").performClick()
        modeButton("Simplified").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, opened)
            assertEquals(ChordOptimizationMode.Automatic, prefs.value.mode)
            assertEquals(ChordProfile.ORIGINAL_LEVEL - 1, level.value)
        }
        modeButton("Simplified").performClick()
        radio("Triads").performClick()
        compose.onNodeWithText("Done").performClick()
        modeButton("Triads").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(ChordOptimizationMode.Triads, prefs.value.mode)
            assertEquals(ChordProfile.ORIGINAL_LEVEL, level.value)
        }
    }
}
