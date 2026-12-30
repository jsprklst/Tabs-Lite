package com.gbros.tabslite.ui.tab

import android.view.KeyEvent
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.gbros.tabslite.LoadingState
import com.gbros.tabslite.data.chord.ChordMarker
import com.gbros.tabslite.data.AutoscrollMode
import com.gbros.tabslite.data.PageTurnerMode
import com.gbros.tabslite.data.chord.ChordProfile
import com.gbros.tabslite.data.chord.ChordSequence
import com.gbros.tabslite.data.chord.ChordVariation
import com.gbros.tabslite.data.chord.PianoChord
import com.gbros.tabslite.utilities.HardwareKeyEvents
import com.gbros.tabslite.data.chord.Finger
import com.gbros.tabslite.data.chord.Instrument
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabContent
import com.gbros.tabslite.ui.create.NewTabKind
import com.gbros.tabslite.ui.common.Message
import com.gbros.tabslite.ui.common.TabPlace
import com.gbros.tabslite.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The tab screen on a phone: what overlaps, what fits with large text, where it starts and what a screen reader says */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-port")
class TabScreenLayoutTest {
    /** Shows the tab screen */
    @get:Rule
    val compose = createComposeRule()

    /** An open A minor shape */
    private val am = ChordVariation(
        "am", "Am",
        arrayListOf(ChordMarker.Note(1, 2, Finger.INDEX), ChordMarker.Note(2, 3, Finger.RING), ChordMarker.Note(2, 4, Finger.MIDDLE)),
        arrayListOf(ChordMarker.Open(1), ChordMarker.Open(5)), arrayListOf(ChordMarker.Muted(6)), arrayListOf(), Instrument.Guitar, "E A D G B E",
    )

    /** A tab of 40 verses */
    private val loaded = TabUiState(
        loadingState = LoadingState.Success,
        tab = Tab("1", songName = "Creep", artistName = "Radiohead", difficulty = "intermediate", tuning = "E A D G B E", capo = 2, tonalityName = "G", version = 2),
        content = TabContent((1..40).joinToString("\n\n") { "[Verse $it]\n[tab]{ch:Am}line $it[/tab]" }).contentBlocks,
        fontSizeSp = 14f,
        chords = TabChordsUiState(pinnedInLandscape = true, pinnedInPortrait = false, pinnedVariations = List(8) { am }),
    )

    /** What the screen shows */
    private var state by mutableStateOf(loaded)

    /** How far the tab is scrolled */
    private val scrollState = LazyListState()

    /** How many times autoscroll was carried on */
    private var continued = 0

    /** How many times the tab was loaded again */
    private var reloads = 0

    /** The places in the tab chord following was moved to */
    private val followPositions = mutableListOf<Int>()

