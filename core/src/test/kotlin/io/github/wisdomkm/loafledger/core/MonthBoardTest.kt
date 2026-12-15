package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.MonthBoard
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class MonthBoardTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.parse("2026-12-15")

    @Test
    fun onePassMatchesMarksOnAndWatching() {
        val rows = listOf(
            batch("cake", "蛋糕", LocalDate.parse("2026-12-17"), Instant.parse("2026-12-16T12:00:00Z")),
            batch("bread", "面包", LocalDate.parse("2026-12-17"), null),
            batch("gone", "荔枝", LocalDate.parse("2026-12-17"), null, ShelfStatus.REMOVED),
            batch("today", "牛奶", today, null),
            batch("early", "点心", LocalDate.parse("2026-12-10"), null),
            batch("next", "果汁", LocalDate.parse("2027-01-02"), Instant.parse("2026-12-16T13:00:00Z")),
        )
        val shot = MonthBoard.snapshot(2026, 12, rows, zone, today)
        assertEquals(MonthBoard.marks(2026, 12, rows), shot.marks)
        val day = LocalDate.parse("2026-12-17")
        assertEquals(MonthBoard.on(day, rows), shot.expiringByDay[day])
        val bell = LocalDate.parse("2026-12-16")
        assertEquals(MonthBoard.watching(bell, rows, zone), shot.remindingByDay[bell])
        assertNull(shot.expiringByDay[LocalDate.parse("2027-01-02")])
        assertEquals(LocalDate.parse("2026-12-17"), shot.nearestStockedDay)
    }

    @Test
    fun aTiePicksTheEarlierDayAndSkipsToday() {
        val rows = listOf(
            batch("today", "牛奶", today, null),
            batch("early", "点心", LocalDate.parse("2026-12-10"), null),
            batch("late", "果汁", LocalDate.parse("2026-12-20"), null),
        )
        val shot = MonthBoard.snapshot(2026, 12, rows, zone, today)
        assertEquals(LocalDate.parse("2026-12-10"), shot.nearestStockedDay)
    }

    private fun batch(
        id: String,
        name: String,
        expiry: LocalDate,
        reminderAt: Instant?,
        status: ShelfStatus = ShelfStatus.ON_SHELF,
    ): StoredBatch {
        return StoredBatch(
            id = id,
            productId = "p",
            productName = name,
            expiry = expiry,
            quantity = 1,
            photoPath = "$id.jpg",
            stockedAt = Instant.parse("2026-12-14T00:00:00Z"),
            status = status,
            reminderAt = reminderAt,
        )
    }
}
