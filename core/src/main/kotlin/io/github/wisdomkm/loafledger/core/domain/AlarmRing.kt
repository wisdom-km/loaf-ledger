package io.github.wisdomkm.loafledger.core.domain

/** How long a due alarm rings, and the words on the alarm screen. No Android types. */
object AlarmRing {
    const val AUTO_STOP_MS = 60_000L
    const val TEST_DELAY_SECONDS = 5
    val VIBRATE_PULSE = longArrayOf(0, 600, 300, 600, 300, 800)

    fun canSnooze(wave: Int, againTimes: Int, testOnly: Boolean): Boolean {
        return !testOnly && wave + 1 < againTimes
    }

    fun title(testOnly: Boolean): String = if (testOnly) "测试闹钟" else "到期提醒"

    fun summary(lines: List<String>, testOnly: Boolean): String {
        if (testOnly) return lines.firstOrNull()?.takeIf { it.isNotBlank() } ?: "测试闹钟"
        return when (lines.size) {
            0 -> "有商品到了下架时间"
            1 -> lines[0]
            else -> "${lines[0]} 等 ${lines.size} 条"
        }
    }

    fun missedText(lines: List<String>): String {
        return when (lines.size) {
            0 -> "刚才的提醒响过了，没有人关掉。"
            1 -> "错过了：${lines[0]}"
            else -> "错过了 ${lines.size} 条，第一条是：${lines[0]}"
        }
    }
}
