package io.github.wisdomkm.loafledger.core.application

import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.LocalDate

interface BatchStore {
    fun productId(name: String): String?

    fun findOnShelf(name: String, expiry: LocalDate): StoredBatch?

    fun insert(batch: StoredBatch)

    fun addQuantity(batchId: String, add: Int, photoPath: String): StoredBatch?

    fun setQuantity(batchId: String, quantity: Int): StoredBatch?

    fun markRemoved(batchId: String): StoredBatch?

    fun all(): List<StoredBatch>
}
