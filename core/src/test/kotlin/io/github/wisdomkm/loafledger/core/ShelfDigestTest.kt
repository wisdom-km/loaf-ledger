package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.ShelfDigest
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ShelfDigestTest {
    @Test
    fun summaryCountsKindsSeparatelyFromBatches() {
        val today = LocalDate.of(2026, 12, 19)
        val rows = ArrayList<StoredBatch>()
        rows += batch("early", "桃李蛋皮", "2026-12-21", 1)
        rows += batch("bread", "桃李酵母面包", "2026-12-22", 1)
        rows += batch("pear", "徐园炖梨", "2026-12-22", 1)
        repeat(6) { index ->
            rows += batch("later-$index", "桃李蛋皮", "2026-12-25", 2)
        }
        repeat(10) { index ->
            val day = LocalDate.of(2026, 12, 26).plusDays(index.toLong())
            val qty = if (index < 7) 2 else 1
            rows += batch("goods-$index", "货${index + 1}", day.toString(), qty)
        }
        val text = ShelfDigest.summary(rows, today, 3)
        assertEquals(19, rows.size)
        assertTrue(text.startsWith("统计：在架共 13 种（去重品名）、19 批、共 32 个。"))
        assertTrue(text.contains("分组：明天要注意 1种/1批/1个；三天内 2种/2批/2个；更晚 11种/16批/29个。"))
        assertTrue(text.contains("要过期（已过期及 3 天内）：3种/3批/3个。"))
        assertTrue(text.contains("按品名：桃李蛋皮 13个 (7批)；徐园炖梨 1个；桃李酵母面包 1个；货1 2个；"))
        assertTrue(text.contains("货7 2个；货8 1个；货9 1个；货10 1个。"))
        assertFalse(text.contains("19 种"))
    }

    @Test
    fun emptyShelfHasNoSummary() {
        assertEquals("", ShelfDigest.summary(emptyList(), LocalDate.of(2026, 12, 19), 3))
    }

    @Test
    fun cleanHistoryDropsFailedAndCutOffAssistantLines() {
        val history = listOf(
            true to "在架有多少",
            false to "这次没有答上来。可以再说一遍。编号 abc",
            false to "这一问没有回来。可以再说一遍。",
            false to "先到右上角的设置里填写火山引擎。",
            false to " {\"say\":\"桃李蛋皮",
            true to "这次没有答上来是什么意思",
            false to "桃李酵母面包 6 个。",
        )
        val kept = ShelfDigest.cleanHistory(history)
        assertEquals(
            listOf(
                true to "在架有多少",
                true to "这次没有答上来是什么意思",
                false to "桃李酵母面包 6 个。",
            ),
            kept,
        )
        val many = (1..10).map { index -> true to "问$index" }
        assertEquals((3..10).map { index -> true to "问$index" }, ShelfDigest.cleanHistory(many))
    }

    private fun batch(id: String, name: String, expiry: String, quantity: Int): StoredBatch {
        return StoredBatch(
            id = id,
            productId = id,
            productName = name,
            expiry = LocalDate.parse(expiry),
            quantity = quantity,
            photoPath = "date.jpg",
            stockedAt = Instant.parse("2026-12-01T00:00:00Z"),
            status = ShelfStatus.ON_SHELF,
        )
    }
}
