package io.github.wisdomkm.loafledger.core.domain

object ProductCodes {
    private val digitRun = Regex("""\d{8,14}""")

    fun normalize(raw: String): String {
        val compact = raw.trim().replace(Regex("""[\s-]+"""), "")
        if (compact.isEmpty()) return ""
        if (compact.all { it.isDigit() }) return if (compact.length in 8..14) compact else ""
        if (compact.length in 6..32 && compact.all { it.isLetterOrDigit() }) return compact
        return digitRun.find(compact)?.value.orEmpty()
    }

    fun latest(rows: List<StoredBatch>, code: String): StoredBatch? {
        val key = normalize(code)
        if (key.isEmpty()) return null
        return rows.filter { normalize(it.barcode) == key }.maxByOrNull { it.stockedAt }
    }
}
