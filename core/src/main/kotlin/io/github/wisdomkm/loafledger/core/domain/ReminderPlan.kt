package io.github.wisdomkm.loafledger.core.domain

import java.time.Instant
import java.time.LocalDate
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

object ReminderPlan {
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

    fun upcoming(batches: List<StoredBatch>, now: Instant): Instant? {
        return batches
            .filter { it.status == ShelfStatus.ON_SHELF && it.reminderAt != null && !it.reminderSent }
            .mapNotNull { it.reminderAt }
            .filter { it.isAfter(now) }
            .minOrNull()
    }

    /** What the shopkeeper should do on [day] for this batch. The day before expiry is just 需要下架. */
    fun action(batch: StoredBatch, day: LocalDate): String {
        return when {
            batch.expiry.isBefore(day) -> "已经过期，需要下架"
            batch.expiry == day -> "今天到期，需要下架"
            batch.expiry == day.plusDays(1) -> "需要下架"
            else -> "${batch.expiry.monthValue}月${batch.expiry.dayOfMonth}日到期，需要下架"
        }
    }

    fun line(batch: StoredBatch, today: LocalDate): String {
        return "${batch.productName}，${action(batch, today)}"
    }
}
