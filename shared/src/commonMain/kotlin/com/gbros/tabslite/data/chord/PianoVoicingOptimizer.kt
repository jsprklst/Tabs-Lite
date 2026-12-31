package com.gbros.tabslite.data.chord

import kotlin.math.abs

/** Local keyboard voicings in a common register, retaining a written slash bass. */
object PianoVoicingOptimizer {
    val modes = setOf(ChordOptimizationMode.Automatic, ChordOptimizationMode.Triads,
        ChordOptimizationMode.PianoRoot, ChordOptimizationMode.PianoCompact)

    fun id(voicing: PianoChordVoicing): String =
        "piano:${voicing.bassKey ?: "-"}:${voicing.keys.joinToString(":")}"

    private fun notesForMode(notes: PianoChord.Notes, mode: ChordOptimizationMode): List<Int> =
        if (mode == ChordOptimizationMode.Triads) {
            // Keep the actual quality (including altered fifths and suspensions). Never add a
            // third or fifth to a chord which explicitly omits it.
            notes.intervals.take(3).let { if (it.size == 3 && it[1] in 2..5 && it[2] in 6..8) it else notes.intervals }
        } else notes.intervals

    fun variations(name: String, mode: ChordOptimizationMode?, leftBass: Boolean): List<PianoChordVoicing> {
        val notes = PianoChord.notes(name) ?: return emptyList()
        val bass = notes.bass ?: notes.root.takeIf { leftBass }
        val original = PianoChord.voicings(name).orEmpty().map { shape ->
            if (leftBass && shape.bassKey == null)
                shape.copy(keys = shape.keys.map { it + 12 }, bassKey = bass)
            else shape
        }
        if (mode == null) return original
        val pitches = notesForMode(notes, mode).map { (notes.root + it).mod(12) }.distinct().sorted()
        if (pitches.isEmpty()) return original
        val rootIndex = pitches.indexOf(notes.root)
        val sortedFromRoot = pitches.drop(rootIndex) + pitches.take(rootIndex).map { it + 12 }
        val inversions = if (mode == ChordOptimizationMode.PianoRoot) listOf(0) else pitches.indices.toList()
        val candidates = inversions.flatMap { inversion ->
            val raw = (sortedFromRoot.drop(inversion) + sortedFromRoot.take(inversion).map { it + 12 }).sorted()
            val normalized = raw.map { it - (raw.first() / 12) * 12 }
            val base = if (bass != null) 12 else 0
            // Allow neighboring octaves where they fit on a shared two-octave upper keyboard.
            listOf(base, base + 12).map { shift ->
                PianoChordVoicing(name, normalized.map { it + shift }, bass, inversion)
            }.filter { it.keys.last() < base + 24 }
        }
        // Root position keeps the written extended voicing (rather than folding a ninth into a second).
        if (mode == ChordOptimizationMode.PianoRoot) {
            val roots = original.filter { it.inversion == 0 }.ifEmpty { original }
            val ceiling = if (bass != null) 36 else 24
            return (roots + roots.map { shape -> shape.copy(keys = shape.keys.map { it + 12 }) }
                .filter { it.keys.last() < ceiling }).distinctBy(::id)
        }
        val combined = if (mode == ChordOptimizationMode.Automatic) original + candidates
            else candidates.ifEmpty { original }
        return combined.distinctBy(::id)
    }

    /** All styles are available to resolve a saved voicing, even after changing mode or bass preference. */
    fun options(name: String, mode: ChordOptimizationMode?, leftBass: Boolean, manual: String?): List<PianoChordVoicing> {
        val active = variations(name, mode, leftBass)
        val saved = if (manual != null && active.none { id(it) == manual }) {
            (listOf(null) + modes).flatMap { style ->
                variations(name, style, leftBass) + variations(name, style, !leftBass)
            }.firstOrNull { id(it) == manual }
        } else null
        return (active + listOfNotNull(saved)).distinctBy(::id)
    }

    /** The selector can override the optimized mode with any complete inversion. */
    fun selectorOptions(name: String, mode: ChordOptimizationMode?, leftBass: Boolean, manual: String?): List<PianoChordVoicing> =
        (options(name, mode, leftBass, manual) +
            variations(name, ChordOptimizationMode.Automatic, leftBass)).distinctBy(::id)

    private fun distance(a: PianoChordVoicing, b: PianoChordVoicing): Double {
        // Match to the nearest note in both directions. Common tones cost zero, even when
        // the number of fingers changes. Add register displacement to discourage octave jumps.
        fun nearest(from: List<Int>, to: List<Int>) =
            from.sumOf { key -> to.minOf { abs(key - it) } }.toDouble() / from.size
        return nearest(a.keys, b.keys) + nearest(b.keys, a.keys) +
            abs(a.keys.average() - b.keys.average()) * 0.6
    }

    /** Deterministic multi-start search over one voicing per chord, weighted by repeated transitions. */
    fun choose(sequence: List<String>, options: Map<String, List<PianoChordVoicing>>,
        manual: Map<String, String> = emptyMap(), optimize: Boolean = true,
        minimizeMovement: Boolean = false): Map<String, PianoChordVoicing> {
        val choices = options.filterValues { it.isNotEmpty() }.mapValues { (name, variants) ->
            variants.firstOrNull { id(it) == manual[name] }?.let { listOf(it) } ?: variants
        }
        val first = choices.mapValues { it.value.first() }
        if (!optimize || first.isEmpty()) return first
        val counts = sequence.groupingBy { it }.eachCount()
        val edges = sequence.zipWithNext().filter { (a,b) -> a != b && a in choices && b in choices }
            .map { (a,b) -> if (a < b) a to b else b to a }.groupingBy { it }.eachCount()
        val weight = if (minimizeMovement) 5.0 else 2.5
        fun ease(v: PianoChordVoicing): Double {
            val span = v.keys.last() - v.keys.first()
            return span * 0.20 + (span - 12).coerceAtLeast(0) * 3.0 +
                abs(v.keys.average() - if (v.bassKey == null) 12.0 else 24.0) * 0.12
        }
        fun local(name: String, v: PianoChordVoicing, chosen: Map<String, PianoChordVoicing>) =
            ease(v) * (counts[name] ?: 1) + edges.entries.sumOf { (edge, n) ->
                when (name) {
                    edge.first -> distance(v, chosen.getValue(edge.second)) * n * weight
                    edge.second -> distance(v, chosen.getValue(edge.first)) * n * weight
                    else -> 0.0
                }
            }
        fun total(chosen: Map<String, PianoChordVoicing>) =
            chosen.entries.sumOf { (name,v) -> ease(v) * (counts[name] ?: 1) } +
                edges.entries.sumOf { (edge,n) -> distance(chosen.getValue(edge.first), chosen.getValue(edge.second)) * n * weight }
        var best = first
        var bestScore = total(best)
        for (center in 4..30 step 3) {
            val current = choices.mapValues { (_, variants) ->
                variants.minBy { ease(it) + abs(it.keys.average() - center) }
            }.toMutableMap()
            repeat(5) {
                for ((name, variants) in choices) current[name] = variants.minBy { local(name, it, current) }
            }
            val score = total(current)
            if (score < bestScore - 1e-8) { best = current.toMap(); bestScore = score }
        }
        return best
    }
}
