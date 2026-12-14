package io.github.wisdomkm.loafledger.core.application

import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel

class ShelfEdit(
    private val store: BatchStore,
    private val logger: AppLogger,
) {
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

    fun markRemoved(batchId: String, requestId: String): RejectReason? {
        val updated = store.markRemoved(batchId)
        if (updated == null) {
            log(LogLevel.ERROR, "remove_missing", requestId, batchId)
            return RejectReason.NO_BATCH_TO_MERGE
        }
        log(LogLevel.INFO, "batch_removed", requestId, batchId)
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
