package com.gbros.tabslite.data.chord

/** Locally generated triads, four-string voicings and root-fifth power chords. */
object GuitarTriads {
    private const val PREFIX = "local-triad:"
    private const val FOUR_STRING_PREFIX = "local-four-string:"
    private const val POWER_PREFIX = "local-power:"
    private const val MAX_FRET = 15
    private const val MAX_SPAN = 3

    fun isGenerated(id: String): Boolean = id.startsWith(PREFIX) || id.startsWith(FOUR_STRING_PREFIX) || id.startsWith(POWER_PREFIX)

    private fun openPitches(tuning: String): List<Int>? {
        val names = tuning.split(' ')
        if (names.size != 6) return null
        val pitches = mutableListOf<Int>()
        for (name in names) {
            val (pc, length) = NoteNames.noteAt(name) ?: return null
            if (length != name.length) return null
            val previous = pitches.lastOrNull()
            pitches += if (previous == null) pc else previous + ((pc - previous - 1).mod(12) + 1)
        }
        return pitches
    }

    /** Check all three distinct chord tones and honor an explicitly written slash bass. */
    fun isCompleteTriad(variation: ChordVariation): Boolean {
        if (variation.instrument != Instrument.Guitar) return false
        val chord = PianoChord.notes(variation.chordId) ?: return false
        if (chord.intervals.size != 3 || chord.pitchClasses.size != 3) return false
        val open = openPitches(variation.tuning) ?: return false
        val sounding = variation.stringPositions(6).filter { it.fret != null }
        if (sounding.size != 3 || sounding.first().string - sounding.last().string != 2) return false
        val pitches = sounding.map { open[6 - it.string] + (it.fret ?: 0) }
        return pitches.map { it.mod(12) }.toSet() == chord.pitchClasses &&
            (chord.bass == null || pitches.min().mod(12) == chord.bass)
    }

    /** Four adjacent fretted strings, with every written chord tone and the requested slash bass. */
    fun isCompleteFourString(variation: ChordVariation): Boolean {
        if (variation.instrument != Instrument.Guitar) return false
        val chord = PianoChord.notes(variation.chordId) ?: return false
        if (chord.intervals.size !in 3..4 || chord.pitchClasses.size !in 3..4) return false
        val open = openPitches(variation.tuning) ?: return false
        val sounding = variation.stringPositions(6).filter { it.fret != null }
        if (sounding.size != 4 || sounding.first().string - sounding.last().string != 3) return false
        val frets = sounding.map { it.fret ?: 0 }
        if (frets.any { it <= 0 } || frets.max() - frets.min() > MAX_SPAN) return false
        val pitches = sounding.map { open[6 - it.string] + (it.fret ?: 0) }
        return pitches.map { it.mod(12) }.toSet() == chord.pitchClasses &&
            (chord.bass == null || pitches.min().mod(12) == chord.bass)
    }

    /** Triads may use three strings only if every written tone fits. */
    fun variations(name: String, tuning: ChordTuning): List<ChordVariation> =
        generate(name, tuning, 3)

    /** Four-note closed shapes also support seventh chords; never discard written chord tones. */
    fun fourStringVariations(name: String, tuning: ChordTuning): List<ChordVariation> =
        generate(name, tuning, 4)

    private fun generate(name: String, tuning: ChordTuning, stringCount: Int): List<ChordVariation> {
        if (tuning.instrument != Instrument.Guitar) return emptyList()
        val canonical = ChordLookup.lookupName(name)
        val chord = PianoChord.notes(canonical) ?: return emptyList()
        if (chord.intervals.size !in 3..stringCount || chord.pitchClasses.size !in 3..stringCount) return emptyList()
        val open = openPitches(tuning.notes) ?: return emptyList()
        val result = mutableListOf<ChordVariation>()
        val prefix = if (stringCount == 3) PREFIX else FOUR_STRING_PREFIX
        for (first in 0..(6 - stringCount)) {
            val strings = (first until first + stringCount).map { 6 - it }
            val allowed = (first until first + stringCount).map { string ->
                (1..MAX_FRET).filter { (open[string] + it).mod(12) in chord.pitchClasses }
            }

            // Prune wide stretches before enumerating further strings.
            fun visit(frets: List<Int>) {
                if (frets.size == stringCount) {
                    val pitches = frets.mapIndexed { i, fret -> open[first + i] + fret }
                    if (pitches.map { it.mod(12) }.toSet() != chord.pitchClasses) return
                    if (chord.bass != null && pitches.min().mod(12) != chord.bass) return
                    result += ChordVariation(
                        varId = "$prefix$canonical:$first:${frets.joinToString(":")}",
                        chordId = canonical,
                        noteChordMarkers = ArrayList(strings.zip(frets).map { (string, fret) -> ChordMarker.Note(fret, string) }),
                        openChordMarkers = arrayListOf(),
                        mutedChordMarkers = ArrayList((6 downTo 1).filterNot { it in strings }.map { ChordMarker.Muted(it) }),
                        barChordMarkers = arrayListOf(),
                        instrument = tuning.instrument,
                        tuning = tuning.notes,
                    )
                    return
                }
                for (fret in allowed[frets.size]) {
                    val next = frets + fret
                    if (next.max() - next.min() <= MAX_SPAN) visit(next)
                }
            }
            visit(emptyList())
        }
        return result.sortedWith(compareBy<ChordVariation> {
            it.noteChordMarkers.maxOf { note -> note.fret } - it.noteChordMarkers.minOf { note -> note.fret }
        }.thenBy { it.noteChordMarkers.minOf { note -> note.fret } }
            .thenBy { it.noteChordMarkers.maxOf { note -> note.string } })
    }

