package com.gbros.tabslite.scenarios

import com.gbros.tabslite.data.chord.ChordOptimizationMode
import com.gbros.tabslite.data.chord.GuitarTriads
import com.gbros.tabslite.data.chord.ChordTuning
import com.gbros.tabslite.data.chord.Instrument
import com.gbros.tabslite.data.chord.PianoVoicingOptimizer
import com.gbros.tabslite.testing.TestApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Saved chord shapes are local to the song and tuning, and override automatic choices. */
@RunWith(RobolectricTestRunner::class)
class ChordShapePreferencesTest {
    @get:Rule
    val app = TestApp()

    @Test
    fun adaptiveAutoscrollSpeedIsSavedOnlyForTheCurrentTab() = app.scenario {
        val first = backend.addTab(songName = "Scroll one", content = "Practice")
        val second = backend.addTab(songName = "Scroll two", content = "Practice")
        val screen = newTabScreen(first.tabId)
        val original = screen.state.shown().autoscroll.sliderPosition
        val learned = (original + 0.1f).coerceAtMost(1f)
        // No learning while paused.
        screen.viewModel.onAdaptiveAutoscrollSpeedChanged(original, learned)
        assertEquals(original, screen.state.shown().autoscroll.sliderPosition)
        screen.viewModel.onAutoscrollButtonClick()
        assertEquals(false, screen.state.shown().autoscroll.paused)
        screen.viewModel.onAdaptiveAutoscrollSpeedChanged(original, learned)
        assertEquals(learned, screen.state.shown().autoscroll.sliderPosition)
        // Ignore an estimate made before the latest speed change.
        screen.viewModel.onAdaptiveAutoscrollSpeedChanged(original, 0.2f)
        assertEquals(learned, screen.state.shown().autoscroll.sliderPosition)
        close(screen)
        restart()
        val reopened = newTabScreen(first.tabId)
        assertEquals(learned, reopened.state.shown().autoscroll.sliderPosition)
        val other = newTabScreen(second.tabId)
        assertEquals(original, other.state.shown().autoscroll.sliderPosition)
    }

    @Test
    fun manualChoiceSurvivesRestartAndDoesNotAffectOtherSongs() = app.scenario {
        backend.addChord("Am", listOf(0, 1, 2, 2, 0, -1))
        backend.addChord("Am", listOf(5, 5, 5, 7, 7, 5))
        val first = backend.addTab(songName = "Practice one", content = "{ch:Am}Practice")
        val second = backend.addTab(songName = "Practice two", content = "{ch:Am}Practice")
        val screen = newTabScreen(first.tabId)
        screen.tapChord("Am")
        val default = screen.state.shown().chords.pinnedVariations.single().varId
        val alternate = screen.state.shown().chordDetails!!.variations.first { it.varId != default }.varId

        screen.viewModel.onChordShapeSelected(alternate)
        assertEquals(alternate, screen.state.shown().chordDetails!!.manualShapeId)
        assertEquals(alternate, screen.state.shown().chords.pinnedVariations.single().varId)
        close(screen)
        restart()

        val reopened = newTabScreen(first.tabId)
        reopened.tapChord("Am")
        assertEquals(alternate, reopened.state.shown().chordDetails!!.preferredShapeId)
        val other = newTabScreen(second.tabId)
        other.tapChord("Am")
        assertNull(other.state.shown().chordDetails!!.manualShapeId)
        assertEquals(default, other.state.shown().chords.pinnedVariations.single().varId)

        reopened.viewModel.onChordShapeSelected(default)
        assertEquals(default, reopened.state.shown().chordDetails!!.manualShapeId)
        reopened.viewModel.onChordShapeSelected(null)
        assertNull(reopened.state.shown().chordDetails!!.manualShapeId)
        assertEquals(default, reopened.state.shown().chords.pinnedVariations.single().varId)
        assertEquals(0, reopened.state.shown().chordDetails!!.savedShapeCount)
    }

