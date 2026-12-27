package com.gbros.tabslite.data.chord

/** Exact, movable three-note voicings on three neighboring guitar strings. */
object GuitarTriads {
    private const val PREFIX = "local-triad:"
    private const val MAX_FRET = 15
    private const val MAX_SPAN = 3

    fun isGenerated(id: String): Boolean = id.startsWith(PREFIX)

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

    /**
     * No approximation of sevenths, extended chords, or non-chord slash basses:
     * if the written harmony needs more than three notes, let the normal chord database handle it.
     */
    fun variations(name: String, tuning: ChordTuning): List<ChordVariation> {
        if (tuning.instrument != Instrument.Guitar) return emptyList()
        val canonical = ChordLookup.lookupName(name)
        val chord = PianoChord.notes(canonical) ?: return emptyList()
        if (chord.intervals.size != 3 || chord.pitchClasses.size != 3) return emptyList()
        val open = openPitches(tuning.notes) ?: return emptyList()
        val result = mutableListOf<ChordVariation>()
        for (first in 0..3) {
            // Search only frets whose pitches are actually in the chord.
            val allowed = (first..first + 2).map { string ->
                (1..MAX_FRET).filter { (open[string] + it).mod(12) in chord.pitchClasses }
            }
            for (a in allowed[0]) for (b in allowed[1]) for (c in allowed[2]) {
                val frets = listOf(a, b, c)
                if (frets.max() - frets.min() > MAX_SPAN) continue
                val pitches = frets.mapIndexed { i, fret -> open[first + i] + fret }
                if (pitches.map { it.mod(12) }.toSet() != chord.pitchClasses) continue
                if (chord.bass != null && pitches.min().mod(12) != chord.bass) continue
                val strings = (first..first + 2).map { 6 - it }
                result += ChordVariation(
                    varId = "$PREFIX$canonical:$first:${frets.joinToString(":")}",
                    chordId = canonical,
                    noteChordMarkers = ArrayList(strings.zip(frets).map { (string, fret) -> ChordMarker.Note(fret, string) }),
                    openChordMarkers = arrayListOf(),
                    mutedChordMarkers = ArrayList((6 downTo 1).filterNot { it in strings }.map { ChordMarker.Muted(it) }),
                    barChordMarkers = arrayListOf(),
                    instrument = tuning.instrument,
                    tuning = tuning.notes,
                )
            }
        }
        return result.sortedWith(compareBy<ChordVariation> {
            it.noteChordMarkers.maxOf { note -> note.fret } - it.noteChordMarkers.minOf { note -> note.fret }
        }.thenBy { it.noteChordMarkers.minOf { note -> note.fret } }
            .thenBy { it.noteChordMarkers.maxOf { note -> note.string } })
    }

    /** Keep generated IDs resolvable even if a manually pinned triad is used in another mode. */
    fun withVariations(
        chord: String,
        tuning: ChordTuning,
        cached: List<ChordVariation>,
        mode: ChordOptimizationMode,
        manualId: String?,
    ): List<ChordVariation> {
        val generated = when {
            mode == ChordOptimizationMode.Triads -> variations(chord, tuning)
            manualId != null && isGenerated(manualId) -> variations(chord, tuning).filter { it.varId == manualId }
            else -> emptyList()
        }
        return (cached + generated).distinctBy { it.varId }
    }
}
