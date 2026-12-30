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

    @Test fun unlabelledTabsKeepTheUngroupedOverview() {
        val sequence = ChordSequence.fromText(listOf(phrase("G", "C", "G")))
        assertEquals(emptyList(), sequence.sections)
        assertEquals(listOf("G", "C"), sequence.distinctChords.map { it.name })
    }
}
