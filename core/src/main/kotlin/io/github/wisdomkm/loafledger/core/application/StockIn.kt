package io.github.wisdomkm.loafledger.core.application

import io.github.wisdomkm.loafledger.core.domain.NameText
import io.github.wisdomkm.loafledger.core.domain.OpenBatch
import io.github.wisdomkm.loafledger.core.domain.ProductCodes
import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import java.time.Instant
import java.time.LocalDate

data class StockInInput(
    val requestId: String,
    val productName: String,
    val expiry: LocalDate,
    val quantity: Int,
    val photoPath: String,
    val namePhotoPath: String,
    val barcode: String = "",
    val barcodePhotoPath: String = "",
    val acceptReadName: Boolean = false,
)

sealed class PrepareResult {
    data class Ready(
        val requestId: String,
        val name: String,
        val expiry: LocalDate,
        val quantity: Int,
        val photoPath: String,
        val namePhotoPath: String,
        val barcode: String,
        val barcodePhotoPath: String,
        val existing: OpenBatch?,
    ) : PrepareResult()

    data class Rejected(val reason: RejectReason) : PrepareResult()
}

sealed class CommitResult {
    data class Saved(val batchId: String, val quantity: Int, val merged: Boolean) : CommitResult()

    data class Rejected(val reason: RejectReason) : CommitResult()
}

class StockIn(
    private val store: BatchStore,
    private val newId: () -> String,
    private val clock: () -> Instant,
    private val logger: AppLogger,
) {
    fun prepare(input: StockInInput): PrepareResult {
        val code = ProductCodes.normalize(input.barcode)
        val prior = if (code.isEmpty()) null else ProductCodes.latest(store.all(), code)
        val typed = NameText.normalize(input.productName)
        val name = when {
            prior != null && !input.acceptReadName -> NameText.normalize(prior.productName)
            else -> typed
        }
        val front = input.namePhotoPath.trim().ifBlank {
            prior?.namePhotoPath?.trim().orEmpty().ifBlank { prior?.photoPath.orEmpty() }
        }
        val reason = when {
            code.isEmpty() -> RejectReason.BLANK_BARCODE
            name.isEmpty() -> RejectReason.BLANK_NAME
            input.quantity < 1 -> RejectReason.BAD_QUANTITY
            input.photoPath.isBlank() || front.isBlank() -> RejectReason.BLANK_PHOTO
            else -> null
        }
        if (reason != null) {
            reject(input.requestId, reason)
            return PrepareResult.Rejected(reason)
        }
        val byCode = store.all()
            .filter {
                it.status == ShelfStatus.ON_SHELF &&
                    it.expiry == input.expiry &&
                    ProductCodes.normalize(it.barcode) == code
            }
            .minByOrNull { it.stockedAt }
        val existing = byCode ?: store.findOnShelf(name, input.expiry)
        return PrepareResult.Ready(
            requestId = input.requestId,
            name = name,
            expiry = input.expiry,
            quantity = input.quantity,
            photoPath = input.photoPath,
            namePhotoPath = front,
            barcode = code,
            barcodePhotoPath = input.barcodePhotoPath,
            existing = existing?.let { OpenBatch(it.id, it.quantity) },
        )
    }

    fun commit(ready: PrepareResult.Ready, addToExisting: Boolean): CommitResult {
        if (addToExisting) {
            val open = ready.existing ?: return rejectCommit(ready.requestId)
            val updated = store.addQuantity(
                open.id,
                ready.quantity,
                ready.photoPath,
                ready.namePhotoPath,
                ready.barcode,
                ready.barcodePhotoPath,
            )
                ?: return rejectCommit(ready.requestId)
            saved(ready.requestId, "stock_in_merged", updated)
            return CommitResult.Saved(updated.id, updated.quantity, merged = true)
        }
        val productId = store.productId(ready.name) ?: newId()
        val batch = StoredBatch(
            id = newId(),
            productId = productId,
            productName = ready.name,
            expiry = ready.expiry,
            quantity = ready.quantity,
            photoPath = ready.photoPath,
            namePhotoPath = ready.namePhotoPath,
            stockedAt = clock(),
            status = ShelfStatus.ON_SHELF,
            barcode = ready.barcode,
            barcodePhotoPath = ready.barcodePhotoPath,
        )
        store.insert(batch)
        saved(ready.requestId, "stock_in_saved", batch)
        return CommitResult.Saved(batch.id, batch.quantity, merged = false)
    }

    private fun rejectCommit(requestId: String): CommitResult.Rejected {
        reject(requestId, RejectReason.NO_BATCH_TO_MERGE)
        return CommitResult.Rejected(RejectReason.NO_BATCH_TO_MERGE)
    }

    private fun reject(requestId: String, reason: RejectReason) {
        logger.log(
            LogEvent(
                level = LogLevel.ERROR,
                event = "stock_in_rejected",
                requestId = requestId,
                module = "stockin",
                fields = mapOf("reason" to reason.name),
            ),
        )
    }

    private fun saved(requestId: String, event: String, batch: StoredBatch) {
        logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = event,
                requestId = requestId,
                module = "stockin",
                fields = mapOf(
                    "batch_id" to batch.id,
                    "quantity" to batch.quantity.toString(),
                ),
            ),
        )
    }
}
