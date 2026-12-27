package com.gbros.tabslite.data.chord

import kotlin.math.abs

/**
 * Selects one consistent cached grip per chord name for the entire song.
 * A multi-start coordinate search minimizes a weighted sum of grip difficulty and
 * transitions (including repeated transitions). Explicit user choices are hard constraints.
 * The search is deterministic, but does not claim a globally optimal solution.
 */
object ChordShapeOptimizer {
    private data class Grip(val variation: ChordVariation) {
        private val notes = variation.noteChordMarkers.map { it.fret } + variation.barChordMarkers.map { it.fret }
        val position = notes.minOrNull() ?: 1
        val span = (notes.maxOrNull() ?: position) - position
        val open = variation.openChordMarkers.size
        val bars = variation.barChordMarkers.size
        val fingers = variation.stringPositions(6).filter { (it.fret ?: 0) > 0 }
            .filter { it.finger != Finger.UNKNOWN }.groupBy { it.finger }

        // Higher and wider grips generally take more effort; bars are not penalized heavily on electric guitar.
        val difficulty = span * 0.6 + (span - 3).coerceAtLeast(0) * 3.0 +
            position * 0.10 + bars * 0.15 + open * 0.08
    }

    private fun transition(a: Grip, b: Grip): Double {
        val shift = abs(a.position - b.position) * 2.5
        // Reward fingers that stay on exactly the same string and fret.
        val anchors = a.fingers.entries.sumOf { (finger, positions) ->
            val same = b.fingers[finger].orEmpty()
            positions.count { p -> same.any { q -> q.string == p.string && q.fret == p.fret } }
        }
        return shift - anchors.coerceAtMost(3) * 0.2
    }

    fun choose(
        sequence: List<String>,
        options: Map<String, List<ChordVariation>>,
        manual: Map<String, ChordVariation> = emptyMap(),
    ): Map<String, ChordVariation> {
        val choices = options.mapValues { (chord, variants) ->
            val pinned = manual[chord]?.let { saved -> variants.firstOrNull { it.varId == saved.varId } }
            (pinned?.let { listOf(it) } ?: variants).map(::Grip)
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
