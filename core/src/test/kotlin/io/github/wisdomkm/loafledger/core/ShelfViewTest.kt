package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.AgentReply
import io.github.wisdomkm.loafledger.core.domain.ShelfBands
import io.github.wisdomkm.loafledger.core.domain.ShelfCards
import io.github.wisdomkm.loafledger.core.domain.ShelfKinds
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ShelfViewTest {
    private val today = LocalDate.parse("2026-12-15")

    @Test
    fun theDayBeforeExpiryIsTodaysPullAndTomorrowDoesNotRepeatIt() {
        val sections = ShelfBands.sections(
            listOf(
                row("late", "荔枝", today.minusDays(1)),
                row("pull", "蛋糕", today.plusDays(1)),
                row("due", "牛奶", today),
                row("watch", "面包", today.plusDays(2)),
                row("soon", "点心", today.plusDays(3)),
                row("far", "果汁", today.plusDays(6)),
            ),
            today,
            3,
        )
        assertEquals(listOf("已过期", "今天要下架", "明天要注意", "三天内", "更晚"), sections.map { it.title })
        assertEquals(listOf("牛奶", "蛋糕"), sections[1].batches.map { it.productName })
        assertEquals(listOf("面包"), sections[2].batches.map { it.productName })
        assertFalse(sections[2].batches.any { it.productName == "蛋糕" })
        assertEquals("三天以后", sections.last().hint)
    }

    @Test
    fun kindsAndSharedPrefixesCanBeFiltered() {
        val rows = listOf(
            row("a", "南山纯蛋糕", today.plusDays(1)),
            row("b", "南山拉丝面包", today.plusDays(2), quantity = 4),
            row("c", "酵母面包", today.plusDays(6)),
            row("d", "角角面包", today.plusDays(6)),
        )
        val names = rows.map { it.productName }
        assertEquals("烘焙面包", ShelfKinds.kind("南山纯蛋糕"))
        assertEquals("烘焙面包", ShelfKinds.kind("南山拉丝面包酸奶味"))
        assertEquals("南山", ShelfKinds.brand("南山纯蛋糕", names))
        assertEquals("", ShelfKinds.brand("酵母面包", names))
        val kinds = ShelfKinds.kindChips(rows)
        assertEquals(4, kinds.first { it.key == "烘焙面包" }.sku)
        assertEquals(7, kinds.first { it.key == "烘焙面包" }.pieces)
        assertEquals(listOf("南山"), ShelfKinds.brandChips(rows).map { it.key })
        assertEquals(2, ShelfKinds.brandChips(rows).single().sku)
    }

    @Test
    fun anAnswerNamesTheGoodsAndAShorterNameDoesNotStealTheCard() {
        val turn = AgentReply.parse("""{"say":"蛋糕 2 个，明天到期。","show":["pull"],"actions":[]}""")
        assertEquals(listOf("pull"), turn.show)
        val rows = listOf(
            row("pull", "蛋糕", today.plusDays(1), quantity = 2),
            row("berry", "草莓蛋糕", today.plusDays(4)),
        )
        assertEquals(listOf("pull"), ShelfCards.pick(turn.show, turn.say, rows).map { it.id })
        assertEquals(listOf("berry"), ShelfCards.pick(emptyList(), "草莓蛋糕 1 个", rows).map { it.id })
        assertTrue(ShelfCards.pick(emptyList(), "一共 2 个", rows).isEmpty())
    }

    @Test
    fun replacingTheFrontPhotoKeepsTheBarcode() {
        val store = MemoryBatchStore()
        store.insert(row("a", "面包", today, productId = "p1", barcode = "6901234567890"))
        store.insert(row("b", "面包", today.plusDays(2), productId = "p1", barcode = "6901234567890"))
        store.insert(row("c", "蛋糕", today, productId = "p2"))
        store.setPhoto("a", "front", "new.jpg")
        assertEquals("new.jpg", store.all().single { it.id == "a" }.namePhotoPath)
        assertEquals("new.jpg", store.all().single { it.id == "b" }.namePhotoPath)
        assertEquals("front.jpg", store.all().single { it.id == "c" }.namePhotoPath)
        assertEquals("6901234567890", store.all().single { it.id == "a" }.barcode)
    }

    private fun row(
        id: String,
        name: String,
        expiry: LocalDate,
        quantity: Int = 1,
        productId: String = "p",
        barcode: String = "",
    ): StoredBatch {
        return StoredBatch(
            id = id,
            productId = productId,
            productName = name,
            expiry = expiry,
            quantity = quantity,
            photoPath = "date.jpg",
            namePhotoPath = "front.jpg",
            stockedAt = Instant.parse("2026-12-14T00:00:00Z"),
            status = ShelfStatus.ON_SHELF,
            barcode = barcode,
        )
    }
}
