package com.gbros.tabslite.ui.tab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdaptiveChordsTest {
    private val lines = (0 until 10).map { AdaptiveLine(it * 30f, (it + 1) * 30f, listOf("chord$it")) }

    @Test fun centersFourRenderedLinesAndFollowsScroll() {
        val window = adaptiveWindow(lines, 0f, 300f)!!
        assertEquals(listOf("chord3", "chord4", "chord5", "chord6"), window.chords)
        assertEquals(90f, window.top, 0.01f)
        assertEquals(210f, window.bottom, 0.01f)
        assertEquals(listOf("chord7", "chord8"), window.upcoming)
        assertEquals(listOf("chord5", "chord6", "chord7", "chord8"),
            adaptiveWindow(lines, 120f, 300f)!!.chords)
    }

    @Test fun excludesObscuredLinesAndHandlesShortSections() {
        val window = adaptiveWindow(lines, 245f, 300f)!!
        assertEquals(listOf("chord8", "chord9"), window.chords)
        assertEquals(245f, window.top, 0.01f)
        assertNull(adaptiveWindow(lines, 300f, 350f))
    }

    @Test fun ordersWindowChordsFirstWithoutLosingAnyOthers() {
        assertEquals(listOf("G", "C", "Am", "Dm"), prioritizeChords(listOf("Am", "C", "Dm", "G"), listOf("G", "C", "unknown")) { it })
        assertEquals(listOf("Am", "C"), prioritizeChords(listOf("Am", "C"), emptyList()) { it })
        val repeated = listOf(AdaptiveLine(0f, 50f, listOf("C", "G")), AdaptiveLine(50f, 100f, listOf("C")))
        assertEquals(listOf("C", "G"), adaptiveWindow(repeated, 0f, 100f)!!.chords)
    }
    @Test fun keepsTheCurrentGroupStableAndPromotesUpcomingChords() {
        val previous = listOf("Am", "G", "C", "Dm")
        assertEquals(listOf("Am", "G", "C", "Dm"),
            stableAdaptivePriority(previous, listOf("G", "Am"), listOf("Dm", "C")))
        assertEquals(listOf("G", "C", "Dm", "F"),
            stableAdaptivePriority(previous, listOf("C", "G"), listOf("F", "Dm")))
    }

    @Test fun keepsSustainedChordAndSeparatesUpcomingFromCurrent() {
        val passage = listOf(
            AdaptiveLine(0f, 20f, listOf("Em")),
            AdaptiveLine(20f, 40f, emptyList()),
            AdaptiveLine(40f, 60f, emptyList()),
            AdaptiveLine(60f, 80f, listOf("G")),
            AdaptiveLine(80f, 100f, listOf("C")),
            AdaptiveLine(100f, 120f, listOf("G", "Am")),
        )
        val window = adaptiveWindow(passage, 20f, 100f)!!
        assertEquals(listOf("Em", "G", "C"), window.chords)
        assertEquals(listOf("Am"), window.upcoming)
    }

    @Test fun snapsToFullCardsForDifferentScreenWidths() {
        val four = snapPinnedChordScale(1f, 370f, 90f, 8f)
        assertEquals((369f - 3 * 8f) / (4 * 90f), four, 0.001f)
        val six = snapPinnedChordScale(0.61f, 370f, 90f, 8f)
        assertEquals((369f - 5 * 8f) / (6 * 90f), six, 0.001f)
        val wide = snapPinnedChordScale(0.8f, 700f, 90f, 8f)
        val count = ((700f + 8f) / (wide * 90f + 8f)).toInt()
        org.junit.Assert.assertTrue(count * wide * 90f + (count - 1) * 8f <= 700f)
        assertEquals(0.5f, snapPinnedChordScale(0.1f, 0f, 90f, 8f), 0.001f)
    }

}
