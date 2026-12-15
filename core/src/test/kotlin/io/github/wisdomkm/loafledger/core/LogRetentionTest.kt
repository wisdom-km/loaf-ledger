package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.kernel.LogRetention
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LogRetentionTest {
    @Test
    fun onlyTodayAndYesterdayStay() {
        val today = LocalDate.parse("2026-12-15")
        val names = listOf(
            "loaf-ledger-2026-12-15.log",
            "loaf-ledger-2026-12-14.log",
            "loaf-ledger-2026-12-13.log",
            "loaf-ledger.log",
            "loaf-ledger.log.1",
            "notes.txt",
        )
        assertEquals(
            listOf("loaf-ledger-2026-12-13.log", "loaf-ledger.log", "loaf-ledger.log.1"),
            LogRetention.expiredFiles(names, today),
        )
    }

    @Test
    fun yesterdayThenTodayKeepsTheNewestThree() {
        assertEquals(listOf("y2", "t1", "t2"), LogRetention.lastLines(listOf("y1", "y2"), listOf("t1", "t2"), 3))
        assertEquals(listOf("t1", "t2", "t3"), LogRetention.lastLines(listOf("y1", "y2"), listOf("t1", "t2", "t3"), 3))
        assertTrue(LogRetention.lastLines(listOf("y1"), emptyList(), 0).isEmpty())
    }
}
