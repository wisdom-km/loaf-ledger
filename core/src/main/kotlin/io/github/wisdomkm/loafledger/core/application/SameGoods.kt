package io.github.wisdomkm.loafledger.core.application

import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import java.time.Instant
import java.time.LocalDate

sealed interface ReviseOutcome {
    data class Saved(val batchId: String, val merged: Boolean, val dateChanged: Boolean) : ReviseOutcome

    data class Rejected(val reason: RejectReason) : ReviseOutcome
}

/** Another date of a product already on the shelf, using the photos already stored. */
class SameGoods(
    private val store: BatchStore,
    private val logger: AppLogger,
) {
    fun addDate(
        sourceId: String,
        expiry: LocalDate,
        quantity: Int,
        newId: String,
        now: Instant,
        requestId: String,
    ): ReviseOutcome {
        if (quantity < 1) return reject("revise_rejected", requestId, sourceId)
        val source = onShelf(sourceId) ?: return reject("revise_missing", requestId, sourceId)
        val existing = store.findOnShelf(source.productName, expiry)
        if (existing != null) {
            val updated = store.setQuantity(existing.id, existing.quantity + quantity)
                ?: return reject("revise_missing", requestId, existing.id)
            log("same_date_merged", requestId, updated.id, quantity)
            return ReviseOutcome.Saved(updated.id, merged = true, dateChanged = false)
        }
        val batch = source.copy(
            id = newId,
            expiry = expiry,
            quantity = quantity,
            photoPath = source.photoPath.ifBlank { source.namePhotoPath },
            namePhotoPath = source.namePhotoPath.ifBlank { source.photoPath },
            stockedAt = now,
            status = ShelfStatus.ON_SHELF,
            reminderAt = null,
            reminderSent = false,
        )
        store.insert(batch)
        log("same_date_added", requestId, newId, quantity)
        return ReviseOutcome.Saved(newId, merged = false, dateChanged = true)
    }

    fun edit(batchId: String, expiry: LocalDate, quantity: Int, requestId: String): ReviseOutcome {
        if (quantity < 1) return reject("revise_rejected", requestId, batchId)
        val current = onShelf(batchId) ?: return reject("revise_missing", requestId, batchId)
        if (current.expiry == expiry) {
            val updated = store.setQuantity(current.id, quantity) ?: return reject("revise_missing", requestId, batchId)
            log("batch_revised", requestId, updated.id, quantity)
            return ReviseOutcome.Saved(updated.id, merged = false, dateChanged = false)
        }
        val other = store.findOnShelf(current.productName, expiry)
        if (other != null && other.id != current.id) {
            val updated = store.setQuantity(other.id, other.quantity + quantity)
                ?: return reject("revise_missing", requestId, other.id)
            store.markRemoved(current.id)
            log("same_date_merged", requestId, updated.id, quantity)
            return ReviseOutcome.Saved(updated.id, merged = true, dateChanged = false)
        }
        val updated = store.setExpiryAndQuantity(current.id, expiry, quantity)
            ?: return reject("revise_missing", requestId, batchId)
        log("batch_revised", requestId, updated.id, quantity)
        return ReviseOutcome.Saved(updated.id, merged = false, dateChanged = true)
    }

    private fun onShelf(batchId: String): StoredBatch? {
        val row = store.findById(batchId) ?: return null
        return row.takeIf { it.status == ShelfStatus.ON_SHELF }
    }

    private fun reject(event: String, requestId: String, batchId: String): ReviseOutcome.Rejected {
        log(event, requestId, batchId, 0)
        val reason = if (event == "revise_rejected") RejectReason.BAD_QUANTITY else RejectReason.NO_BATCH_TO_MERGE
        return ReviseOutcome.Rejected(reason)
    }

    private fun log(event: String, requestId: String, batchId: String, quantity: Int) {
        logger.log(
            LogEvent(
                level = if (event.endsWith("rejected") || event.endsWith("missing")) LogLevel.ERROR else LogLevel.INFO,
                event = event,
                requestId = requestId,
                module = "shelf",
                fields = mapOf("batch_id" to batchId, "quantity" to quantity.toString()),
            ),
        )
    }
}
