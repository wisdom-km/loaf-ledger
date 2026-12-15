package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate
import java.time.ZoneId

/** Which slice of the shelf a question is actually asking about. */
data class ShelfLookup(
    val name: String? = null,
    val dues: Set<Due>? = null,
    val full: Boolean = false,
    val pull: Boolean = false,
    val on: LocalDate? = null,
    val from: LocalDate? = null,
    val until: LocalDate? = null,
) {
    fun dated(): Boolean = on != null || from != null || until != null
}

object ShelfAnswer {
    fun lookup(text: String, names: List<String>, today: LocalDate = LocalDate.now()): ShelfLookup? {
        val raw = text.trim()
        if (raw.isEmpty()) return null
        val name = containedName(raw, names)
        val day = DayQueryReader.read(raw, today)
        if (day != null && !ShelfQuestion.changes(raw)) {
            return ShelfLookup(name = name, on = day.on, from = day.from, until = day.until)
        }
        val dues = duesOf(raw)
        val count = asksCount(raw)
        val overview = asksOverview(raw)
        val pull = asksPull(raw) && !asksSoon(raw)
        if (name != null && (count || dues != null)) return ShelfLookup(name, dues, pull = pull)
        if (dues != null && (count || overview || raw.contains("货") || raw.contains("商品") || raw.contains("哪些") || raw.contains("查"))) {
            return ShelfLookup(dues = dues, pull = pull)
        }
        if (name == null && dues == null && !count && overview) return ShelfLookup(full = true)
        return null
    }

    /** The shopkeeper asked to see the whole shelf, not one slice. */
    fun overview(text: String): Boolean = asksOverview(text.trim())

    /** Model prose that copies the shelf. The program drops it. */
    fun dumps(text: String): Boolean {
        val raw = text.trim()
        if (raw.contains("今天是")) return true
        if (raw.contains("未过期")) return true
        if (raw.contains("天内算快要过期")) return true
        return raw.count { it == '·' } >= 2
    }

    fun asksCount(text: String): Boolean {
        val raw = text.trim()
        return raw.contains("几个") || raw.contains("多少") || raw.contains("有几") || raw.contains("一共")
    }

    /** A question about what to pull, not an order to pull one batch. */
    fun asksPull(text: String): Boolean {
        val raw = text.trim()
        if (!raw.contains("下架")) return false
        val asking = asksCount(raw) || raw.contains("查") || raw.contains("哪些") ||
            raw.contains("什么") || raw.contains("吗") || raw.contains("呢")
        if (!asking) return false
        if (raw.contains("把") || raw.contains("卖掉") || raw.contains("卖了") || raw.contains("改成") || raw.contains("设成")) {
            return false
        }
        return true
    }

    fun asks(text: String): Boolean {
        val raw = text.trim()
        return asksCount(raw) || raw.contains("？") || raw.contains("?") ||
            raw.contains("吗") || raw.contains("呢") || raw.contains("为什么") || raw.contains("怎么")
    }

    fun text(
        batches: List<StoredBatch>,
        today: LocalDate,
        soonDays: Int,
        lookup: ShelfLookup,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        if (lookup.full) {
            return ShelfBrief.text(HomeBoard.sections(batches, today, soonDays), today, soonDays, zone)
        }
        val rows = batches
            .filter { it.status == ShelfStatus.ON_SHELF }
            .filter { batch ->
                val wanted = lookup.name ?: return@filter true
                squash(batch.productName) == squash(wanted)
            }
            .filter { batch ->
                val wanted = lookup.dues ?: return@filter true
                HomeBoard.dueOf(batch.expiry, today, soonDays) in wanted
            }
            .filter { batch ->
                val on = lookup.on
                if (on != null && batch.expiry != on) return@filter false
                val from = lookup.from
                if (from != null && batch.expiry.isBefore(from)) return@filter false
                val until = lookup.until
                if (until != null && !batch.expiry.isBefore(until)) return@filter false
                true
            }
            .sortedBy { it.expiry }
        val total = rows.sumOf { it.quantity }
        if (rows.isEmpty()) return emptyLine(lookup)
        val head = headline(lookup, total)
        if (lookup.name != null && lookup.dues == null && !lookup.dated() && rows.size == 1) return head
        val lines = rows.joinToString("\n") { row ->
            if (lookup.name != null && lookup.dues == null) "· ${row.expiry} · ${row.quantity}个"
            else "· ${row.productName} · ${row.expiry} · ${row.quantity}个"
        }
        return head + "\n" + lines
    }

