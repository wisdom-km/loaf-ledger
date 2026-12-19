package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.PullCause
import io.github.wisdomkm.loafledger.core.domain.PullCauses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PullCauseTest {
    private val today = LocalDate.of(2026, 12, 19)

    @Test
    fun expiredWhenOverdueTodayOrStillInsideTheSoonWindow() {
        assertEquals(PullCause.EXPIRED, PullCauses.choose(today.minusDays(1), today, 3))
        assertEquals(PullCause.EXPIRED, PullCauses.choose(today, today, 3))
        assertEquals(PullCause.EXPIRED, PullCauses.choose(today.plusDays(1), today, 3))
        assertEquals(PullCause.EXPIRED, PullCauses.choose(today.plusDays(3), today, 3))
    }

    @Test
    fun soldWhenTheBandIsLater() {
        assertEquals(PullCause.SOLD, PullCauses.choose(today.plusDays(10), today, 3))
    }

    @Test
    fun chooseFollowsTheLiveSoonWindow() {
        val day = today.plusDays(5)
        assertEquals(PullCause.SOLD, PullCauses.choose(day, today, 3))
        assertEquals(PullCause.EXPIRED, PullCauses.choose(day, today, 7))
    }

    @Test
    fun tokenRoundTripKeepsTheWordAndDropsTheClock() {
        assertEquals("expired", PullCauses.token(PullCause.EXPIRED))
        assertEquals("sold", PullCauses.token(PullCause.SOLD))
        assertEquals(PullCause.SOLD, PullCauses.parse("sold"))
        assertEquals(PullCause.EXPIRED, PullCauses.parse("expired|1700000000000"))
        assertEquals(1700000000000L, PullCauses.atMillis("expired|1700000000000"))
        assertNull(PullCauses.atMillis("expired"))
        assertNull(PullCauses.parse("bread"))
        assertEquals("到期下架", PullCauses.label(PullCause.EXPIRED))
        assertEquals("卖完下架", PullCauses.label(PullCause.SOLD))
    }
}
