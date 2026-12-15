package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.application.GoodsName
import io.github.wisdomkm.loafledger.core.application.RenameOutcome
import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class GoodsNameTest {
    private val store = MemoryBatchStore()
    private val events = mutableListOf<LogEvent>()
    private val goods = GoodsName(store, AppLogger { events += it })

    @Test
    fun theBarcodeCarriesTheNewNameOntoEveryDate() {
        store.insert(row("early", "徐园炖梨", "69275731533374", ShelfStatus.ON_SHELF))
        store.insert(row("later", "徐园炖梨", "69275731533374", ShelfStatus.ON_SHELF))
        store.insert(row("gone", "徐园炖梨", "69275731533374", ShelfStatus.REMOVED))
        store.insert(row("cake", "蛋糕", "6900000000001", ShelfStatus.ON_SHELF))
        val outcome = goods.rename("徐园炖梨", "炖梨", "req")
        assertTrue(outcome is RenameOutcome.Saved)
        assertEquals("炖梨", store.all().single { it.id == "early" }.productName)
        assertEquals("炖梨", store.all().single { it.id == "later" }.productName)
        assertEquals("炖梨", store.all().single { it.id == "gone" }.productName)
        assertEquals("蛋糕", store.all().single { it.id == "cake" }.productName)
        val logged = events.single()
        assertEquals("name_renamed", logged.event)
        assertEquals("3", logged.fields["count"])
        assertTrue(logged.fields.values.none { it.contains("徐园") || it.contains("6927") })
    }

    @Test
    fun aDifferentNameWithTheSameBarcodeFollows() {
        store.insert(row("kept", "徐园炖梨", "69275731533374", ShelfStatus.ON_SHELF))
        store.insert(row("drift", "炖梨饮料", "69275731533374", ShelfStatus.ON_SHELF))
        goods.rename("徐园炖梨", "炖梨", "req")
        assertEquals("炖梨", store.all().single { it.id == "drift" }.productName)
    }

    @Test
    fun renamingOntoAnExistingNameUsesThatProduct() {
        store.insert(row("bread", "面包", "69012341", ShelfStatus.ON_SHELF).copy(productId = "p-bread"))
        store.insert(row("cake", "蛋糕", "69012342", ShelfStatus.ON_SHELF).copy(productId = "p-cake"))
        val outcome = goods.rename("面包", "蛋糕", "req")
        assertTrue(outcome is RenameOutcome.Saved)
        val moved = store.all().single { it.id == "bread" }
        assertEquals("蛋糕", moved.productName)
        assertEquals("p-cake", moved.productId)
        assertEquals("69012341", moved.barcode)
    }

    @Test
    fun aBlankNameIsRejected() {
        store.insert(row("one", "徐园炖梨", "69275731533374", ShelfStatus.ON_SHELF))
        val outcome = goods.rename("徐园炖梨", "  ", "req") as RenameOutcome.Rejected
        assertEquals(RejectReason.BLANK_NAME, outcome.reason)
        assertEquals("徐园炖梨", store.all().single().productName)
    }

    private fun row(id: String, name: String, barcode: String, status: ShelfStatus): StoredBatch {
        return StoredBatch(
            id = id,
            productId = "p",
            productName = name,
            expiry = LocalDate.parse("2026-12-20"),
            quantity = 1,
            photoPath = "date.jpg",
            namePhotoPath = "front.jpg",
            stockedAt = Instant.parse("2026-12-14T00:00:00Z"),
            status = status,
            barcode = barcode,
            barcodePhotoPath = "code.jpg",
        )
    }
}
