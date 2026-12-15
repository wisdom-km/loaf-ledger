package io.github.wisdomkm.loafledger.core.kernel

import java.time.LocalDate

/** Which log files are older than the kept days, plus the single-file names left by older builds. */
object LogRetention {
    private val dated = Regex("""loaf-ledger-(\d{4}-\d{2}-\d{2})\.log""")

    fun expiredFiles(fileNames: List<String>, today: LocalDate, keepDays: Int = 2): List<String> {
        val kept = (0 until keepDays.coerceAtLeast(1)).map { today.minusDays(it.toLong()).toString() }.toSet()
        return fileNames.filter { name ->
            if (name == "loaf-ledger.log" || name == "loaf-ledger.log.1") return@filter true
            val day = dated.matchEntire(name)?.groupValues?.get(1) ?: return@filter false
            day !in kept
        }
    }

    /** Older day first, then today. The last [limit] lines are the newest. */
    fun lastLines(older: List<String>, newer: List<String>, limit: Int): List<String> {
        if (limit <= 0) return emptyList()
        return (older + newer).takeLast(limit)
    }
}
