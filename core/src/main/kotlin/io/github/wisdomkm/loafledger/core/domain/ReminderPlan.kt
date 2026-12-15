package io.github.wisdomkm.loafledger.core.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

object ReminderWhen {
    fun plan(expiry: LocalDate, now: ZonedDateTime, hour: Int, minute: Int): Instant? {
        val zone = now.zone
        val eveningBefore = expiry.minusDays(1).atTime(hour, minute).atZone(zone).toInstant()
        if (eveningBefore.isAfter(now.toInstant())) return eveningBefore
        val onTheDay = expiry.atTime(hour, minute).atZone(zone).toInstant()
        if (onTheDay.isAfter(now.toInstant())) return onTheDay
        return null
    }
}

enum class PullVisit { START, RETURN, CLOCK }

object ReminderPlan {
    /** A full start shows the pull list once. Coming back from another app does not. A clock does. */
    fun opens(visit: PullVisit): Boolean = visit != PullVisit.RETURN
    /** On-shelf batches that are overdue, due today, or due tomorrow. */
    fun mention(batches: List<StoredBatch>, today: LocalDate): List<StoredBatch> {
        val until = today.plusDays(1)
        return batches
            .filter { it.status == ShelfStatus.ON_SHELF && !it.expiry.isAfter(until) }
            .sortedWith(compareBy({ it.expiry }, { it.productName }))
    }

    fun pending(batches: List<StoredBatch>, now: Instant): List<StoredBatch> {
        return batches
            .filter { it.status == ShelfStatus.ON_SHELF && it.reminderAt != null && !it.reminderSent }
            .filter { !it.reminderAt!!.isAfter(now) }
            .sortedBy { it.reminderAt }
    }

    /**
     * Still on the shelf, and the reminder day is today or earlier.
     * A later clock on the same day is included. The notification itself still waits for that clock.
     */
    fun arrived(
        batches: List<StoredBatch>,
        now: Instant,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<StoredBatch> {
        val today = now.atZone(zone).toLocalDate()
        return batches
            .filter { it.status == ShelfStatus.ON_SHELF && it.reminderAt != null }
            .filter { !it.reminderAt!!.atZone(zone).toLocalDate().isAfter(today) }
            .sortedBy { it.reminderAt }
    }

    fun upcoming(batches: List<StoredBatch>, now: Instant): Instant? {
        return batches
            .filter { it.status == ShelfStatus.ON_SHELF && it.reminderAt != null && !it.reminderSent }
            .mapNotNull { it.reminderAt }
            .filter { it.isAfter(now) }
            .minOrNull()
    }

    /** Day total for the calendar heading. Counts pieces, not batches. */
    fun pullHeading(batches: List<StoredBatch>, today: Boolean = false): String {
        val day = if (today) "今天" else "这一天"
        return "${day}要下架 ${batches.sumOf { it.quantity }} 个"
    }

    /** What the shopkeeper should do on [day] for this batch. The count is how many to pull. */
    fun action(batch: StoredBatch, day: LocalDate): String {
        val count = "${batch.quantity} 个"
        return when {
            batch.expiry.isBefore(day) -> "${count}已经过期，需要下架"
            batch.expiry == day -> "${count}今天到期，需要下架"
            batch.expiry == day.plusDays(1) -> "${count}需要下架"
            else -> "$count，${batch.expiry.monthValue}月${batch.expiry.dayOfMonth}日到期，需要下架"
        }
    }

    fun line(batch: StoredBatch, today: LocalDate): String {
        return "${batch.productName}，${action(batch, today)}"
    }
}
