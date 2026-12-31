package com.gbros.tabslite.data.chord

import kotlin.math.abs

enum class ChordOptimizationMode { Automatic, OpenChords, BarreChords, MinimalMovement, Triads, Funk, StandardChords, CompactChords, PowerChords, PianoRoot, PianoCompact }

/**
 * Selects one consistent cached grip per chord name for the entire song.
 * A multi-start coordinate search minimizes a weighted sum of grip difficulty and
 * transitions (including repeated transitions). Explicit user choices are hard constraints.
 * The search is deterministic, but does not claim a globally optimal solution.
 */
object ChordShapeOptimizer {
    private enum class BarreFamily { E, A }

    // Prefer the usual lower-neck barre positions without imposing a hard fret limit.
    private const val PREFERRED_BARRE_MAX_FRET = 7
    // A standard closed grip is often easier to slide than to release and rebuild
    // around the nut or capo. Keep these preferences soft, not hard filters.
    private const val MID_NECK_BARRE_DISTANCE = 4
    private const val MID_NECK_OPEN_COST = 12.0
    private const val OPEN_BARRE_SWITCH_COST = 3.0
    private const val BARRE_SLIDE_WEIGHT = 0.65

    private fun movementWeight(mode: ChordOptimizationMode, minimizeMovement: Boolean = false): Double =
        if (minimizeMovement || mode == ChordOptimizationMode.MinimalMovement) 5.0 else 2.5

    // When both preferences are enabled, fret position is a secondary soft preference.
    // Keep the full movement weighting and reduce only the additional low-fret penalty.
    private fun lowerFretWeight(mode: ChordOptimizationMode, preferLowerFrets: Boolean, minimizeMovement: Boolean): Double =
        when {
            !preferLowerFrets -> 0.0
            minimizeMovement || mode == ChordOptimizationMode.MinimalMovement -> 0.25
            else -> 1.0
        }

    private fun usesBarreContext(mode: ChordOptimizationMode): Boolean =
        mode == ChordOptimizationMode.Automatic || mode == ChordOptimizationMode.BarreChords || mode == ChordOptimizationMode.StandardChords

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

