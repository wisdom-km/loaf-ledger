package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.NameText
import io.github.wisdomkm.loafledger.core.domain.ShelfBands
import io.github.wisdomkm.loafledger.core.domain.ShelfCodes
import io.github.wisdomkm.loafledger.core.domain.ShelfDigest
import io.github.wisdomkm.loafledger.core.domain.ShelfKinds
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
        val text = ShelfDigest.summary(rows, today, 3, ShelfCodes())
        assertEquals(19, rows.size)
        assertTrue(text.startsWith("统计：在架 13 种、19 批、共 32 个"))
        assertTrue(text.contains("大类汇总：烘焙面包 1种（1个）；饮品乳品 1种（1个）；其他 11种（30个）"))
        assertTrue(text.contains("已过期：无"))
        assertTrue(text.contains("今天到期（2026-12-19）：无"))
        assertTrue(text.contains("今天要下架（明天到期）：无"))
        assertTrue(text.contains("明天要注意（后天到期）：#1 桃李蛋皮 1个"))
        assertTrue(text.contains("临期（3天内其余）：#3 徐园炖梨 2026-12-22 1个；#2 桃李酵母面包 2026-12-22 1个"))
        assertTrue(text.contains("[烘焙面包] 1种（1个）\n- 桃李酵母面包 · 1个"))
        assertTrue(text.contains("[其他] 11种（30个）\n- 桃李蛋皮 · 13个"))
        assertFalse(text.contains("19 种"))
        assertFalse(text.substringAfter("临期（3天内其余）：").substringBefore("\n").contains("货"))
    }

    @Test
    fun emptyShelfHasNoSummary() {
        val text = ShelfDigest.summary(emptyList(), LocalDate.of(2026, 12, 19), 3, ShelfCodes())
        assertEquals("统计：在架 0 种、0 批、共 0 个", text)
    }

    @Test
    fun categoriesMatchShelfKindsAndBandsMatchTheShelfPage() {
        val today = LocalDate.of(2026, 12, 19)
        val rows = listOf(
            batch("old", "过期货", "2026-12-18", 2),
            batch("today", "桃李酵母面包", "2026-12-19", 1),
            batch("pull", "桃李巧乐角面包（巧克力味）", "2026-12-20", 1),
            batch("watch", "徐园炖梨", "2026-12-21", 3),
            batch("near", "奥利奥饼干", "2026-12-22", 4),
            batch("noodle", "康师傅方便面", "2026-12-22", 2),
            batch("sauce", "海天生抽", "2026-12-30", 5),
            batch("paper", "清风抽纸", "2026-12-30", 6),
            batch("other", "无名货", "2026-12-30", 7),
            batch("gone", "已下架面包", "2026-12-18", 9).copy(status = ShelfStatus.REMOVED),
        )
        assertEquals("烘焙面包", ShelfKinds.kind("桃李酵母面包"))
        assertEquals("烘焙面包", ShelfKinds.kind("桃李巧乐角面包（巧克力味）"))
        assertEquals("饮品乳品", ShelfKinds.kind("徐园炖梨"))
        assertEquals("零食饼干", ShelfKinds.kind("奥利奥饼干"))
        assertEquals("速食主食", ShelfKinds.kind("康师傅方便面"))
        assertEquals("粮油调味", ShelfKinds.kind("海天生抽"))
        assertEquals("日化百货", ShelfKinds.kind("清风抽纸"))
        assertEquals("其他", ShelfKinds.kind("无名货"))
        assertEquals("其他", ShelfKinds.kind("过期货"))
        assertEquals("已过期", ShelfBands.group(LocalDate.parse("2026-12-18"), today, 3))
        assertEquals("今天要下架", ShelfBands.group(today, today, 3))
        assertEquals("今天要下架", ShelfBands.group(today.plusDays(1), today, 3))
        assertEquals("明天要注意", ShelfBands.group(today.plusDays(2), today, 3))
        assertEquals("三天内", ShelfBands.group(today.plusDays(3), today, 3))
        assertEquals("更晚", ShelfBands.group(LocalDate.parse("2026-12-30"), today, 3))
        val text = ShelfDigest.summary(rows, today, 3, ShelfCodes())
        assertTrue(text.startsWith("统计：在架 9 种、9 批、共 31 个"))
        assertTrue(text.contains("大类汇总：烘焙面包 2种（2个）；饮品乳品 1种（3个）；零食饼干 1种（4个）；速食主食 1种（2个）；粮油调味 1种（5个）；日化百货 1种（6个）；其他 2种（9个）"))
        assertTrue(text.contains("已过期：#1 过期货 2026-12-18 2个"))
        assertTrue(text.contains("今天到期（2026-12-19）：#2 桃李酵母面包 1个"))
        assertTrue(text.contains("今天要下架（明天到期）：#3 桃李巧乐角面包（巧克力味） 1个"))
        assertTrue(text.contains("明天要注意（后天到期）：#4 徐园炖梨 3个"))
        assertTrue(text.contains("临期（3天内其余）：#5 奥利奥饼干 2026-12-22 4个；#6 康师傅方便面 2026-12-22 2个"))
        assertTrue(text.contains("[烘焙面包] 2种（2个）\n- 桃李巧乐角面包（巧克力味） · 1个\n- 桃李酵母面包 · 1个"))
        assertTrue(text.contains("[零食饼干] 1种（4个）\n- 奥利奥饼干 · 4个"))
        assertTrue(text.contains("[饮品乳品] 1种（3个）\n- 徐园炖梨 · 3个"))
        assertTrue(text.contains("[速食主食] 1种（2个）\n- 康师傅方便面 · 2个"))
        assertTrue(text.contains("[粮油调味] 1种（5个）\n- 海天生抽 · 5个"))
        assertTrue(text.contains("[日化百货] 1种（6个）\n- 清风抽纸 · 6个"))
        assertTrue(text.contains("[其他] 2种（9个）\n- 无名货 · 7个\n- 过期货 · 2个"))
        assertFalse(text.contains("已下架面包"))
        val pullLine = text.lineSequence().first { it.startsWith("今天要下架（明天到期）：") }
        assertFalse(pullLine.contains("桃李酵母面包"))
        val todayLine = text.lineSequence().first { it.startsWith("今天到期（") }
        assertFalse(todayLine.contains("巧克力"))
    }

    @Test
    fun aManualKindMovesTheDigestWithTheShelfGrid() {
        val today = LocalDate.of(2026, 12, 19)
        val rows = listOf(batch("smoke", "娇子", "2026-12-30", 2), batch("local", "无名特产", "2026-12-30", 3))
        val overrides = mapOf(
            NameText.normalize("娇子") to "零食饼干",
            NameText.normalize("无名特产") to "粮油调味",
        )
        val grid = ShelfKinds.categoryGrid(rows, overrides)
        val text = ShelfDigest.summary(rows, today, 3, ShelfCodes(), overrides)
        assertEquals(1, grid.first { it.key == "零食饼干" }.sku)
        assertEquals(3, grid.first { it.key == "粮油调味" }.pieces)
        assertTrue(text.contains("大类汇总：零食饼干 1种（2个）；粮油调味 1种（3个）"))
        assertTrue(text.contains("[零食饼干] 1种（2个）\n- 娇子 · 2个"))
        assertTrue(text.contains("[粮油调味] 1种（3个）\n- 无名特产 · 3个"))
        assertFalse(text.contains("[其他]"))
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
