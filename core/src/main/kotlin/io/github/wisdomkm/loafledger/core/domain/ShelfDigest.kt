package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate

/** Exact on-shelf totals the assistant must quote instead of adding batches by hand. */
object ShelfDigest {
    fun summary(rows: List<StoredBatch>, today: LocalDate, soonDays: Int): String {
        val onShelf = rows.filter { it.status == ShelfStatus.ON_SHELF }
        if (onShelf.isEmpty()) return ""
        val kinds = onShelf.map { it.productName }.distinct().size
        val units = onShelf.sumOf { it.quantity }
        val stats = "统计：在架共 $kinds 种（去重品名）、${onShelf.size} 批、共 $units 个。"
        val groups = ShelfBands.sections(onShelf, today, soonDays).joinToString("；") { band ->
            tally(band.title, band.batches)
        }
        val days = SoonWindow.clean(soonDays)
        val due = onShelf.filter { HomeBoard.dueOf(it.expiry, today, days) != Due.LATER }
        val dueKinds = due.map { it.productName }.distinct().size
        val dueLine = "要过期（已过期及 $days 天内）：${dueKinds}种/${due.size}批/${due.sumOf { it.quantity }}个"
        val names = onShelf.groupBy { it.productName }
            .map { (name, batches) ->
                NameRoll(name, batches.size, batches.sumOf { it.quantity }, batches.minOf { it.expiry })
            }
            .sortedWith(compareBy({ it.earliest }, { it.name }))
            .joinToString("；") { roll ->
                val lots = if (roll.batches > 1) " (${roll.batches}批)" else ""
                "${roll.name} ${roll.units}个$lots"
            }
        return "$stats\n分组：$groups。$dueLine。\n按品名：$names。"
    }

    fun cleanHistory(
        history: List<Pair<Boolean, String>>,
        limit: Int = 8,
    ): List<Pair<Boolean, String>> {
        return history.filter { (mine, text) ->
            mine || !dropped(text)
        }.takeLast(limit)
    }

    private fun dropped(text: String): Boolean {
        val trimmed = text.trimStart()
        return trimmed.startsWith("这次没有答上来") ||
            trimmed.startsWith("这一问没有回来") ||
            trimmed.startsWith("先到右上角的设置") ||
            trimmed.startsWith("{\"say\"")
    }

    private fun tally(title: String, batches: List<StoredBatch>): String {
        val kinds = batches.map { it.productName }.distinct().size
        val units = batches.sumOf { it.quantity }
        return "$title ${kinds}种/${batches.size}批/${units}个"
    }

    private data class NameRoll(
        val name: String,
        val batches: Int,
        val units: Int,
        val earliest: LocalDate,
    )
}
