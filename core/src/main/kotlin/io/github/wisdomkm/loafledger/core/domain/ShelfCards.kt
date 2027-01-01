package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate

/** Cards under an assistant answer. The model names the batches; this only matches them. */
object ShelfCards {
    private val isoDay = Regex("""(\d{4})-(\d{2})-(\d{2})""")
    private val monthDay = Regex("""(\d{1,2})月(\d{1,2})[日号]""")
    private val bareDay = Regex("""(?<!月)(\d{1,2})[号日]""")
    private val numberedDay = Regex("""\d{1,2}[日号]""")
    private val daysLater = Regex("""\d+\s*天\s*后""")

    fun pick(
        show: List<String>,
        say: String,
        rows: List<StoredBatch>,
        question: String = "",
        today: LocalDate? = null,
        soonDays: Int = SoonWindow.DEFAULT,
        allowFallback: Boolean = true,
    ): List<StoredBatch> {
        val onShelf = rows.filter { it.status == ShelfStatus.ON_SHELF }
        val listed = show.mapNotNull { id -> onShelf.firstOrNull { it.id == id } }.distinctBy { it.id }
        if (listed.isEmpty() && !allowFallback) return emptyList()
        if (listed.isEmpty() && broadInventoryQuestion(question) && !namesProduct(question, onShelf)) {
            if (byName(say, onShelf).size > 6) return emptyList()
        }
        val chosen = if (listed.isNotEmpty()) listed else byName(say, onShelf)
        if (!allowFallback) return chosen.sortedWith(compareBy({ it.expiry }, { it.productName }))
        val narrowed = narrow(chosen, listed.isEmpty(), say, question, today, soonDays)
        return narrowed.sortedWith(compareBy({ it.expiry }, { it.productName }))
    }

    fun broadInventoryQuestion(question: String): Boolean {
        val asks = listOf("总库存", "全部库存", "库存", "种类", "分类").any { question.contains(it) }
        if (!asks) return false
        val filtered = listOf("到期", "过期", "下架", "临期").any { question.contains(it) }
        if (filtered) return false
        if (isoDay.containsMatchIn(question) || monthDay.containsMatchIn(question)) return false
        if (numberedDay.containsMatchIn(question) || daysLater.containsMatchIn(question)) return false
        if (question.contains("以后")) return false
        return true
    }

    private fun namesProduct(question: String, onShelf: List<StoredBatch>): Boolean {
        return onShelf.any { it.productName.length >= 2 && question.contains(it.productName) }
    }

    private fun byName(say: String, onShelf: List<StoredBatch>): List<StoredBatch> {
        val names = onShelf.map { it.productName }.filter { it.isNotBlank() }.distinct().sortedByDescending { it.length }
        val hit = names.filter { say.contains(it) }
        val specific = hit.filter { name -> hit.none { longer -> longer.length > name.length && longer.contains(name) } }
        return onShelf.filter { it.productName in specific }
    }

    private fun narrow(
        rows: List<StoredBatch>,
        fallback: Boolean,
        say: String,
        question: String,
        today: LocalDate?,
        soonDays: Int,
    ): List<StoredBatch> {
        val day = today ?: return rows
        var chosen = rows
        if (dueQuestion(question)) {
            val nearer = chosen.filter { HomeBoard.dueOf(it.expiry, day, soonDays) != Due.LATER }
            if (nearer.isNotEmpty()) chosen = nearer
        }
        if (fallback) {
            val dates = datesIn(say, day)
            if (dates.isNotEmpty()) return chosen.filter { it.expiry in dates }
        }
        return chosen
    }

    private fun dueQuestion(question: String): Boolean {
        val asks = listOf("到期", "过期", "临期", "下架").any { question.contains(it) }
        if (!asks) return false
        val broad = listOf("未过期", "没过期", "更晚", "全部", "所有").any { question.contains(it) }
        if (broad) return false
        if (isoDay.containsMatchIn(question) || monthDay.containsMatchIn(question)) return false
        if (numberedDay.containsMatchIn(question) || daysLater.containsMatchIn(question)) return false
        if (question.contains("以后")) return false
        return true
    }

    private fun datesIn(say: String, today: LocalDate): Set<LocalDate> {
        val found = linkedSetOf<LocalDate>()
        isoDay.findAll(say).forEach { match ->
            dateOf(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
                ?.let(found::add)
        }
        monthDay.findAll(say).forEach { match ->
            resolveMonthDay(today, match.groupValues[1].toInt(), match.groupValues[2].toInt())?.let(found::add)
        }
        bareDay.findAll(say).forEach { match ->
            resolveBareDay(today, match.groupValues[1].toInt())?.let(found::add)
        }
        if (say.contains("今天")) found.add(today)
        if (say.contains("明天")) found.add(today.plusDays(1))
        if (say.contains("后天")) found.add(today.plusDays(2))
        if (say.contains("昨天")) found.add(today.minusDays(1))
        return found
    }

    private fun resolveMonthDay(today: LocalDate, month: Int, day: Int): LocalDate? {
        val sameYear = dateOf(today.year, month, day)
        if (sameYear == null) return dateOf(today.year + 1, month, day)
        if (sameYear.isBefore(today.minusDays(90))) {
            return dateOf(today.year + 1, month, day) ?: sameYear
        }
        return sameYear
    }

    private fun resolveBareDay(today: LocalDate, day: Int): LocalDate? {
        val sameMonth = dateOf(today.year, today.monthValue, day)
        val next = today.plusMonths(1)
        if (sameMonth == null) return dateOf(next.year, next.monthValue, day)
        if (sameMonth.isBefore(today.minusDays(15))) {
            return dateOf(next.year, next.monthValue, day) ?: sameMonth
        }
        return sameMonth
    }

    private fun dateOf(year: Int, month: Int, day: Int): LocalDate? {
        return runCatching { LocalDate.of(year, month, day) }.getOrNull()
    }
}
