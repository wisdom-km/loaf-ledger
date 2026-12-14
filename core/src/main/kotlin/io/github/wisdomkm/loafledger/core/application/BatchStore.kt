package io.github.wisdomkm.loafledger.core.application

import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.Instant
import java.time.LocalDate

interface BatchStore {
    fun productId(name: String): String?

    fun findOnShelf(name: String, expiry: LocalDate): StoredBatch?

    fun insert(batch: StoredBatch)

    fun addQuantity(
        batchId: String,
        add: Int,
        photoPath: String,
        namePhotoPath: String,
        barcode: String,
        barcodePhotoPath: String,
    ): StoredBatch?

    fun setQuantity(batchId: String, quantity: Int): StoredBatch?

    fun setExpiryAndQuantity(batchId: String, expiry: LocalDate, quantity: Int): StoredBatch?

    fun setName(batchId: String, name: String): StoredBatch?

    fun markRemoved(batchId: String): StoredBatch?

    fun setReminder(
        batchId: String,
        at: Instant?,
        sent: Boolean,
        sound: String,
        vibrate: Boolean,
    ): StoredBatch?

    fun all(): List<StoredBatch>
}
