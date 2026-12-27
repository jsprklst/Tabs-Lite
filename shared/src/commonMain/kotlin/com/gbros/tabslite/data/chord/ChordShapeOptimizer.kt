package com.gbros.tabslite.data.chord

import kotlin.math.abs

enum class ChordOptimizationMode { Automatic, OpenChords, BarreChords, MinimalMovement, Triads }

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
        val triad by lazy { GuitarTriads.isCompleteTriad(variation) }
        val lowestString = positions.filter { it.fret != null }.maxOfOrNull { it.string } ?: 6
        val familiarOpen = positions.any { it.fret == 0 } && bars == 0 && (notes.maxOrNull() ?: 0) <= 4 && positions.count { it.fret != null } >= 4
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
        fun difficulty(mode: ChordOptimizationMode): Double {
            val basics = span * 0.6 + (span - 3).coerceAtLeast(0) * 3.0 + position * 0.10 + bars * 0.15
            // Muting extra strings is intentional for triads, not a loss of chord tones.
            return if (mode == ChordOptimizationMode.Triads && triad)
                basics + (lowestString - 3).coerceAtLeast(0) * 0.25
            else basics + defaultDeviation
        }
    }

    private fun transition(a: Grip, b: Grip, movementWeight: Double): Double {
        val shift = abs(a.position - b.position) * movementWeight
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
        mode: ChordOptimizationMode = ChordOptimizationMode.Automatic,
    ): Map<String, ChordVariation> {
        val candidates = options.mapValues { (chord, variants) ->
            val default = variants.firstOrNull() ?: return@mapValues emptyList()
            val pinned = manual[chord]?.let { saved -> variants.firstOrNull { it.varId == saved.varId } }
            (pinned?.let { listOf(it) } ?: variants).map { Grip(it, default) }
        }.filterValues { it.isNotEmpty() }
        if (candidates.isEmpty()) return emptyMap()

        // Recognize a barre-oriented song from the default (or explicitly selected) grips.
        // Count distinct chord names, not repetitions of one frequent chord. Require at least
        // two different standard barres and at least half the known chords to be barre shapes.
        val initial = candidates.values.map { it.first() }.distinctBy { it.variation.chordId }
        val barreCount = initial.count { it.family != null }
        val barreOriented = barreCount >= 2 && barreCount * 2 >= initial.size
        val choices = candidates.mapValues { (_, grips) ->
            // In a barre-oriented song, even an open default should use a familiar movable shape
            // if one is available. If no such shape exists, retain its default (or manual choice).
            // Outside that context, a familiar default barre may still only move to another barre.
            // A manual choice is the only candidate, so it remains honored in either case.
            val barres = grips.filter { it.family != null }
            when (mode) {
                ChordOptimizationMode.Automatic ->
                    if (barreOriented || grips.first().family != null) barres.ifEmpty { listOf(grips.first()) } else grips
                ChordOptimizationMode.BarreChords -> barres.ifEmpty { listOf(grips.first()) }
                ChordOptimizationMode.OpenChords -> grips.filter { it.familiarOpen }.ifEmpty {
                    if (grips.first().family != null) barres.ifEmpty { listOf(grips.first()) } else listOf(grips.first())
                }
                ChordOptimizationMode.MinimalMovement -> grips
                ChordOptimizationMode.Triads -> grips.filter { it.triad }.ifEmpty { listOf(grips.first()) }
            }
        }

        val movementWeight = if (mode == ChordOptimizationMode.MinimalMovement) 5.0 else 2.5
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
            grip.difficulty(mode) * (counts[chord] ?: 1) +
                neighbors.getValue(chord).sumOf { (other, count) -> transition(grip, current.getValue(other), movementWeight) * count }

        fun total(current: Map<String, Grip>): Double =
            current.entries.sumOf { (chord, grip) -> grip.difficulty(mode) * (counts[chord] ?: 1) } +
                edges.entries.sumOf { (edge, count) ->
                    transition(current.getValue(edge.first), current.getValue(edge.second), movementWeight) * count
                }

        // Start around several positions, then improve each choice in turn; ties preserve database order.
        var best = choices.mapValues { it.value.first() }
        var bestCost = total(best)
        for (anchor in 1..12) {
            val current = choices.mapValues { (_, variants) ->
                variants.minBy { it.difficulty(mode) + abs(it.position - anchor) * movementWeight }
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

    /** Comparable playability score for a full chord sequence; lower is easier. */
    fun playabilityScore(
        sequence: List<String>,
        chosen: Map<String, ChordVariation>,
        mode: ChordOptimizationMode,
    ): Double? {
        if (sequence.isEmpty() || sequence.any { it !in chosen }) return null
        val grips = chosen.mapValues { (_, shape) -> Grip(shape, shape) }
        val weight = if (mode == ChordOptimizationMode.MinimalMovement) 5.0 else 2.5
        val costs = sequence.sumOf { chord ->
            val grip = grips.getValue(chord)
            val preferenceCost = when (mode) {
                ChordOptimizationMode.OpenChords -> if (grip.familiarOpen) 0.0 else 3.0
                ChordOptimizationMode.BarreChords -> if (grip.family != null) 0.0 else 3.0
                ChordOptimizationMode.Triads -> if (grip.triad) 0.0 else 3.0
                ChordOptimizationMode.Automatic -> if (grip.familiarOpen) 0.0 else if (grip.family != null) 1.0 else 1.5
                ChordOptimizationMode.MinimalMovement -> 0.0
            }
            grip.difficulty(mode) + preferenceCost
        }
        val moves = sequence.zipWithNext().sumOf { (a, b) ->
            if (a == b) 0.0 else transition(grips.getValue(a), grips.getValue(b), weight).coerceAtLeast(0.0)
        }
        // Identical movable shapes count once, even at different frets.
        val shapeCount = chosen.values.map { shape ->
            val positions = shape.stringPositions(6).associate { it.string to it.fret }
            val base = positions.values.filterNotNull().minOrNull() ?: 0
            (6 downTo 1).map { string -> positions[string]?.minus(base) }
        }.distinct().size
        return (costs + moves + shapeCount * 0.5) / sequence.size
    }

}
