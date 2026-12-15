package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate

data class ShelfBand(
    val title: String,
    val hint: String,
    val batches: List<StoredBatch>,
)

/** Shelf order: pull today, watch tomorrow, then the rest of the window. A batch is in one band. */
object ShelfBands {
    fun sections(batches: List<StoredBatch>, today: LocalDate, soonDays: Int = SoonWindow.DEFAULT): List<ShelfBand> {
        val window = SoonWindow.clean(soonDays).coerceAtLeast(3)
        val onShelf = batches.filter { it.status == ShelfStatus.ON_SHELF }
        val titles = listOf("已过期", "今天要下架", "明天要注意", nearTitle(window), "更晚")
        return titles.map { title ->
            ShelfBand(
                title = title,
                hint = hint(title, window),
                batches = onShelf.filter { group(it.expiry, today, window) == title }.sortedBy { it.expiry },
            )
        }.filter { it.batches.isNotEmpty() }
    }

    fun group(expiry: LocalDate, today: LocalDate, soonDays: Int = SoonWindow.DEFAULT): String {
        val window = SoonWindow.clean(soonDays).coerceAtLeast(3)
        return when {
            expiry < today -> "已过期"
            !expiry.isAfter(today.plusDays(1)) -> "今天要下架"
            expiry == today.plusDays(2) -> "明天要注意"
            !expiry.isAfter(today.plusDays(window.toLong())) -> nearTitle(window)
            else -> "更晚"
        }
    }

    private fun nearTitle(window: Int): String = if (window <= 3) "三天内" else "${window}天内"

    private fun hint(title: String, window: Int): String {
        return when (title) {
            "今天要下架" -> "过期前一天"
            "更晚" -> if (window <= 3) "三天以后" else "${window}天以后"
            else -> ""
        }
    }
}
