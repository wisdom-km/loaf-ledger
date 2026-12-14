package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.application.CommitResult
import io.github.wisdomkm.loafledger.core.application.PrepareResult
import io.github.wisdomkm.loafledger.core.application.StockIn
import io.github.wisdomkm.loafledger.core.application.StockInInput
import io.github.wisdomkm.loafledger.core.domain.RejectReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class StockInTest {
    private val store = MemoryBatchStore()
    private val logger = MemoryLogger()
    private var ids = 0
    private val stockIn = StockIn(
        store = store,
        newId = { "id-${++ids}" },
        clock = { Instant.parse("2026-12-14T02:00:00Z") },
        logger = logger,
    )

    @Test
    fun savesANewBatchWhenTheNameAndDateAreNew() {
        val saved = commit(sample(), addToExisting = false) as CommitResult.Saved
        assertEquals(false, saved.merged)
        assertEquals(4, saved.quantity)
        assertEquals(1, store.all().size)
    }

    @Test
    fun addsQuantityWhenTheOwnerChoosesTheOpenBatch() {
        commit(sample(), addToExisting = false)
        val again = commit(sample(quantity = 2, photoPath = "b.jpg"), addToExisting = true) as CommitResult.Saved
        assertEquals(true, again.merged)
        assertEquals(6, again.quantity)
        assertEquals(1, store.all().size)
        assertEquals("b.jpg", store.all().single().photoPath)
    }

    @Test
    fun opensAnotherBatchWhenTheOwnerDeclinesTheMerge() {
        commit(sample(), addToExisting = false)
        commit(sample(quantity = 1), addToExisting = false)
        assertEquals(2, store.all().size)
    }

    @Test
    fun opensANewBatchWhenTheExpiryDiffers() {
        commit(sample(), addToExisting = false)
        val ready = stockIn.prepare(sample(expiry = LocalDate.parse("2026-12-18"))) as PrepareResult.Ready
        assertNull(ready.existing)
    }

    @Test
    fun rejectsABlankNameAndLogsTheRequestId() {
        val result = stockIn.prepare(sample(name = "  ")) as PrepareResult.Rejected
        assertEquals(RejectReason.BLANK_NAME, result.reason)
        val event = logger.events.single()
        assertEquals("stock_in_rejected", event.event)
        assertEquals("req-1", event.requestId)
        assertEquals("BLANK_NAME", event.fields["reason"])
    }

    private fun sample(
        name: String = " 原味 吐司 ",
        expiry: LocalDate = LocalDate.parse("2026-12-16"),
        quantity: Int = 4,
        photoPath: String = "a.jpg",
    ): StockInInput {
        return StockInInput(
            requestId = "req-1",
            productName = name,
            expiry = expiry,
            quantity = quantity,
            photoPath = photoPath,
        )
    }

    private fun commit(input: StockInInput, addToExisting: Boolean): CommitResult {
        val ready = stockIn.prepare(input) as PrepareResult.Ready
        return stockIn.commit(ready, addToExisting)
    }
}
