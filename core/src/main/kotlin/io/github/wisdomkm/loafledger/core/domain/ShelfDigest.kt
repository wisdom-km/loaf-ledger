package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate

/** Exact on-shelf totals the assistant must quote instead of adding batches by hand. */
object ShelfDigest {
    fun summary(
        rows: List<StoredBatch>,
        today: LocalDate,
        soonDays: Int,
        codes: ShelfCodes,
        kindOverrides: Map<String, String> = emptyMap(),
    ): String {
        val onShelf = rows.filter { it.status == ShelfStatus.ON_SHELF }
        if (onShelf.isEmpty()) return "统计：在架 0 种、0 批、共 0 个"
        onShelf.forEach { codes.label(it.id) }
        val kinds = onShelf.map { it.productName }.distinct().size
        val units = onShelf.sumOf { it.quantity }
        val overview = "统计：在架 $kinds 种、${onShelf.size} 批、共 $units 个"
        val categories = ShelfKinds.categoryGrid(onShelf, kindOverrides).filter { it.sku > 0 }
        val categoryLine = "大类汇总：" + categories.joinToString("；") { chip ->
            "${chip.key} ${chip.sku}种（${chip.pieces}个）"
        }
        val window = SoonWindow.clean(soonDays).coerceAtLeast(3)
        val tomorrow = today.plusDays(1)
        val dayAfter = today.plusDays(2)
        val horizon = today.plusDays(window.toLong())
        val time = ArrayList<String>(5)
        time += band("已过期", onShelf.filter { it.expiry < today }, codes, withDate = true)
        time += band("今天到期（$today）", onShelf.filter { it.expiry == today }, codes, withDate = false)
        time += band("今天要下架（明天到期）", onShelf.filter { it.expiry == tomorrow }, codes, withDate = false)
        time += band("明天要注意（后天到期）", onShelf.filter { it.expiry == dayAfter }, codes, withDate = false)
        val rest = onShelf.filter { it.expiry.isAfter(dayAfter) && !it.expiry.isAfter(horizon) }
        if (rest.isNotEmpty()) time += band("临期（${window}天内其余）", rest, codes, withDate = true)
        val detail = StringBuilder("分类明细：")
        for (chip in categories) {
            val names = onShelf.filter { ShelfKinds.kind(it.productName, kindOverrides) == chip.key }
                .groupBy { it.productName }
                .map { (name, batches) -> name to batches.sumOf { it.quantity } }
                .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
            detail.append('\n')
            detail.append('[')
            detail.append(chip.key)
            detail.append("] ")
            detail.append(chip.sku)
            detail.append("种（")
            detail.append(chip.pieces)
            detail.append("个）")
            for ((name, qty) in names) {
                detail.append('\n')
                detail.append("- ")
                detail.append(name)
                detail.append(" · ")
                detail.append(qty)
                detail.append("个")
            }
        }
        return "$overview\n$categoryLine\n${time.joinToString("\n")}\n$detail"
    }

    fun cleanHistory(
        history: List<Pair<Boolean, String>>,
        limit: Int = 8,
    ): List<Pair<Boolean, String>> {
        return history.filter { (mine, text) ->
            mine || !dropped(text)
        }.takeLast(limit)
    }

    private fun band(
        title: String,
        batches: List<StoredBatch>,
        codes: ShelfCodes,
        withDate: Boolean,
    ): String {
        if (batches.isEmpty()) return "$title：无"
        val ordered = batches.sortedWith(compareBy({ it.expiry }, { it.productName }, { it.id }))
        val body = ordered.joinToString("；") { batch ->
            val date = if (withDate) " ${batch.expiry}" else ""
            "#${codes.label(batch.id)} ${batch.productName}$date ${batch.quantity}个"
        }
        return "$title：$body"
    }

    private fun dropped(text: String): Boolean {
        val trimmed = text.trimStart()
        return trimmed.startsWith("这次没有答上来") ||
            trimmed.startsWith("这一问没有回来") ||
            trimmed.startsWith("先到右上角的设置") ||
            trimmed.startsWith("{\"say\"")
    }
}
