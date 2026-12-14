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
    SOON,
    LATER,
}

fun Due.shelfTitle(): String {
    return when (this) {
        Due.OVERDUE -> "已过期"
        Due.TODAY -> "今天到期"
        Due.SOON -> "快要过期"
        Due.LATER -> "未过期"
    }
}

enum class RejectReason {
    BLANK_NAME,
    BAD_QUANTITY,
    BLANK_PHOTO,
    BLANK_BARCODE,
    NO_BATCH_TO_MERGE,
}

data class StoredBatch(
    val id: String,
    val productId: String,
    val productName: String,
    val expiry: LocalDate,
    val quantity: Int,
    val photoPath: String,
    val namePhotoPath: String = "",
    val stockedAt: Instant,
    val status: ShelfStatus,
    val reminderAt: Instant? = null,
    val reminderSent: Boolean = false,
    val reminderSound: String = "",
    val reminderVibrate: Boolean = true,
    val barcode: String = "",
    val barcodePhotoPath: String = "",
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
    val barcode: String = "",
)
