package io.github.wisdomkm.loafledger.core.domain

import java.time.Instant
import java.time.temporal.ChronoUnit

/** Due reminders, and the next instant that is still ahead. */
data class ReminderWindow(
    val due: List<StoredBatch>,
    val nextAt: Instant?,
) {
    companion object {
        /** SQL upper bound. Wide enough that `Z` still sorts before a fractional now. */
        fun sqlUpper(now: Instant): String = now.plusSeconds(2).truncatedTo(ChronoUnit.SECONDS).toString()

        fun partition(candidates: List<StoredBatch>, now: Instant): ReminderWindow {
            val due = candidates
                .filter { batch ->
                    val at = batch.reminderAt
                    at != null && !at.isAfter(now)
                }
                .distinctBy { it.id }
                .sortedBy { it.reminderAt }
            val nextAt = candidates
                .mapNotNull { it.reminderAt }
                .filter { it.isAfter(now) }
                .minOrNull()
            return ReminderWindow(due, nextAt)
        }
    }
}
