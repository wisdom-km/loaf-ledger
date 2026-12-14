package io.github.wisdomkm.loafledger.core.domain

import java.time.ZonedDateTime

object ClockText {
    private val clock = Regex("""^\s*(\d{1,2}):(\d{2})\s*$""")

    fun parse(raw: String): Pair<Int, Int>? {
        val match = clock.find(raw) ?: return null
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toInt()
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }
}

object NextChime {
    fun at(now: ZonedDateTime, hour: Int, minute: Int): ZonedDateTime {
        val candidate = now.toLocalDate().atTime(hour, minute).atZone(now.zone)
        return if (candidate.isAfter(now)) candidate else candidate.plusDays(1)
    }
}
