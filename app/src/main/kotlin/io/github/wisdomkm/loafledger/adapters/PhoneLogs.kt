package io.github.wisdomkm.loafledger.adapters

import io.github.wisdomkm.loafledger.core.kernel.LogRetention
import java.io.File
import java.io.RandomAccessFile
import java.time.LocalDate

class PhoneLogs(private val dir: File) {
    fun recent(limit: Int = 3): String {
        val today = LocalDate.now()
        val lines = LogRetention.lastLines(
            tailLines(File(dir, "loaf-ledger-${today.minusDays(1)}.log")),
            tailLines(File(dir, "loaf-ledger-$today.log")),
            limit,
        )
        return if (lines.isEmpty()) "还没有日志。" else lines.joinToString("\n")
    }

    fun exportFile(): File? {
        val today = LocalDate.now()
        val kept = listOf(today.minusDays(1), today).map { File(dir, "loaf-ledger-$it.log") }.filter { it.isFile }
        if (kept.isEmpty()) return null
        val out = File(dir, "export-log.txt")
        val text = kept.joinToString("\n") { file ->
            file.readLines().joinToString("\n") { line -> scrub(line) }
        }
        out.writeText(text, Charsets.UTF_8)
        return out
    }

    fun sweepExpired() {
        dir.mkdirs()
        val names = dir.list()?.toList().orEmpty()
        LogRetention.expiredFiles(names, LocalDate.now()).forEach { name -> File(dir, name).delete() }
    }

    private fun tailLines(file: File): List<String> {
        if (!file.isFile || file.length() == 0L) return emptyList()
        val raw = RandomAccessFile(file, "r").use { access ->
            val start = (access.length() - 48_000L).coerceAtLeast(0L)
            access.seek(start)
            val bytes = ByteArray((access.length() - start).toInt())
            access.readFully(bytes)
            String(bytes, Charsets.UTF_8)
        }
        val text = if (file.length() > 48_000L) raw.substringAfter('\n') else raw
        return text.lineSequence().map { scrub(it) }.filter { it.isNotBlank() }.toList()
    }

    private fun scrub(line: String): String {
        return line
            .replace(Regex("(?i)bearer\\s+\\S+"), "Bearer ***")
            .replace(Regex("sk-[A-Za-z0-9_-]{8,}"), "sk-***")
            .replace(Regex("(?i)(api[_-]?key\\s*[=:]\\s*)\\S+"), "$1***")
    }
}
