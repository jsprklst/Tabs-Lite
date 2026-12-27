package com.gbros.tabslite.data.chord

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GuitarTriadsTest {
    private val standard = ChordTuning.standard(Instrument.Guitar)!!

    @Test fun generatesExactMajorMinorDiminishedAndAugmentedTriads() {
        for (chord in listOf("C", "F#m", "Bdim", "Gaug", "Dsus4")) {
            val shapes = GuitarTriads.variations(chord, standard)
            assertTrue(shapes.isNotEmpty(), chord)
            assertTrue(shapes.all(GuitarTriads::isCompleteTriad), chord)
            assertTrue(shapes.all { shape ->
                val frets = shape.stringPositions(6).mapNotNull { it.fret }
                frets.size == 3 && frets.all { it in 1..15 } && frets.max() - frets.min() <= 3
            }, chord)
            assertEquals(shapes.size, shapes.map { it.varId }.distinct().size)
            assertEquals(shapes.map { it.varId }, GuitarTriads.variations(chord, standard).map { it.varId })
        }
    }

    @Test fun respectsExplicitInversionAndRejectsMoreThanThreePitchClasses() {
        val shapes = GuitarTriads.variations("C/E", standard)
        assertTrue(shapes.isNotEmpty())
        assertTrue(shapes.all(GuitarTriads::isCompleteTriad))
        assertTrue(GuitarTriads.variations("C7", standard).isEmpty())
        assertTrue(GuitarTriads.variations("Cmaj7", standard).isEmpty())
        assertTrue(GuitarTriads.variations("C/D", standard).isEmpty())
        assertTrue(GuitarTriads.variations("C5", standard).isEmpty())
    }

    @Test fun worksInAlternateGuitarTuningAndKeepsGeneratedManualShapeResolvable() {
        val dropD = ChordTuning.find(Instrument.Guitar, "D A D G B E")!!
        val triads = GuitarTriads.variations("Dm", dropD)
        assertTrue(triads.isNotEmpty())
        assertTrue(triads.all(GuitarTriads::isCompleteTriad))
        val selected = triads.last()
        assertTrue(GuitarTriads.isGenerated(selected.varId))
        assertEquals(listOf(selected), GuitarTriads.withVariations("Dm", dropD, emptyList(),
            ChordOptimizationMode.Automatic, selected.varId))
        assertFalse(GuitarTriads.withVariations("Dm", dropD, emptyList(), ChordOptimizationMode.Automatic, null).isNotEmpty())
    }

    @Test fun triadModePrefersThreeStringShapesButManualFullGripWins() {
        val standardShape = ChordVariation(
            varId = "open-c", chordId = "C",
            noteChordMarkers = arrayListOf(ChordMarker.Note(3, 5), ChordMarker.Note(2, 4), ChordMarker.Note(1, 2)),
            openChordMarkers = arrayListOf(ChordMarker.Open(3), ChordMarker.Open(1)),
            mutedChordMarkers = arrayListOf(ChordMarker.Muted(6)),
            barChordMarkers = arrayListOf(), instrument = Instrument.Guitar, tuning = standard.notes,
        )
        val options = mapOf("C" to GuitarTriads.withVariations("C", standard, listOf(standardShape), ChordOptimizationMode.Triads, null))
        assertTrue(GuitarTriads.isCompleteTriad(ChordShapeOptimizer.choose(listOf("C"), options, mode = ChordOptimizationMode.Triads).getValue("C")))
        assertEquals(standardShape, ChordShapeOptimizer.choose(listOf("C"), options, mapOf("C" to standardShape), ChordOptimizationMode.Triads)["C"])
        assertEquals(standardShape, ChordShapeOptimizer.choose(listOf("C"), mapOf("C" to listOf(standardShape)), mode = ChordOptimizationMode.Triads)["C"])
    }

    @Test fun generatesClosedFourStringVoicingsAndPreservesAllChordTones() {
        for (chord in listOf("C", "Em", "F#m", "C7", "Cmaj7", "Am7", "C/E")) {
            val shapes = GuitarTriads.fourStringVariations(chord, standard)
            assertTrue(shapes.isNotEmpty(), chord)
            assertTrue(shapes.all(GuitarTriads::isCompleteFourString), chord)
            assertTrue(shapes.all { shape ->
                val frets = shape.stringPositions(6).mapNotNull { it.fret }
                frets.size == 4 && frets.all { it in 1..15 } && frets.max() - frets.min() <= 3
            }, chord)
            assertEquals(shapes.size, shapes.map { it.varId }.distinct().size)
            assertEquals(shapes.map { it.varId }, GuitarTriads.fourStringVariations(chord, standard).map { it.varId })
        }
        // Extended harmonies must not silently lose a tone to fit four strings.
        assertTrue(GuitarTriads.fourStringVariations("Cmaj9", standard).isEmpty())
    }

    @Test fun funkGeneratedManualShapesRemainResolvableAcrossModesAndTunings() {
        val dropD = ChordTuning.find(Instrument.Guitar, "D A D G B E")!!
        val four = GuitarTriads.fourStringVariations("Dm", dropD).last()
        val triad = GuitarTriads.variations("Dm", dropD).last()
        assertTrue(GuitarTriads.isCompleteFourString(four))
        assertTrue(GuitarTriads.isGenerated(four.varId))
        assertEquals(listOf(four), GuitarTriads.withVariations("Dm", dropD, emptyList(),
            ChordOptimizationMode.Automatic, four.varId))
        assertTrue(four in GuitarTriads.withVariations("Dm", dropD, emptyList(), ChordOptimizationMode.Triads, four.varId))
        assertTrue(triad in GuitarTriads.withVariations("Dm", dropD, emptyList(), ChordOptimizationMode.Funk, triad.varId))
        assertTrue(GuitarTriads.withVariations("Dm", dropD, emptyList(), ChordOptimizationMode.Automatic, null).isEmpty())
    }
}
