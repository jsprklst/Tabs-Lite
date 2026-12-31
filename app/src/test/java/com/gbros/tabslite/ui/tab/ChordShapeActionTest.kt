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
import com.gbros.tabslite.data.tab.TabContentBlock
import com.gbros.tabslite.data.tab.TabText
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
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.gbros.tabslite.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Browsing grips is separate from explicitly saving or resetting them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-w411dp-h891dp-xxhdpi")
class ChordShapeActionTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun swipingOnlyBrowsesAndStarSavesUntilExplicitReset() {
        val selected = mutableStateOf<String?>(null)
        val writes = mutableListOf<String?>()
        val alternate = SampleAm.copy(varId = "alternate-am")
        val third = SampleAm.copy(varId = "third-am")
        compose.setContent {
            AppTheme {
                ChordPager(
                    title = "Am",
                    modifier = Modifier.testTag("shapePager"),
                    chordVariations = listOf(SampleAm, alternate, third),
                    manualShapeId = selected.value,
                    preferredShapeId = selected.value,
                    onChordShapeSelected = { writes += it; selected.value = it },
                )
            }
        }
        val pager = compose.onNodeWithTag("shapePager")
        val save = compose.onNodeWithContentDescription("Save this shape")
        val reset = compose.onNodeWithContentDescription("Reset saved shape")
        reset.assertIsNotEnabled()
        val initialHeight = pager.fetchSemanticsNode().boundsInRoot.height
        pager.performTouchInput { swipeLeft() }
        compose.onNodeWithText("2 of 3").assertIsDisplayed()
        compose.runOnIdle { assertEquals(emptyList<String?>(), writes) }
        save.performClick()
        compose.onNodeWithContentDescription("Shape saved").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Manually saved shape").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(alternate.varId), writes) }
        pager.performTouchInput { swipeLeft() }
        compose.onNodeWithText("3 of 3").assertIsDisplayed()
        compose.runOnIdle { assertEquals(alternate.varId, selected.value) }
        reset.performClick()
        compose.onNodeWithText("1 of 3").assertIsDisplayed()
        compose.runOnIdle {
            assertNull(selected.value)
            assertEquals(listOf(alternate.varId, null), writes)
        }
        assertEquals(initialHeight, pager.fetchSemanticsNode().boundsInRoot.height, 0.1f)
        // The default grip can also be explicitly locked.
        save.performClick()
        compose.runOnIdle { assertEquals(SampleAm.varId, selected.value) }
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
                        TabChordActions(onChordModeSelected = { mode, _ -> prefs.value = prefs.value.copy(optimize = mode != null, mode = mode ?: prefs.value.mode) }),
                        onSimplify = {},
                    )
                }
            }
        }
        val original = modeButton("Original chords")
        val before = original.fetchSemanticsNode().boundsInRoot
        original.performClick()
        radio("Funk (four strings)").performClick()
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
                    automaticallyOptimizedShapeId = automatic.value.takeIf { selected.value == null && it != SampleAm.varId },
                    resetShapeId = automatic.value,
                    onChordShapeSelected = { writes += it; selected.value = it },
                )
            }
        }
        compose.onNodeWithText("2 of 2").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Automatically optimized shape", useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithContentDescription("Reset saved shape").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(emptyList<String?>(), writes) }
        val pager = compose.onNodeWithTag("shapePager")
        pager.performTouchInput { swipeRight() }
        compose.onNodeWithText("1 of 2").assertIsDisplayed()
        compose.runOnIdle { assertEquals(emptyList<String?>(), writes) }
        compose.onNodeWithContentDescription("Save this shape").performClick()
        compose.onNodeWithContentDescription("Manually saved shape").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(SampleAm.varId), writes) }
        compose.onNodeWithContentDescription("Reset saved shape").performClick()
        compose.onNodeWithText("2 of 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("Automatically optimized shape").assertIsDisplayed()
        compose.runOnIdle { assertNull(selected.value); assertEquals(listOf(SampleAm.varId, null), writes) }
        compose.runOnIdle { automatic.value = SampleAm.varId }
        compose.onNodeWithText("1 of 2").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(SampleAm.varId, null), writes) }
    }

    @Test
    fun resetAllRequiresConfirmationAndDisablesWhenEmpty() {
        val count = mutableStateOf(2)
        compose.setContent {
            AppTheme {
                ChordSettingsButton(
                    useFlats = false, onUseFlatsToggled = {},
                    simplify = SimplifyChordsUiState(), onSimplifyClick = null,
                    notation = ChordNotation.English, onNotationChange = {},
                    savedShapeCount = count.value, onResetAllChordShapes = { count.value = 0 },
                )
            }
        }
        val resetAll = compose.onNodeWithText("Reset all shapes")
        val settings = compose.onNodeWithContentDescription("Chord settings")
        resetAll.assertDoesNotExist()
        settings.performClick()
        resetAll.performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(2, count.value)
        settings.performClick()
        resetAll.performClick()
        compose.onNodeWithText("Reset").performClick()
        assertEquals(0, count.value)
        settings.performClick()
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
    fun onlyActuallySimplifiedChordsGetBlueMarkersInOverviewAndSelector() {
        val content = TabContentBlock(TabText.build {
            chord("Am", inline = true, original = "Am7") { append("Am") }
            append(" ")
            chord("Em", inline = true) { append("Em") }
            append(" ")
            chord("G", inline = true, original = "G") { append("G") }
            append(" ")
            chord("Am", inline = true) { append("Am") }
        }, tab = false)
        val state = mutableStateOf(TabUiState(content = listOf(content)))
        assertEquals(setOf("Am"), state.value.simplifiedChordNames)
        compose.setContent {
            AppTheme {
                androidx.compose.foundation.layout.Column {
                    ChordQuickPicker(listOf("Am", "Em", "G"), "Am", ChordNotation.English,
                        simplifiedChords = state.value.simplifiedChordNames) {}
                    PinnedChords(
                        chords = listOf(SampleAm, SampleAm.copy(chordId = "Em", varId = "em"),
                            SampleAm.copy(chordId = "G", varId = "g")),
                        instrument = Instrument.Guitar,
                        simplifiedChords = state.value.simplifiedChordNames,
                    )
                }
            }
        }
        val stars = compose.onAllNodesWithContentDescription("Simplified chord", useUnmergedTree = true)
        stars.assertCountEquals(2)
        compose.onAllNodesWithContentDescription("Automatically optimized shape", useUnmergedTree = true).assertCountEquals(0)
        compose.runOnIdle { state.value = state.value.copy(content = emptyList()) }
        stars.assertCountEquals(0)
    }

    @Test
    fun directModesAreExclusiveAndSettingsAreRetainedAcrossModes() {
        val prefs = mutableStateOf(ChordShapePreferences(manual = mapOf("Am" to "my-am")))
        compose.setContent {
            AppTheme {
                ChordPlayabilityButton(
                    state = TabUiState(chords = TabChordsUiState(canOptimizeShapes = true, shapePreferences = prefs.value)),
                    actions = TabChordActions(
                        onChordModeSelected = { mode, _ -> prefs.value = prefs.value.copy(optimize = mode != null, mode = mode ?: prefs.value.mode) },
                        onChordPlayingStyleChanged = { prefs.value = it },
                    ),
                    onSimplify = {},
                )
            }
        }
        modeButton("Original chords").performClick()
        radio("Original chords").assertIsSelected()
        compose.onNodeWithText("Prefer lower frets").assertDoesNotExist()
        compose.onNodeWithText("No capo (+3)").assertDoesNotExist()
        compose.onNodeWithText("Adaptive chords").assertDoesNotExist()
        compose.onNodeWithText("Choose shapes that fit the song").assertIsDisplayed()
        compose.onNodeWithText("Settings").assertDoesNotExist()
        compose.onNodeWithContentDescription("Original chords settings").assertDoesNotExist()
        radio("Optimized").assertIsNotSelected()
        compose.onNodeWithContentDescription("Optimized settings").performTouchInput { click() }
        compose.runOnIdle { assertEquals(ChordOptimizationMode.Automatic, prefs.value.mode); assertEquals(true, prefs.value.optimize) }
        compose.onNodeWithText("Optimization preferences (optional)").assertIsDisplayed()
        compose.onNodeWithText("Automatically changed chord shapes: 0").assertIsDisplayed()
        compose.onNodeWithText("Prefer lower frets").performClick()
        compose.onNodeWithText("Prioritize minimal movement").performClick()
        compose.onNodeWithText("Done").performClick()
        modeButton("Optimized").performClick()
        radio("Funk (four strings)").performClick()
        modeButton("Funk").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(ChordOptimizationMode.Funk, prefs.value.mode)
            assertEquals(true, prefs.value.optimize)
            assertEquals(true, prefs.value.preferLowerFrets)
            assertEquals(true, prefs.value.minimizeMovement)
            assertEquals(mapOf("Am" to "my-am"), prefs.value.manual)
        }
        modeButton("Funk").performClick()
        radio("Funk (four strings)").assertIsSelected()
        compose.onNodeWithContentDescription("Funk (four strings) settings").performTouchInput { click() }
        compose.onNodeWithText("Prefer lower frets").assertIsOn()
        compose.onNodeWithText("Prefer lower frets").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(true, prefs.value.preferLowerFrets) }
        modeButton("Funk").performClick()
        radio("Power chords").performClick()
        modeButton("Power chords").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(ChordOptimizationMode.PowerChords, prefs.value.mode)
            assertEquals(true, prefs.value.optimize)
            assertEquals(mapOf("Am" to "my-am"), prefs.value.manual)
        }
        modeButton("Power chords").performClick()
        radio("Original chords").performClick()
        modeButton("Original chords").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(false, prefs.value.optimize)
            assertEquals(mapOf("Am" to "my-am"), prefs.value.manual)
        }
    }

    @Test
    fun pianoSelectorShowsOnlyKeyboardModesAndPreferences() {
        val prefs = mutableStateOf(ChordShapePreferences())
        compose.setContent {
            AppTheme {
                ChordPlayabilityButton(
                    state = TabUiState(chords = TabChordsUiState(instrument = Instrument.Piano, tuning = null,
                        canOptimizeShapes = true, shapePreferences = prefs.value)),
                    actions = TabChordActions(
                        onChordModeSelected = { mode, _ -> prefs.value = prefs.value.copy(optimize = mode != null, mode = mode ?: prefs.value.mode) },
                        onChordPlayingStyleChanged = { prefs.value = it },
                    ),
                    onSimplify = {},
                )
            }
        }
        modeButton("Original chords").performClick()
        radio("Root position").assertIsDisplayed()
        radio("Compact voicings").assertIsDisplayed()
        radio("Power chords").assertDoesNotExist()
        radio("Funk (four strings)").assertDoesNotExist()
        radio("Compact voicings").performClick()
        modeButton("Compact voicings").performClick()
        compose.onNodeWithContentDescription("Compact voicings settings").performTouchInput { click() }
        compose.onNodeWithText("Prefer lower frets").assertDoesNotExist()
        compose.onNodeWithText("Show left-hand bass").performClick()
        compose.onNodeWithText("Prioritize minimal movement").performClick()
        compose.onNodeWithText("Done").performClick()
        compose.runOnIdle {
            assertEquals(ChordOptimizationMode.PianoCompact, prefs.value.mode)
            assertEquals(true, prefs.value.pianoLeftBass)
            assertEquals(true, prefs.value.minimizeMovement)
        }
    }

    @Test
    fun directSettingsWaitForTheNewModeBeforeEditing() {
        val prefs = mutableStateOf(ChordShapePreferences())
        var requested: ChordOptimizationMode? = null
        compose.setContent {
            AppTheme {
                ChordPlayabilityButton(
                    TabUiState(chords = TabChordsUiState(canOptimizeShapes = true, shapePreferences = prefs.value)),
                    TabChordActions(onChordModeSelected = { mode, _ -> requested = mode },
                        onChordPlayingStyleChanged = { prefs.value = it }),
                    onSimplify = {},
                )
            }
        }
        modeButton("Original chords").performClick()
        compose.onNodeWithContentDescription("Optimized settings").performTouchInput { click() }
        compose.runOnIdle { assertEquals(ChordOptimizationMode.Automatic, requested) }
        compose.onNodeWithText("Optimization preferences (optional)").assertDoesNotExist()
        // The persisted mode arrives after the menu has already closed.
        compose.runOnIdle { prefs.value = prefs.value.copy(optimize = true, mode = requested!!) }
        compose.onNodeWithText("Optimization preferences (optional)").assertIsDisplayed()
        compose.onNodeWithText("Prefer lower frets").performClick()
        compose.onNodeWithText("Done").performClick()
        modeButton("Optimized").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(ChordOptimizationMode.Automatic, prefs.value.mode)
            assertEquals(true, prefs.value.optimize)
            assertEquals(true, prefs.value.preferLowerFrets)
        }
    }

    @Test
    fun simplifiedSettingsAreOnlyOpenedOnRequest() {
        val prefs = mutableStateOf(ChordShapePreferences(optimize = true, mode = ChordOptimizationMode.Funk))
        val level = mutableStateOf(ChordProfile.ORIGINAL_LEVEL)
        var opened = 0
        compose.setContent {
            AppTheme {
                ChordPlayabilityButton(
                    TabUiState(chords = TabChordsUiState(canOptimizeShapes = true, shapePreferences = prefs.value,
                        simplify = SimplifyChordsUiState(level = level.value))),
                    TabChordActions(onChordModeSelected = { mode, simplified ->
                        prefs.value = prefs.value.copy(optimize = mode != null, mode = mode ?: prefs.value.mode)
                        level.value = if (simplified) 1 else ChordProfile.ORIGINAL_LEVEL
                    }),
                    onSimplify = { opened++ },
                )
            }
        }
        modeButton("Funk").performClick()
        radio("Simplified").performClick()
        modeButton("Simplified").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(0, opened)
            assertEquals(false, prefs.value.optimize)
            assertEquals(1, level.value)
        }
        modeButton("Simplified").performClick()
        compose.onNodeWithContentDescription("Simplified settings").performTouchInput { click() }
        compose.runOnIdle { assertEquals(1, opened) }
        modeButton("Simplified").performClick()
        radio("Triads").performClick()
        modeButton("Triads").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(ChordOptimizationMode.Triads, prefs.value.mode)
            assertEquals(ChordProfile.ORIGINAL_LEVEL, level.value)
        }
        modeButton("Triads").performClick()
        // The chevron of an inactive mode switches modes and opens its settings.
        compose.onNodeWithContentDescription("Simplified settings").performTouchInput { click() }
        modeButton("Simplified").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(2, opened)
            assertEquals(false, prefs.value.optimize)
            assertEquals(1, level.value)
        }
    }

    @Test
    fun capoChoiceLivesBehindTransposeAndKeepsOuterButtonsInPlace() {
        val transpose = mutableStateOf(0)
        compose.setContent {
            AppTheme {
                TabTransposeControls(currentTransposition = transpose.value,
                    onTransposeResetClick = { transpose.value = 0 },
                    onTransposeDownClick = { transpose.value-- },
                    onTransposeUpClick = { transpose.value++ },
                    noCapoSteps = 3, noCapoSelected = transpose.value == 3,
                    onNoCapoClick = { transpose.value = if (transpose.value == 3) 0 else 3 })
            }
        }
        val up = compose.onNodeWithContentDescription("Transpose up")
        val before = up.fetchSemanticsNode().boundsInRoot
        modeButton("Transpose").performClick()
        val noCapo = compose.onNodeWithText("No capo (+3)")
        noCapo.assertIsDisplayed()
        compose.onNode(hasText("No capo (+3)") and SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)).assertDoesNotExist()
        noCapo.performClick()
        modeButton("+3").assertIsDisplayed()
        assertEquals(before, up.fetchSemanticsNode().boundsInRoot)
        modeButton("+3").performClick()
        compose.onNodeWithText("No capo (+3)").assertDoesNotExist()
        compose.onNodeWithText("Restore capo").performClick()
        modeButton("Transpose").assertIsDisplayed()
        assertEquals(before, up.fetchSemanticsNode().boundsInRoot)
    }
}
