package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

data class DayMark(
    val date: LocalDate,
    val count: Int,
)

data class MonthSnapshot(
    val marks: List<DayMark>,
    val expiringByDay: Map<LocalDate, List<StoredBatch>>,
    val remindingByDay: Map<LocalDate, List<StoredBatch>>,
    val nearestStockedDay: LocalDate?,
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

    /** One pass over [batches]. Day lists match [on] and [watching]. */
    fun snapshot(
        year: Int,
        month: Int,
        batches: List<StoredBatch>,
        zone: ZoneId,
        today: LocalDate = LocalDate.now(),
    ): MonthSnapshot {
        val start = LocalDate.of(year, month, 1)
        val expiring = LinkedHashMap<LocalDate, MutableList<StoredBatch>>()
        val reminding = LinkedHashMap<LocalDate, MutableList<StoredBatch>>()
        repeat(start.lengthOfMonth()) { offset ->
            val date = start.plusDays(offset.toLong())
            expiring[date] = mutableListOf()
            reminding[date] = mutableListOf()
        }
        var nearest: LocalDate? = null
        var nearestDays = Long.MAX_VALUE
        for (batch in batches) {
            if (batch.status != ShelfStatus.ON_SHELF) continue
            expiring[batch.expiry]?.add(batch)
            val reminderDay = batch.reminderAt?.atZone(zone)?.toLocalDate()
            if (reminderDay != null) reminding[reminderDay]?.add(batch)
            if (batch.expiry != today) {
                val days = abs(java.time.temporal.ChronoUnit.DAYS.between(today, batch.expiry))
                if (days < nearestDays || (days == nearestDays && (nearest == null || batch.expiry < nearest))) {
                    nearestDays = days
                    nearest = batch.expiry
                }
            }
        }
        val expiringByDay = expiring.mapValues { (_, rows) -> rows.sortedBy { it.productName } }
        val remindingByDay = reminding.mapValues { (_, rows) -> rows.sortedBy { it.reminderAt } }
        val marks = expiringByDay.map { (date, rows) -> DayMark(date, rows.size) }
        return MonthSnapshot(marks, expiringByDay, remindingByDay, nearest)
    }
}
