package com.gbros.tabslite.ui.tab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdaptiveChordsTest {
    private val lines = (0 until 10).map { AdaptiveLine(it * 30f, (it + 1) * 30f, listOf("chord$it")) }

    @Test fun centersFourRenderedLinesAndFollowsScroll() {
        val window = adaptiveWindow(lines, 0f, 300f, 120f)!!
        assertEquals(listOf("chord3", "chord4", "chord5", "chord6"), window.chords)
        assertEquals(90f, window.top, 0.01f)
        assertEquals(210f, window.bottom, 0.01f)
        assertEquals(listOf("chord7", "chord8"), window.upcoming)
        assertEquals(listOf("chord5", "chord6", "chord7", "chord8"),
            adaptiveWindow(lines, 120f, 300f, 120f)!!.chords)
    }

    @Test fun keepsTheBandStillWhileContentScrollsThroughIt() {
        val original = adaptiveWindow(lines, 0f, 300f, 120f)!!
        val shifted = lines.map { it.copy(top = it.top - 15f, bottom = it.bottom - 15f) }
        val scrolled = adaptiveWindow(shifted, 0f, 300f, 120f)!!
        assertEquals(original.top, scrolled.top, 0.01f)
        assertEquals(original.bottom, scrolled.bottom, 0.01f)
        assertEquals(listOf("chord3", "chord4", "chord5", "chord6", "chord7"), scrolled.chords)
    }

    @Test fun movesContinuouslyBetweenEdgeAndCenter() {
        val top = adaptiveWindow(lines, 0f, 300f, 120f, startWeight = 0.5f)!!
        val bottom = adaptiveWindow(lines, 0f, 300f, 120f, endWeight = 0.5f)!!
        assertEquals(45f, top.top, 0.01f)
        assertEquals(135f, bottom.top, 0.01f)
        assertEquals(120f, bottom.bottom - bottom.top, 0.01f)
        assertEquals(1f, adaptiveEdgeWeight(true, null, null), 0.01f)
        assertEquals(0.5f, adaptiveEdgeWeight(false, 50, 100), 0.01f)
        assertEquals(0f, adaptiveEdgeWeight(false, 100, 100), 0.01f)
        assertEquals(0f, adaptiveEdgeWeight(false, null, null), 0.01f)
    }

    @Test fun excludesObscuredLinesAndHandlesShortSections() {
        val window = adaptiveWindow(lines, 245f, 300f, 120f)!!
        assertEquals(listOf("chord8", "chord9"), window.chords)
        assertEquals(245f, window.top, 0.01f)
        assertNull(adaptiveWindow(lines, 300f, 350f, 120f))
    }

    @Test fun ordersWindowChordsFirstWithoutLosingAnyOthers() {
        assertEquals(listOf("G", "C", "Am", "Dm"), prioritizeChords(listOf("Am", "C", "Dm", "G"), listOf("G", "C", "unknown")) { it })
        assertEquals(listOf("Am", "C"), prioritizeChords(listOf("Am", "C"), emptyList()) { it })
        val repeated = listOf(AdaptiveLine(0f, 50f, listOf("C", "G")), AdaptiveLine(50f, 100f, listOf("C")))
        assertEquals(listOf("C", "G"), adaptiveWindow(repeated, 0f, 100f, 120f)!!.chords)
    }
    @Test fun anchorsToFirstFourLinesAtTheTopEvenWithHeaderSpace() {
        val shifted = lines.map { it.copy(top = it.top + 80f, bottom = it.bottom + 80f) }
        val window = adaptiveWindow(shifted, 60f, 380f, 120f, startWeight = 1f)!!
        assertEquals(80f, window.top, 0.01f)
        assertEquals(200f, window.bottom, 0.01f)
        assertEquals(listOf("chord0", "chord1", "chord2", "chord3"), window.chords)
    }

    @Test fun anchorsToLastFourLinesAtTheBottomEvenWithFooterSpace() {
        val window = adaptiveWindow(lines, 0f, 400f, 120f, endWeight = 1f)!!
        assertEquals(180f, window.top, 0.01f)
        assertEquals(300f, window.bottom, 0.01f)
        assertEquals(listOf("chord6", "chord7", "chord8", "chord9"), window.chords)
        assertEquals(emptyList<String>(), window.upcoming)
    }

    @Test fun shortContentIsClippedToReadableViewportAtBothEdges() {
        val window = adaptiveWindow(lines.take(2), 5f, 100f, 120f, startWeight = 1f, endWeight = 1f)!!
        assertEquals(5f, window.top, 0.01f)
        assertEquals(60f, window.bottom, 0.01f)
        assertEquals(listOf("chord0", "chord1"), window.chords)
    }

    @Test fun followsNewWindowOrderEvenWhenSameChordsWerePreviouslyReversed() {
        assertEquals(listOf("Am", "G", "C", "Dm"),
            adaptivePriority(listOf("Am", "G"), listOf("C", "Dm")))
        assertEquals(listOf("G", "Am", "Dm", "C"),
            adaptivePriority(listOf("G", "Am", "G"), listOf("Dm", "Am", "C")))
        assertEquals(listOf("G", "Am", "Dm", "C"),
            prioritizeChords(listOf("C", "Am", "Dm", "G"),
                adaptivePriority(listOf("G", "Am"), listOf("Dm", "C"))) { it })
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
        val window = adaptiveWindow(passage, 20f, 100f, 80f)!!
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

    @Test
    fun nearFitOnlyShrinksCardsByAFewPercent() {
        assertEquals(88, nearFitChordCardWidth(377, 90, 8))
        assertEquals(90, nearFitChordCardWidth(384, 90, 8))
        assertEquals(90, nearFitChordCardWidth(355, 90, 8))
        assertEquals(90, nearFitChordCardWidth(0, 90, 8))
        // Device pixel rounding is included in the decision.
        assertEquals(198, nearFitChordCardWidth(846, 203, 18))
    }

}
