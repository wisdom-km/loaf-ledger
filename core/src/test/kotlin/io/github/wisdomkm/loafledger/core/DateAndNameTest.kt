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

class DateAndNameTest {
    @Test
    fun readsAnIsoDateAndAChineseDate() {
        assertEquals(LocalDate.parse("2026-12-16"), DateText.parse("最好在 2026-12-16 前"))
        assertEquals(LocalDate.parse("2026-12-16"), DateText.parse("2026年12月16日"))
        assertEquals(LocalDate.parse("2026-12-17"), DateText.parse("20261217"))
        assertEquals(LocalDate.parse("2026-12-17"), DateText.parse("最好在20261217前"))
        assertNull(DateText.parse("2026-13-40"))
        assertNull(DateText.parse("20260231"))
    }

    @Test
    fun readsTheNameAndExpiryOutOfAModelReply() {
        val parsed = LabelReply.parse(
            """
            ```json
            {"name":"红豆面包","expiry":"2026-12-20"}
            ```
            """.trimIndent(),
        )
        assertEquals("红豆面包", parsed.name)
        assertEquals("2026-12-20", parsed.expiryText)
        assertEquals("", parsed.barcode)
    }

    @Test
    fun readsABarcodeOutOfAModelReply() {
        val parsed = LabelReply.parse("""{"barcode":"6901 2345 67890"}""")
        assertEquals("6901 2345 67890", parsed.barcode)
    }

    @Test
    fun keepsARetailBarcodeAndDropsAShortNumber() {
        assertEquals("6901234567890", ProductCodes.normalize("6901 2345 67890"))
        assertEquals("6901234567890", ProductCodes.normalize("条码是6901234567890。"))
        assertEquals("", ProductCodes.normalize("123"))
        assertEquals("", ProductCodes.normalize("123456789012345"))
    }

    @Test
    fun reusesANameAlreadyOnTheBooks() {
        val known = listOf("荔枝珍珍", "蛋糕")
        assertEquals("荔枝珍珍", KnownNames.prefer("荔枝珍珍", known))
        assertEquals("荔枝珍珍", KnownNames.prefer("荔枝 珍珍", known))
        assertEquals("荔枝珍珍", KnownNames.prefer("荔枝珍珍饮料", known))
        assertEquals("草莓蛋糕", KnownNames.prefer("草莓蛋糕", known))
        assertEquals("新牌子", KnownNames.prefer("新牌子", known))
    }

    @Test
    fun readsANewDateAndANewName() {
        val turn = AgentReply.parse(
            """{"say":"好","actions":[{"op":"add_date","name":"蛋糕","expiry":"2026-12-30","quantity":2},{"op":"set_reminder","name":"蛋糕","expiry":"2026-12-17","at":"","quantity":3},{"op":"rename","name":"蛋糕","to":"草莓蛋糕"}]}""",
        )
        assertEquals("add_date", turn.actions[0].op)
        assertEquals("2026-12-30", turn.actions[0].expiry)
        assertEquals(2, turn.actions[0].quantity)
        assertEquals("", turn.actions[1].at)
        assertEquals(3, turn.actions[1].quantity)
        assertEquals("草莓蛋糕", turn.actions[2].to)
        val spoken = AgentReply.plain("add_date set_expiry rename remove 已记下")
        assertFalse(spoken.contains("add_date"))
        assertFalse(spoken.contains("set_expiry"))
        assertFalse(spoken.contains("rename"))
        assertFalse(spoken.contains("remove"))
        assertTrue(spoken.contains("已记下"))
    }
}
