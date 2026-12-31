package com.gbros.tabslite.ui.tab

import com.gbros.tabslite.data.chord.Instrument
import com.gbros.tabslite.data.tab.Tab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CapoToggleTest {
    @Test
    fun removesCapoWithoutChangingOriginalSoundingKey() {
        for (capo in 1..11) {
            val steps = capoToggleTranspose(capo, 0)!!
            assertEquals(capo, steps)
            assertEquals(0, effectiveCapo(capo, steps))
            assertEquals(capo, steps + effectiveCapo(capo, steps))
            assertEquals(0, capoToggleTranspose(capo, steps))
        }
    }

    @Test
    fun recognizesEquivalentSavedTransposeAndRestoresWrittenArrangement() {
        assertEquals(0, effectiveCapo(3, -9))
        assertEquals(0, capoToggleTranspose(3, -9))
        assertEquals(3, effectiveCapo(3, 0))
        assertEquals(3, capoToggleTranspose(3, -2))
    }

    @Test
    fun stateUsesSavedTransposeForTheNoCapoShortcut() {
        val tab = Tab(tabId = "test", songName = "Example", artistName = "Example", version = 1, capo = 3)
        val original = TabUiState(tab = tab, chordNames = listOf("Em"), chords = TabChordsUiState(instrument = Instrument.Guitar))
        assertEquals(true, original.canToggleCapo)
        assertEquals(false, original.capoRemoved)
        val saved = original.copy(transpose = 3)
        assertEquals(true, saved.capoRemoved)
        assertEquals(0, saved.displayedCapo)
        assertEquals(3, saved.tab?.capo)
        assertEquals(false, original.copy(tab = tab.copy(capo = 0)).canToggleCapo)
        assertEquals(false, original.copy(isCopyFromPhone = true).canToggleCapo)
    }

    @Test
    fun leavesOtherManualTranspositionsAndCapoFreeSongsAlone() {
        assertEquals(3, effectiveCapo(3, 2))
        assertEquals(3, effectiveCapo(3, 4))
        assertEquals(0, effectiveCapo(0, 4))
        assertNull(capoToggleTranspose(0, 4))
        assertNull(capoToggleTranspose(12, 0))
    }
    @Test fun pianoStartsAtSoundingPitchAndNeverAddsCapoTwice() {
        assertEquals(0, initialPianoTranspose(3, 0))
        assertEquals(0, initialPianoTranspose(3, 3))
        assertEquals(0, initialPianoTranspose(3, -9))
        assertEquals(2, initialPianoTranspose(3, 2))
        assertEquals(-2, initialPianoTranspose(3, -2))
        assertEquals(4, initialPianoTranspose(0, 4))
    }

}
