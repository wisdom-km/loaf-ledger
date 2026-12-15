package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.ShelfCodes
import org.junit.Assert.assertEquals
import org.junit.Test

class ShelfCodesTest {
    @Test
    fun shortNumbersMapBackAndARealIdIsLeftAlone() {
        val codes = ShelfCodes()
        val first = "11111111-1111-1111-1111-111111111111"
        val second = "22222222-2222-2222-2222-222222222222"
        assertEquals("1", codes.label(first))
        assertEquals("2", codes.label(second))
        assertEquals("1", codes.label(first))
        assertEquals(first, codes.resolve("1"))
        assertEquals(first, codes.resolve("id=1"))
        assertEquals(first, codes.resolve("#1"))
        assertEquals(second, codes.resolve(second))
        assertEquals("", codes.resolve(""))
    }
}
