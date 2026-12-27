package com.gbros.tabslite.data.chord

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SmartTransposeTest {
    private val tuning = ChordTuning.standard(Instrument.Guitar)!!
    private fun shape(chord: String, frets: List<Int>) = ChordVariation(
        varId = chord, chordId = chord,
        noteChordMarkers = ArrayList(frets.mapIndexedNotNull { i, fret -> if (fret > 0) ChordMarker.Note(fret, 6 - i) else null }),
        openChordMarkers = ArrayList(frets.mapIndexedNotNull { i, fret -> if (fret == 0) ChordMarker.Open(6 - i) else null }),
        mutedChordMarkers = ArrayList(frets.mapIndexedNotNull { i, fret -> if (fret < 0) ChordMarker.Muted(6 - i) else null }),
        barChordMarkers = arrayListOf(), instrument = Instrument.Guitar, tuning = tuning.notes,
    )

    @Test fun recommendsEasierKeyAndNeverRewardsMissingShapes() {
        val sequences = linkedMapOf(0 to listOf("F#", "Bm"), 1 to listOf("G", "Cm"), 2 to listOf("G#", "C#m"))
        val cached = mapOf(
            "F#" to listOf(shape("F#", listOf(2, 4, 4, 3, 2, 2))),
            "Bm" to listOf(shape("Bm", listOf(-1, 2, 4, 4, 3, 2))),
            "G" to listOf(shape("G", listOf(3, 2, 0, 0, 0, 3))),
            "Cm" to listOf(shape("Cm", listOf(-1, 3, 5, 5, 4, 3))),
            "G#" to listOf(shape("G#", listOf(4, 6, 6, 5, 4, 4))),
        )
        val ranked = SmartTranspose.rank(sequences, cached, tuning, ChordOptimizationMode.OpenChords, emptyMap(), 0)
        assertEquals(listOf(1, 0), ranked.map { it.steps })
        assertTrue(ranked.first().score < ranked.last().score)
    }

    @Test fun triadsCanRankKeysWithoutServerShapes() {
        val sequences = (-5..6).associateWith { steps ->
            listOf("C", "Dm", "F").map { Chord.transposeChord(it, steps, false) }
        }
        val ranked = SmartTranspose.rank(sequences, emptyMap(), tuning, ChordOptimizationMode.Triads, emptyMap(), 0)
        assertEquals(12, ranked.size)
        assertEquals((-5..6).toSet(), ranked.map { it.steps }.toSet())
    }

    @Test fun normalizesOffsetsAndReturnsNoIncompleteKeys() {
        assertEquals(-1, SmartTranspose.canonicalSteps(11))
        assertEquals(6, SmartTranspose.canonicalSteps(-6))
        assertEquals(emptyList(), SmartTranspose.rank(mapOf(0 to listOf("C7")), emptyMap(), tuning,
            ChordOptimizationMode.Triads, emptyMap(), 0))
    }

    @Test fun funkCanRankAllKeysUsingLocalFourStringVoicings() {
        val sequences = (-5..6).associateWith { steps ->
            listOf("Cmaj7", "Dm7", "G7").map { Chord.transposeChord(it, steps, false) }
        }
        val ranked = SmartTranspose.rank(sequences, emptyMap(), tuning, ChordOptimizationMode.Funk, emptyMap(), 0)
        assertEquals(12, ranked.size)
        assertEquals((-5..6).toSet(), ranked.map { it.steps }.toSet())
    }

    @Test fun funkDoesNotRecommendAnIncompleteExtendedChordWithoutDatabaseShapes() {
        val ranked = SmartTranspose.rank(mapOf(0 to listOf("Cmaj9")), emptyMap(), tuning,
            ChordOptimizationMode.Funk, emptyMap(), 0)
        assertTrue(ranked.isEmpty())
    }
}
