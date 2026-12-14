package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate
import java.time.ZoneId

data class DayMark(
    val date: LocalDate,
    val count: Int,
)

object MonthBoard {
    fun marks(year: Int, month: Int, batches: List<StoredBatch>): List<DayMark> {
        val start = LocalDate.of(year, month, 1)
        val counts = batches
            .filter { it.status == ShelfStatus.ON_SHELF }
            .filter { it.expiry.year == year && it.expiry.monthValue == month }
            .groupingBy { it.expiry }
            .eachCount()
        return (0 until start.lengthOfMonth()).map { offset ->
            val date = start.plusDays(offset.toLong())
            DayMark(date, counts[date] ?: 0)
        }
    }

    fun on(date: LocalDate, batches: List<StoredBatch>): List<StoredBatch> {
        return batches
            .filter { it.status == ShelfStatus.ON_SHELF && it.expiry == date }
            .sortedBy { it.productName }
    }

    fun watching(date: LocalDate, batches: List<StoredBatch>, zone: ZoneId): List<StoredBatch> {
        return batches
            .filter { it.status == ShelfStatus.ON_SHELF && it.reminderAt != null }
            .filter { it.reminderAt!!.atZone(zone).toLocalDate() == date }
            .sortedBy { it.reminderAt }
    }
}
