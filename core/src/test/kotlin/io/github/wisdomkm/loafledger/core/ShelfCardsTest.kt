package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.application.ShelfEdit
import io.github.wisdomkm.loafledger.core.domain.ShelfCards
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ShelfCardsTest {
    private val today = LocalDate.parse("2026-12-15")
    private val dueQuestion = "帮我查查有几个商品要到期了"
    private val dueSay = "要到期：桃李面包 2 个，徐园炖梨 1 个，都是明天到期。"
    private val rows = listOf(
        batch("bread", "桃李面包", "2026-12-16", 2),
        batch("pear16", "徐园炖梨", "2026-12-16", 1),
        batch("pear20", "徐园炖梨", "2026-12-20", 1),
        batch("pear25", "徐园炖梨", "2026-12-25", 1),
    )

    @Test
    fun anEmptyShowKeepsOnlyTomorrowWhenTheAnswerSaysSo() {
        val picked = ShelfCards.pick(emptyList(), dueSay, rows, dueQuestion, today, 3)
        assertEquals(listOf("pear16", "bread"), picked.map { it.id })
    }

    @Test
    fun aShowOfEveryBatchStillDropsLaterDatesOnADueQuestion() {
        val picked = ShelfCards.pick(rows.map { it.id }, dueSay, rows, dueQuestion, today, 3)
        assertEquals(listOf("pear16", "bread"), picked.map { it.id })
    }

    @Test
    fun askingHowManyOfOneNameKeepsEveryDate() {
        val picked = ShelfCards.pick(emptyList(), "徐园炖梨有 3 批。", rows, "徐园炖梨有几个", today, 3)
        assertEquals(listOf("pear16", "pear20", "pear25"), picked.map { it.id })
    }

    @Test
    fun aLaterDayInTheQuestionKeepsThoseBatches() {
        val picked = ShelfCards.pick(rows.map { it.id }, dueSay, rows, "12月20号以后有哪些", today, 3)
        assertEquals(listOf("pear16", "bread", "pear20", "pear25"), picked.map { it.id })
    }

    @Test
    fun aNamedDayThatIsAlreadyGoneDoesNotShowAnotherDate() {
        val left = listOf(batch("pear25", "徐园炖梨", "2026-12-25", 1))
        val picked = ShelfCards.pick(
            emptyList(),
            "20号到期的徐园炖梨已下架",
            left,
            "把20号的徐园炖梨下架",
            today,
            3,
        )
        assertEquals(emptyList<String>(), picked.map { it.id })
    }

    @Test
    fun aBroadInventoryQuestionDoesNotAttachEveryBatch() {
        val many = (1..19).map { index ->
            batch("id$index", "货$index", today.plusDays(index.toLong()).toString(), 1)
        }
        val say = many.joinToString(" ") { "${it.productName} ${it.quantity}个" }
        val picked = ShelfCards.pick(emptyList(), say, many, "统计一下商品总库存", today, 3)
        assertEquals(emptyList<String>(), picked.map { it.id })
        assertEquals(true, ShelfCards.broadInventoryQuestion("统计一下商品总库存"))
    }

    @Test
    fun aSmallInventoryStillShowsTheBatches() {
        val say = rows.joinToString(" ") { "${it.productName} ${it.quantity}个" }
        val picked = ShelfCards.pick(emptyList(), say, rows, "统计库存", today, 3)
        assertEquals(listOf("pear16", "bread", "pear20", "pear25"), picked.map { it.id })
    }

    @Test
    fun anExplicitShowOnAnInventoryQuestionKeepsThoseBatches() {
        val say = "在架共 4 种、4 批、共 5 个。"
        val picked = ShelfCards.pick(listOf("bread", "pear16"), say, rows, "统计一下商品总库存", today, 3)
        assertEquals(listOf("pear16", "bread"), picked.map { it.id })
    }

    @Test
    fun aNamedProductOrADueListIsNotCapped() {
        val loaves = (0 until 8).map { index ->
            batch("b$index", "桃李面包", today.plusDays(index.toLong()).toString(), 1)
        }
        val stock = ShelfCards.pick(
            emptyList(),
            "桃李面包有 8 批。",
            loaves,
            "桃李面包还有多少库存",
            today,
            3,
        )
        assertEquals(loaves.map { it.id }, stock.map { it.id })
        val many = rows + (1..16).map { index ->
            batch("extra$index", "货$index", today.plusDays(10L + index).toString(), 1)
        }
        val say = "要到期：桃李面包 2 个，徐园炖梨 1 个，都是明天到期。"
        val due = ShelfCards.pick(emptyList(), say, many, "今天有哪些商品要过期", today, 3)
        assertEquals(listOf("pear16", "bread"), due.map { it.id })
        assertEquals(false, ShelfCards.broadInventoryQuestion("今天有哪些商品要过期"))
    }

    @Test
    fun aWriteWithAnEmptyShowReturnsNothingWhenFallbackIsOff() {
        val picked = ShelfCards.pick(emptyList(), "已改好。", rows, "改一下个数", today, 3, allowFallback = false)
        assertEquals(emptyList<String>(), picked.map { it.id })
    }

    @Test
    fun crossYearMonthDayAndMonthEndBareDayRollForward() {
        val dec28 = LocalDate.parse("2026-12-28")
        val yearEndRows = listOf(
            batch("jan2", "纯珍杏仁露", "2027-01-02", 4),
            batch("dec20", "桃李面包", "2026-12-20", 1),
        )
        val pickedMonthDay = ShelfCards.pick(
            emptyList(),
            "1月2日到期：纯珍杏仁露 4 个。",
            yearEndRows,
            "1月2日有哪些到期",
            dec28,
            7,
        )
        assertEquals(listOf("jan2"), pickedMonthDay.map { it.id })
        val pickedBareDay = ShelfCards.pick(
            emptyList(),
            "2号到期：纯珍杏仁露 4 个。",
            yearEndRows,
            "2号有哪些到期",
            dec28,
            7,
        )
        assertEquals(listOf("jan2"), pickedBareDay.map { it.id })
        val pickedRecentPast = ShelfCards.pick(
            emptyList(),
            "12月20日已过期：桃李面包 1 个。",
            yearEndRows,
            "哪些已经过期",
            dec28,
            7,
        )
        assertEquals(listOf("dec20"), pickedRecentPast.map { it.id })
    }

    @Test
    fun clearRemovedDropsOnlyRemovedBatchesAndLogsTheCount() {
        val store = MemoryBatchStore()
        val events = mutableListOf<LogEvent>()
        val edit = ShelfEdit(store, AppLogger { events += it })
        store.insert(batch("on", "桃李面包", "2026-12-16", 2))
        store.insert(batch("gone", "徐园炖梨", "2026-12-20", 1).copy(status = ShelfStatus.REMOVED))
        assertEquals(1, edit.clearRemoved("req-clear"))
        assertEquals(listOf("on"), store.all().map { it.id })
        val logged = events.single()
        assertEquals("removed_cleared", logged.event)
        assertEquals("req-clear", logged.requestId)
        assertEquals("shelf", logged.module)
        assertEquals("1", logged.fields["count"])
    }

    private fun batch(id: String, name: String, expiry: String, quantity: Int): StoredBatch {
        return StoredBatch(
            id = id,
            productId = "p",
            productName = name,
            expiry = LocalDate.parse(expiry),
            quantity = quantity,
            photoPath = "date.jpg",
            namePhotoPath = "front.jpg",
            stockedAt = Instant.parse("2026-12-14T00:00:00Z"),
            status = ShelfStatus.ON_SHELF,
        )
    }
}
