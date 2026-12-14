package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.application.ReviseOutcome
import io.github.wisdomkm.loafledger.core.application.SameGoods
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class SameGoodsTest {
    private val store = MemoryBatchStore()
    private val goods = SameGoods(store, AppLogger { _: LogEvent -> })
    private val now = Instant.parse("2026-12-15T02:00:00Z")

    @Test
    fun anotherDateReusesTheStoredPhotos() {
        store.insert(sample("old", LocalDate.parse("2025-12-23"), 2))
        val outcome = goods.addDate("old", LocalDate.parse("2026-12-23"), 1, "new", now, "req") as ReviseOutcome.Saved
        val added = store.all().single { it.id == "new" }
        assertEquals("new", outcome.batchId)
        assertEquals(false, outcome.merged)
        assertEquals(true, outcome.dateChanged)
        assertEquals("荔枝珍珍", added.productName)
        assertEquals("front.jpg", added.namePhotoPath)
        assertEquals("date.jpg", added.photoPath)
        assertEquals("code.jpg", added.barcodePhotoPath)
        assertEquals("6901234567890", added.barcode)
        assertEquals(1, added.quantity)
        assertNull(added.reminderAt)
    }

    @Test
    fun theSameDayAddsOntoTheBatchAlreadyThere() {
        store.insert(sample("old", LocalDate.parse("2026-12-23"), 1))
        val outcome = goods.addDate("old", LocalDate.parse("2026-12-23"), 2, "unused", now, "req") as ReviseOutcome.Saved
        assertEquals("old", outcome.batchId)
        assertTrue(outcome.merged)
        assertEquals(3, store.all().single().quantity)
    }

    @Test
    fun movingOntoAnExistingDayMergesAndTakesThisOneOff() {
        store.insert(sample("early", LocalDate.parse("2025-12-23"), 2))
        store.insert(sample("later", LocalDate.parse("2026-12-23"), 1))
        val outcome = goods.edit("early", LocalDate.parse("2026-12-23"), 2, "req") as ReviseOutcome.Saved
        assertEquals("later", outcome.batchId)
        assertTrue(outcome.merged)
        val rows = store.all()
        assertEquals(3, rows.single { it.id == "later" }.quantity)
        assertEquals(ShelfStatus.REMOVED, rows.single { it.id == "early" }.status)
    }

    @Test
    fun aNewDateKeepsTheSameBatchAndCountCanChangeWithIt() {
        store.insert(sample("cake", LocalDate.parse("2026-12-17"), 1))
        val outcome = goods.edit("cake", LocalDate.parse("2026-12-20"), 4, "req") as ReviseOutcome.Saved
        val row = store.all().single()
        assertEquals(true, outcome.dateChanged)
        assertEquals(LocalDate.parse("2026-12-20"), row.expiry)
        assertEquals(4, row.quantity)
        assertEquals("front.jpg", row.namePhotoPath)
    }

    @Test
    fun rejectsAZeroCount() {
        store.insert(sample("old", LocalDate.parse("2026-12-23"), 1))
        val outcome = goods.addDate("old", LocalDate.parse("2026-12-30"), 0, "new", now, "req")
        assertTrue(outcome is ReviseOutcome.Rejected)
        assertEquals(1, store.all().size)
    }

    private fun sample(id: String, expiry: LocalDate, quantity: Int): StoredBatch {
        return StoredBatch(
            id = id,
            productId = "p",
            productName = "荔枝珍珍",
            expiry = expiry,
            quantity = quantity,
            photoPath = "date.jpg",
            namePhotoPath = "front.jpg",
            stockedAt = Instant.parse("2026-12-14T00:00:00Z"),
            status = ShelfStatus.ON_SHELF,
            barcode = "6901234567890",
            barcodePhotoPath = "code.jpg",
        )
    }
}
