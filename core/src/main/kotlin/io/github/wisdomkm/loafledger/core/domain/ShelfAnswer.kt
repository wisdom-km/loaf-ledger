package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate
import java.time.ZoneId

/** Which slice of the shelf a question is actually asking about. */
data class ShelfLookup(
    val name: String? = null,
    val dues: Set<Due>? = null,
    val full: Boolean = false,
)

object ShelfAnswer {
    fun lookup(text: String, names: List<String>): ShelfLookup? {
        val raw = text.trim()
        if (raw.isEmpty()) return null
        val name = containedName(raw, names)
        val dues = duesOf(raw)
        val count = asksCount(raw)
        val overview = asksOverview(raw)
        if (name != null && (count || dues != null)) return ShelfLookup(name, dues)
        if (dues != null && (count || overview || raw.contains("货") || raw.contains("商品") || raw.contains("哪些"))) {
            return ShelfLookup(dues = dues)
        }
        if (name == null && dues == null && (overview || raw.contains("查查") || raw.contains("查一下"))) {
            return ShelfLookup(full = true)
        }
        return null
    }

    fun asksCount(text: String): Boolean {
        val raw = text.trim()
        return raw.contains("几个") || raw.contains("多少") || raw.contains("有几") || raw.contains("一共")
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
            .sortedBy { it.expiry }
        val total = rows.sumOf { it.quantity }
        if (rows.isEmpty()) return emptyLine(lookup)
        val head = headline(lookup, total)
        if (lookup.name != null && lookup.dues == null && rows.size == 1) return head
        val lines = rows.joinToString("\n") { row ->
            if (lookup.name != null && lookup.dues == null) "· ${row.expiry} · ${row.quantity}个"
            else "· ${row.productName} · ${row.expiry} · ${row.quantity}个"
        }
        return head + "\n" + lines
    }

    private fun headline(lookup: ShelfLookup, total: Int): String {
        val name = lookup.name
        val kind = kindLabel(lookup.dues)
        return when {
            name != null && lookup.dues == null -> "${name}一共有 $total 个。"
            name != null -> "${name}${kind}一共有 $total 个。"
            else -> "${kind}一共有 $total 个。"
        }
    }

    private fun emptyLine(lookup: ShelfLookup): String {
        val name = lookup.name
        return when {
            name != null -> "架上没有$name。"
            lookup.dues == setOf(Due.SOON) -> "现在没有快要过期的货。"
            lookup.dues == setOf(Due.TODAY, Due.SOON, Due.LATER) -> "现在没有还没过期的货。"
            else -> "现在没有这种货。"
        }
    }

    private fun kindLabel(dues: Set<Due>?): String {
        return when (dues) {
            setOf(Due.SOON) -> "快要过期的"
            setOf(Due.LATER) -> "未过期的"
            setOf(Due.OVERDUE) -> "已经过期的"
            setOf(Due.TODAY) -> "今天到期的"
            setOf(Due.TODAY, Due.SOON, Due.LATER) -> "没有过期的"
            setOf(Due.OVERDUE, Due.TODAY, Due.SOON) -> "到期的"
            else -> "这些"
        }
    }

    private fun duesOf(raw: String): Set<Due>? {
        val soon = raw.contains("快要") || raw.contains("临期") || raw.contains("快到期") || raw.contains("快过期")
        val notExpired = raw.contains("没有过期") || raw.contains("没过期") || raw.contains("还没过期")
        val later = raw.contains("未过期") && !notExpired
        if (soon) return setOf(Due.SOON)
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
