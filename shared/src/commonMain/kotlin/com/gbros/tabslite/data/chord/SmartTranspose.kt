package com.gbros.tabslite.data.chord

import kotlin.math.abs

/** One evaluated transposition, relative to the written tab. */
data class SmartTransposeOption(val steps: Int, val score: Double)

/** Compare only complete keys: missing shapes must never falsely improve a score. */
object SmartTranspose {
    fun canonicalSteps(steps: Int): Int = (steps + 5).mod(12) - 5

    fun rank(
        sequences: Map<Int, List<String>>,
        cached: Map<String, List<ChordVariation>>,
        tuning: ChordTuning,
        mode: ChordOptimizationMode,
        manualIds: Map<String, String>,
        currentSteps: Int,
    ): List<SmartTransposeOption> {
        val names = sequences.values.flatten().distinct()
        val variants = names.associateWith { chord ->
            val id = manualIds[ChordLookup.lookupName(chord)]
            GuitarTriads.withVariations(chord, tuning, cached[chord].orEmpty(), mode, id)
        }
        return sequences.mapNotNull { (steps, sequence) ->
            val chords = sequence.filterNot(ChordLookup::isNoChord)
            if (chords.isEmpty()) return@mapNotNull null
            val options = chords.distinct().associateWith { variants[it].orEmpty() }
            if (options.values.any { it.isEmpty() }) return@mapNotNull null
            val manual = options.mapNotNull { (chord, shapes) ->
                val id = manualIds[ChordLookup.lookupName(chord)]
                shapes.firstOrNull { it.varId == id }?.let { chord to it }
            }.toMap()
            val chosen = ChordShapeOptimizer.choose(chords, options, manual, mode)
            val score = ChordShapeOptimizer.playabilityScore(chords, chosen, mode) ?: return@mapNotNull null
            SmartTransposeOption(steps, score)
        }.sortedWith(compareBy<SmartTransposeOption> { it.score }
            .thenBy { abs(canonicalSteps(it.steps - currentSteps)) }
            .thenBy { abs(it.steps) }.thenBy { it.steps })
    }
}
