package com.gbros.tabslite.ui.tab

import com.gbros.tabslite.data.chord.Instrument
import com.gbros.tabslite.data.tab.KeyChoices
import com.gbros.tabslite.data.tab.Tab
import kotlin.test.Test
import kotlin.test.assertEquals

class CapoTranspositionTest {
    private val tab = Tab(tabId = "test", songName = "Example", artistName = "Example", version = 1, capo = 3)
    private fun state(steps: Int, capo: Int = 3): TabUiState = TabUiState(
        tab = tab.copy(capo = capo),
        transpose = steps,
        keys = KeyChoices.of("{ch:C} {ch:G} {ch:Am}", "C", capo, steps, false, null),
        chords = TabChordsUiState(instrument = Instrument.Guitar),
    )

    @Test
    fun allTranspositionsUseTheUpstreamCapoForOriginalPitch() {
        for (capo in 0..11) {
            for (steps in -11..11) {
                val shown = state(steps, capo)
                assertEquals((capo - steps).mod(12), shown.displayedCapo)
                assertEquals(capo, (shown.displayedCapo + steps).mod(12))
                assertEquals(capo, shown.tab?.capo)
            }
        }
    }

    @Test
    fun pianoIgnoresGuitarCapoAndSourceMetadataRemainsUnchanged() {
        val guitar = state(1)
        assertEquals(2, guitar.displayedCapo)
        val piano = guitar.copy(chords = guitar.chords.copy(instrument = Instrument.Piano))
        assertEquals(0, piano.displayedCapo)
        assertEquals(3, piano.tab?.capo)
    }
}
