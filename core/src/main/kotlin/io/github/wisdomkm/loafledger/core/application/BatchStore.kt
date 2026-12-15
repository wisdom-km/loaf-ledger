package io.github.wisdomkm.loafledger.core.application

import io.github.wisdomkm.loafledger.core.domain.ReminderWindow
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

    /** `slot` is front, date, or barcode. front updates every batch of that product. */
    fun setPhoto(batchId: String, slot: String, path: String): StoredBatch?

    fun markRemoved(batchId: String): StoredBatch?

    fun recentRemoved(limit: Int = 50): List<StoredBatch>

    /** Deletes removed batches and products left with no batch. Does not touch photo files or on-shelf rows. */
    fun clearRemoved(): Int

    fun restoreToShelf(batchId: String): StoredBatch?

    fun setReminder(
        batchId: String,
        at: Instant?,
        sent: Boolean,
        sound: String,
        vibrate: Boolean,
    ): StoredBatch?

    fun all(): List<StoredBatch>

    fun findById(batchId: String): StoredBatch?

    fun onShelf(): List<StoredBatch>

    fun latestByBarcode(code: String): StoredBatch?

    fun findOnShelfByBarcode(code: String, expiry: LocalDate): StoredBatch?

    fun nextReminderWindow(now: Instant): ReminderWindow

    /** One transaction. Returns how many targeted batches changed name. Orphan products are removed. */
    fun renameAll(targetIds: Set<String>, newName: String): Int

    fun rowsNamed(name: String): List<StoredBatch>

    fun rowsCoded(code: String): List<StoredBatch>

    fun productNames(): List<String>
}
