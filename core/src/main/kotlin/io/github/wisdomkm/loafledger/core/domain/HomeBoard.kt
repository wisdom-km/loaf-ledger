package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate

object HomeBoard {
    fun sections(batches: List<StoredBatch>, today: LocalDate, soonDays: Int = SoonWindow.DEFAULT): List<HomeSection> {
        val days = SoonWindow.clean(soonDays)
        val onShelf = batches.filter { it.status == ShelfStatus.ON_SHELF }
        return Due.entries.map { due ->
            HomeSection(
                due = due,
                batches = onShelf.filter { dueOf(it.expiry, today, days) == due }.sortedBy { it.expiry },
            )
        }.filter { it.batches.isNotEmpty() }
    }

    fun dueOf(expiry: LocalDate, today: LocalDate, soonDays: Int): Due {
        val days = SoonWindow.clean(soonDays)
        return when {
            expiry < today -> Due.OVERDUE
            expiry == today -> Due.TODAY
            !expiry.isAfter(today.plusDays(days.toLong())) -> Due.SOON
            else -> Due.LATER
        }
    }
}