    /** A root/fifth reduction is deliberate in Power chords mode. Don't invent a perfect
     * fifth for diminished or augmented harmony, or discard a different written slash bass. */
    private fun powerRoot(name: String): Int? {
        val notes = PianoChord.notes(ChordLookup.lookupName(name)) ?: return null
        if (notes.bass != null && notes.bass != notes.root) return null
        if (notes.intervals.none { it.mod(12) == 7 }) return null
        return notes.root
    }

    /** Root, perfect fifth, optional octave on neighboring low strings. */
    fun isPowerChord(variation: ChordVariation): Boolean {
        if (variation.instrument != Instrument.Guitar) return false
        val root = powerRoot(variation.chordId) ?: return false
        val open = openPitches(variation.tuning) ?: return false
        val sounding = variation.stringPositions(6).filter { it.fret != null }
        if (sounding.size !in 2..3 || sounding.first().string !in 4..6 ||
            sounding.first().string - sounding.last().string != sounding.size - 1) return false
        val pitches = sounding.map { open[6 - it.string] + (it.fret ?: 0) }
        return pitches.first().mod(12) == root &&
            pitches[1] == pitches.first() + 7 &&
            (pitches.size == 2 || pitches[2] == pitches.first() + 12)
    }

    /** Generate the familiar two- and three-string powerchord grips, including open strings
     * and alternate tunings. The chord ID remains the written name for song-wide selection. */
    fun powerVariations(name: String, tuning: ChordTuning): List<ChordVariation> {
        if (tuning.instrument != Instrument.Guitar) return emptyList()
        val canonical = ChordLookup.lookupName(name)
        val root = powerRoot(canonical) ?: return emptyList()
        val open = openPitches(tuning.notes) ?: return emptyList()
        val result = mutableListOf<ChordVariation>()
        for (first in 0..2) {
            for (rootFret in 0..MAX_FRET) {
                val rootPitch = open[first] + rootFret
                if (rootPitch.mod(12) != root) continue
                val fifth = rootPitch + 7 - open[first + 1]
                val octave = rootPitch + 12 - open[first + 2]
                for (frets in listOf(listOf(rootFret, fifth, octave), listOf(rootFret, fifth))) {
                    if (frets.any { it !in 0..MAX_FRET } || frets.max() - frets.min() > MAX_SPAN) continue
                    val strings = frets.indices.map { 6 - first - it }
                    val pairs = strings.zip(frets)
                    result += ChordVariation(
                        varId = "$POWER_PREFIX$canonical:$first:${frets.joinToString(":")}",
                        chordId = canonical,
                        noteChordMarkers = ArrayList(pairs.filter { it.second > 0 }.map { (string, fret) -> ChordMarker.Note(fret, string) }),
                        openChordMarkers = ArrayList(pairs.filter { it.second == 0 }.map { (string, _) -> ChordMarker.Open(string) }),
                        mutedChordMarkers = ArrayList((6 downTo 1).filterNot { it in strings }.map { ChordMarker.Muted(it) }),
                        barChordMarkers = arrayListOf(),
                        instrument = tuning.instrument,
                        tuning = tuning.notes,
                    )
                }
            }
        }
        // Three-note shapes first, then the lower positions and bass string groups.
        return result.sortedWith(compareByDescending<ChordVariation> { it.stringPositions(6).count { p -> p.fret != null } }
            .thenBy { it.stringPositions(6).first { p -> p.fret != null }.fret }
            .thenByDescending { it.stringPositions(6).first { p -> p.fret != null }.string })
    }

    /** Keep locally generated IDs resolvable even when switching modes. */
    fun withVariations(
        chord: String,
        tuning: ChordTuning,
        cached: List<ChordVariation>,
        mode: ChordOptimizationMode,
        manualId: String?,
    ): List<ChordVariation> {
        val generated = when (mode) {
            ChordOptimizationMode.Triads -> variations(chord, tuning)
            ChordOptimizationMode.Funk -> fourStringVariations(chord, tuning)
            ChordOptimizationMode.PowerChords -> powerVariations(chord, tuning)
            ChordOptimizationMode.CompactChords -> variations(chord, tuning) + fourStringVariations(chord, tuning)
            else -> emptyList()
        }
        val pinned = if (manualId != null && isGenerated(manualId) && generated.none { it.varId == manualId }) {
            val shapes = when {
                manualId.startsWith(POWER_PREFIX) -> powerVariations(chord, tuning)
                manualId.startsWith(FOUR_STRING_PREFIX) -> fourStringVariations(chord, tuning)
                else -> variations(chord, tuning)
            }
            shapes.filter { it.varId == manualId }
        } else emptyList()
        return (cached + generated + pinned).distinctBy { it.varId }
    }
}
