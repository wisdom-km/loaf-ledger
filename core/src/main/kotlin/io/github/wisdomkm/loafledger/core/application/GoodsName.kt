package io.github.wisdomkm.loafledger.core.application

import io.github.wisdomkm.loafledger.core.domain.NameText
import io.github.wisdomkm.loafledger.core.domain.ProductCodes
import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel

sealed class RenameOutcome {
    data object Saved : RenameOutcome()

    data class Rejected(val reason: RejectReason) : RenameOutcome()
}

class GoodsName(
    private val store: BatchStore,
    private val logger: AppLogger,
) {
    fun rename(from: String, to: String, requestId: String): RenameOutcome {
        val next = NameText.normalize(to)
        if (next.isEmpty()) return RenameOutcome.Rejected(RejectReason.BLANK_NAME)
        val previous = NameText.normalize(from)
        val named = store.rowsNamed(previous)
        if (named.isEmpty()) return RenameOutcome.Rejected(RejectReason.NO_BATCH_TO_MERGE)
        val codes = named.map { ProductCodes.normalize(it.barcode) }.filter { it.isNotEmpty() }.toSet()
        val extra = codes.flatMap { store.rowsCoded(it) }
        val targets = (named + extra).distinctBy { it.id }.filter { batch ->
            NameText.normalize(batch.productName) == previous ||
                (codes.isNotEmpty() && ProductCodes.normalize(batch.barcode) in codes)
        }
        val changed = store.renameAll(
            targets.filter { it.productName != next }.map { it.id }.toSet(),
            next,
        )
        logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "name_renamed",
                requestId = requestId,
                module = "shelf",
                fields = mapOf("count" to changed.toString()),
            ),
        )
        return RenameOutcome.Saved
    }
}
