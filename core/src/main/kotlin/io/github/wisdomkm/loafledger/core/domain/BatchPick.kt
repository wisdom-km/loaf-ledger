package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate

/** Which on-shelf batch a sentence names. Same-name rows need an expiry. */
object BatchPick {
    fun match(rows: List<StoredBatch>, name: String, expiry: LocalDate?): Match {
        val wanted = NameText.normalize(name)
        if (wanted.isEmpty()) return Match.None
        val named = rows.filter { NameText.normalize(it.productName) == wanted }
        val picked = if (expiry == null) named else named.filter { it.expiry == expiry }
        val days = picked.map { it.expiry }.distinct().sorted()
        return when {
            picked.size == 1 -> Match.One(picked.single())
            picked.size > 1 && days.size == 1 -> Match.SameDay(days.single(), picked.size)
            picked.size > 1 -> Match.Many(days)
            else -> Match.None
        }
    }

    sealed interface Match {
        data class One(val batch: StoredBatch) : Match

        data class Many(val dates: List<LocalDate>) : Match

        data class SameDay(val expiry: LocalDate, val count: Int) : Match

        data object None : Match
    }
}
