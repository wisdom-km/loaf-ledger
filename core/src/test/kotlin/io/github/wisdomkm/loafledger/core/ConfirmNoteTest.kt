package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.ConfirmNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ConfirmNoteTest {
    @Test
    fun namesTheMissingDateAndTheMatchedFields() {
        val text = ConfirmNote.say("69275731533374", "徐园炖梨", "", "徐园炖梨")
        assertEquals("到期日没认出来。条码、品名已经对上以前记过的：徐园炖梨。把到期日填上再入库。", text)
        assertFalse(text.contains("编号"))
    }

    @Test
    fun saysEverythingMatched() {
        val text = ConfirmNote.say("69275731533374", "徐园炖梨", "20261220", "徐园炖梨")
        assertEquals("条码、品名、到期日都对上了：徐园炖梨。", text)
    }

    @Test
    fun saysANewCodeWasRead() {
        val text = ConfirmNote.say("69275731533374", "徐园炖梨", "20261220", null)
        assertEquals("这是新条码。核对品名和到期日后再入库。", text)
    }

    @Test
    fun namesAMissingBarcode() {
        val text = ConfirmNote.say("", "徐园炖梨", "20261220", null)
        assertEquals("条码没认出来。品名、到期日已经核对上了。把条码填上再入库。", text)
    }
}
