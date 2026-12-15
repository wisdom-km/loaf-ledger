package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.application.ShelfEdit
import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class RestoreShelfTest {
    private val store = MemoryBatchStore()
    private val events = mutableListOf<LogEvent>()
    private val edit = ShelfEdit(store, AppLogger { events += it })

    @Test
    fun puttingARemovedBatchBackLogsBatchRestored() {
        store.insert(batch("cake", ShelfStatus.REMOVED))
        assertNull(edit.restoreBatch("cake", "req-1"))
        val back = store.findById("cake")
        assertEquals(ShelfStatus.ON_SHELF, back?.status)
        assertFalse(back!!.reminderSent)
        val logged = events.single()
        assertEquals("batch_restored", logged.event)
        assertEquals("req-1", logged.requestId)
        assertEquals("cake", logged.fields["batch_id"])
        assertFalse(logged.fields.values.any { it.contains("面包") })
    }

    @Test
    fun aMissingBatchIsNotRestored() {
        val reason = edit.restoreBatch("missing", "req-2")
        assertEquals(RejectReason.NO_BATCH_TO_MERGE, reason)
        assertEquals("batch_restore_failed", events.single().event)
        assertEquals("missing", events.single().fields["batch_id"])
    }

    private fun batch(id: String, status: ShelfStatus): StoredBatch {
        return StoredBatch(
            id = id,
            productId = "p",
            productName = "面包",
            expiry = LocalDate.parse("2026-12-16"),
            quantity = 2,
            photoPath = "a.jpg",
            stockedAt = Instant.parse("2026-12-15T00:00:00Z"),
            status = status,
            reminderSent = true,
        )
    }
}
