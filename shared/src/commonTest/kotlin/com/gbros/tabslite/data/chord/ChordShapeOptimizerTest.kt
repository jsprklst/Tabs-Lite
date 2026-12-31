package com.gbros.tabslite.data.chord

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordShapeOptimizerTest {
    private fun grip(chord: String, position: Int, id: String = "$chord-$position") = ChordVariation(
        varId = id,
        chordId = chord,
        noteChordMarkers = arrayListOf(ChordMarker.Note(position + 2, 5, Finger.RING)),
        openChordMarkers = arrayListOf(),
        mutedChordMarkers = arrayListOf(),
        barChordMarkers = arrayListOf(ChordMarker.Bar(position, 1, 6, Finger.INDEX)),
        instrument = Instrument.Guitar,
        tuning = "E A D G B E",
    )

    /** Frets are written from the low E string to the high E string; -1 is muted. */
    private fun guitarShape(chord: String, id: String, frets: List<Int>) = ChordVariation(
        varId = id,
        chordId = chord,
        noteChordMarkers = ArrayList(frets.mapIndexedNotNull { index, fret ->
            if (fret > 0) ChordMarker.Note(fret, 6 - index) else null
        }),
        openChordMarkers = ArrayList(frets.mapIndexedNotNull { index, fret ->
            if (fret == 0) ChordMarker.Open(6 - index) else null
        }),
        mutedChordMarkers = ArrayList(frets.mapIndexedNotNull { index, fret ->
            if (fret < 0) ChordMarker.Muted(6 - index) else null
        }),
        barChordMarkers = arrayListOf(),
        instrument = Instrument.Guitar,
        tuning = "E A D G B E",
    )

    @Test fun keepsDefaultEmAndItsOpenHighE() {
        val standard = guitarShape("Em", "em-default", listOf(0, 2, 2, 0, 0, 0))
        val muted = guitarShape("Em", "em-muted", listOf(0, 2, 2, 0, 0, -1))
        val options = mapOf("Em" to listOf(standard, muted))
        assertEquals(standard, ChordShapeOptimizer.choose(listOf("Em"), options)["Em"])
    }

    @Test fun stillMovesUpTheNeckButKeepsTheHighEWhenPossible() {
        val standard = guitarShape("Em", "em-default", listOf(0, 2, 2, 0, 0, 0))
        val muted = guitarShape("Em", "em-seven-muted", listOf(-1, 7, 9, 9, 8, -1))
        val open = guitarShape("Em", "em-seven-open", listOf(-1, 7, 9, 9, 8, 0))
        val bMinor = guitarShape("Bm", "bm-seven", listOf(7, 9, 9, 7, 7, 7))
        val options = mapOf("Em" to listOf(standard, muted, open), "Bm" to listOf(bMinor))
        val sequence = listOf("Bm", "Em", "Bm", "Em", "Bm")
        assertEquals(open, ChordShapeOptimizer.choose(sequence, options)["Em"])
    }

    @Test fun prefersFamiliarEMinorBarreOverCompactVoicingAtTheSamePosition() {
        val anchor = guitarShape("G#m", "g-sharp-minor-four", listOf(4, 6, 6, 4, 4, 4))
        val standard = guitarShape("A#m", "a-sharp-minor-one", listOf(-1, 1, 3, 3, 2, 1))
        val compact = guitarShape("A#m", "a-sharp-minor-compact", listOf(-1, -1, 8, 6, 6, 6))
        val barre = guitarShape("A#m", "a-sharp-minor-six", listOf(6, 8, 8, 6, 6, 6))
        val options = mapOf("G#m" to listOf(anchor), "A#m" to listOf(standard, compact, barre))
        assertEquals(barre, ChordShapeOptimizer.choose(listOf("G#m", "A#m", "G#m"), options)["A#m"])
    }

    @Test fun prefersFamiliarAMinorBarreOverCompactVoicingAtTheSamePosition() {
        val anchor = guitarShape("Db", "d-flat-four", listOf(-1, 4, 6, 6, 6, 4))
        val standard = guitarShape("D#m", "d-sharp-minor-one", listOf(-1, -1, 1, 3, 4, 2))
        val compact = guitarShape("D#m", "d-sharp-minor-compact", listOf(-1, -1, 8, 8, 7, 6))
        val barre = guitarShape("D#m", "d-sharp-minor-six", listOf(-1, 6, 8, 8, 7, 6))
        val options = mapOf("Db" to listOf(anchor), "D#m" to listOf(standard, compact, barre))
        assertEquals(barre, ChordShapeOptimizer.choose(listOf("Db", "D#m", "Db"), options)["D#m"])
    }

    @Test fun preservesDefaultFullBarresEvenWhenCompactShapesAreCloser() {
        val anchor = guitarShape("Fm", "fm-one", listOf(1, 3, 3, 1, 1, 1))
        val defaults = listOf(
            guitarShape("G#", "g-sharp-four", listOf(4, 6, 6, 5, 4, 4)),
            guitarShape("Gm", "gm-three", listOf(3, 5, 5, 3, 3, 3)),
            guitarShape("Cm", "cm-three", listOf(-1, 3, 5, 5, 4, 3)),
        )
        val compact = listOf(
            guitarShape("G#", "g-sharp-compact", listOf(4, 3, 1, 1, 1, -1)),
            guitarShape("Gm", "gm-compact", listOf(3, 1, 0, 3, -1, -1)),
            guitarShape("Cm", "cm-compact", listOf(-1, 3, 1, 0, 1, -1)),
        )
        // Exercise each chord independently against a fixed first-position barre.
        defaults.zip(compact).forEach { (standard, alternative) ->
            val options = mapOf("Fm" to listOf(anchor), standard.chordId to listOf(standard, alternative))
            val exercise = listOf("Fm", standard.chordId, "Fm")
            assertEquals(standard, ChordShapeOptimizer.choose(exercise, options)[standard.chordId])
            assertEquals(alternative, ChordShapeOptimizer.choose(exercise, options, mapOf(standard.chordId to alternative))[standard.chordId])
        }
    }

    @Test fun defaultBarreCanStillMoveToAnotherStandardBarre() {
        val anchor = guitarShape("G#m", "g-sharp-minor-four", listOf(4, 6, 6, 4, 4, 4))
        val standard = guitarShape("A#m", "a-sharp-minor-one", listOf(-1, 1, 3, 3, 2, 1))
        val moved = guitarShape("A#m", "a-sharp-minor-six", listOf(6, 8, 8, 6, 6, 6))
        val options = mapOf("G#m" to listOf(anchor), "A#m" to listOf(standard, moved))
        assertEquals(moved, ChordShapeOptimizer.choose(listOf("G#m", "A#m", "G#m"), options)["A#m"])
    }

    @Test fun barreOrientedSongCanKeepOpenChordsWhenTheyAreCloser() {
        val fSharp = guitarShape("F#m", "f-sharp-two", listOf(2, 4, 4, 2, 2, 2))
        val bFlat = guitarShape("Bb", "b-flat-one", listOf(-1, 1, 3, 3, 3, 1))
        val openEm = guitarShape("Em", "em-open", listOf(0, 2, 2, 0, 0, 0))
        val barreEm = guitarShape("Em", "em-seven", listOf(-1, 7, 9, 9, 8, 7))
        val openG = guitarShape("G", "g-open", listOf(3, 2, 0, 0, 0, 3))
        val barreG = guitarShape("G", "g-three", listOf(3, 5, 5, 4, 3, 3))
        val options = linkedMapOf(
            "F#m" to listOf(fSharp),
            "Bb" to listOf(bFlat),
            "Em" to listOf(openEm, barreEm),
            "G" to listOf(openG, barreG),
        )
        val exercise = listOf("F#m", "Em", "Bb", "G", "F#m")
        val result = ChordShapeOptimizer.choose(exercise, options)
        assertEquals(openEm, result["Em"])
        assertEquals(openG, result["G"])

        // If a suitable barre is missing, keep the open default rather than an odd grip.
        val withoutBarre = options + ("Em" to listOf(openEm))
        assertEquals(openEm, ChordShapeOptimizer.choose(exercise, withoutBarre)["Em"])
        // A manual open grip always wins, even within a barre-oriented song.
        assertEquals(openEm, ChordShapeOptimizer.choose(exercise, options, mapOf("Em" to openEm))["Em"])
    }

    @Test fun automaticBarreContextCanStillMoveOpenChordsToMidNeckBarres() {
        val first = guitarShape("G#m", "g-sharp-four", listOf(4, 6, 6, 4, 4, 4))
        val second = guitarShape("Db", "d-flat-four", listOf(-1, 4, 6, 6, 6, 4))
        val open = guitarShape("Am", "am-open", listOf(-1, 0, 2, 2, 1, 0))
        val barre = guitarShape("Am", "am-five", listOf(5, 7, 7, 5, 5, 5))
        val options = mapOf("G#m" to listOf(first), "Db" to listOf(second), "Am" to listOf(open, barre))
        val exercise = listOf("G#m", "Am", "Db", "Am", "G#m")
        assertEquals(barre, ChordShapeOptimizer.choose(exercise, options)["Am"])
        assertEquals(open, ChordShapeOptimizer.choose(exercise, options, mode = ChordOptimizationMode.OpenChords)["Am"])
        assertEquals(open, ChordShapeOptimizer.choose(exercise, options, manual = mapOf("Am" to open))["Am"])
    }

    @Test fun recurringBarrePassagesAreNotOutvotedByRareOpenChordNames() {
        val aFlat = guitarShape("Ab", "ab-four", listOf(4, 6, 6, 5, 4, 4))
        val cMinor = guitarShape("Cm", "cm-three", listOf(-1, 3, 5, 5, 4, 3))
        val openDm = guitarShape("Dm", "dm-open", listOf(-1, -1, 0, 2, 3, 1))
        val barreDm = guitarShape("Dm", "dm-five", listOf(-1, 5, 7, 7, 6, 5))
        val options = linkedMapOf(
            "Ab" to listOf(aFlat), "Cm" to listOf(cMinor), "Dm" to listOf(openDm, barreDm),
            "G" to listOf(guitarShape("G", "g-open", listOf(3, 2, 0, 0, 0, 3))),
            "A" to listOf(guitarShape("A", "a-open", listOf(-1, 0, 2, 2, 2, 0))),
            "Em" to listOf(guitarShape("Em", "em-open", listOf(0, 2, 2, 0, 0, 0))),
        )
        val sequence = List(8) { listOf("Ab", "Dm", "Cm", "Ab", "Cm") }.flatten() +
            listOf("G", "A", "Em")
        val chosen = ChordShapeOptimizer.choose(sequence, options)
        assertEquals(barreDm, chosen["Dm"])
        assertEquals(openDm, ChordShapeOptimizer.choose(sequence, options, mapOf("Dm" to openDm))["Dm"])
    }

    @Test fun oneBarreInAnOpenChordSongDoesNotForceEveryChordToBarre() {
        val fSharp = guitarShape("F#m", "f-sharp-two", listOf(2, 4, 4, 2, 2, 2))
        val openEm = guitarShape("Em", "em-open", listOf(0, 2, 2, 0, 0, 0))
        val barreEm = guitarShape("Em", "em-seven", listOf(-1, 7, 9, 9, 8, 7))
        val options = mapOf("F#m" to listOf(fSharp), "Em" to listOf(openEm, barreEm))
        assertEquals(openEm, ChordShapeOptimizer.choose(listOf("F#m", "Em", "F#m"), options)["Em"])
    }

    @Test fun lowerBarresFitTheOtherChordsInAMidNeckRegion() {
        val anchor = guitarShape("G#", "g-sharp-four", listOf(4, 6, 6, 5, 4, 4))
        val em = guitarShape("Em", "em-seven", listOf(-1, 7, 9, 9, 8, 7))
        val highDm = guitarShape("Dm", "dm-ten", listOf(10, 12, 12, 10, 10, 10))
        val lowDm = guitarShape("Dm", "dm-five", listOf(-1, 5, 7, 7, 6, 5))
        val highG = guitarShape("G", "g-ten", listOf(-1, 10, 12, 12, 12, 10))
        val lowG = guitarShape("G", "g-three", listOf(3, 5, 5, 4, 3, 3))
        // Independent transition exercises with familiar fourth- and seventh-fret barres.
        for ((high, low) in listOf(highDm to lowDm, highG to lowG)) {
            val options = mapOf("G#" to listOf(anchor), "Em" to listOf(em), high.chordId to listOf(high, low))
            val exercise = listOf("G#", high.chordId, "Em", high.chordId, "G#")
            for (mode in listOf(ChordOptimizationMode.Automatic, ChordOptimizationMode.BarreChords)) {
                assertEquals(low, ChordShapeOptimizer.choose(exercise, options, mode = mode)[high.chordId])
            }
            assertEquals(high, ChordShapeOptimizer.choose(exercise, options, mapOf(high.chordId to high))[high.chordId])
        }
    }

    @Test fun wholeSongRegionCanOutweighImmediateNeighbors() {
        val fSharp = guitarShape("F#m", "f-sharp-two", listOf(2, 4, 4, 2, 2, 2))
        val bMinor = guitarShape("Bm", "bm-two", listOf(-1, 2, 4, 4, 3, 2))
        val c = guitarShape("C", "c-eight", listOf(8, 10, 10, 9, 8, 8))
        val high = guitarShape("G", "g-ten", listOf(-1, 10, 12, 12, 12, 10))
        val low = guitarShape("G", "g-three", listOf(3, 5, 5, 4, 3, 3))
        val options = mapOf("F#m" to listOf(fSharp), "Bm" to listOf(bMinor), "C" to listOf(c), "G" to listOf(high, low))
        val local = listOf("C", "G", "C")
        val broader = listOf("F#m", "Bm", "F#m", "Bm", "F#m", "Bm") + local +
            listOf("F#m", "Bm", "F#m")
        for (mode in listOf(ChordOptimizationMode.Automatic, ChordOptimizationMode.BarreChords)) {
            assertEquals(high, ChordShapeOptimizer.choose(local, options.filterKeys { it in local }, mode = mode)["G"])
            assertEquals(low, ChordShapeOptimizer.choose(broader, options, mode = mode)["G"])
        }
        assertEquals(high, ChordShapeOptimizer.choose(broader, options, mode = ChordOptimizationMode.MinimalMovement)["G"])
    }

    @Test fun higherBarreRemainsAvailableWhenItAvoidsLargeJumpsOrHasNoAlternative() {
        val anchor = guitarShape("Em", "em-twelve", listOf(12, 14, 14, 12, 12, 12))
        val low = guitarShape("G", "g-three", listOf(3, 5, 5, 4, 3, 3))
        val high = guitarShape("G", "g-ten", listOf(-1, 10, 12, 12, 12, 10))
        val options = mapOf("Em" to listOf(anchor), "G" to listOf(low, high))
        val exercise = listOf("Em", "G", "Em")
        for (mode in listOf(ChordOptimizationMode.Automatic, ChordOptimizationMode.BarreChords)) {
            assertEquals(high, ChordShapeOptimizer.choose(exercise, options, mode = mode)["G"])
            assertEquals(high, ChordShapeOptimizer.choose(listOf("G"), mapOf("G" to listOf(high)), mode = mode)["G"])
        }
    }

    @Test fun playabilityScoreAlsoPrefersLowerBarresForSmartTranspose() {
        val low = guitarShape("G", "g-three", listOf(3, 5, 5, 4, 3, 3))
        val high = guitarShape("G", "g-ten", listOf(-1, 10, 12, 12, 12, 10))
        for (mode in listOf(ChordOptimizationMode.Automatic, ChordOptimizationMode.BarreChords)) {
            val lowScore = ChordShapeOptimizer.playabilityScore(listOf("G"), mapOf("G" to low), mode)!!
            val highScore = ChordShapeOptimizer.playabilityScore(listOf("G"), mapOf("G" to high), mode)!!
            assertTrue(lowScore < highScore)
        }
    }

    @Test fun minimizesPositionChangesAcrossRecurringChordNames() {
        val options = linkedMapOf(
            "F#m" to listOf(grip("F#m", 2)),
            "A" to listOf(grip("A", 9), grip("A", 2)),
            "Bm" to listOf(grip("Bm", 7), grip("Bm", 2)),
        )
        val result = ChordShapeOptimizer.choose(listOf("F#m", "A", "Bm", "A", "F#m"), options)
        assertEquals("A-2", result.getValue("A").varId)
        assertEquals("Bm-2", result.getValue("Bm").varId)
    }

    @Test fun preservesExplicitChoice() {
        val selected = grip("A", 9)
        val options = mapOf("F#m" to listOf(grip("F#m", 2)), "A" to listOf(grip("A", 2), selected))
        assertEquals(selected, ChordShapeOptimizer.choose(listOf("F#m", "A"), options, mapOf("A" to selected))["A"])
    }

    @Test fun missingShapesAndStaleChoiceDoNotBreakOptimization() {
        val available = grip("A", 2)
        assertEquals(mapOf("A" to available), ChordShapeOptimizer.choose(
            listOf("A", "N.C.", "A"), mapOf("A" to listOf(available), "N.C." to emptyList()),
            mapOf("A" to grip("A", 9)),
        ))
    }
    @Test fun explicitBarreAndOpenPreferencesOverrideAutomaticContext() {
        val anchor = guitarShape("F#m", "f-sharp-two", listOf(2, 4, 4, 2, 2, 2))
        val open = guitarShape("Am", "am-open", listOf(-1, 0, 2, 2, 1, 0))
        val barre = guitarShape("Am", "am-five", listOf(5, 7, 7, 5, 5, 5))
        val options = mapOf("F#m" to listOf(anchor), "Am" to listOf(open, barre))
        val exercise = listOf("F#m", "Am", "F#m")
        assertEquals(barre, ChordShapeOptimizer.choose(exercise, options, mode = ChordOptimizationMode.BarreChords)["Am"])
        assertEquals(open, ChordShapeOptimizer.choose(exercise, options, mode = ChordOptimizationMode.OpenChords)["Am"])
        assertEquals(open, ChordShapeOptimizer.choose(exercise, options, mapOf("Am" to open), ChordOptimizationMode.BarreChords)["Am"])
        assertEquals(barre, ChordShapeOptimizer.choose(exercise, options, mapOf("Am" to barre), ChordOptimizationMode.OpenChords)["Am"])
    }

    @Test fun minimalMovementCanChooseCompactShapeInsteadOfDistantBarre() {
        val anchor = guitarShape("Fm", "fm-one", listOf(1, 3, 3, 1, 1, 1))
        val full = guitarShape("G#", "g-sharp-four", listOf(4, 6, 6, 5, 4, 4))
        val compact = guitarShape("G#", "g-sharp-compact", listOf(4, 3, 1, 1, 1, -1))
        val options = mapOf("Fm" to listOf(anchor), "G#" to listOf(full, compact))
        val exercise = listOf("Fm", "G#", "Fm", "G#", "Fm")
        assertEquals(full, ChordShapeOptimizer.choose(exercise, options)["G#"])
        assertEquals(compact, ChordShapeOptimizer.choose(exercise, options, mode = ChordOptimizationMode.MinimalMovement)["G#"])
    }

    @Test fun forcedBarreFallsBackToDefaultWhenNoStandardBarreExists() {
        val open = guitarShape("C", "c-open", listOf(-1, 3, 2, 0, 1, 0))
        val odd = guitarShape("C", "c-other", listOf(-1, -1, 5, 5, 5, 3))
        assertEquals(open, ChordShapeOptimizer.choose(listOf("C"), mapOf("C" to listOf(open, odd)),
            mode = ChordOptimizationMode.BarreChords)["C"])
    }

    @Test fun funkPrefersFourClosedStringsButHonorsManualAndFallbackShapes() {
        val open = guitarShape("Em", "em-open", listOf(0, 2, 2, 0, 0, 0))
        val closed = guitarShape("Em", "em-four", listOf(-1, -1, 5, 4, 5, 3))
        val incomplete = guitarShape("Em", "em-incomplete", listOf(-1, -1, 2, 4, 5, 0))
        val options = mapOf("Em" to listOf(open, incomplete, closed))
        val mode = ChordOptimizationMode.Funk
        assertEquals(closed, ChordShapeOptimizer.choose(listOf("Em"), options, mode = mode)["Em"])
        assertEquals(open, ChordShapeOptimizer.choose(listOf("Em"), options, mapOf("Em" to open), mode)["Em"])
        assertEquals(open, ChordShapeOptimizer.choose(listOf("Em"), mapOf("Em" to listOf(open, incomplete)), mode = mode)["Em"])
    }

    @Test fun funkPrefersSameStringGroupAndNearbyVoicings() {
        val anchor = guitarShape("C", "c-high-strings", listOf(-1, -1, 5, 5, 5, 3))
        val otherGroup = guitarShape("Em", "em-middle-strings", listOf(-1, 7, 5, 4, 5, -1))
        val nearby = guitarShape("Em", "em-high-strings", listOf(-1, -1, 5, 4, 5, 3))
        val distant = guitarShape("Em", "em-distant", listOf(-1, -1, 14, 12, 12, 12))
        val exercise = listOf("C", "Em", "C")
        val options = mapOf("C" to listOf(anchor), "Em" to listOf(otherGroup, distant, nearby))
        val mode = ChordOptimizationMode.Funk
        assertTrue(listOf(anchor, otherGroup, nearby, distant).all(GuitarTriads::isCompleteFourString))
        assertEquals(nearby, ChordShapeOptimizer.choose(exercise, options, mode = mode)["Em"])
        val nearScore = ChordShapeOptimizer.playabilityScore(exercise, mapOf("C" to anchor, "Em" to nearby), mode)!!
        val middleScore = ChordShapeOptimizer.playabilityScore(exercise, mapOf("C" to anchor, "Em" to otherGroup), mode)!!
        assertTrue(nearScore < middleScore)
    }
    @Test fun lowerFretPreferenceFavorsLowerStandardBarreButRespectsContextAndManualChoice() {
        val low = guitarShape("Bbm", "bbm-one", listOf(-1, 1, 3, 3, 2, 1))
        val high = guitarShape("Bbm", "bbm-six", listOf(6, 8, 8, 6, 6, 6))
        val middleAnchor = guitarShape("Abm", "abm-four", listOf(4, 6, 6, 4, 4, 4))
        val middleOptions = mapOf("Abm" to listOf(middleAnchor), "Bbm" to listOf(low, high))
        val exercise = listOf("Abm", "Bbm", "Abm")
        assertEquals(high, ChordShapeOptimizer.choose(exercise, middleOptions)["Bbm"])
        assertEquals(low, ChordShapeOptimizer.choose(exercise, middleOptions, preferLowerFrets = true)["Bbm"])
        assertEquals(high, ChordShapeOptimizer.choose(exercise, middleOptions, mapOf("Bbm" to high),
            preferLowerFrets = true)["Bbm"])

        val highAnchor = guitarShape("Ebm", "ebm-six", listOf(-1, 6, 8, 8, 7, 6))
        val highOptions = mapOf("Ebm" to listOf(highAnchor), "Bbm" to listOf(low, high))
        assertEquals(high, ChordShapeOptimizer.choose(listOf("Ebm", "Bbm", "Ebm"), highOptions,
            preferLowerFrets = true)["Bbm"])
    }

    @Test fun combinedPreferencesFavorMovementOverLowerFrets() {
        val anchor = guitarShape("Abm", "abm-four", listOf(4, 6, 6, 4, 4, 4))
        val low = guitarShape("Bbm", "bbm-one", listOf(-1, 1, 3, 3, 2, 1))
        val near = guitarShape("Bbm", "bbm-six", listOf(6, 8, 8, 6, 6, 6))
        val options = mapOf("Abm" to listOf(anchor), "Bbm" to listOf(low, near))
        val sequence = listOf("Abm", "Bbm")
        for (mode in listOf(ChordOptimizationMode.Automatic, ChordOptimizationMode.BarreChords)) {
            assertEquals(low, ChordShapeOptimizer.choose(sequence, options, mode = mode,
                preferLowerFrets = true)["Bbm"])
            assertEquals(near, ChordShapeOptimizer.choose(sequence, options, mode = mode,
                minimizeMovement = true)["Bbm"])
            assertEquals(near, ChordShapeOptimizer.choose(sequence, options, mode = mode,
                preferLowerFrets = true, minimizeMovement = true)["Bbm"])
            assertEquals(low, ChordShapeOptimizer.choose(sequence, options, manual = mapOf("Bbm" to low),
                mode = mode, preferLowerFrets = true, minimizeMovement = true)["Bbm"])
        }
    }

    @Test fun combinedPreferencesStillFavorLowerFretsWhenMovementIsComparable() {
        val low = guitarShape("Bbm", "bbm-one", listOf(-1, 1, 3, 3, 2, 1))
        val high = guitarShape("Bbm", "bbm-six", listOf(6, 8, 8, 6, 6, 6))
        val left = guitarShape("Gm", "gm-three", listOf(3, 5, 5, 3, 3, 3))
        val right = guitarShape("Db", "db-four", listOf(-1, 4, 6, 6, 6, 4))
        val options = mapOf("Gm" to listOf(left), "Bbm" to listOf(high, low), "Db" to listOf(right))
        val sequence = listOf("Gm", "Bbm", "Db")
        // Both candidate positions require five total frets of travel.
        val mode = ChordOptimizationMode.MinimalMovement
        assertEquals(high, ChordShapeOptimizer.choose(sequence, options, mode = mode)["Bbm"])
        assertEquals(low, ChordShapeOptimizer.choose(sequence, options, mode = mode,
            preferLowerFrets = true)["Bbm"])
    }

    @Test fun combinedPlayabilityScoreUsesSecondaryLowerFretPenalty() {
        val high = guitarShape("Bbm", "bbm-six", listOf(6, 8, 8, 6, 6, 6))
        val low = guitarShape("Bbm", "bbm-one", listOf(-1, 1, 3, 3, 2, 1))
        val sequence = listOf("Bbm")
        val mode = ChordOptimizationMode.Automatic
        fun score(shape: ChordVariation, lower: Boolean, movement: Boolean) =
            ChordShapeOptimizer.playabilityScore(sequence, mapOf("Bbm" to shape), mode, lower, movement)!!
        val fullPenalty = score(high, true, false) - score(high, false, false)
        val secondaryPenalty = score(high, true, true) - score(high, false, true)
        assertTrue(fullPenalty > secondaryPenalty && secondaryPenalty > 0)
        assertEquals(score(low, false, true), score(low, true, true))
    }

    @Test fun combinedStandardAndCompactModesAllowBothShapeFamilies() {
        val open = guitarShape("Am", "am-open", listOf(-1, 0, 2, 2, 1, 0))
        val barre = guitarShape("Am", "am-five", listOf(5, 7, 7, 5, 5, 5))
        val triad = guitarShape("Am", "am-three", listOf(-1, -1, -1, 5, 5, 5))
        val four = guitarShape("Am", "am-four", listOf(-1, -1, 7, 5, 5, 5))
        val options = mapOf("Am" to listOf(open, barre, triad, four))
        val standard = ChordShapeOptimizer.choose(listOf("Am"), options, mode = ChordOptimizationMode.StandardChords)["Am"]
        assertTrue(standard == open || standard == barre)
        val compact = ChordShapeOptimizer.choose(listOf("Am"), options, mode = ChordOptimizationMode.CompactChords)["Am"]
        assertTrue(compact == triad || compact == four)
        assertEquals(barre, ChordShapeOptimizer.choose(listOf("Am"), options,
            manual = mapOf("Am" to barre), mode = ChordOptimizationMode.CompactChords,
            preferLowerFrets = true, minimizeMovement = true)["Am"])
    }
    @Test fun automaticCanSwitchFromDefaultBarreToNearbyFamiliarOpenShape() {
        val bb = guitarShape("Bb", "bb-one", listOf(-1, 1, 3, 3, 3, 1))
        val barre = guitarShape("G", "g-three", listOf(3, 5, 5, 4, 3, 3))
        val open = guitarShape("G", "g-open", listOf(3, 2, 0, 0, 0, 3))
        val options = mapOf("Bb" to listOf(bb), "G" to listOf(barre, open))
        val exercise = listOf("Bb", "G")
        assertEquals(open, ChordShapeOptimizer.choose(exercise, options)["G"])
        assertEquals(barre, ChordShapeOptimizer.choose(exercise, options, mode = ChordOptimizationMode.BarreChords)["G"])
        assertEquals(barre, ChordShapeOptimizer.choose(exercise, options, manual = mapOf("G" to barre))["G"])
    }

    @Test fun automaticAdaptsToChordContextWithAndWithoutCapo() {
        // Independent transition exercise; transposed up three semitones for removing a capo at 3.
        val ab = guitarShape("G#", "ab-four", listOf(4, 6, 6, 5, 4, 4))
        val cm = guitarShape("Cm", "cm-three", listOf(-1, 3, 5, 5, 4, 3))
        val dm = guitarShape("Dm", "dm-open", listOf(-1, -1, 0, 2, 3, 1))
        val dmFive = guitarShape("Dm", "dm-five", listOf(-1, 5, 7, 7, 6, 5))
        val capoOptions = mapOf("G#" to listOf(ab), "Dm" to listOf(dm, dmFive), "Cm" to listOf(cm))
        val capoSequence = listOf("G#", "Dm", "Cm", "Dm", "G#")
        assertEquals(dmFive, ChordShapeOptimizer.choose(capoSequence, capoOptions)["Dm"])
        assertEquals(dm, ChordShapeOptimizer.choose(capoSequence, capoOptions, manual = mapOf("Dm" to dm))["Dm"])

        val b = guitarShape("B", "b-two", listOf(-1, 2, 4, 4, 4, 2))
        val fm = guitarShape("Fm", "fm-one", listOf(1, 3, 3, 1, 1, 1))
        val ebm = guitarShape("Ebm", "ebm-one", listOf(-1, -1, 1, 3, 4, 2))
        val ebmSix = guitarShape("Ebm", "ebm-six", listOf(-1, 6, 8, 8, 7, 6))
        val noCapoOptions = mapOf("B" to listOf(b), "Ebm" to listOf(ebm, ebmSix), "Fm" to listOf(fm))
        val noCapoSequence = listOf("B", "Ebm", "Fm", "Ebm", "B")
        assertEquals(ebmSix, ChordShapeOptimizer.choose(noCapoSequence, noCapoOptions)["Ebm"])
        assertEquals(ebm, ChordShapeOptimizer.choose(noCapoSequence, noCapoOptions, manual = mapOf("Ebm" to ebm))["Ebm"])
    }

    /** Independent chord-transition exercise, not a transcription of any song. */
    private fun midNeckOptions() = linkedMapOf(
        "Ab" to listOf(guitarShape("Ab", "ab-four", listOf(4, 6, 6, 5, 4, 4))),
        "Cm" to listOf(guitarShape("Cm", "cm-three", listOf(-1, 3, 5, 5, 4, 3))),
        "Gm" to listOf(guitarShape("Gm", "gm-three", listOf(3, 5, 5, 3, 3, 3))),
        "Fm" to listOf(guitarShape("Fm", "fm-one", listOf(1, 3, 3, 1, 1, 1))),
        "Bb" to listOf(guitarShape("Bb", "bb-one", listOf(-1, 1, 3, 3, 3, 1))),
        "Dm" to listOf(
            guitarShape("Dm", "dm-open", listOf(-1, -1, 0, 2, 3, 1)),
            guitarShape("Dm", "dm-five", listOf(-1, 5, 7, 7, 6, 5)),
            guitarShape("Dm", "dm-ten", listOf(10, 12, 12, 10, 10, 10)),
        ),
        "Em" to listOf(
            guitarShape("Em", "em-open", listOf(0, 2, 2, 0, 0, 0)),
            guitarShape("Em", "em-seven", listOf(-1, 7, 9, 9, 8, 7)),
            guitarShape("Em", "em-twelve", listOf(12, 14, 14, 12, 12, 12)),
        ),
        "Am" to listOf(
            guitarShape("Am", "am-open", listOf(-1, 0, 2, 2, 1, 0)),
            guitarShape("Am", "am-five", listOf(5, 7, 7, 5, 5, 5)),
        ),
        "G" to listOf(
            guitarShape("G", "g-open", listOf(3, 2, 0, 0, 0, 3)),
            guitarShape("G", "g-three", listOf(3, 5, 5, 4, 3, 3)),
            guitarShape("G", "g-ten", listOf(-1, 10, 12, 12, 12, 10)),
        ),
    )

    private fun midNeckExercise() =
        listOf("Ab", "Dm", "Cm", "Em", "Gm", "Am", "Ab", "G", "Cm", "Fm", "Bb", "Cm", "Ab", "Gm", "Cm")

    @Test fun automaticRecognizesMidNeckBarreStyleWithCapoRelativeGrips() {
        val options = midNeckOptions()
        val sequence = midNeckExercise()
        for (mode in listOf(ChordOptimizationMode.Automatic, ChordOptimizationMode.BarreChords)) {
            val chosen = ChordShapeOptimizer.choose(sequence, options, mode = mode)
            for (name in listOf("Dm", "Em", "Am", "G")) {
                assertEquals(options.getValue(name)[1], chosen[name], name)
            }
        }
        val open = ChordShapeOptimizer.choose(sequence, options, mode = ChordOptimizationMode.OpenChords)
        for (name in listOf("Dm", "Em", "Am", "G")) {
            assertEquals(options.getValue(name).first(), open[name], name)
        }
    }

    @Test fun automaticStillUsesOpenGripInTheLowPositionPartOfAMixedExercise() {
        val options = midNeckOptions()
        // The same chord set, but Em is surrounded by first-position grips.
        val sequence = listOf("Ab", "Dm", "Cm", "Am", "Gm", "G", "Ab", "Cm", "Gm", "Fm", "Em", "Bb", "Cm", "Ab", "Gm", "Cm")
        val automatic = ChordShapeOptimizer.choose(sequence, options)
        val barre = ChordShapeOptimizer.choose(sequence, options, mode = ChordOptimizationMode.BarreChords)
        val open = ChordShapeOptimizer.choose(sequence, options, mode = ChordOptimizationMode.OpenChords)
        assertEquals(options.getValue("Em").first(), automatic["Em"])
        assertEquals(options.getValue("Em")[1], barre["Em"])
        assertEquals(options.getValue("Am")[1], automatic["Am"])
        assertEquals(options.getValue("Am").first(), open["Am"])
        assertEquals(options.getValue("Am").first(), ChordShapeOptimizer.choose(sequence, options,
            manual = mapOf("Am" to options.getValue("Am").first()))["Am"])
    }

    @Test fun automaticKeepsAnOpenChordExerciseOpen() {
        val options = linkedMapOf(
            "C" to listOf(guitarShape("C", "c-open", listOf(-1, 3, 2, 0, 1, 0)),
                guitarShape("C", "c-three", listOf(-1, 3, 5, 5, 5, 3))),
            "G" to midNeckOptions().getValue("G"),
            "Am" to midNeckOptions().getValue("Am"),
            "D" to listOf(guitarShape("D", "d-open", listOf(-1, -1, 0, 2, 3, 2)),
                guitarShape("D", "d-five", listOf(-1, 5, 7, 7, 7, 5))),
        )
        val sequence = listOf("D", "C", "Am", "G", "C", "D", "G")
        val automatic = ChordShapeOptimizer.choose(sequence, options)
        assertEquals(options.mapValues { it.value.first() }, automatic)
        assertEquals(automatic, ChordShapeOptimizer.choose(sequence, options, mode = ChordOptimizationMode.OpenChords))
        assertTrue(automatic != ChordShapeOptimizer.choose(sequence, options, mode = ChordOptimizationMode.BarreChords))
    }

    @Test fun sameExerciseWithoutCapoKeepsStandardBarresAndHonorsLowerFrets() {
        // Removing capo 3 transposes the exercise up three semitones.
        val transpose = mapOf("Ab" to "B", "Cm" to "Ebm", "Gm" to "Bbm", "Fm" to "Abm", "Bb" to "Db",
            "Dm" to "Fm", "Em" to "Gm", "Am" to "Cm", "G" to "Bb")
        val sequence = midNeckExercise().map { transpose.getValue(it) }
        val options = linkedMapOf(
            "B" to listOf(guitarShape("B", "b-two", listOf(-1, 2, 4, 4, 4, 2)),
                guitarShape("B", "b-seven", listOf(7, 9, 9, 8, 7, 7))),
            "Ebm" to listOf(guitarShape("Ebm", "ebm-one", listOf(-1, -1, 1, 3, 4, 2)),
                guitarShape("Ebm", "ebm-six", listOf(-1, 6, 8, 8, 7, 6))),
            "Bbm" to listOf(guitarShape("Bbm", "bbm-one", listOf(-1, 1, 3, 3, 2, 1)),
                guitarShape("Bbm", "bbm-six", listOf(6, 8, 8, 6, 6, 6))),
            "Abm" to listOf(guitarShape("Abm", "abm-four", listOf(4, 6, 6, 4, 4, 4))),
            "Db" to listOf(guitarShape("Db", "db-four", listOf(-1, 4, 6, 6, 6, 4))),
            "Fm" to listOf(guitarShape("Fm", "fm-one", listOf(1, 3, 3, 1, 1, 1)),
                guitarShape("Fm", "fm-eight", listOf(-1, 8, 10, 10, 9, 8))),
            "Gm" to listOf(guitarShape("Gm", "gm-three", listOf(3, 5, 5, 3, 3, 3)),
                guitarShape("Gm", "gm-ten", listOf(-1, 10, 12, 12, 11, 10))),
            "Cm" to listOf(guitarShape("Cm", "cm-three", listOf(-1, 3, 5, 5, 4, 3)),
                guitarShape("Cm", "cm-eight", listOf(8, 10, 10, 8, 8, 8))),
            "Bb" to listOf(guitarShape("Bb", "bb-one", listOf(-1, 1, 3, 3, 3, 1)),
                guitarShape("Bb", "bb-six", listOf(6, 8, 8, 7, 6, 6))),
        )
        for (lower in listOf(false, true)) {
            val automatic = ChordShapeOptimizer.choose(sequence, options, preferLowerFrets = lower)
            val barre = ChordShapeOptimizer.choose(sequence, options, mode = ChordOptimizationMode.BarreChords, preferLowerFrets = lower)
            assertEquals(barre, automatic)
            assertEquals(options.getValue("Ebm")[1], automatic["Ebm"])
            if (lower) {
                assertEquals(options.getValue("B").first(), automatic["B"])
                assertEquals(options.getValue("Bbm").first(), automatic["Bbm"])
                assertEquals(options.getValue("Fm").first(), automatic["Fm"])
            }
        }
    }

    @Test fun pianoCompactKeepsEveryNoteAndSlashBass() {
        val chord = "Cmaj9/E"
        val shapes = PianoVoicingOptimizer.variations(chord, ChordOptimizationMode.PianoCompact, false)
        assertTrue(shapes.isNotEmpty())
        assertTrue(shapes.all { shape ->
            shape.bassKey == 4 && shape.keys.first() >= 12 &&
                shape.keys.last() - shape.keys.first() <= 11 &&
                shape.keys.map { it.mod(12) }.toSet() == setOf(0, 4, 7, 11, 2)
        })
        assertEquals(shapes.size, shapes.distinctBy(PianoVoicingOptimizer::id).size)
    }

    @Test fun pianoStylesKeepRootOrReduceOnlyInTriadMode() {
        val root = PianoVoicingOptimizer.variations("Dm7", ChordOptimizationMode.PianoRoot, true)
        assertTrue(root.all { it.inversion == 0 && it.keys.first().mod(12) == 2 && it.bassKey == 2 })
        assertTrue(root.all { it.keys.map { key -> key.mod(12) }.toSet() == setOf(2, 5, 9, 0) })
        val triads = PianoVoicingOptimizer.variations("Dm7", ChordOptimizationMode.Triads, false)
        assertTrue(triads.isNotEmpty() && triads.all { it.keys.map { key -> key.mod(12) }.toSet() == setOf(2, 5, 9) })
        val fifth = PianoVoicingOptimizer.variations("C5", ChordOptimizationMode.Triads, false)
        assertTrue(fifth.all { it.keys.map { key -> key.mod(12) }.toSet() == setOf(0, 7) })
    }

    @Test fun pianoOptimizationUsesNearbyInversionsAndManualChoiceWins() {
        val mode = ChordOptimizationMode.Automatic
        val names = listOf("C", "F")
        val sequence = listOf("C", "F", "C", "F")
        val options = names.associateWith { PianoVoicingOptimizer.variations(it, mode, false) }
        val anchor = options.getValue("C").first()
        val chosen = PianoVoicingOptimizer.choose(sequence, options,
            mapOf("C" to PianoVoicingOptimizer.id(anchor)), minimizeMovement = true)
        assertEquals(anchor, chosen["C"])
        // F's second inversion keeps the C and lies close to the fixed C chord.
        val f = chosen.getValue("F")
        assertTrue(f.keys.contains(0))
        assertTrue(f.keys.last() <= 12)
        val saved = PianoVoicingOptimizer.id(f)
        val afterModeChange = PianoVoicingOptimizer.options("F", ChordOptimizationMode.PianoRoot, true, saved)
        assertTrue(afterModeChange.any { PianoVoicingOptimizer.id(it) == saved })
        assertEquals(f, PianoVoicingOptimizer.choose(listOf("F"), mapOf("F" to afterModeChange),
            mapOf("F" to saved))["F"])
    }

}
