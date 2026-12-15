package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.application.BatchStore
import io.github.wisdomkm.loafledger.core.domain.ProductCodes
import io.github.wisdomkm.loafledger.core.domain.ReminderWindow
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
        if (current.productName == name) return current
        val existing = batches.values.firstOrNull { it.productName == name && it.productId != current.productId }?.productId
        val updated = current.copy(productName = name, productId = existing ?: current.productId)
        batches[batchId] = updated
        return updated
    }

    override fun setPhoto(batchId: String, slot: String, path: String): StoredBatch? {
        val current = batches[batchId] ?: return null
        if (path.isBlank()) return null
        when (slot) {
            "front" -> {
                batches.keys.toList().forEach { key ->
                    val row = batches.getValue(key)
                    if (row.productId == current.productId) batches[key] = row.copy(namePhotoPath = path)
                }
            }
            "date" -> batches[batchId] = current.copy(photoPath = path)
            "barcode" -> batches[batchId] = current.copy(barcodePhotoPath = path)
            else -> return null
        }
        return batches[batchId]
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

    override fun findById(batchId: String): StoredBatch? = batches[batchId]

    override fun onShelf(): List<StoredBatch> {
        return batches.values.filter { it.status == ShelfStatus.ON_SHELF }
    }

    override fun latestByBarcode(code: String): StoredBatch? = ProductCodes.latest(batches.values.toList(), code)

    override fun findOnShelfByBarcode(code: String, expiry: LocalDate): StoredBatch? {
        val key = ProductCodes.normalize(code)
        if (key.isEmpty()) return null
        return onShelf()
            .filter { it.expiry == expiry && ProductCodes.normalize(it.barcode) == key }
            .minByOrNull { it.stockedAt }
    }

    override fun nextReminderWindow(now: Instant): ReminderWindow {
        val open = onShelf().filter { it.reminderAt != null && !it.reminderSent }
        return ReminderWindow.partition(open, now)
    }

    override fun recentRemoved(limit: Int): List<StoredBatch> {
        return batches.values
            .filter { it.status == ShelfStatus.REMOVED }
            .sortedByDescending { it.stockedAt }
            .take(limit)
    }

    override fun clearRemoved(): Int {
        val gone = batches.filterValues { it.status == ShelfStatus.REMOVED }.keys.toList()
        gone.forEach { batches.remove(it) }
        return gone.size
    }

    override fun restoreToShelf(batchId: String): StoredBatch? {
        val current = batches[batchId] ?: return null
        if (current.status != ShelfStatus.REMOVED) return null
        val updated = current.copy(status = ShelfStatus.ON_SHELF, reminderSent = false)
        batches[batchId] = updated
        return updated
    }

    override fun renameAll(targetIds: Set<String>, newName: String): Int {
        var changed = 0
        targetIds.forEach { id ->
            val current = batches[id] ?: return@forEach
            if (current.productName == newName) return@forEach
            if (setName(id, newName) != null) changed += 1
        }
        return changed
    }

    override fun rowsNamed(name: String): List<StoredBatch> {
        return batches.values.filter { it.productName == name }
    }

    override fun rowsCoded(code: String): List<StoredBatch> {
        val key = ProductCodes.normalize(code)
        if (key.isEmpty()) return emptyList()
        return batches.values.filter { ProductCodes.normalize(it.barcode) == key }
    }

    override fun productNames(): List<String> = batches.values.map { it.productName }.distinct()
}
