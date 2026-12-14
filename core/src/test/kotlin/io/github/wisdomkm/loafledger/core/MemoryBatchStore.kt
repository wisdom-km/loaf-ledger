package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.application.BatchStore
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.Instant
import java.time.LocalDate

class MemoryBatchStore : BatchStore {
    private val batches = linkedMapOf<String, StoredBatch>()

    override fun productId(name: String): String? {
        return batches.values.firstOrNull { it.productName == name }?.productId
    }

    override fun findOnShelf(name: String, expiry: LocalDate): StoredBatch? {
        return batches.values
            .filter { it.status == ShelfStatus.ON_SHELF && it.productName == name && it.expiry == expiry }
            .minByOrNull { it.stockedAt }
    }

    override fun insert(batch: StoredBatch) {
        batches[batch.id] = batch
    }

    override fun addQuantity(
        batchId: String,
        add: Int,
        photoPath: String,
        namePhotoPath: String,
        barcode: String,
        barcodePhotoPath: String,
    ): StoredBatch? {
        val current = batches[batchId] ?: return null
        if (current.status != ShelfStatus.ON_SHELF) return null
        val updated = current.copy(
            quantity = current.quantity + add,
            photoPath = photoPath,
            namePhotoPath = namePhotoPath,
            barcode = barcode.ifBlank { current.barcode },
            barcodePhotoPath = barcodePhotoPath.ifBlank { current.barcodePhotoPath },
        )
        batches[batchId] = updated
        return updated
    }

    override fun setQuantity(batchId: String, quantity: Int): StoredBatch? {
        val current = batches[batchId] ?: return null
        if (current.status != ShelfStatus.ON_SHELF) return null
        val updated = current.copy(quantity = quantity)
        batches[batchId] = updated
        return updated
    }

    override fun setName(batchId: String, name: String): StoredBatch? {
        val current = batches[batchId] ?: return null
        val updated = current.copy(productName = name)
        batches[batchId] = updated
        return updated
    }

    override fun setExpiryAndQuantity(batchId: String, expiry: LocalDate, quantity: Int): StoredBatch? {
        val current = batches[batchId] ?: return null
        if (current.status != ShelfStatus.ON_SHELF) return null
        val updated = current.copy(expiry = expiry, quantity = quantity)
        batches[batchId] = updated
        return updated
    }

    override fun setReminder(
        batchId: String,
        at: Instant?,
        sent: Boolean,
        sound: String,
        vibrate: Boolean,
    ): StoredBatch? {
        val current = batches[batchId] ?: return null
        val updated = current.copy(
            reminderAt = at,
            reminderSent = sent,
            reminderSound = sound,
            reminderVibrate = vibrate,
        )
        batches[batchId] = updated
        return updated
    }

    override fun markRemoved(batchId: String): StoredBatch? {
        val current = batches[batchId] ?: return null
        val updated = current.copy(status = ShelfStatus.REMOVED)
        batches[batchId] = updated
        return updated
    }

    override fun all(): List<StoredBatch> = batches.values.toList()
}