    // Conventional open-position grips, not just any voicing containing an open string.
    // These can compete with standard barres even in a barre-oriented song.
    private val commonOpenPatterns: Set<List<Int?>> = eBarrePatterns + aBarrePatterns + setOf(
        listOf(null, null, 0, 2, 3, 2), // D
        listOf(null, null, 0, 2, 3, 1), // Dm
        listOf(null, null, 0, 2, 1, 2), // D7
        listOf(null, null, 0, 2, 1, 1), // Dm7
        listOf(null, 3, 2, 0, 1, 0), // C
        listOf(null, 3, 2, 3, 1, 0), // C7
        listOf(3, 2, 0, 0, 0, 3), // G
        listOf(3, 2, 0, 0, 3, 3), // G
        listOf(3, 2, 0, 0, 0, 1), // G7
        listOf(null, 2, 1, 2, 0, 2), // B7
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
        val funk by lazy { GuitarTriads.isCompleteFourString(variation) }
        val power by lazy { GuitarTriads.isPowerChord(variation) }
        val lowestString = positions.filter { it.fret != null }.maxOfOrNull { it.string } ?: 6
        val familiarOpen = positions.any { it.fret == 0 } && bars == 0 && (notes.maxOrNull() ?: 0) <= 4 && positions.count { it.fret != null } >= 4
        val commonOpen = standardTuning && (6 downTo 1).map { fretsByString[it] } in commonOpenPatterns
        // Standard A-family barres deliberately leave the lowest string out. Other missing
        // notes (including the high E) still carry their normal penalty.
        private val lostSoundingCost = defaultPositions.filter { fretsByString[it.string] == null }
            .sumOf { if (family == BarreFamily.A && it.string == 6) 0.45 else 1.4 }
        private val lostOpenStrings = defaultPositions.count { it.fret == 0 && fretsByString[it.string] != 0 }
        // Fretting a previously open string is normal when translating a familiar barre shape.
        private val shapePreference = when {
            variation.varId == default.varId -> 0.0
            family != null -> 0.5
            commonOpen -> 0.5
            standardTuning -> 2.4
            else -> 1.0
        }
        private val defaultDeviation = shapePreference + lostSoundingCost +
            (if (family == null) lostOpenStrings * 0.4 else 0.0)

        // Higher and wider grips generally take more effort; bars are not penalized heavily on electric guitar.
        fun difficulty(mode: ChordOptimizationMode, lowerFretWeight: Double = 0.0): Double {
            val basics = span * 0.6 + (span - 3).coerceAtLeast(0) * 3.0 + position * 0.10 + bars * 0.15
            // Muting extra strings is intentional for triads, not a loss of chord tones.
            val lowerFretCost = lowerFretWeight *
                ((position - 1).coerceAtLeast(0) * 0.9 + (position - 5).coerceAtLeast(0) * 0.75)
            // Familiar grips are a built-in soft preference in standard modes. Compact
            // modes intentionally use different voicings and are not penalized for that.
            val standardMode = mode == ChordOptimizationMode.Automatic || mode == ChordOptimizationMode.OpenChords ||
                mode == ChordOptimizationMode.BarreChords || mode == ChordOptimizationMode.StandardChords
            val familiarCost = if (standardMode && standardTuning && variation.varId != default.varId &&
                family == null && !commonOpen) (if (mode == ChordOptimizationMode.Automatic) 0.75 else 1.5) else 0.0
            return lowerFretCost + familiarCost + when {
                mode == ChordOptimizationMode.PowerChords && power ->
                    basics + (6 - lowestString) * 0.35 +
                        (if (positions.count { it.fret != null } == 2) 1.5 else 0.0)
                (mode == ChordOptimizationMode.Triads || mode == ChordOptimizationMode.CompactChords) && triad ->
                    basics + (lowestString - 3).coerceAtLeast(0) * 0.25
                (mode == ChordOptimizationMode.Funk || mode == ChordOptimizationMode.CompactChords) && funk ->
                    basics + (lowestString - 4).coerceAtLeast(0) * 1.0 +
                        (position - 1).coerceAtLeast(0) * 0.15
                else -> basics + defaultDeviation + lowerBarreCost(mode)
            }
        }

        private fun lowerBarreCost(mode: ChordOptimizationMode): Double {
            if (family == null || !usesBarreContext(mode)) return 0.0
            // A soft low-neck preference; the actual playing region and transitions can outweigh it.
            return (position - 1).coerceAtLeast(0) * 0.35 +
                (position - PREFERRED_BARRE_MAX_FRET).coerceAtLeast(0) * 2.5
        }

        fun regionCost(mode: ChordOptimizationMode, center: Int): Double {
            if (!(usesBarreContext(mode) && family != null) && !((mode == ChordOptimizationMode.Funk || mode == ChordOptimizationMode.CompactChords) && (funk || triad))) return 0.0
            // Grips within two frets of a shared center belong to the same comfortable region.
            // Penalize outliers, not movement within that region.
            return (abs(position - center) - 2).coerceAtLeast(0) * 2.0
        }

        // Same string group means the picking hand can keep its target. Common fretted notes
        // also reduce finger movement, even if a locally generated shape has no finger labels.
        fun funkTransitionCost(other: Grip): Double {
            if (!(funk || triad) || !(other.funk || other.triad)) return 0.0
            val groupShift = abs(lowestString - other.lowestString) * 2.5
            val noteShift = fretsByString.entries.sumOf { (string, fret) ->
                val next = other.fretsByString[string]
                if (fret != null && next != null) abs(fret - next) * 0.20 else 0.0
            }
            return groupShift + noteShift
        }
    }

    private fun transition(
        a: Grip, b: Grip, movementWeight: Double, mode: ChordOptimizationMode,
        midNeckBarreContext: Boolean = false,
    ): Double {
        val bothBarres = a.family != null && b.family != null
        val shift = abs(a.position - b.position) * movementWeight *
            (if (midNeckBarreContext && bothBarres) BARRE_SLIDE_WEIGHT else 1.0)
        val styleSwitch = if (midNeckBarreContext &&
            ((a.family != null && b.commonOpen) || (b.family != null && a.commonOpen))) OPEN_BARRE_SWITCH_COST else 0.0
        // Reward fingers that stay on exactly the same string and fret.
        val anchors = a.fingers.entries.sumOf { (finger, positions) ->
            val same = b.fingers[finger].orEmpty()
            positions.count { p -> same.any { q -> q.string == p.string && q.fret == p.fret } }
        }
        // A familiar E- or A-family grip can be moved or adjusted with little finger rearrangement.
        val familiarTransition = if (a.family != null && a.family == b.family) 0.5 else 0.0
        return shift + styleSwitch - anchors.coerceAtMost(3) * 0.2 - familiarTransition +
            (if (mode == ChordOptimizationMode.Funk || mode == ChordOptimizationMode.CompactChords) a.funkTransitionCost(b) else 0.0)
    }

