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
    fun aWriteWithAnEmptyShowReturnsNothingWhenFallbackIsOff() {
        val picked = ShelfCards.pick(emptyList(), "已改好。", rows, "改一下个数", today, 3, allowFallback = false)
        assertEquals(emptyList<String>(), picked.map { it.id })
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
