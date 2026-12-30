package com.gbros.tabslite.data.chord

import com.gbros.tabslite.data.tab.ChordSpan
import com.gbros.tabslite.data.tab.TabContentBlock
import com.gbros.tabslite.data.tab.TabMarkupSyntax
import com.gbros.tabslite.data.tab.TabText

/**
 * [name] is as shown (already transposed); [root], [bass] (null unless a slash chord) and
 * [pitchClasses] (which include the bass) are pitch classes, C = 0.
 */
data class ChordEvent(
    /** This chord's position in [ChordSequence.events] */
    val index: Int,
    /** The index of the block the chord is in */
    val blockIndex: Int,
    /** The offset in that block's text of the character the chord is attached to */
    val charOffset: Int,
    /** The chord's name, trimmed */
    val name: String,
    /** The pitch class of the chord's root */
    val root: Int,
    /** The pitch class of a slash chord's bass note, or null */
    val bass: Int?,
    /** Every pitch class in the chord */
    val pitchClasses: Set<Int>,
    /** The line of the tab the chord is on, counting every line of every block from 0 (a block can hold many lines) */
    val line: Int = blockIndex,
)

/** One occurrence of a marked song section, with its chord names in song order. */
data class ChordSection(val name: String?, val chords: List<String>)

/** Removes repeated chords and duplicate sections, retaining first appearance order.
 * Numbered labels collapse only if all occurrences of that section type match.
 */
fun uniqueChordSections(sections: List<ChordSection>): List<ChordSection> {
    val number = Regex("\\s+\\d+$")
    fun family(section: ChordSection) = section.name?.trim()?.replace(number, "")?.lowercase()
    val visible = sections.map { it.copy(chords = it.chords.distinct()) }
    val families = visible.groupBy(::family)
    return visible.distinctBy { family(it) to it.chords }.map { section ->
        val siblings = families.getValue(family(section))
        if (siblings.size > 1 && siblings.map { it.chords }.distinct().size == 1) {
            section.copy(name = section.name?.trim()?.replace(number, ""))
        } else section
    }
}

/**
 * Chords whose names can't be understood (e.g. N.C.) are left out. [sectionStarts] index [events]
 * at the first chord after each section header, where a player is likely to jump back to for a repeat.
 */
class ChordSequence(
    /** The chords in the order they appear in the tab */
    val events: List<ChordEvent>,
    /** Indexes into [events] of the first chord after each section header */
    val sectionStarts: List<Int>,
    sectionNames: List<String> = emptyList(),
) {
    /** Section occurrences before filtering available chord diagrams and removing duplicates.
     * The complete event sequence and section jump points remain unchanged.
     */
    val sectionOccurrences: List<ChordSection> =
        if (sectionNames.isEmpty() || sectionNames.size != sectionStarts.size) emptyList() else buildList {
            fun names(from: Int, to: Int) = events.subList(from, to).map { it.name }
            if (sectionStarts.first() > 0) add(ChordSection(null, names(0, sectionStarts.first())))
            sectionStarts.forEachIndexed { index, start ->
                val chords = names(start, sectionStarts.getOrElse(index + 1) { events.size })
                if (chords.isNotEmpty()) add(ChordSection(sectionNames[index], chords))
            }
        }

    /** Unique sections for the chord overview. */
    val sections: List<ChordSection> = uniqueChordSections(sectionOccurrences)

    /** The first chord of each name, in order */
    val distinctChords: List<ChordEvent> = events.distinctBy { it.name }

    /** The last chord at or before [charOffset] in the block, or else the next one in the tab; null if there are no more. */
    fun eventAt(blockIndex: Int, charOffset: Int): ChordEvent? =
        events.lastOrNull { it.blockIndex == blockIndex && it.charOffset <= charOffset }
            ?: events.firstOrNull { it.blockIndex >= blockIndex }

    companion object {

        /** A sequence with no chords */
        val EMPTY = ChordSequence(emptyList(), emptyList())

        /** The chord sequence of a tab's content blocks */
        fun from(blocks: List<TabContentBlock>): ChordSequence = fromText(blocks.map { it.content })

        /** The chord sequence of each block's text, in block order */
        fun fromText(blocks: List<TabText>): ChordSequence {
            val events = mutableListOf<ChordEvent>()
            val sectionStarts = mutableListOf<Int>()
            val sectionNames = mutableListOf<String>()
            var sectionPending: String? = null
            var line = 0

            blocks.forEachIndexed { blockIndex, content ->
                val annotations = content.chords.sortedBy { it.start }
                val text = content.text
                var lineStart = 0
                var annotationIndex = 0
                // walk the block line by line, so section headers between chords are noticed in order
                while (lineStart <= text.length) {
                    val newline = text.indexOf('\n', lineStart)
                    val lineEnd = if (newline < 0) text.length else newline
                    val lineAnnotations = mutableListOf<ChordSpan>()
                    // a chord at the end of a line can be attached to the line break itself
                    while (annotationIndex < annotations.size && annotations[annotationIndex].start <= lineEnd) {
                        lineAnnotations.add(annotations[annotationIndex])
                        annotationIndex++
                    }

                    if (lineAnnotations.isEmpty()) {
                        TabMarkupSyntax.sectionName(text.substring(lineStart, lineEnd))?.let { sectionPending = it }
                    }

                    for (annotation in lineAnnotations) {
                        val name = annotation.chord.trim()
                        val notes = PianoChord.notes(name) ?: continue
                        sectionPending?.let { section ->
                            sectionStarts.add(events.size)
                            sectionNames.add(section)
                            sectionPending = null
                        }
                        events.add(
                            ChordEvent(
                                index = events.size,
                                blockIndex = blockIndex,
                                charOffset = annotation.start,
                                name = name,
                                root = notes.root,
                                bass = notes.bass,
                                pitchClasses = notes.pitchClasses,
                                line = line,
                            )
                        )
                    }

                    line++
                    if (newline < 0) break
                    lineStart = newline + 1
                }
            }

            return ChordSequence(events, sectionStarts, sectionNames)
        }
    }
}