    fun choose(
        sequence: List<String>,
        options: Map<String, List<ChordVariation>>,
        manual: Map<String, ChordVariation> = emptyMap(),
        mode: ChordOptimizationMode = ChordOptimizationMode.Automatic,
        preferLowerFrets: Boolean = false,
        minimizeMovement: Boolean = false,
    ): Map<String, ChordVariation> {
        val candidates = options.mapValues { (chord, variants) ->
            val default = variants.firstOrNull() ?: return@mapValues emptyList()
            val pinned = manual[chord]?.let { saved -> variants.firstOrNull { it.varId == saved.varId } }
            (pinned?.let { listOf(it) } ?: variants).map { Grip(it, default) }
        }.filterValues { it.isNotEmpty() }
        if (candidates.isEmpty()) return emptyMap()

        // Recognize a barre-oriented song from the default (or explicitly selected) grips.
        // Require at least two distinct barre grips, but also consider how often those
        // chords are actually played. In a long mostly-barre passage, incidental open
        // chords elsewhere must not obscure the playing context.
        val counts = sequence.groupingBy { it }.eachCount()
        val initial = candidates.values.map { it.first() }.distinctBy { it.variation.chordId }
        val barreCount = initial.count { it.family != null }
        val knownOccurrences = candidates.keys.sumOf { counts[it] ?: 0 }
        val barreOccurrences = candidates.entries.sumOf { (chord, grips) ->
            if (grips.first().family != null) counts[chord] ?: 0 else 0
        }
        val barreOriented = barreCount >= 2 && (barreCount * 2 >= initial.size ||
            (knownOccurrences > 0 && barreOccurrences * 2 >= knownOccurrences))
        // Find the typical playing position from the actual default/selected barre
        // anchors, weighted by occurrences. First-position barre songs can still
        // benefit from open chords; a mid-neck closed-grip song has different costs.
        val weightedBarres = candidates.entries.mapNotNull { (chord, grips) ->
            grips.first().takeIf { it.family != null }?.let { it.position to maxOf(1, counts[chord] ?: 0) }
        }.sortedBy { it.first }
        val totalBarreWeight = weightedBarres.sumOf { it.second }
        var cumulativeBarreWeight = 0
        val barreCenter = weightedBarres.firstOrNull { (_, weight) ->
            cumulativeBarreWeight += weight
            cumulativeBarreWeight * 2 >= totalBarreWeight
        }?.first ?: 0
        val midNeckBarreContext = mode == ChordOptimizationMode.Automatic && barreOriented && barreCenter >= 3
        val choices = candidates.mapValues { (_, grips) ->
            // Keep conventional movable shapes in barre-oriented songs, but allow
            // common open grips when they make the surrounding transitions easier.
            // A manual choice is the only candidate and always survives filtering.
            val barres = grips.filter { it.family != null }
            when (mode) {
                ChordOptimizationMode.Automatic ->
                    if (barreOriented || grips.first().family != null) {
                        grips.filter { it.family != null || it.commonOpen }.ifEmpty { listOf(grips.first()) }
                    } else grips
                ChordOptimizationMode.BarreChords -> barres.ifEmpty { listOf(grips.first()) }
                ChordOptimizationMode.OpenChords -> grips.filter { it.familiarOpen }.ifEmpty {
                    if (grips.first().family != null) barres.ifEmpty { listOf(grips.first()) } else listOf(grips.first())
                }
                ChordOptimizationMode.MinimalMovement, ChordOptimizationMode.PianoRoot, ChordOptimizationMode.PianoCompact -> grips
                ChordOptimizationMode.Triads -> grips.filter { it.triad }.ifEmpty { listOf(grips.first()) }
                ChordOptimizationMode.Funk -> grips.filter { it.funk }.ifEmpty { listOf(grips.first()) }
                ChordOptimizationMode.PowerChords -> grips.filter { it.power }.ifEmpty { listOf(grips.first()) }
                ChordOptimizationMode.StandardChords -> grips.filter { it.familiarOpen || it.family != null }.ifEmpty { listOf(grips.first()) }
                ChordOptimizationMode.CompactChords -> grips.filter { it.triad || it.funk }.ifEmpty { listOf(grips.first()) }
            }
        }

        val movementWeight = movementWeight(mode, minimizeMovement)
        val lowerFretWeight = lowerFretWeight(mode, preferLowerFrets, minimizeMovement)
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
        val preferBarreFor = if (mode == ChordOptimizationMode.Automatic) choices.keys.filter { chord ->
            (barreOriented || candidates.getValue(chord).first().family != null) &&
                choices.getValue(chord).any { it.family != null }
        }.toSet() else emptySet()

        val nearbyBarreFor = if (midNeckBarreContext) preferBarreFor.filter { chord ->
            choices.getValue(chord).any { it.family != null && abs(it.position - barreCenter) <= MID_NECK_BARRE_DISTANCE }
        }.toSet() else emptySet()

        fun gripCost(chord: String, grip: Grip, center: Int): Double =
            grip.difficulty(mode, lowerFretWeight) + grip.regionCost(mode, center) +
                // Stay in a movable family when it is within the song's region.
                // Open grips remain candidates: e.g. a nearby first-position passage
                // can still outweigh the preference. Manual choices are unchanged.
                (if (grip.commonOpen && chord in nearbyBarreFor) MID_NECK_OPEN_COST
                else if (grip.commonOpen && chord in preferBarreFor) 1.5 else 0.0)

        fun moveCost(a: Grip, b: Grip): Double =
            transition(a, b, movementWeight, mode, midNeckBarreContext && !minimizeMovement)

        fun localCost(chord: String, grip: Grip, current: Map<String, Grip>, center: Int): Double =
            gripCost(chord, grip, center) * (counts[chord] ?: 1) +
                neighbors.getValue(chord).sumOf { (other, count) -> moveCost(grip, current.getValue(other)) * count }

        fun total(current: Map<String, Grip>, center: Int): Double =
            current.entries.sumOf { (chord, grip) ->
                gripCost(chord, grip, center) * (counts[chord] ?: 1)
            } +
                edges.entries.sumOf { (edge, count) ->
                    moveCost(current.getValue(edge.first), current.getValue(edge.second)) * count
                }

        // Evaluate playing regions jointly with the chosen grips. The region is not predetermined
        // by the first chord or the default positions: all recurring chords contribute to its cost.
        val centers = 1..maxOf(12, choices.values.flatten().maxOf { it.position })
        var best = choices.mapValues { it.value.first() }
        var bestCost = centers.minOf { total(best, it) }
        for (anchor in centers) {
            val current = choices.mapValues { (chord, variants) ->
                variants.minBy { gripCost(chord, it, anchor) + abs(it.position - anchor) * movementWeight }
            }.toMutableMap()
            repeat(5) {
                for ((chord, variants) in choices) {
                    current[chord] = variants.minBy { localCost(chord, it, current, anchor) }
                }
            }
            val cost = total(current, anchor)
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
        preferLowerFrets: Boolean = false,
        minimizeMovement: Boolean = false,
    ): Double? {
        if (sequence.isEmpty() || sequence.any { it !in chosen }) return null
        val grips = chosen.mapValues { (_, shape) -> Grip(shape, shape) }
        val weight = movementWeight(mode, minimizeMovement)
        val lowerFretWeight = lowerFretWeight(mode, preferLowerFrets, minimizeMovement)
        val costs = sequence.sumOf { chord ->
            val grip = grips.getValue(chord)
            val preferenceCost = when (mode) {
                ChordOptimizationMode.OpenChords -> if (grip.familiarOpen) 0.0 else 3.0
                ChordOptimizationMode.BarreChords -> if (grip.family != null) 0.0 else 3.0
                ChordOptimizationMode.Triads -> if (grip.triad) 0.0 else 3.0
                ChordOptimizationMode.Funk -> if (grip.funk) 0.0 else 3.0
                ChordOptimizationMode.PowerChords -> if (grip.power) 0.0 else 3.0
                ChordOptimizationMode.Automatic -> if (grip.familiarOpen) 0.0 else if (grip.family != null) 1.0 else 1.5
                ChordOptimizationMode.MinimalMovement, ChordOptimizationMode.PianoRoot, ChordOptimizationMode.PianoCompact -> 0.0
                ChordOptimizationMode.StandardChords -> if (grip.family != null || grip.familiarOpen) 0.0 else 3.0
                ChordOptimizationMode.CompactChords -> if (grip.triad || grip.funk) 0.0 else 3.0
            }
            grip.difficulty(mode, lowerFretWeight) + preferenceCost
        }
        val moves = sequence.zipWithNext().sumOf { (a, b) ->
            if (a == b) 0.0 else transition(grips.getValue(a), grips.getValue(b), weight, mode).coerceAtLeast(0.0)
        }
        // Use the same playing-region preference when comparing transpositions.
        val centers = 1..maxOf(12, grips.values.maxOf { it.position })
        val region = if (usesBarreContext(mode) || mode == ChordOptimizationMode.Funk || mode == ChordOptimizationMode.CompactChords) centers.minOf { center ->
            sequence.sumOf { grips.getValue(it).regionCost(mode, center) }
        } else 0.0
        // Identical movable shapes count once, even at different frets.
        val shapeCount = chosen.values.map { shape ->
            val positions = shape.stringPositions(6).associate { it.string to it.fret }
            val base = positions.values.filterNotNull().minOrNull() ?: 0
            (6 downTo 1).map { string -> positions[string]?.minus(base) }
        }.distinct().size
        return (costs + moves + region + shapeCount * 0.5) / sequence.size
    }

}
