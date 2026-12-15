package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate

/** The closed choice a model may return. The program writes the words the shopkeeper sees. */
data class ShelfChoice(val filter: String = "", val name: String = "", val day: String = "")

object ShelfSlice {
    private val filter = Regex(""""filter"\s*:\s*"([^"]+)"""")
    private val name = Regex(""""name"\s*:\s*"((?:\\.|[^"\\])*)"""")
    private val day = Regex(""""day"\s*:\s*"([^"]*)"""")

    fun parse(content: String): ShelfChoice {
        val kind = filter.find(content)?.groupValues?.get(1)?.trim().orEmpty()
        val picked = name.find(content)?.groupValues?.get(1)?.replace("\\\"", "\"").orEmpty()
        val whenDay = day.find(content)?.groupValues?.get(1)?.trim().orEmpty()
        return ShelfChoice(kind, picked.trim(), whenDay)
    }

    /**
     * Turn a choice into the slice to render.
     * A name that is not on the shelf yields nothing, so a made-up product is not answered.
     * `all` is kept only when the sentence asked to see the whole shelf.
     */
    fun toLookup(choice: ShelfChoice, names: List<String>, allowFull: Boolean): ShelfLookup? {
        val wanted = choice.name.trim()
        val known = if (wanted.isEmpty()) null else matchName(wanted, names)
        if (wanted.isNotEmpty() && known == null) return null
        return when (choice.filter) {
            "overdue" -> ShelfLookup(known, setOf(Due.OVERDUE))
            "today" -> ShelfLookup(known, setOf(Due.TODAY))
            "soon" -> ShelfLookup(known, setOf(Due.SOON))
            "later" -> ShelfLookup(known, setOf(Due.LATER))
            "not_expired" -> ShelfLookup(known, setOf(Due.TODAY, Due.SOON, Due.LATER))
            "pull" -> ShelfLookup(known, setOf(Due.OVERDUE, Due.TODAY, Due.SOON), pull = true)
            "named" -> known?.let { ShelfLookup(name = it) }
            "all" -> if (allowFull) ShelfLookup(full = true) else null
            "after" -> dated(choice.day)?.let { ShelfLookup(known, from = it) }
            "before" -> dated(choice.day)?.let { ShelfLookup(known, until = it) }
            "on" -> dated(choice.day)?.let { ShelfLookup(known, on = it) }
            else -> null
        }
    }

    private fun dated(raw: String): LocalDate? = DateText.parse(raw)

    private fun matchName(raw: String, names: List<String>): String? {
        val wanted = squash(NameText.normalize(raw))
        if (wanted.isEmpty()) return null
        return names
            .map { NameText.normalize(it) }
            .filter { it.isNotEmpty() }
            .distinct()
            .firstOrNull { squash(it) == wanted }
    }

    private fun squash(value: String): String = value.replace(" ", "")
}
