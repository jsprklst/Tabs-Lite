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
    private fun grip(shape: ChordVariation): String {
        val positions = shape.stringPositions(6).associate { it.string to it.fret }
        return (6 downTo 1).joinToString("") { positions[it]?.toString() ?: "x" }
    }

    @Test fun powerModeIncludesTwoAndThreeStringRootFifthGrips() {
        for ((chord, expected) in mapOf("Dm" to "x577xx", "C" to "x355xx", "Bb" to "x133xx")) {
            val shapes = GuitarTriads.powerVariations(chord, standard)
            assertTrue(shapes.any { grip(it) == expected }, chord)
            assertTrue(shapes.all(GuitarTriads::isPowerChord), chord)
            assertEquals(setOf(2, 3), shapes.map { shape -> shape.stringPositions(6).count { it.fret != null } }.toSet())
            assertEquals(shapes.size, shapes.map { it.varId }.distinct().size)
            assertEquals(shapes.map { it.varId }, GuitarTriads.powerVariations(chord, standard).map { it.varId })
        }
        assertTrue(GuitarTriads.powerVariations("E5", standard).any { grip(it) == "022xxx" })
        val dropD = ChordTuning.find(Instrument.Guitar, "D A D G B E")!!
        val shapes = GuitarTriads.powerVariations("Dm", dropD)
        assertTrue(shapes.any { grip(it) == "000xxx" })
        assertTrue(shapes.all(GuitarTriads::isPowerChord))
        for (chord in listOf("Bdim", "Gaug", "C/E")) {
            assertTrue(GuitarTriads.powerVariations(chord, standard).isEmpty(), chord)
        }
    }

    @Test fun powerModePrefersPowerGripsButRespectsManualSelectionAcrossModes() {
        val original = ChordVariation(
            varId = "open-c", chordId = "C",
            noteChordMarkers = arrayListOf(ChordMarker.Note(3, 5), ChordMarker.Note(2, 4), ChordMarker.Note(1, 2)),
            openChordMarkers = arrayListOf(ChordMarker.Open(3), ChordMarker.Open(1)),
            mutedChordMarkers = arrayListOf(ChordMarker.Muted(6)),
            barChordMarkers = arrayListOf(), instrument = Instrument.Guitar, tuning = standard.notes,
        )
        val options = GuitarTriads.withVariations("C", standard, listOf(original), ChordOptimizationMode.PowerChords, null)
        assertTrue(GuitarTriads.isPowerChord(ChordShapeOptimizer.choose(listOf("C"), mapOf("C" to options), mode = ChordOptimizationMode.PowerChords).getValue("C")))
        assertEquals(original, ChordShapeOptimizer.choose(listOf("C"), mapOf("C" to options), mapOf("C" to original), ChordOptimizationMode.PowerChords)["C"])
        val power = options.first { GuitarTriads.isPowerChord(it) }
        assertTrue(GuitarTriads.isGenerated(power.varId))
        assertEquals(listOf(original, power), GuitarTriads.withVariations("C", standard, listOf(original), ChordOptimizationMode.Automatic, power.varId))
    }

}
