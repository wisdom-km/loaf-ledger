package io.github.wisdomkm.loafledger.core.kernel

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Auto snapshot names, one per day, and which older copies to drop. */
object BackupKeep {
    private val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
    private val auto = Regex("""auto-(\d{8})-(\d{6})\.db""")
    private val before = Regex("""before-restore-\d{8}-\d{6}\.db""")

    fun autoName(time: LocalDateTime): String = "auto-${time.format(stamp)}.db"

    fun beforeRestoreName(time: LocalDateTime): String = "before-restore-${time.format(stamp)}.db"

    fun hasAutoToday(names: List<String>, day: String): Boolean {
        return names.any { name -> auto.matchEntire(name)?.groupValues?.get(1) == day }
    }

    /** Auto files to delete. One file per day, then only the newest [keep] days stay. */
    fun dropAutos(names: List<String>, keep: Int = 5): List<String> {
        val autos = names.mapNotNull { name ->
            val match = auto.matchEntire(name) ?: return@mapNotNull null
            name to match.groupValues[1]
        }
        val newestEachDay = autos.groupBy { it.second }.map { (_, rows) -> rows.maxBy { it.first }.first }.sorted()
        val stay = newestEachDay.takeLast(keep.coerceAtLeast(1)).toSet()
        val extrasSameDay = autos.map { it.first }.filter { it !in newestEachDay.toSet() }
        return (autos.map { it.first }.filter { it !in stay } + extrasSameDay).distinct()
    }

    /** Safety copies made just before a restore. Only the newest [keep] stay. */
    fun dropBefores(names: List<String>, keep: Int = 5): List<String> {
        val files = names.filter { before.matches(it) }.sorted()
        val stay = files.takeLast(keep.coerceAtLeast(1)).toSet()
        return files.filter { it !in stay }
    }

    fun caption(name: String): String? {
        val auto = AUTO_CAPTION.matchEntire(name)
        if (auto != null) return labeled("自动快照", auto.groupValues)
        val safety = BEFORE_CAPTION.matchEntire(name) ?: return null
        return labeled("恢复前备份", safety.groupValues)
    }

    /** Sortable `YYYYMMDD-HHmmss` from an auto snapshot or a pre-restore copy. */
    fun stampOf(name: String): String? = STAMP.matchEntire(name)?.groupValues?.get(1)

    private fun labeled(label: String, groups: List<String>): String {
        return "$label ${groups[1]}-${groups[2]}-${groups[3]} ${groups[4]}:${groups[5]}"
    }

    private val AUTO_CAPTION = Regex("""auto-(\d{4})(\d{2})(\d{2})-(\d{2})(\d{2})(\d{2})\.db""")
    private val BEFORE_CAPTION = Regex("""before-restore-(\d{4})(\d{2})(\d{2})-(\d{2})(\d{2})(\d{2})\.db""")
    private val STAMP = Regex("""(?:auto|before-restore)-(\d{8}-\d{6})\.db""")
}
