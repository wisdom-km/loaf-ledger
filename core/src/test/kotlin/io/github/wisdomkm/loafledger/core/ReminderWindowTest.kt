package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.ReminderWindow
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ReminderWindowTest {
    @Test
    fun aWholeSecondReminderIsDueDuringTheFollowingMillisecond() {
        val stored = Instant.parse("2026-12-15T12:00:00Z")
        val now = Instant.parse("2026-12-15T12:00:00.050Z")
        val window = ReminderWindow.partition(listOf(batch(stored)), now)
        assertEquals(listOf("hour"), window.due.map { it.id })
        assertEquals(null, window.nextAt)
        assertTrue(stored.toString() > now.toString())
        assertTrue(stored.toString() <= ReminderWindow.sqlUpper(now))
    }

    @Test
    fun aFutureInstantInsideTheWideStringWindowIsNotDue() {
        val now = Instant.parse("2026-12-15T12:00:00.050Z")
        val future = Instant.parse("2026-12-15T12:00:01Z")
        val window = ReminderWindow.partition(listOf(batch(future)), now)
        assertTrue(window.due.isEmpty())
        assertEquals(future, window.nextAt)
        assertTrue(future.toString() <= ReminderWindow.sqlUpper(now))
    }

    private fun batch(at: Instant): StoredBatch {
        return StoredBatch(
            id = "hour",
            productId = "p",
            productName = "面包",
            expiry = LocalDate.parse("2026-12-16"),
            quantity = 1,
            photoPath = "a.jpg",
            stockedAt = Instant.parse("2026-12-15T00:00:00Z"),
            status = ShelfStatus.ON_SHELF,
            reminderAt = at,
        )
    }
}
