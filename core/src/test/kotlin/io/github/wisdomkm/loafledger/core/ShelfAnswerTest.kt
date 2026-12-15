package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.AgentReply
import io.github.wisdomkm.loafledger.core.domain.BatchPick
import io.github.wisdomkm.loafledger.core.domain.ClockText
import io.github.wisdomkm.loafledger.core.domain.DateText
import io.github.wisdomkm.loafledger.core.domain.Due
import io.github.wisdomkm.loafledger.core.domain.HomeBoard
import io.github.wisdomkm.loafledger.core.domain.KnownNames
import io.github.wisdomkm.loafledger.core.domain.LabelReply
import io.github.wisdomkm.loafledger.core.domain.NextChime
import io.github.wisdomkm.loafledger.core.domain.ProductCodes
import io.github.wisdomkm.loafledger.core.domain.PullVisit
import io.github.wisdomkm.loafledger.core.domain.ReminderPlan
import io.github.wisdomkm.loafledger.core.domain.ReminderWhen
import io.github.wisdomkm.loafledger.core.domain.ShelfAnswer
import io.github.wisdomkm.loafledger.core.domain.ShelfBrief
import io.github.wisdomkm.loafledger.core.domain.ShelfQuestion
import io.github.wisdomkm.loafledger.core.domain.ShelfSlice
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.SoonWindow
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ShelfAnswerTest {
    @Test
    fun speaksExpiredBeforeSoonAndSkipsLaterWording() {
        val today = LocalDate.parse("2026-12-15")
        val zone = ZoneId.of("Asia/Shanghai")
        val cake = batch("cake", LocalDate.parse("2026-12-17"), productName = "蛋糕")
            .copy(reminderAt = Instant.parse("2026-12-16T12:00:00Z"))
        val sections = HomeBoard.sections(
            listOf(
                batch("a", LocalDate.parse("2025-12-01"), productName = "荔枝"),
                batch("b", LocalDate.parse("2025-12-23"), productName = "荔枝味汽水"),
                batch("c", LocalDate.parse("2025-12-23"), productName = "荔枝珍珍"),
                cake,
            ),
            today,
            3,
        )
        val text = ShelfBrief.text(sections, today, 3, zone)
        assertTrue(text.indexOf("已过期") < text.indexOf("· 荔枝 ·"))
        assertTrue(text.indexOf("· 荔枝 ·") < text.indexOf("快要过期"))
        assertTrue(text.indexOf("快要过期") < text.indexOf("· 蛋糕 ·"))
        assertTrue(text.contains("已经过期 3 件"))
        assertTrue(text.contains("3 天内要到期 1 件"))
        assertTrue(text.contains("· 提醒 12月16日 20:00"))
        assertFalse(text.contains("更晚"))
    }

    @Test
    fun answersOnlyTheGoodsTheQuestionNamed() {
        val today = LocalDate.parse("2026-12-15")
        val soonCake = batch("soon", LocalDate.parse("2026-12-17"), productName = "蛋糕")
        val laterCake = batch("later", LocalDate.parse("2026-12-25"), productName = "蛋糕").copy(quantity = 1)
        val laterBerry = batch("berry", LocalDate.parse("2026-12-25"), productName = "草莓蛋糕")
        val rows = listOf(soonCake, laterCake, laterBerry)
        val names = listOf("蛋糕", "草莓蛋糕")
        val soonOnly = ShelfAnswer.text(
            rows,
            today,
            3,
            ShelfAnswer.lookup("帮我查看有几个商品快要过期的。", names)!!,
        )
        assertTrue(soonOnly.startsWith("快要过期的一共有 1 个。"))
        assertTrue(soonOnly.contains("蛋糕"))
        assertFalse(soonOnly.contains("草莓蛋糕"))
        assertFalse(soonOnly.contains("未过期"))
        val notExpired = ShelfAnswer.text(
            rows,
            today,
            3,
            ShelfAnswer.lookup("帮我查看有几个货没有过期的。", names)!!,
        )
        assertTrue(notExpired.startsWith("没有过期的一共有 3 个。"))
        assertFalse(notExpired.contains("快要过期\n"))
        val oneKind = ShelfAnswer.text(
            rows,
            today,
            3,
            ShelfAnswer.lookup("帮我查看蛋糕这个品有几个。", names)!!,
        )
        assertTrue(oneKind.startsWith("蛋糕一共有 2 个。"))
        assertFalse(oneKind.contains("草莓蛋糕"))
        assertFalse(oneKind.contains("未过期"))
        val total = ShelfAnswer.text(
            rows,
            today,
            3,
            ShelfAnswer.lookup("帮我查蛋糕这个商品一共有几个。", names)!!,
        )
        assertEquals(oneKind, total)
        val pullLookup = ShelfAnswer.lookup("帮我查查有几个商品需要下架。", names)!!
        assertFalse(pullLookup.full)
        assertTrue(pullLookup.pull)
        val pull = ShelfAnswer.text(rows, today, 3, pullLookup)
        assertTrue(pull.startsWith("需要下架的一共有 1 个。"))
        assertTrue(pull.contains("蛋糕"))
        assertFalse(pull.contains("草莓蛋糕"))
        assertFalse(pull.contains("未过期"))
        assertFalse(pull.contains("今天是"))
        val namedPull = ShelfAnswer.text(
            rows,
            today,
            3,
            ShelfAnswer.lookup("蛋糕有几个需要下架", names)!!,
        )
        assertTrue(namedPull.startsWith("蛋糕需要下架的一共有 1 个。"))
        assertFalse(namedPull.contains("2026-12-25"))
        assertTrue(ShelfAnswer.asksPull("帮我查查有几个商品需要下架。"))
        assertFalse(ShelfAnswer.asksPull("把蛋糕下架"))
        assertNull(ShelfAnswer.lookup("有几个呀？", names))
        assertTrue(ShelfAnswer.asksCount("有几个呀？"))
        assertEquals(
            "草莓蛋糕",
            ShelfAnswer.lookup("草莓蛋糕一共有几个", names)!!.name,
        )
        assertNull(ShelfAnswer.lookup("把蛋糕下架", names))
        assertNull(ShelfAnswer.lookup("帮我查查", names))
        assertTrue(ShelfAnswer.lookup("帮我查查哪些货", names)!!.full)
        assertNull(ShelfSlice.toLookup(ShelfSlice.parse("""{"filter":"all","name":""}"""), names, allowFull = false))
        val soonChoice = ShelfSlice.toLookup(ShelfSlice.parse("""{"filter":"soon","name":""}"""), names, false)!!
        val soonText = ShelfAnswer.text(rows, today, 3, soonChoice)
        assertTrue(soonText.startsWith("快要过期的一共有 1 个。"))
        assertFalse(soonText.contains("草莓蛋糕"))
        assertFalse(soonText.contains("未过期"))
        val pulled = ShelfSlice.toLookup(ShelfSlice.parse("""{"filter":"pull","name":""}"""), names, false)!!
        assertTrue(pulled.pull)
        assertFalse(ShelfAnswer.text(rows, today, 3, pulled).contains("草莓蛋糕"))
        assertNull(ShelfSlice.toLookup(ShelfSlice.parse("""{"filter":"named","name":"面包"}"""), names, false))
        val one = ShelfSlice.toLookup(ShelfSlice.parse("""{"filter":"soon","name":"蛋糕"}"""), names, false)!!
        assertEquals("蛋糕", one.name)
        assertTrue(ShelfAnswer.dumps("今天是 2026-12-15。\n未过期\n· 蛋糕 · 1个\n· 面包 · 1个"))
        assertFalse(ShelfAnswer.dumps("已改到 20:00"))
        val asked = "帮我查一下 20 号以后的，有几个品要过期呢?"
        val byDay = ShelfAnswer.lookup(asked, names, today)!!
        assertEquals(LocalDate.parse("2026-12-20"), byDay.from)
        assertNull(byDay.dues)
        val after = ShelfAnswer.text(
            listOf(
                batch("early", LocalDate.parse("2026-12-16"), productName = "蛋糕").copy(quantity = 2),
                batch("on", LocalDate.parse("2026-12-20"), productName = "面包"),
            ),
            today,
            3,
            byDay,
        )
        assertTrue(after.startsWith("12月20日及以后要到期的一共有 1 个。"))
        assertTrue(after.contains("面包"))
        assertFalse(after.contains("蛋糕"))
        assertFalse(after.contains("草莓蛋糕"))
        val fromModel = ShelfSlice.toLookup(
            ShelfSlice.parse("""{"filter":"after","day":"2026-12-20","name":""}"""),
            names,
            false,
        )!!
        assertEquals(LocalDate.parse("2026-12-20"), fromModel.from)
    }

    @Test
    fun readsASoonWindowAndLeavesALookupAlone() {
        assertEquals(3, SoonWindow.asked("三天内算快要过期"))
        assertEquals(7, SoonWindow.asked("快要过期改成7天"))
        assertEquals(2, SoonWindow.asked("两天内算快要过期"))
        assertEquals(31, SoonWindow.asked("三十一天内算快要过期"))
        assertNull(SoonWindow.asked("帮我查查哪些货快要到期了"))
        assertTrue(ShelfQuestion.lists("帮我查查哪些货快要到期了。"))
        assertFalse(ShelfQuestion.changes("帮我查查哪些货快要到期了。"))
        assertTrue(ShelfQuestion.changes("把荔枝下架"))
    }

    private fun batch(
        id: String,
        expiry: LocalDate,
        status: ShelfStatus = ShelfStatus.ON_SHELF,
        productName: String = id,
    ): StoredBatch {
        return StoredBatch(
            id = id,
            productId = "p",
            productName = productName,
            expiry = expiry,
            quantity = 1,
            photoPath = "$id.jpg",
            stockedAt = Instant.parse("2026-12-14T00:00:00Z"),
            status = status,
        )
    }
}
