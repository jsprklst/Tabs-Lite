package com.gbros.tabslite.data.chord

import kotlin.test.Test
import kotlin.test.assertEquals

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

    @Test fun barreOrientedSongMovesOpenChordsToFamiliarBarres() {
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
        assertEquals(barreEm, result["Em"])
        assertEquals(barreG, result["G"])

        // If a suitable barre is missing, keep the open default rather than an odd grip.
        val withoutBarre = options + ("Em" to listOf(openEm))
        assertEquals(openEm, ChordShapeOptimizer.choose(exercise, withoutBarre)["Em"])
        // A manual open grip always wins, even within a barre-oriented song.
        assertEquals(openEm, ChordShapeOptimizer.choose(exercise, options, mapOf("Em" to openEm))["Em"])
    }

    @Test fun oneBarreInAnOpenChordSongDoesNotForceEveryChordToBarre() {
        val fSharp = guitarShape("F#m", "f-sharp-two", listOf(2, 4, 4, 2, 2, 2))
        val openEm = guitarShape("Em", "em-open", listOf(0, 2, 2, 0, 0, 0))
        val barreEm = guitarShape("Em", "em-seven", listOf(-1, 7, 9, 9, 8, 7))
        val options = mapOf("F#m" to listOf(fSharp), "Em" to listOf(openEm, barreEm))
        assertEquals(openEm, ChordShapeOptimizer.choose(listOf("F#m", "Em", "F#m"), options)["Em"])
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
}
