package io.github.wisdomkm.loafledger.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun reminderCaption(at: Instant): String {
    val zoned = at.atZone(ZoneId.systemDefault())
    return "${zoned.monthValue}月${zoned.dayOfMonth}日 %02d:%02d 提醒".format(zoned.hour, zoned.minute)
}

fun pullByCaption(day: LocalDate): String {
    return "${day.year}年${day.monthValue}月${day.dayOfMonth}日 下架"
}

fun removedWhen(at: Instant, today: LocalDate = LocalDate.now()): String {
    val zoned = at.atZone(ZoneId.systemDefault())
    val clock = "%02d:%02d".format(zoned.hour, zoned.minute)
    return when (zoned.toLocalDate()) {
        today -> "今天 $clock"
        today.minusDays(1) -> "昨天 $clock"
        else -> "${zoned.monthValue}月${zoned.dayOfMonth}日 $clock"
    }
}

fun stockedCaption(at: Instant): String {
    val zoned = at.atZone(ZoneId.systemDefault())
    return "${zoned.year}年${zoned.monthValue}月${zoned.dayOfMonth}日 %02d:%02d 录入".format(zoned.hour, zoned.minute)
}
