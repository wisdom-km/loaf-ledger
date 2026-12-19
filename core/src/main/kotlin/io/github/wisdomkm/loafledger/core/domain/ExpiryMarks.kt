package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Badge copy for one expiry. Colors stay with the shelf band. */
object ExpiryMarks {
    fun label(expiry: LocalDate, today: LocalDate, soonDays: Int = SoonWindow.DEFAULT): String {
        val days = ChronoUnit.DAYS.between(today, expiry).toInt()
        return when {
            days < 0 -> "已过期 ${-days} 天"
            days == 0 -> "今天下架"
            days == 1 -> "明天到期"
            ShelfBands.group(expiry, today, soonDays) == "更晚" -> "更晚"
            else -> "剩 $days 天"
        }
    }
}
