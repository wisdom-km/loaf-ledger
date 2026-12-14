package io.github.wisdomkm.loafledger.core.domain

import java.time.DateTimeException
import java.time.LocalDate

object DateText {
    private val iso = Regex("""(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})""")
    private val cjk = Regex("""(\d{4})\s*年\s*(\d{1,2})\s*月\s*(\d{1,2})\s*日""")
    private val compact = Regex("""(?<!\d)(\d{4})(\d{2})(\d{2})(?!\d)""")

    fun parse(raw: String): LocalDate? {
        val match = cjk.find(raw) ?: iso.find(raw) ?: compact.find(raw) ?: return null
        return try {
            LocalDate.of(
                match.groupValues[1].toInt(),
                match.groupValues[2].toInt(),
                match.groupValues[3].toInt(),
            )
        } catch (_: DateTimeException) {
            null
        }
    }
}
