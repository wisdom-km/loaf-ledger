package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate

object HomeBoard {
    fun sections(batches: List<StoredBatch>, today: LocalDate): List<HomeSection> {
        val onShelf = batches.filter { it.status == ShelfStatus.ON_SHELF }
        return Due.entries.map { due ->
            HomeSection(
                due = due,
                batches = onShelf.filter { classify(it.expiry, today) == due }.sortedBy { it.expiry },
            )
        }.filter { it.batches.isNotEmpty() }
    }

    private fun classify(expiry: LocalDate, today: LocalDate): Due {
        return when {
            expiry < today -> Due.OVERDUE
            expiry == today -> Due.TODAY
            expiry == today.plusDays(1) -> Due.TOMORROW
            else -> Due.LATER
        }
    }
}
