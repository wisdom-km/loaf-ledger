package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.application.CommitResult
import io.github.wisdomkm.loafledger.core.application.PrepareResult
import io.github.wisdomkm.loafledger.core.application.StockIn
import io.github.wisdomkm.loafledger.core.application.StockInInput
import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    companion object {
        private const val CODE = "6901234567890"
    }

    @Test
    fun aRemovedBatchStillRemembersTheBarcode() {
        store.insert(prior().copy(status = ShelfStatus.REMOVED))
        val ready = stockIn.prepare(sample(name = "新名字")) as PrepareResult.Ready
        assertEquals("荔枝珍珍", ready.name)
        assertEquals(CODE, ready.barcode)
        val saved = stockIn.commit(ready, addToExisting = false) as CommitResult.Saved
        val row = store.all().single { it.id == saved.batchId }
        assertEquals(CODE, row.barcode)
        assertEquals("code.jpg", row.barcodePhotoPath)
    }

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
        val again = commit(
            sample(quantity = 2, photoPath = "b.jpg", namePhotoPath = "bn.jpg"),
            addToExisting = true,
        ) as CommitResult.Saved
        assertEquals(true, again.merged)
        assertEquals(6, again.quantity)
        assertEquals(1, store.all().size)
        assertEquals("b.jpg", store.all().single().photoPath)
        assertEquals("bn.jpg", store.all().single().namePhotoPath)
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
    fun rejectsWhenEitherPhotoIsMissing() {
        val result = stockIn.prepare(sample(namePhotoPath = " ")) as PrepareResult.Rejected
        assertEquals(RejectReason.BLANK_PHOTO, result.reason)
    }

    @Test
    fun barcodeKeepsTheStoredNameWhenTheReadingDiffers() {
        store.insert(prior())
        val ready = stockIn.prepare(
            sample(name = "荔枝味汽水", barcode = CODE, namePhotoPath = " "),
        ) as PrepareResult.Ready
        assertEquals("荔枝珍珍", ready.name)
        assertEquals("front.jpg", ready.namePhotoPath)
        assertNotNull(ready.existing)
    }

    @Test
    fun anEditedNameOverridesTheStoredBarcodeName() {
        store.insert(prior())
        val ready = stockIn.prepare(
            sample(name = "荔枝珍珍罐装", barcode = CODE, acceptReadName = true),
        ) as PrepareResult.Ready
        assertEquals("荔枝珍珍罐装", ready.name)
    }

    @Test
    fun sameBarcodeAndANewExpiryReusesTheStoredNameAndFront() {
        store.insert(prior())
        val ready = stockIn.prepare(
            sample(
                name = "荔枝",
                barcode = CODE,
                expiry = LocalDate.parse("2026-12-20"),
                namePhotoPath = " ",
            ),
        ) as PrepareResult.Ready
        assertNull(ready.existing)
        assertEquals("荔枝珍珍", ready.name)
        assertEquals("front.jpg", ready.namePhotoPath)
        commit(sample(
            name = "荔枝",
            barcode = CODE,
            expiry = LocalDate.parse("2026-12-20"),
            namePhotoPath = " ",
        ), addToExisting = false)
        val created = store.all().maxBy { it.stockedAt }
        assertEquals("荔枝珍珍", created.productName)
        assertEquals(CODE, created.barcode)
        assertEquals("front.jpg", created.namePhotoPath)
    }

    @Test
    fun aNewBarcodeMergesWhenTheNameAlreadyMatchesAndKeepsTheCode() {
        store.insert(prior(barcode = ""))
        val ready = stockIn.prepare(sample(name = "荔枝珍珍", barcode = CODE)) as PrepareResult.Ready
        assertNotNull(ready.existing)
        commit(sample(name = "荔枝珍珍", barcode = CODE, photoPath = "new-date.jpg"), addToExisting = true)
        val row = store.all().single()
        assertEquals(CODE, row.barcode)
        assertEquals("new-date.jpg", row.photoPath)
    }

    @Test
    fun rejectsABlankBarcode() {
        val result = stockIn.prepare(sample(barcode = " ")) as PrepareResult.Rejected
        assertEquals(RejectReason.BLANK_BARCODE, result.reason)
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
        namePhotoPath: String = "an.jpg",
        barcode: String = CODE,
        acceptReadName: Boolean = false,
    ): StockInInput {
        return StockInInput(
            requestId = "req-1",
            productName = name,
            expiry = expiry,
            quantity = quantity,
            photoPath = photoPath,
            namePhotoPath = namePhotoPath,
            barcode = barcode,
            barcodePhotoPath = "code.jpg",
            acceptReadName = acceptReadName,
        )
    }

    private fun prior(
        expiry: LocalDate = LocalDate.parse("2026-12-16"),
        barcode: String = CODE,
    ): StoredBatch {
        return StoredBatch(
            id = "old",
            productId = "p-lychee",
            productName = "荔枝珍珍",
            expiry = expiry,
            quantity = 1,
            photoPath = "date-old.jpg",
            namePhotoPath = "front.jpg",
            stockedAt = Instant.parse("2026-12-01T00:00:00Z"),
            status = ShelfStatus.ON_SHELF,
            barcode = barcode,
        )
    }

    private fun commit(input: StockInInput, addToExisting: Boolean): CommitResult {
        val ready = stockIn.prepare(input) as PrepareResult.Ready
        return stockIn.commit(ready, addToExisting)
    }
}
