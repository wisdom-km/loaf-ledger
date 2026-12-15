package io.github.wisdomkm.loafledger.core.application

import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import java.time.Instant

class ShelfEdit(
    private val store: BatchStore,
    private val logger: AppLogger,
) {
    fun sellOne(batchId: String, quantity: Int, requestId: String): RejectReason? {
        if (quantity <= 1) return markRemoved(batchId, requestId)
        return setQuantity(batchId, quantity - 1, requestId)
    }

    fun setQuantity(batchId: String, quantity: Int, requestId: String): RejectReason? {
        if (quantity < 1) {
            log(LogLevel.ERROR, "quantity_rejected", requestId, batchId)
            return RejectReason.BAD_QUANTITY
        }
        val updated = store.setQuantity(batchId, quantity)
        if (updated == null) {
            log(LogLevel.ERROR, "quantity_missing", requestId, batchId)
            return RejectReason.NO_BATCH_TO_MERGE
        }
        log(LogLevel.INFO, "quantity_set", requestId, batchId)
        return null
    }

    fun setReminder(
        batchId: String,
        at: Instant?,
        requestId: String,
        sound: String,
        vibrate: Boolean,
    ): StoredBatch? {
        val updated = store.setReminder(batchId, at, sent = false, sound, vibrate)
        log(
            if (updated == null) LogLevel.ERROR else LogLevel.INFO,
            "reminder_set",
            requestId,
            batchId,
        )
        return updated
    }

    fun copyTone(batchId: String, sound: String, vibrate: Boolean) {
        val current = store.findById(batchId) ?: return
        if (current.reminderAt == null) return
        store.setReminder(batchId, current.reminderAt, current.reminderSent, sound, vibrate)
    }

    fun markReminderSent(batchId: String) {
        val current = store.findById(batchId) ?: return
        store.setReminder(batchId, current.reminderAt, sent = true, current.reminderSound, current.reminderVibrate)
    }

    fun markRemoved(batchId: String, requestId: String): RejectReason? {
        val updated = store.markRemoved(batchId)
        if (updated == null) {
            log(LogLevel.ERROR, "remove_missing", requestId, batchId)
            return RejectReason.NO_BATCH_TO_MERGE
        }
        log(LogLevel.INFO, "batch_removed", requestId, batchId)
        return null
    }

    fun clearRemoved(requestId: String): Int {
        val count = store.clearRemoved()
        logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "removed_cleared",
                requestId = requestId,
                module = "shelf",
                fields = mapOf("count" to count.toString()),
            ),
        )
        return count
    }

    fun restoreBatch(batchId: String, requestId: String): RejectReason? {
        val updated = store.restoreToShelf(batchId)
        if (updated == null) {
            log(LogLevel.ERROR, "batch_restore_failed", requestId, batchId)
            return RejectReason.NO_BATCH_TO_MERGE
        }
        log(LogLevel.INFO, "batch_restored", requestId, batchId)
        return null
    }

    private fun log(level: LogLevel, event: String, requestId: String, batchId: String) {
        logger.log(
            LogEvent(
                level = level,
                event = event,
                requestId = requestId,
                module = "shelf",
                fields = mapOf("batch_id" to batchId),
            ),
        )
    }
}