    /** Shows the screen starting at [place], with text at [fontScale] */
    private fun open(place: TabPlace = TabPlace(), fontScale: Float = 1f, chordActions: TabChordActions = TabChordActions()) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                AppTheme {
                    TabScreen(
                        state = state,
                        chordActions = chordActions,
                        scrollState = scrollState,
                        placeKeeper = rememberTabPlaceKeeper(scrollState, place),
                        autoscrollActions = TabAutoscrollActions(onContinue = { continued++ }, onFollowPositionSet = { followPositions += it }),
                        actions = TabActions(onReload = { reloads++ }),
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    /** The state before the tab has loaded, or after loading it failed with [error] */
    private fun notLoaded(error: Message? = null) =
        TabUiState(loadingState = if (error == null) LoadingState.Loading else LoadingState.Error(error))

    @Test
    fun aTabStartsAtItsPlaceOnceItHasLoaded() {
        state = notLoaded()
        open(TabPlace(item = 12, offsetPx = 5, autoscrolling = true))
        assertEquals(0, continued)

        state = loaded
        compose.waitForIdle()

        // The collapsed handle stays in the list even when the chords are unpinned.
        assertEquals(12 to 5, scrollState.firstVisibleItemIndex to scrollState.firstVisibleItemScrollOffset)
        assertEquals(1, continued)
    }

    @Test
    fun unpinningTheChordsKeepsTheSameLinesOnScreen() {
        state = loaded.copy(chords = loaded.chords.copy(pinnedInPortrait = true))
        open(TabPlace(item = 12, offsetPx = 5))

        state = loaded
        compose.waitForIdle()
        assertEquals(12 to 5, scrollState.firstVisibleItemIndex to scrollState.firstVisibleItemScrollOffset)

        state = loaded.copy(chords = loaded.chords.copy(pinnedInPortrait = true))
        compose.waitForIdle()
        assertEquals(12 to 5, scrollState.firstVisibleItemIndex to scrollState.firstVisibleItemScrollOffset)
    }

    @Test
    fun chordHandleRemainsAfterUnpinning() {
        state = loaded.copy(chords = loaded.chords.copy(pinnedInPortrait = true))
        open()
        val handle = compose.onNodeWithContentDescription("Height of the pinned chords")
        handle.assertIsDisplayed()
        compose.onNodeWithContentDescription("Adaptive chords").assertIsDisplayed()
        compose.onNodeWithContentDescription("Open full-screen chord overview").assertIsDisplayed()
        state = loaded
        compose.waitForIdle()
        handle.assertIsDisplayed()
        compose.onNodeWithContentDescription("Adaptive chords").assertDoesNotExist()
        compose.onNodeWithContentDescription("Open full-screen chord overview").assertDoesNotExist()
        compose.onNodeWithContentDescription("Chord diagram size").assertDoesNotExist()
    }

    @Test
    fun chordHandleButtonsHideWithTitleAndReturnAtTop() {
        state = loaded.copy(chords = loaded.chords.copy(pinnedInPortrait = true, adaptiveChords = true))
        open()
        val filter = compose.onNodeWithContentDescription("Adaptive chords")
        val fullscreen = compose.onNodeWithContentDescription("Open full-screen chord overview")
        val handle = compose.onNodeWithContentDescription("Height of the pinned chords")
        filter.assertIsOn()
        fullscreen.assertIsDisplayed()
        val titleBottom = compose.onNodeWithTag("tabTitle").fetchSemanticsNode().boundsInRoot.bottom.toInt()
        compose.runOnIdle { scrollState.requestScrollToItem(0, titleBottom + 2) }
        compose.waitForIdle()
        filter.assertDoesNotExist()
        fullscreen.assertDoesNotExist()
        handle.assertIsDisplayed()
        compose.runOnIdle { scrollState.requestScrollToItem(12) }
        compose.waitForIdle()
        filter.assertDoesNotExist()
        fullscreen.assertDoesNotExist()
        handle.assertIsDisplayed()
        compose.runOnIdle { scrollState.requestScrollToItem(0) }
        compose.waitForIdle()
        filter.assertIsOn()
        fullscreen.assertIsDisplayed()
    }

    @Test
    fun chordOverviewFullScreenKeepsChordControlsAndCanCollapse() {
        state = loaded.copy(chords = loaded.chords.copy(pinnedInPortrait = true))
        var transpositions = 0
        var simplified = false
        open(chordActions = TabChordActions(
            onTransposeUp = { transpositions++; state = state.copy(transpose = state.transpose + 1) },
            onChordModeSelected = { _, simplify ->
                simplified = simplify
                state = state.copy(chords = state.chords.copy(simplify = SimplifyChordsUiState(level = 0)))
            },
        ))
        val handle = compose.onNodeWithContentDescription("Height of the pinned chords")
        handle.assertIsDisplayed()
        compose.onNodeWithContentDescription("Open full-screen chord overview").performClick()
        compose.onNodeWithText("Version 2").assertDoesNotExist()
        val sizeControl = compose.onNodeWithContentDescription("Chord diagram size")
        sizeControl.assertIsDisplayed()
        val up = compose.onNodeWithContentDescription("Transpose up")
        val mode = compose.onNode(hasText("Original chords") and hasClickAction())
        up.assertIsDisplayed()
        mode.assertIsDisplayed()
        assertTrue(up.getUnclippedBoundsInRoot().bottom <= sizeControl.getUnclippedBoundsInRoot().top)
        up.performClick()
        compose.runOnIdle { assertEquals(1, transpositions) }
        mode.performClick()
        compose.onNodeWithText("Simplified").performClick()
        compose.runOnIdle { assertTrue(simplified) }
        compose.onNode(hasText("Simplified") and hasClickAction()).assertIsDisplayed()
        sizeControl.assertIsDisplayed()
        handle.assertIsDisplayed()
        compose.onNodeWithContentDescription("Exit full-screen chord overview").performClick()
        compose.onNodeWithText("Version 2").assertIsDisplayed()
        handle.assertIsDisplayed()
    }

    @Test
    fun aPlaceIsTheSameLinesWithAndWithoutPinnedChords() {
        state = loaded.copy(chords = loaded.chords.copy(pinnedInPortrait = true))
        open(TabPlace(item = 12, offsetPx = 5))
        assertEquals(12 to 5, scrollState.firstVisibleItemIndex to scrollState.firstVisibleItemScrollOffset)
        assertEquals(0, continued)
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun thePlayButtonIsBesideThePinnedChordsInLandscape() {
        open()
        val button = compose.onNodeWithContentDescription("Play", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val chord = compose.onAllNodes(hasText("Am") and hasClickAction() and hasContentDescription("String", substring = true))[0].getUnclippedBoundsInRoot()
        assertTrue("button to ${button.right}, chords from ${chord.left}", button.right <= chord.left)
    }

    @Test
    fun theHeaderFitsWithLargeText() {
        open(fontScale = 2f)
        val up = compose.onNodeWithContentDescription("Transpose up", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(24.dp, up.right - up.left)
        // one line each
        for (text in listOf("Original chords", "Version 2")) {
            val bounds = compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertTrue("$text is ${bounds.bottom - bounds.top} tall", bounds.bottom - bounds.top < 60.dp)
        }
        assertTrue("up to ${up.right}", up.right <= 411.dp)
    }

    @Test
    @Config(qualifiers = "w384dp-h832dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theHeaderHasCompactChordControlAndVersionAboveWhileSimplified() {
        for (level in 0 until ChordProfile.ORIGINAL_LEVEL) {
            state = loaded.copy(chords = loaded.chords.copy(simplify = SimplifyChordsUiState(level = level)))
            if (level == 0) open() else compose.waitForIdle()
            val chords = compose.onNodeWithText("Simplified", useUnmergedTree = true).getUnclippedBoundsInRoot()
            val version = compose.onNode(hasText("Version 2") and hasClickAction()).getUnclippedBoundsInRoot()
            val up = compose.onNodeWithContentDescription("Transpose up").getUnclippedBoundsInRoot()
            assertTrue("level $level: $chords, $version", version.bottom <= chords.top)
            assertTrue("transpose and chords share the controls row: $up, $chords",
                up.right < chords.left && up.top < chords.bottom && chords.top < up.bottom)
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun theHeaderPutsVersionBesideDetailsAndChordsBesideTranspose() {
        open()
        val down = compose.onNodeWithContentDescription("Transpose down").getUnclippedBoundsInRoot()
        val chords = compose.onNodeWithText("Original chords", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val version = compose.onNode(hasText("Version 2") and hasClickAction()).getUnclippedBoundsInRoot()
        assertTrue("$down beside $chords", down.right < chords.left && down.top < chords.bottom && chords.top < down.bottom)
        assertTrue("$version above $chords", version.bottom <= chords.top)
        assertTrue("the version is at the right edge: $version", version.right > 330.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun versionStaysAtTopBesideDescriptionAndMetadata() {
        state = loaded.copy(tab = loaded.tab!!.copy(
            versionDescription = "No capo", capo = 0, tonalityName = "",
        ))
        open()
        val description = compose.onNodeWithText("No capo", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val details = compose.onNodeWithText("Intermediate · E A D G B E", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val version = compose.onNode(hasText("Version 2") and hasClickAction()).getUnclippedBoundsInRoot()
        assertTrue("description $description above metadata $details", description.bottom <= details.top)
        assertTrue("the two lines should stay close", details.top - description.bottom <= 4.dp)
        assertTrue("version $version should be aligned to the top of $description",
            kotlin.math.abs((version.top - description.top).value) <= 8f)
        assertTrue("version remains at the right edge", version.right > 330.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun versionStaysAtTopWhenDescriptionExpands() {
        state = loaded.copy(tab = loaded.tab!!.copy(versionDescription = ""))
        open()
        val version = compose.onNode(hasText("Version 2") and hasClickAction())
        val initial = version.getUnclippedBoundsInRoot()
        state = state.copy(tab = state.tab!!.copy(versionDescription = "Short note"))
        compose.waitForIdle()
        assertEquals(initial, version.getUnclippedBoundsInRoot())
        val longDescription = "This is a longer description with multiple lines of information about the arrangement.\n" +
            "It includes additional details about tuning and playing style."
        state = state.copy(tab = state.tab!!.copy(versionDescription = longDescription))
        compose.waitForIdle()
        assertEquals(initial, version.getUnclippedBoundsInRoot())
        val description = compose.onNodeWithText(longDescription, useUnmergedTree = true)
        val collapsed = description.getUnclippedBoundsInRoot()
        description.performClick()
        compose.waitForIdle()
        assertTrue("the description expands", description.getUnclippedBoundsInRoot().bottom > collapsed.bottom)
        assertEquals(initial, version.getUnclippedBoundsInRoot())
        description.performClick()
        compose.waitForIdle()
        assertEquals(initial, version.getUnclippedBoundsInRoot())
    }

    @Test
    fun theHeaderLeavesMostOfTheScreenToTheMusic() {
        open()
        compose.onNodeWithText("Intermediate · Capo 2 · Key: G · E A D G B E").assertIsDisplayed()
        assertTrue("music from ${musicTop()}", musicTop() < 230.dp)
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land")
    fun theMusicStartsHalfwayDownInLandscape() {
        open()
        assertTrue("music from ${musicTop()}", musicTop() < 205.dp)
    }

    /** Where the first verse starts */
    private fun musicTop() = compose.onNodeWithText("[Verse 1]", substring = true).getUnclippedBoundsInRoot().top

    @Test
    fun transposingDoesntMoveItsButtons() {
        open()
        fun up() = compose.onNodeWithContentDescription("Transpose up", useUnmergedTree = true).getUnclippedBoundsInRoot()
        compose.onNodeWithContentDescription("Reset transposition").assertDoesNotExist()
        val before = up()

        state = state.copy(transpose = 1)
        compose.waitForIdle()

        assertEquals(before, up())
        compose.onNodeWithContentDescription("Reset transposition").assertIsDisplayed()
    }

    @Test
    fun theVersionMenuMarksTheTabShownAndSaysWhatSetsVersionsApart() {
        state = loaded.copy(versionGroups = listOf(VersionGroup(NewTabKind.Chords, listOf(
            Tab("9", version = 1, votes = 30, rating = 4.6, tonalityName = "Em", difficulty = "novice", versionDescription = "\n Easier chords \nSee the video"),
            Tab("1", version = 2, votes = 20, rating = 4.5, capo = 2, versionDescription = "As on the record"),
        )), VersionGroup(NewTabKind.BassTabs, listOf(Tab("5", type = "Bass Tabs", version = 7)))), versionMarks = mapOf("1" to VersionMarks(isOwn = true, isFavorite = true, inPlaylist = true)))
        open()

        compose.onNode(hasText("Version 2") and hasClickAction()).performClick()

        // not the capo or key, which transposing changes
        compose.onNode(hasText("Novice · Easier chords") and hasText("4.6") and hasText("(30)")).assertIsNotSelected()
        compose.onNode(hasText("Novice · As on the record") and hasText("4.5") and hasClickAction()).assertIsSelected()
        for (mark in listOf("You wrote this", "In Favorites", "In a playlist")) {
            compose.onNodeWithContentDescription(mark, useUnmergedTree = true).assertIsDisplayed()
        }

        // the kind shown can be closed, and the others opened
        compose.onNodeWithText("Version 7").assertDoesNotExist()
        compose.onNodeWithText("Chords (2)").performClick()
        compose.onNode(hasText("As on the record", substring = true)).assertDoesNotExist()
        compose.onNodeWithText("Bass tabs (1)").performClick()
        compose.onNodeWithText("Version 7").assertIsDisplayed()
    }

    @Test
    fun aTabThatDidntLoadCanBeTriedAgain() {
        state = notLoaded(Message.TabLoadNoInternet)
        open()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, reloads)
        // there's nothing to share or export yet
        compose.onNodeWithContentDescription("Share").assertIsNotEnabled()
        compose.onNodeWithContentDescription("More").performClick()
        compose.onNodeWithText("Import / export").performClick()
        compose.onNode(hasText("PDF", substring = true) and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun aPageTurnerMovesTheChordFollowed() {
        val sequence = ChordSequence.from(loaded.content)
        state = loaded.copy(
            autoscroll = AutoscrollUiState(paused = false, mode = AutoscrollMode.FollowChords, canFollowChords = true),
            pageTurnerMode = PageTurnerMode.PageDown,
            chordSequence = sequence,
            currentChord = sequence.events.first(),
        )
        // the microphone button pulses for as long as it listens, so the screen is never idle
        compose.mainClock.autoAdvance = false
        open(TabPlace(item = 2))
        compose.mainClock.advanceTimeBy(3_000)
        followPositions.clear()

        compose.runOnUiThread { HardwareKeyEvents.dispatch(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_PAGE_DOWN)) }
        compose.mainClock.advanceTimeBy(3_000)

        assertTrue("moved to $followPositions", followPositions.isNotEmpty() && followPositions.last() > 5)
    }

    @Test
    fun theHeartSaysWhetherTheTabIsAFavorite() {
        open()
        compose.onNode(hasContentDescription("Favorite") and isToggleable()).assertIsOff()
        state = loaded.copy(isFavorite = true)
        compose.waitForIdle()
        compose.onNode(hasContentDescription("Favorite") and isToggleable()).assertIsOn()
    }

    @Test
    fun theSpeedSliderIsLabelled() {
        state = loaded.copy(autoscroll = AutoscrollUiState(paused = false, sliderPosition = 0f))
        compose.mainClock.autoAdvance = false
        open()
        compose.onNode(hasContentDescription("Autoscroll speed") and SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertIsDisplayed()
    }

    @Test
    fun aChordsShapeIsReadOut() {
        compose.setContent { AppTheme { ChordPager(title = "Am", chordVariations = listOf(am, am)) } }
        compose.onNodeWithContentDescription("String 6 not played; String 5 open; String 4, fret 2, finger 2; String 3, fret 2, finger 3; String 2, fret 1, finger 1; String 1 open")
            .assertIsDisplayed()
        compose.onNodeWithContentDescription("Shape 1 of 2").assertIsDisplayed()
    }

    @Test
    fun aPianoChordsNotesAreReadOut() {
        val bb = PianoChord.voicings("Bb")!!.first()
        compose.setContent { AppTheme { PianoKeyboard(voicing = bb, useFlats = true) } }
        compose.onNodeWithContentDescription("Keys: Bb, D, F").assertExists()
    }

    @Test
    fun theSimplifySheetsRowsToggleAndItsSliderIsNamed() {
        var customized: Boolean? = null
        var keepBass: Boolean? = null
        compose.setContent {
            AppTheme {
                SimplifyChordsSheet(
                    SimplifyChordsUiState(level = 1, customize = true, isPlus = true),
                    SimplifyChordsActions(onCustomizeToggled = { customized = it }, onKeepBassToggled = { keepBass = it }),
                    onDismiss = {},
                )
            }
        }
        compose.onNode(hasText("Customize") and isToggleable()).performClick()
        assertEquals(false, customized)
        compose.onNode(hasText("bass", substring = true, ignoreCase = true) and isToggleable()).performClick()
        assertTrue(keepBass != null)

        val slider = compose.onNode(hasContentDescription("Simplify chords")).fetchSemanticsNode()
        assertTrue(slider.config.getOrNull(SemanticsProperties.StateDescription).orEmpty().isNotEmpty())
    }
}
