package io.github.wisdomkm.loafledger.core.domain

import java.time.Instant
import java.time.LocalDate

enum class ShelfStatus {
    ON_SHELF,
    REMOVED,
}

enum class Due {
    OVERDUE,
    TODAY,
    TOMORROW,
    LATER,
}

enum class RejectReason {
    BLANK_NAME,
    BAD_QUANTITY,
    BLANK_PHOTO,
    NO_BATCH_TO_MERGE,
}

data class StoredBatch(
    val id: String,
    val productId: String,
    val productName: String,
    val expiry: LocalDate,
    val quantity: Int,
    val photoPath: String,
    val stockedAt: Instant,
    val status: ShelfStatus,
)

data class OpenBatch(
    val id: String,
    val quantity: Int,
)

data class HomeSection(
    val due: Due,
    val batches: List<StoredBatch>,
)

data class ParsedLabel(
    val name: String,
    val expiryText: String,
)
