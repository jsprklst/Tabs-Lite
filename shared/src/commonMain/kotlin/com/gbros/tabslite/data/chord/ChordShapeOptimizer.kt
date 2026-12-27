package com.gbros.tabslite.data.chord

import kotlin.math.abs

/**
 * Selects one consistent cached grip per chord name for the entire song.
 * A multi-start coordinate search minimizes a weighted sum of grip difficulty and
 * transitions (including repeated transitions). Explicit user choices are hard constraints.
 * The search is deterministic, but does not claim a globally optimal solution.
 */
object ChordShapeOptimizer {
    private enum class BarreFamily { E, A }

    // Familiar movable guitar shapes. Relative frets are listed from the low E to high E;
    // a null means that string is muted. Match the sounding pattern, even when the database
    // represents the barre as separate note markers instead of a single bar marker.
    private val eBarrePatterns: Set<List<Int?>> = setOf(
        listOf(0, 2, 2, 1, 0, 0), // E major
        listOf(0, 2, 2, 0, 0, 0), // E minor
        listOf(0, 2, 0, 1, 0, 0), // E7
        listOf(0, 2, 0, 0, 0, 0), // Em7
    )
    private val aBarrePatterns: Set<List<Int?>> = setOf(
        listOf(null, 0, 2, 2, 2, 0), // A major
        listOf(null, 0, 2, 2, 1, 0), // A minor
        listOf(null, 0, 2, 0, 2, 0), // A7
        listOf(null, 0, 2, 0, 1, 0), // Am7
    )

    private fun barreFamily(frets: Map<Int, Int?>, position: Int): BarreFamily? {
        val relative = (6 downTo 1).map { string -> frets[string]?.minus(position) }
        return when (relative) {
            in eBarrePatterns -> BarreFamily.E
            in aBarrePatterns -> BarreFamily.A
            else -> null
        }
    }

    private data class Grip(val variation: ChordVariation, val default: ChordVariation) {
        private val notes = variation.noteChordMarkers.map { it.fret } + variation.barChordMarkers.map { it.fret }
        val position = notes.minOrNull() ?: 1
        val span = (notes.maxOrNull() ?: position) - position
        val bars = variation.barChordMarkers.size
        private val positions = variation.stringPositions(6)
        val fingers = positions.filter { (it.fret ?: 0) > 0 }
            .filter { it.finger != Finger.UNKNOWN }.groupBy { it.finger }

        // Keep the familiar default voicing unless a different grip noticeably improves playability.
        // Penalize losing sounding strings (especially the default's open strings), rather than open strings themselves.
        private val defaultPositions = default.stringPositions(6).filter { it.fret != null }
        private val fretsByString = positions.associate { it.string to it.fret }
        private val standardTuning = variation.tuning == "E A D G B E"
        val family = if (standardTuning) barreFamily(fretsByString, position) else null
        // Standard A-family barres deliberately leave the lowest string out. Other missing
        // notes (including the high E) still carry their normal penalty.
        private val lostSoundingCost = defaultPositions.filter { fretsByString[it.string] == null }
            .sumOf { if (family == BarreFamily.A && it.string == 6) 0.45 else 1.4 }
        private val lostOpenStrings = defaultPositions.count { it.fret == 0 && fretsByString[it.string] != 0 }
        // Fretting a previously open string is normal when translating a familiar barre shape.
        private val shapePreference = when {
            variation.varId == default.varId -> 0.0
            family != null -> 0.8
            standardTuning -> 2.4
            else -> 1.0
        }
        private val defaultDeviation = shapePreference + lostSoundingCost +
            (if (family == null) lostOpenStrings * 0.4 else 0.0)

        // Higher and wider grips generally take more effort; bars are not penalized heavily on electric guitar.
        val difficulty = span * 0.6 + (span - 3).coerceAtLeast(0) * 3.0 +
            position * 0.10 + bars * 0.15 + defaultDeviation
    }

    private fun transition(a: Grip, b: Grip): Double {
        val shift = abs(a.position - b.position) * 2.5
        // Reward fingers that stay on exactly the same string and fret.
        val anchors = a.fingers.entries.sumOf { (finger, positions) ->
            val same = b.fingers[finger].orEmpty()
            positions.count { p -> same.any { q -> q.string == p.string && q.fret == p.fret } }
        }
        // A familiar E- or A-family grip can be moved or adjusted with little finger rearrangement.
        val familiarTransition = if (a.family != null && a.family == b.family) 0.5 else 0.0
        return shift - anchors.coerceAtMost(3) * 0.2 - familiarTransition
    }

    fun choose(
        sequence: List<String>,
        options: Map<String, List<ChordVariation>>,
        manual: Map<String, ChordVariation> = emptyMap(),
    ): Map<String, ChordVariation> {
        val choices = options.mapValues { (chord, variants) ->
            val default = variants.firstOrNull() ?: return@mapValues emptyList()
            val pinned = manual[chord]?.let { saved -> variants.firstOrNull { it.varId == saved.varId } }
            if (pinned != null) {
                listOf(Grip(pinned, default))
            } else {
                val grips = variants.map { Grip(it, default) }
                // A familiar default barre is already easy to play. Move it only to another
                // familiar full barre, not to an awkward compact voicing just to save a fret shift.
                if (grips.first().family != null) grips.filter { it.family != null } else grips
            }
        }.filterValues { it.isNotEmpty() }
        if (choices.isEmpty()) return emptyMap()

        val counts = sequence.groupingBy { it }.eachCount()
        val edges = sequence.zipWithNext().filter { (a, b) -> a != b && a in choices && b in choices }
            .map { (a, b) -> if (a < b) a to b else b to a }
            .groupingBy { it }.eachCount()
        val neighbors = choices.keys.associateWith { chord ->
            edges.mapNotNull { (edge, count) ->
                when (chord) {
                    edge.first -> edge.second to count
                    edge.second -> edge.first to count
                    else -> null
                }
            }
        }
        fun localCost(chord: String, grip: Grip, current: Map<String, Grip>): Double =
            grip.difficulty * (counts[chord] ?: 1) +
                neighbors.getValue(chord).sumOf { (other, count) -> transition(grip, current.getValue(other)) * count }

        fun total(current: Map<String, Grip>): Double =
            current.entries.sumOf { (chord, grip) -> grip.difficulty * (counts[chord] ?: 1) } +
                edges.entries.sumOf { (edge, count) ->
                    transition(current.getValue(edge.first), current.getValue(edge.second)) * count
                }

        // Start around several positions, then improve each choice in turn; ties preserve database order.
        var best = choices.mapValues { it.value.first() }
        var bestCost = total(best)
        for (anchor in 1..12) {
            val current = choices.mapValues { (_, variants) ->
                variants.minBy { it.difficulty + abs(it.position - anchor) * 2.5 }
            }.toMutableMap()
            repeat(5) {
                for ((chord, variants) in choices) {
                    current[chord] = variants.minBy { localCost(chord, it, current) }
                }
            }
            val cost = total(current)
            if (cost < bestCost - 1e-8) {
                best = current.toMap()
                bestCost = cost
            }
        }
        return best.mapValues { it.value.variation }
    }
}
