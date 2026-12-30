package com.gbros.tabslite.data.chord

import com.gbros.tabslite.data.tab.TabText
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordSectionsTest {
    private fun phrase(vararg chords: String): TabText = TabText.build {
        chords.forEach { name -> chord(name, inline = true) { append(name) }; append(" ") }
    }

    @Test fun sectionsRepeatChordsAcrossSectionsButNotWithinThem() {
        val sequence = ChordSequence.fromText(listOf(
            phrase("D"), TabText("[Intro]"), phrase("C", "G", "C"),
            TabText("[Verse]"), phrase("G", "Am"), TabText("[Chorus]"), phrase("C", "Am"),
            TabText("[Chorus]"), phrase("Am", "C"),
        ))
        assertEquals(listOf(
            ChordSection(null, listOf("D")),
            ChordSection("Intro", listOf("C", "G")),
            ChordSection("Verse", listOf("G", "Am")),
            ChordSection("Chorus", listOf("C", "Am")),
            ChordSection("Chorus", listOf("Am", "C")),
        ), sequence.sections)
        assertEquals(listOf(1, 4, 6, 8), sequence.sectionStarts)
    }

    @Test fun repeatedSectionsAppearOnceWithoutChangingPlaybackJumpPoints() {
        val sequence = ChordSequence.fromText(listOf(
            TabText("[Verse 1]"), phrase("C", "G", "C"),
            TabText("[Chorus]"), phrase("Am", "G"),
            TabText("[Verse 2]"), phrase("C", "G"),
            TabText("[Chorus]"), phrase("Am", "G"),
            TabText("[Verse 3]"), phrase("G", "C"),
        ))
        assertEquals(listOf(
            ChordSection("Verse 1", listOf("C", "G")),
            ChordSection("Chorus", listOf("Am", "G")),
            ChordSection("Verse 3", listOf("G", "C")),
        ), sequence.sections)
        assertEquals(listOf(0, 3, 5, 7, 9), sequence.sectionStarts)
        assertEquals(11, sequence.events.size)
    }

    @Test fun identicalNumberedSectionsShareLabelButDifferentProgressionsStaySeparate() {
        val sections = listOf(
            ChordSection("Verse 1", listOf("C", "G", "C")),
            ChordSection("Verse 2", listOf("C", "G", "C")),
            ChordSection("Verse 3", listOf("C", "G")),
        )
        assertEquals(listOf(ChordSection("Verse", listOf("C", "G"))), uniqueChordSections(sections))
        assertEquals(listOf(sections[0], sections[2]), uniqueChordSections(sections, inOrder = true))
        assertEquals(listOf(ChordSection("Verse", listOf("C", "G", "C"))),
            uniqueChordSections(sections.take(2), inOrder = true))
    }

    @Test fun unlabelledTabsKeepTheUngroupedOverview() {
        val sequence = ChordSequence.fromText(listOf(phrase("G", "C", "G")))
        assertEquals(emptyList(), sequence.sections)
        assertEquals(listOf("G", "C"), sequence.distinctChords.map { it.name })
    }
}
