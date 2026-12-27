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
}
