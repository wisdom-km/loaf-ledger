package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class BatchQueryTest {
    private val now = Instant.parse("2026-12-15T12:00:00Z")
    private val store = MemoryBatchStore()

    @Test
    fun lookupsUseTheMatchingRowAndSkipANameThatAlreadyMatches() {
        store.insert(row("same", "面包", "69012341", ShelfStatus.ON_SHELF, "2026-12-20", "2026-12-14T08:00:00Z"))
        store.insert(row("on", "面包", "69012341", ShelfStatus.ON_SHELF, "2026-12-20", "2026-12-14T09:00:00Z", now.minusSeconds(60)))
        store.insert(row("gone", "蛋糕", "69012341", ShelfStatus.REMOVED, "2026-12-20", "2026-12-14T10:00:00Z", now.minusSeconds(30)))
        store.insert(row("later", "荔枝", "69012342", ShelfStatus.ON_SHELF, "2026-12-21", "2026-12-14T11:00:00Z", now.plusSeconds(3600)))

        assertEquals("on", store.findById("on")?.id)
        assertNull(store.findById("missing"))
        assertEquals(listOf("same", "on", "later"), store.onShelf().map { it.id })
        assertEquals("gone", store.latestByBarcode("69012341")?.id)
        assertEquals("same", store.findOnShelfByBarcode("69012341", LocalDate.parse("2026-12-20"))?.id)
        val window = store.nextReminderWindow(now)
        assertEquals(listOf("on"), window.due.map { it.id })
        assertEquals(now.plusSeconds(3600), window.nextAt)
        assertEquals(1, store.renameAll(setOf("on", "later", "missing"), "荔枝"))
        assertEquals("荔枝", store.findById("on")?.productName)
        assertEquals("荔枝", store.findById("later")?.productName)
    }

    private fun row(
        id: String,
        name: String,
        barcode: String,
        status: ShelfStatus,
        expiry: String,
        stockedAt: String,
        reminderAt: Instant? = null,
    ): StoredBatch {
        return StoredBatch(
            id = id,
            productId = "p-$id",
            productName = name,
            expiry = LocalDate.parse(expiry),
            quantity = 1,
            photoPath = "date.jpg",
            stockedAt = Instant.parse(stockedAt),
            status = status,
            reminderAt = reminderAt,
            barcode = barcode,
        )
    }
}
