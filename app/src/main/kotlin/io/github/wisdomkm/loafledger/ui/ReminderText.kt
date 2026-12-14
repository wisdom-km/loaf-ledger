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

fun stockedCaption(at: Instant): String {
    val zoned = at.atZone(ZoneId.systemDefault())
    return "${zoned.year}年${zoned.monthValue}月${zoned.dayOfMonth}日 %02d:%02d 录入".format(zoned.hour, zoned.minute)
}
