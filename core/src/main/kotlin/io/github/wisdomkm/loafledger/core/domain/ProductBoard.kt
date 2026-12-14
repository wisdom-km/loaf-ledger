package io.github.wisdomkm.loafledger.core.domain

object ProductBoard {
    fun of(name: String, batches: List<StoredBatch>): List<StoredBatch> {
        return batches
            .filter { it.status == ShelfStatus.ON_SHELF && it.productName == name }
            .sortedWith(compareBy({ it.expiry }, { it.stockedAt }))
    }
}
