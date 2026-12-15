package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.ShelfKinds
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ShelfKindsTest {
    @Test
    fun theIndexMatchesTheOldBrandAndStaysLinear() {
        val fixture = listOf("南山纯蛋糕", "南山拉丝面包", "酵母面包", "角角面包")
        val extra = (1..500).map { index -> "货%03d面包".format(index) }
        val names = fixture + extra
        val index = ShelfKinds.brandIndex(names)
        names.forEach { name ->
            assertEquals(ShelfKinds.brand(name, names), index[name].orEmpty())
        }
        assertEquals("南山", index["南山纯蛋糕"])
        assertEquals("", index["酵母面包"])
        val started = System.nanoTime()
        val timed = ShelfKinds.brandIndex(names)
        val millis = (System.nanoTime() - started) / 1_000_000
        assertEquals(index, timed)
        assertTrue("brandIndex took ${millis}ms", millis < 500)
    }

    @Test
    fun sevenCategoriesPreferTheLongerWordAndKeepBakeryAheadOfDrinks() {
        assertEquals("烘焙面包", ShelfKinds.kind("桃李面包"))
        assertEquals("烘焙面包", ShelfKinds.kind("南山拉丝面包酸奶味"))
        assertEquals("饮品乳品", ShelfKinds.kind("徐园炖梨"))
        assertEquals("饮品乳品", ShelfKinds.kind("酸奶"))
        assertEquals("零食饼干", ShelfKinds.kind("奥利奥饼干"))
        assertEquals("速食主食", ShelfKinds.kind("康师傅方便面"))
        assertEquals("粮油调味", ShelfKinds.kind("海天酱油"))
        assertEquals("粮油调味", ShelfKinds.kind("花生油"))
        assertEquals("粮油调味", ShelfKinds.kind("白糖"))
        assertEquals("日化百货", ShelfKinds.kind("维达抽纸"))
        assertEquals("其他", ShelfKinds.kind("荔枝"))
        val rows = listOf(
            batch("bread", "桃李面包", 2),
            batch("yogurt-bread", "南山拉丝面包酸奶味"),
            batch("pear", "徐园炖梨"),
            batch("cookie", "奥利奥饼干"),
            batch("noodle", "康师傅方便面"),
            batch("sauce", "海天酱油"),
            batch("lychee", "荔枝"),
            batch("gone", "维达抽纸", status = ShelfStatus.REMOVED),
        )
        val grid = ShelfKinds.categoryGrid(rows)
        assertEquals(ShelfKinds.ALL_CATEGORIES, grid.map { it.key })
        assertEquals(2, grid[0].sku)
        assertEquals(3, grid[0].pieces)
        assertEquals(1, grid[1].sku)
        assertEquals(1, grid[2].sku)
        assertEquals(1, grid[3].sku)
        assertEquals(1, grid[4].sku)
        assertEquals(0, grid[5].sku)
        assertEquals(0, grid[5].pieces)
        assertEquals(1, grid[6].sku)
        assertEquals(listOf("烘焙面包", "饮品乳品", "零食饼干", "速食主食", "粮油调味", "其他"), ShelfKinds.kindChips(rows).map { it.key })
        val names = listOf("南山纯蛋糕", "南山拉丝面包")
        assertEquals("南山", ShelfKinds.brand("南山纯蛋糕", names))
        assertEquals("南山", ShelfKinds.brand("南山拉丝面包", names))
        assertEquals("南山", ShelfKinds.brandIndex(names)["南山纯蛋糕"])
    }

    private fun batch(
        id: String,
        name: String,
        quantity: Int = 1,
        status: ShelfStatus = ShelfStatus.ON_SHELF,
    ): StoredBatch {
        return StoredBatch(
            id = id,
            productId = "p$id",
            productName = name,
            expiry = LocalDate.parse("2026-12-20"),
            quantity = quantity,
            photoPath = "date.jpg",
            stockedAt = Instant.parse("2026-12-14T00:00:00Z"),
            status = status,
        )
    }
}
