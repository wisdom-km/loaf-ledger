package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.ExpiryMarks
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ExpiryMarkTest {
    private val today = LocalDate.of(2026, 12, 19)

    @Test
    fun overdueTodayAndTomorrowUseTheShortWords() {
        assertEquals("已过期 1 天", ExpiryMarks.label(today.minusDays(1), today))
        assertEquals("已过期 3 天", ExpiryMarks.label(today.minusDays(3), today))
        assertEquals("今天下架", ExpiryMarks.label(today, today))
        assertEquals("明天到期", ExpiryMarks.label(today.plusDays(1), today))
    }

    @Test
    fun insideTheWindowCountsDownAndLaterStaysLater() {
        assertEquals("剩 4 天", ExpiryMarks.label(today.plusDays(4), today, 7))
        assertEquals("更晚", ExpiryMarks.label(today.plusDays(4), today, 3))
        assertEquals("更晚", ExpiryMarks.label(today.plusDays(20), today, 7))
    }
}