    @Test
    fun bulkResetClearsManualMarkersAndRetainsAutomaticOptimization() = app.scenario {
        backend.addChord("Am", listOf(0, 1, 2, 2, 0, -1))
        backend.addChord("Am", listOf(5, 5, 5, 7, 7, 5))
        backend.addChord("Bm", listOf(2, 3, 4, 4, 2, -1))
        backend.addChord("Bm", listOf(7, 7, 7, 9, 9, 7))
        val first = backend.addTab(songName = "Reset exercise", content = "{ch:Am}One {ch:Bm}Two")
        val second = backend.addTab(songName = "Keep exercise", content = "{ch:Am}Practice")
        val other = newTabScreen(second.tabId)
        other.tapChord("Am")
        val otherSaved = other.state.shown().chordDetails!!.variations.last().varId
        other.viewModel.onChordShapeSelected(otherSaved)
        assertEquals(otherSaved, other.state.shown().chordDetails!!.manualShapeId)

        val screen = newTabScreen(first.tabId)
        screen.tapChord("Am")
        assertEquals(0, screen.state.shown().chordDetails!!.savedShapeCount)
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(mode = ChordOptimizationMode.BarreChords))
        assertEquals(ChordOptimizationMode.BarreChords, screen.state.shown().chords.shapePreferences.mode)
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(optimize = true))
        assertEquals(true, screen.state.shown().chords.shapePreferences.optimize)
        assertEquals(true, "Am" in screen.state.shown().chords.automaticallyOptimizedChords)
        val am = screen.state.shown().chordDetails!!.let { detail ->
            detail.variations.first { it.varId != detail.resetShapeId }.varId
        }
        screen.viewModel.onChordShapeSelected(am)
        assertEquals(1, screen.state.shown().chordDetails!!.savedShapeCount)
        assertEquals(setOf("Am"), screen.state.shown().chords.manuallySavedChords)
        assertEquals(false, "Am" in screen.state.shown().chords.automaticallyOptimizedChords)

        screen.tapChord("Bm")
        val bm = screen.state.shown().chordDetails!!.let { detail ->
            detail.variations.first { it.varId != detail.resetShapeId }.varId
        }
        screen.viewModel.onChordShapeSelected(bm)
        assertEquals(2, screen.state.shown().chordDetails!!.savedShapeCount)
        assertEquals(setOf("Am", "Bm"), screen.state.shown().chords.manuallySavedChords)

        // Returning just Am to its optimized baseline must not clear the saved Bm.
        screen.tapChord("Am")
        // Wait for the newly selected chord to reach the UI, as the real reset button does.
        assertEquals("Am", screen.state.shown().chordDetails!!.chord)
        screen.viewModel.onChordShapeSelected(null)
        assertEquals(setOf("Bm"), screen.state.shown().chords.manuallySavedChords)
        assertEquals(1, screen.state.shown().chordDetails!!.savedShapeCount)
        assertNull(screen.state.shown().chordDetails!!.manualShapeId)

        screen.viewModel.onResetAllChordShapes()
        val reset = screen.state.shown().chordDetails!!
        assertEquals(0, reset.savedShapeCount)
        assertNull(reset.manualShapeId)
        assertEquals(true, screen.state.shown().chords.shapePreferences.optimize)
        assertEquals(ChordOptimizationMode.BarreChords, screen.state.shown().chords.shapePreferences.mode)
        assertEquals(emptySet<String>(), screen.state.shown().chords.manuallySavedChords)
        assertEquals(true, "Am" in screen.state.shown().chords.automaticallyOptimizedChords)
        screen.tapChord("Am")
        assertNull(screen.state.shown().chordDetails!!.manualShapeId)
        assertEquals(otherSaved, other.state.shown().chordDetails!!.manualShapeId)
        assertEquals(setOf("Am"), other.state.shown().chords.manuallySavedChords)
    }

    @Test
    fun optimizerIsScopedToSongAndRespectsManualChoice() = app.scenario {
        backend.addChord("F#m", listOf(2, 2, 2, 4, 4, 2))
        backend.addChord("Bm", listOf(7, 7, 7, 9, 9, 7))
        backend.addChord("Bm", listOf(2, 3, 4, 4, 2, -1))
        val screen = newTabScreen(backend.addTab(songName = "Practice", content = "{ch:F#m}One {ch:Bm}Two {ch:F#m}Three").tabId)
        screen.tapChord("Bm")
        val details = screen.state.shown().chordDetails!!
        val nearer = details.variations.minBy { it.fretRange().first }.varId
        val farther = details.variations.maxBy { it.fretRange().first }.varId
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(optimize = true))
        assertEquals(true, screen.state.shown().chords.shapePreferences.optimize)
        assertEquals(nearer, screen.state.shown().chordDetails!!.preferredShapeId)
        screen.viewModel.onChordShapeSelected(farther)
        assertEquals(farther, screen.state.shown().chordDetails!!.preferredShapeId)
        assertEquals(nearer, screen.state.shown().chordDetails!!.resetShapeId)
        screen.viewModel.onChordShapeSelected(null)
        assertEquals(nearer, screen.state.shown().chordDetails!!.preferredShapeId)
        assertNull(screen.state.shown().chordDetails!!.manualShapeId)
        assertEquals(0, screen.state.shown().chordDetails!!.savedShapeCount)
        assertEquals(details.variations.first().varId != nearer, "Bm" in screen.state.shown().chords.automaticallyOptimizedChords)
    }

    @Test
    fun choicesAreSeparatedByInstrument() = app.scenario {
        backend.addChord("Am", listOf(0, 1, 2, 2, 0, -1))
        backend.addChord("Am", listOf(5, 5, 5, 7, 7, 5))
        val ukulele = ChordTuning.standard(Instrument.Ukulele)!!
        backend.addChord("Am", listOf(0, 0, 0, 2), ukulele)
        val screen = newTabScreen(backend.addTab(songName = "Practice", content = "{ch:Am}Practice").tabId)
        screen.tapChord("Am")
        val selected = screen.state.shown().chordDetails!!.variations.last().varId
        screen.viewModel.onChordShapeSelected(selected)
        assertEquals(selected, screen.state.shown().chordDetails!!.manualShapeId)
        screen.chooseInstrument(Instrument.Ukulele)
        assertNull(screen.state.shown().chordDetails!!.manualShapeId)
        screen.chooseInstrument(Instrument.Guitar)
        assertEquals(selected, screen.state.shown().chordDetails!!.manualShapeId)
    }
    @Test
    fun preferredModeSurvivesRestartPerSongWithoutChangingOtherSongs() = app.scenario {
        backend.addChord("Am", listOf(0, 1, 2, 2, 0, -1))
        backend.addChord("Am", listOf(5, 5, 5, 7, 7, 5))
        val first = backend.addTab(songName = "Practice one", content = "{ch:Am}Practice")
        val second = backend.addTab(songName = "Practice two", content = "{ch:Am}Practice")
        val screen = newTabScreen(first.tabId)
        screen.tapChord("Am")
        assertEquals(ChordOptimizationMode.Automatic, screen.state.shown().chords.shapePreferences.mode)
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(mode = ChordOptimizationMode.BarreChords))
        assertEquals(ChordOptimizationMode.BarreChords, screen.state.shown().chords.shapePreferences.mode)
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(preferLowerFrets = true))
        assertEquals(true, screen.state.shown().chords.shapePreferences.preferLowerFrets)
        assertEquals(false, screen.state.shown().chords.shapePreferences.optimize)
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(optimize = true))
        val barre = screen.state.shown().chordDetails!!.variations.maxBy { it.fretRange().first }.varId
        assertEquals(barre, screen.state.shown().chordDetails!!.preferredShapeId)
        close(screen)
        restart()
        val reopened = newTabScreen(first.tabId)
        reopened.tapChord("Am")
        assertEquals(true, reopened.state.shown().chords.shapePreferences.preferLowerFrets)
        assertEquals(ChordOptimizationMode.BarreChords, reopened.state.shown().chords.shapePreferences.mode)
        assertEquals(true, reopened.state.shown().chords.shapePreferences.optimize)
        val other = newTabScreen(second.tabId)
        other.tapChord("Am")
        assertEquals(false, other.state.shown().chords.shapePreferences.preferLowerFrets)
        assertEquals(ChordOptimizationMode.Automatic, other.state.shown().chords.shapePreferences.mode)
        assertEquals(false, other.state.shown().chords.shapePreferences.optimize)
        other.viewModel.onChordPlayingStyleChanged(other.state.shown().chords.shapePreferences.copy(mode = ChordOptimizationMode.Funk))
        assertEquals(ChordOptimizationMode.Funk, other.state.shown().chords.shapePreferences.mode)
        assertEquals(ChordOptimizationMode.BarreChords, reopened.state.shown().chords.shapePreferences.mode)
        close(other)
        close(reopened)
        restart()
        val secondReopened = newTabScreen(second.tabId)
        secondReopened.tapChord("Am")
        assertEquals(false, secondReopened.state.shown().chords.shapePreferences.preferLowerFrets)
        assertEquals(ChordOptimizationMode.Funk, secondReopened.state.shown().chords.shapePreferences.mode)
        assertEquals(false, secondReopened.state.shown().chords.shapePreferences.optimize)
    }
    @Test
    fun triadModeShowsGeneratedVariationsAndKeepsManualTriadAfterRestart() = app.scenario {
        backend.addChord("C", listOf(0, 1, 0, 2, 3, -1))
        val tab = backend.addTab(songName = "Triad exercise", content = "{ch:C}Practice")
        val screen = newTabScreen(tab.tabId)
        screen.tapChord("C")
        assertEquals(ChordOptimizationMode.Automatic, screen.state.shown().chords.shapePreferences.mode)
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(mode = ChordOptimizationMode.Triads))
        assertEquals(ChordOptimizationMode.Triads, screen.state.shown().chords.shapePreferences.mode)
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(optimize = true))
        assertEquals(true, screen.state.shown().chords.shapePreferences.optimize)
        val generated = screen.state.shown().chordDetails!!.let { detail ->
            detail.variations.first { GuitarTriads.isGenerated(it.varId) && it.varId != detail.resetShapeId }
        }
        assertEquals(true, GuitarTriads.isCompleteTriad(screen.state.shown().chords.pinnedVariations.single()))
        screen.viewModel.onChordShapeSelected(generated.varId)
        assertEquals(generated.varId, screen.state.shown().chordDetails!!.manualShapeId)
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(mode = ChordOptimizationMode.Automatic))
        assertEquals(ChordOptimizationMode.Automatic, screen.state.shown().chords.shapePreferences.mode)
        assertEquals(generated.varId, screen.state.shown().chordDetails!!.preferredShapeId)
        close(screen)
        restart()
        val reopened = newTabScreen(tab.tabId)
        reopened.tapChord("C")
        assertEquals(generated.varId, reopened.state.shown().chordDetails!!.preferredShapeId)
        assertEquals(generated.varId, reopened.state.shown().chordDetails!!.manualShapeId)
    }

    @Test
    fun funkModeShowsFourStringShapesAndRemembersGeneratedManualChoice() = app.scenario {
        backend.addChord("C", listOf(0, 1, 0, 2, 3, -1))
        val tab = backend.addTab(songName = "Four-string exercise", content = "{ch:C}Practice")
        val screen = newTabScreen(tab.tabId)
        screen.tapChord("C")
        // The real UI exposes these controls only once an editable chord detail has appeared.
        val initial = screen.state.shown().chordDetails!!
        assertEquals(ChordOptimizationMode.Automatic, screen.state.shown().chords.shapePreferences.mode)
        assertEquals(true, initial.canChooseShape)
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(mode = ChordOptimizationMode.Funk))
        // Let the asynchronous preference update reach the shown state before the next action.
        assertEquals(ChordOptimizationMode.Funk, screen.state.shown().chords.shapePreferences.mode)
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(optimize = true))
        assertEquals(true, screen.state.shown().chords.shapePreferences.optimize)
        assertEquals(true, GuitarTriads.isCompleteFourString(screen.state.shown().chords.pinnedVariations.single()))
        val generated = screen.state.shown().chordDetails!!.let { detail ->
            detail.variations.first { GuitarTriads.isGenerated(it.varId) && it.varId != detail.resetShapeId }
        }
        screen.viewModel.onChordShapeSelected(generated.varId)
        assertEquals(generated.varId, screen.state.shown().chordDetails!!.manualShapeId)
        close(screen)
        restart()
        val reopened = newTabScreen(tab.tabId)
        reopened.tapChord("C")
        assertEquals(ChordOptimizationMode.Funk, reopened.state.shown().chords.shapePreferences.mode)
        assertEquals(generated.varId, reopened.state.shown().chordDetails!!.manualShapeId)
        reopened.viewModel.onChordPlayingStyleChanged(reopened.state.shown().chords.shapePreferences.copy(mode = ChordOptimizationMode.Triads))
        assertEquals(ChordOptimizationMode.Triads, reopened.state.shown().chords.shapePreferences.mode)
        assertEquals(generated.varId, reopened.state.shown().chordDetails!!.preferredShapeId)
    }

    @Test
    fun powerModeShowsGeneratedGripsAndPersistsManualChoice() = app.scenario {
        backend.addChord("C", listOf(0, 1, 0, 2, 3, -1))
        val tab = backend.addTab(songName = "Power chord exercise", content = "{ch:C}Practice")
        val screen = newTabScreen(tab.tabId)
        screen.tapChord("C")
        assertEquals(true, screen.state.shown().chordDetails!!.canChooseShape)
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(mode = ChordOptimizationMode.PowerChords))
        assertEquals(ChordOptimizationMode.PowerChords, screen.state.shown().chords.shapePreferences.mode)
        screen.viewModel.onChordPlayingStyleChanged(screen.state.shown().chords.shapePreferences.copy(optimize = true))
        assertEquals(true, screen.state.shown().chords.shapePreferences.optimize)
        assertEquals(true, GuitarTriads.isPowerChord(screen.state.shown().chords.pinnedVariations.single()))
        val generated = screen.state.shown().chordDetails!!.let { detail ->
            detail.variations.first { GuitarTriads.isGenerated(it.varId) && it.varId != detail.resetShapeId }
        }
        screen.viewModel.onChordShapeSelected(generated.varId)
        assertEquals(generated.varId, screen.state.shown().chordDetails!!.manualShapeId)
        close(screen)
        restart()
        val reopened = newTabScreen(tab.tabId)
        reopened.tapChord("C")
        assertEquals(ChordOptimizationMode.PowerChords, reopened.state.shown().chords.shapePreferences.mode)
        assertEquals(generated.varId, reopened.state.shown().chordDetails!!.manualShapeId)
        reopened.viewModel.onChordPlayingStyleChanged(reopened.state.shown().chords.shapePreferences.copy(mode = ChordOptimizationMode.Triads))
        assertEquals(ChordOptimizationMode.Triads, reopened.state.shown().chords.shapePreferences.mode)
        assertEquals(generated.varId, reopened.state.shown().chordDetails!!.preferredShapeId)
    }

    @Test
    fun homeInstrumentChoiceAppliesToAllTabsAndSurvivesRestart() = app.scenario {
        val first = backend.addTab(songName = "Instrument practice one", content = "{ch:C}Practice")
        val second = backend.addTab(songName = "Instrument practice two", content = "{ch:Am}Practice")
        val home = newHome()
        val open = newTabScreen(first.tabId)
        open.viewModel.onInstrumentSelected(Instrument.Guitar)
        assertEquals(Instrument.Guitar, open.state.shown().chords.instrument)
        home.selectInstrument(Instrument.Piano)
        assertEquals(Instrument.Piano, home.state.shown().instrument)
        assertEquals(Instrument.Piano, open.state.shown().chords.instrument)
        val other = newTabScreen(second.tabId)
        assertEquals(Instrument.Piano, other.state.shown().chords.instrument)
        close(home)
        close(open)
        close(other)

        restart()
        val restoredHome = newHome()
        assertEquals(Instrument.Piano, restoredHome.state.shown().instrument)
        val reopened = newTabScreen(first.tabId)
        assertEquals(Instrument.Piano, reopened.state.shown().chords.instrument)
        restoredHome.selectInstrument(Instrument.Guitar)
        assertEquals(Instrument.Guitar, reopened.state.shown().chords.instrument)
        assertEquals(Instrument.Guitar, newTabScreen(second.tabId).state.shown().chords.instrument)
    }

    @Test
    fun pianoConcertPitchAndPreferencesAreIndependentOfGuitar() = app.scenario {
        backend.addChord("C", listOf(0, 1, 0, 2, 3, -1))
        backend.addChord("D", listOf(2, 3, 2, 0, -1, -1))
        val tab = backend.addTab(songName = "Instrument switch exercise", capo = 2, content = "{ch:C}Practice")
        val screen = newTabScreen(tab.tabId)
        screen.tapChord("C")
        screen.viewModel.onChordModeSelected(ChordOptimizationMode.BarreChords, false)
        assertEquals(ChordOptimizationMode.BarreChords, screen.state.shown().chords.shapePreferences.mode)
        // The guitar is already set to no capo: moving to piano must not add another two semitones.
        screen.viewModel.onKeyChosen(2)
        assertEquals(2, screen.state.shown().transpose)
        screen.viewModel.onInstrumentSelected(Instrument.Piano)
        val piano = screen.state.shown()
        assertEquals(Instrument.Piano, piano.chords.instrument)
        assertEquals(0, piano.displayedCapo)
        assertEquals(0, piano.transpose)
        assertEquals(listOf("D"), piano.chordNames)
        assertEquals(false, piano.chords.shapePreferences.optimize)
        screen.viewModel.onTransposeUpClick()
        assertEquals(1, screen.state.shown().transpose)
        screen.viewModel.onTransposeResetClick()
        assertEquals(listOf("D"), screen.state.shown().chordNames)
        screen.viewModel.onChordModeSelected(ChordOptimizationMode.PianoCompact, false)
        val prefs = screen.state.shown().chords.shapePreferences
        assertEquals(ChordOptimizationMode.PianoCompact, prefs.mode)
        screen.viewModel.onChordPlayingStyleChanged(prefs.copy(pianoLeftBass = true, minimizeMovement = true))
        assertEquals(2, screen.state.shown().chords.pinnedPianoChords.single().bassKey)
        screen.tapChord("D")
        val detail = screen.state.shown().chordDetails!!
        val manual = detail.pianoVoicings.last().let(PianoVoicingOptimizer::id)
        screen.viewModel.onChordShapeSelected(manual)
        assertEquals(manual, screen.state.shown().chordDetails!!.manualShapeId)
        screen.viewModel.onInstrumentSelected(Instrument.Guitar)
        assertEquals(ChordOptimizationMode.BarreChords, screen.state.shown().chords.shapePreferences.mode)
        assertEquals(2, screen.state.shown().transpose)
        screen.viewModel.onInstrumentSelected(Instrument.Piano)
        assertEquals(Instrument.Piano, screen.state.shown().chords.instrument)
        screen.tapChord("D")
        assertEquals(manual, screen.state.shown().chordDetails!!.manualShapeId)
        close(screen)
        restart()
        val reopened = newTabScreen(tab.tabId)
        reopened.tapChord("D")
        val restored = reopened.state.shown()
        assertEquals(Instrument.Piano, restored.chords.instrument)
        assertEquals(ChordOptimizationMode.PianoCompact, restored.chords.shapePreferences.mode)
        assertEquals(true, restored.chords.shapePreferences.pianoLeftBass)
        assertEquals(manual, restored.chordDetails!!.manualShapeId)
    }

    @Test
    fun transposingACapoFreeSongUsesUpstreamCapoWithoutEnablingOptimization() = app.scenario {
        backend.addChord("G", listOf(3, 0, 0, 0, 2, 3))
        val screen = newTabScreen(backend.addTab(songName = "No capo exercise", content = "{ch:G}Practice").tabId)
        screen.tapChord("G")
        assertEquals(0, screen.state.shown().displayedCapo)
        screen.viewModel.onKeyChosen(1)
        assertEquals(1, screen.state.shown().transpose)
        assertEquals(11, screen.state.shown().displayedCapo)
        assertEquals(false, screen.state.shown().chords.shapePreferences.optimize)
        screen.viewModel.onTransposeResetClick()
        assertEquals(0, screen.state.shown().displayedCapo)
    }

    @Test
    fun sharedPlayingStyleAndSimplificationAreSavedPerSong() = app.scenario {
        backend.addChord("Am", listOf(0, 1, 2, 2, 0, -1))
        val first = backend.addTab(songName = "Style one", content = "{ch:Am}Practice")
        val second = backend.addTab(songName = "Style two", content = "{ch:Am}Practice")
        val screen = newTabScreen(first.tabId)
        screen.tapChord("Am")
        val initial = screen.state.shown().chords
        screen.viewModel.onChordPlayingStyleChanged(initial.shapePreferences.copy(
            optimize = true, mode = ChordOptimizationMode.CompactChords,
            preferLowerFrets = true, minimizeMovement = true,
        ))
        val prefs = screen.state.shown().chords.shapePreferences
        assertEquals(ChordOptimizationMode.Triads, prefs.mode)
        assertEquals(true, prefs.minimizeMovement)
        screen.viewModel.onSimplifyLevelChange(1)
        assertEquals(1, screen.state.shown().chords.simplify.level)
        close(screen)
        restart()
        val reopened = newTabScreen(first.tabId)
        reopened.tapChord("Am")
        assertEquals(ChordOptimizationMode.Triads, reopened.state.shown().chords.shapePreferences.mode)
        assertEquals(true, reopened.state.shown().chords.shapePreferences.preferLowerFrets)
        assertEquals(1, reopened.state.shown().chords.simplify.level)
        val other = newTabScreen(second.tabId)
        other.tapChord("Am")
        assertEquals(false, other.state.shown().chords.shapePreferences.optimize)
        assertEquals(false, other.state.shown().chords.simplify.active)
    }

    @Test
    fun switchingStylesRestoresSavedSimplificationWithoutOptimizingIt() = app.scenario {
        backend.addChord("Am", listOf(0, 1, 2, 2, 0, -1))
        val screen = newTabScreen(backend.addTab(songName = "Style settings exercise", content = "{ch:Am}Practice").tabId)
        screen.tapChord("Am")
        screen.viewModel.onChordModeSelected(null, true)
        assertEquals(true, screen.state.shown().chords.simplify.active)
        screen.viewModel.onSimplifyLevelChange(1)
        assertEquals(1, screen.state.shown().chords.simplify.level)
        screen.viewModel.onChordModeSelected(ChordOptimizationMode.Automatic, false)
        val automatic = screen.state.shown().chords
        assertEquals(false, automatic.simplify.active)
        assertEquals(true, automatic.shapePreferences.optimize)
        screen.viewModel.onChordModeSelected(null, true)
        assertEquals(1, screen.state.shown().chords.simplify.level)
        assertEquals(false, screen.state.shown().chords.shapePreferences.optimize)
    }

    @Test
    fun automaticRecomputesShapesAcrossCapoRoundTrip() = app.scenario {
        // Original transition exercise using a few of the chord names supplied by the tester.
        // No song lyrics, melody or complete song arrangement.
        backend.addChord("G#", listOf(4, 4, 5, 6, 6, 4))
        backend.addChord("Ab", listOf(4, 4, 5, 6, 6, 4))
        backend.addChord("Cm", listOf(3, 4, 5, 5, 3, -1))
        backend.addChord("Dm", listOf(1, 3, 2, 0, -1, -1))
        backend.addChord("Dm", listOf(5, 6, 7, 7, 5, -1))
        backend.addChord("B", listOf(2, 4, 4, 4, 2, -1))
        backend.addChord("Fm", listOf(1, 1, 1, 3, 3, 1))
        backend.addChord("D#m", listOf(2, 4, 3, 1, -1, -1))
        backend.addChord("D#m", listOf(6, 7, 8, 8, 6, -1))
        backend.addChord("Ebm", listOf(2, 4, 3, 1, -1, -1))
        backend.addChord("Ebm", listOf(6, 7, 8, 8, 6, -1))
        val tab = backend.addTab(songName = "Capo context exercise", capo = 3,
            content = "{ch:G#}One {ch:Dm}Two {ch:Cm}Three {ch:Dm}Four {ch:G#}Five")
        val screen = newTabScreen(tab.tabId)
        screen.tapChord("Dm")
        val before = screen.state.shown().chordDetails!!.preferredShapeId
        screen.viewModel.onChordDetailsDismiss()
        screen.viewModel.onChordModeSelected(ChordOptimizationMode.Automatic, false)
        assertEquals(3, screen.state.shown().displayedCapo)
        assertEquals(true, screen.state.shown().chords.shapePreferences.optimize)
        assertEquals(5, screen.state.shown().chords.pinnedVariations.first { it.chordId == "Dm" }.fretRange().first)
        screen.tapChord("Dm")
        val optimized = screen.state.shown().chordDetails!!
        val expected = optimized.variations.maxBy { it.fretRange().first }.varId
        assertEquals(expected, optimized.preferredShapeId)
        assertEquals(true, "Dm" in screen.state.shown().chords.automaticallyOptimizedChords)
        org.junit.Assert.assertNotEquals(before, expected)
        screen.viewModel.onKeyChosen(3)
        assertEquals(3, screen.state.shown().transpose)
        assertEquals(0, screen.state.shown().displayedCapo)
        val noCapo = screen.state.shown().chords
        assertEquals(true, noCapo.shapePreferences.optimize)
        val dSharp = noCapo.pinnedVariations.first { it.chordId == "D#m" || it.chordId == "Ebm" }
        assertEquals(6, dSharp.fretRange().first)
        screen.viewModel.onKeyChosen(0)
        assertEquals(3, screen.state.shown().displayedCapo)
        assertEquals(true, screen.state.shown().chords.shapePreferences.optimize)
        screen.tapChord("Dm")
        assertEquals(expected, screen.state.shown().chordDetails!!.preferredShapeId)
    }

    @Test
    fun simplificationChangesChordNamesWithAndWithoutCapoAndRestoresOriginals() = app.scenario {
        backend.addChord("C7", listOf(0, 1, 3, 2, 3, -1))
        backend.addChord("Am7", listOf(0, 1, 0, 2, 0, -1))
        backend.addChord("C", listOf(0, 1, 0, 2, 3, -1))
        backend.addChord("Am", listOf(0, 1, 2, 2, 0, -1))
        backend.addChord("Cm", listOf(3, 4, 5, 5, 3, -1))
        backend.addChord("D#", listOf(6, 8, 8, 8, 6, -1))
        backend.addChord("Eb", listOf(6, 8, 8, 8, 6, -1))
        val screen = newTabScreen(backend.addTab(songName = "Simplification exercise", capo = 3,
            content = "{ch:C7}One {ch:Am7}Two").tabId)
        screen.tapChord("C7")
        fun names() = screen.state.shown().content.flatMap { it.content.chords }.map { it.chord }
        assertEquals(listOf("C7", "Am7"), names())
        screen.viewModel.onChordDetailsDismiss()

        screen.viewModel.onChordModeSelected(null, true)
        assertEquals(1, screen.state.shown().chords.simplify.level)
        assertEquals(3, screen.state.shown().displayedCapo)
        assertEquals(listOf("C", "Am"), names())
        assertEquals(listOf("C", "Am"), screen.state.shown().chords.pinnedVariations.map { it.chordId })
        assertEquals(false, screen.state.shown().chords.shapePreferences.optimize)

        screen.viewModel.onKeyChosen(3)
        assertEquals(0, screen.state.shown().displayedCapo)
        val transposed = names()
        assertEquals(2, transposed.size)
        assertEquals(true, transposed[0] == "D#" || transposed[0] == "Eb")
        assertEquals("Cm", transposed[1])
        assertEquals(transposed, screen.state.shown().chords.pinnedVariations.map { it.chordId })

        screen.viewModel.onKeyChosen(0)
        assertEquals(3, screen.state.shown().displayedCapo)
        assertEquals(listOf("C", "Am"), names())
        screen.viewModel.onChordModeSelected(ChordOptimizationMode.Automatic, false)
        assertEquals(listOf("C7", "Am7"), names())
        assertEquals(false, screen.state.shown().chords.simplify.active)
        assertEquals(true, screen.state.shown().chords.shapePreferences.optimize)
        assertEquals(3, screen.state.shown().displayedCapo)
    }

}
