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
}