    private fun headline(lookup: ShelfLookup, total: Int): String {
        val name = lookup.name
        val kind = kindLabel(lookup)
        return when {
            name != null && lookup.dues == null && !lookup.dated() -> "${name}一共有 $total 个。"
            name != null -> "${name}${kind}一共有 $total 个。"
            else -> "${kind}一共有 $total 个。"
        }
    }

    private fun emptyLine(lookup: ShelfLookup): String {
        val name = lookup.name
        return when {
            name != null -> "架上没有$name。"
            lookup.from != null -> dayWords(lookup.from) + "及以后没有要到期的货。"
            lookup.until != null -> dayWords(lookup.until) + "以前没有要到期的货。"
            lookup.on != null -> dayWords(lookup.on) + "没有要到期的货。"
            lookup.pull -> "现在没有需要下架的货。"
            lookup.dues == setOf(Due.SOON) -> "现在没有快要过期的货。"
            lookup.dues == setOf(Due.TODAY, Due.SOON, Due.LATER) -> "现在没有还没过期的货。"
            else -> "现在没有这种货。"
        }
    }

    private fun dayWords(day: LocalDate): String = "${day.monthValue}月${day.dayOfMonth}日"

    private fun kindLabel(lookup: ShelfLookup): String {
        lookup.from?.let { return dayWords(it) + "及以后要到期的" }
        lookup.until?.let { return dayWords(it) + "以前要到期的" }
        lookup.on?.let { return dayWords(it) + "要到期的" }
        if (lookup.pull) return "需要下架的"
        return when (val dues = lookup.dues) {
            setOf(Due.SOON) -> "快要过期的"
            setOf(Due.LATER) -> "未过期的"
            setOf(Due.OVERDUE) -> "已经过期的"
            setOf(Due.TODAY) -> "今天到期的"
            setOf(Due.TODAY, Due.SOON, Due.LATER) -> "没有过期的"
            setOf(Due.OVERDUE, Due.TODAY, Due.SOON) -> "到期的"
            else -> "这些"
        }
    }

    private fun asksSoon(raw: String): Boolean {
        return raw.contains("快要") || raw.contains("临期") || raw.contains("快到期") || raw.contains("快过期")
    }

    private fun duesOf(raw: String): Set<Due>? {
        val soon = asksSoon(raw)
        val notExpired = raw.contains("没有过期") || raw.contains("没过期") || raw.contains("还没过期")
        val later = raw.contains("未过期") && !notExpired
        if (soon) return setOf(Due.SOON)
        if (asksPull(raw)) return setOf(Due.OVERDUE, Due.TODAY, Due.SOON)
        if (notExpired) return setOf(Due.TODAY, Due.SOON, Due.LATER)
        if (later) return setOf(Due.LATER)
        if (raw.contains("已过期") || raw.contains("已经过期") || raw.contains("过期了")) return setOf(Due.OVERDUE)
        if (raw.contains("今天到期") || (raw.contains("今天") && raw.contains("到期"))) return setOf(Due.TODAY)
        if (raw.contains("到期") || raw.contains("过期")) return setOf(Due.OVERDUE, Due.TODAY, Due.SOON)
        return null
    }

    private fun asksOverview(raw: String): Boolean {
        return listOf("哪些货", "什么货", "在架", "还有什么", "看看货", "有什么货", "哪些商品").any { raw.contains(it) }
    }

    private fun containedName(text: String, names: List<String>): String? {
        val hay = squash(text)
        return names
            .map { NameText.normalize(it) }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedByDescending { squash(it).length }
            .firstOrNull { hay.contains(squash(it)) }
    }

    private fun squash(value: String): String = value.replace(" ", "")
}
