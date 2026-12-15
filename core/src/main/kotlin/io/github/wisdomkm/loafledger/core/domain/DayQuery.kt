package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate

/** A day the shopkeeper named. [from] is included. [until] is not. */
data class DayQuery(
    val on: LocalDate? = null,
    val from: LocalDate? = null,
    val until: LocalDate? = null,
)

object DayQueryReader {
    private val after = Regex("""(?:(\d{1,2})月)?(\d{1,2})[号日]\s*(及以后|以后|之后|过后|起)""")
    private val before = Regex("""(?:(\d{1,2})月)?(\d{1,2})[号日]\s*(以前|之前)""")
    private val on = Regex("""(?:(\d{1,2})月)?(\d{1,2})[号日]""")

    fun read(text: String, today: LocalDate): DayQuery? {
        val raw = text.replace(" ", "")
        after.find(raw)?.let { found ->
            val day = resolve(found.groupValues[1], found.groupValues[2], today) ?: return null
            return DayQuery(from = day)
        }
        before.find(raw)?.let { found ->
            val day = resolve(found.groupValues[1], found.groupValues[2], today) ?: return null
            return DayQuery(until = day)
        }
        if (!raw.contains("到期") && !raw.contains("过期")) return null
        if (raw.contains("以后") || raw.contains("之后") || raw.contains("以前") || raw.contains("之前")) return null
        on.find(raw)?.let { found ->
            val day = resolve(found.groupValues[1], found.groupValues[2], today) ?: return null
            return DayQuery(on = day)
        }
        return null
    }

    private fun resolve(monthRaw: String, dayRaw: String, today: LocalDate): LocalDate? {
        val day = dayRaw.toIntOrNull() ?: return null
        if (day !in 1..31) return null
        val month = monthRaw.toIntOrNull()
        if (month != null) {
            if (month !in 1..12) return null
            return runCatching { LocalDate.of(today.year, month, day) }.getOrNull()
        }
        val sameMonth = runCatching { today.withDayOfMonth(day) }.getOrNull() ?: return null
        if (!sameMonth.isBefore(today)) return sameMonth
        val next = sameMonth.plusMonths(1)
        return runCatching { next.withDayOfMonth(day) }.getOrNull()
    }
}
