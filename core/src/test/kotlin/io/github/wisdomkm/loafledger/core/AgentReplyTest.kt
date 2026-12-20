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
import io.github.wisdomkm.loafledger.core.domain.ThinkGear
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AgentReplyTest {
    @Test
    fun hidesTheBatchIdFromTheShopkeeper() {
        val raw = "在架没有面包；17 号到期的是蛋糕（id=aa9140e6-812b-4c8c-8bfe-5fb1f48e6812），已设 16 号 20:00。"
        assertEquals(ThinkGear.LOW, ThinkGear.stored(null))
        assertEquals("low", ThinkGear.effort("low"))
        assertEquals("low", ThinkGear.effort(""))
        assertEquals("high", ThinkGear.effort("mid"))
        assertEquals("max", ThinkGear.effort("high"))
        assertEquals(4096, ThinkGear.tokens("low"))
        assertEquals(6144, ThinkGear.tokens("mid"))
        assertEquals(8192, ThinkGear.tokens("high"))
        assertEquals(4096, ThinkGear.tokens("nope"))
        assertEquals("", AgentReply.saySoFar("""{"actions":[]}"""))
        assertEquals("20号之后有1个", AgentReply.saySoFar("""{"say":"20号之后有1个"""))
        assertEquals("20号之后有1个", AgentReply.saySoFar("""{"say":"20号之后有1个","actions":[]}"""))
        val spoken = AgentReply.plain(raw)
        assertFalse(spoken.contains("aa9140"))
        assertFalse(spoken.contains("id"))
        assertTrue(spoken.contains("蛋糕"))
        assertTrue(spoken.contains("20:00"))
        val keys = AgentReply.plain("set_reminder batch_id 已记下")
        assertFalse(keys.contains("set_reminder"))
        assertFalse(keys.contains("batch_id"))
        assertTrue(keys.contains("已记下"))
    }

    @Test
    fun unescapeKeepsABackslashAndReadsTabReturnAndUnicode() {
        val raw = """{"say":"a\\b\t\r\u4e2d"}"""
        assertEquals("a\\b\t\r中", AgentReply.parse(raw).say)
        assertFalse(AgentReply.parse(raw).truncated)
        assertEquals("a\\b\t\r中", AgentReply.unescape("""a\\b\t\r\u4e2d"""))
    }

    @Test
    fun aCutOffSayShowsTheWrittenTextAndRunsNoAction() {
        val raw = """{"say":"在架共 13 种、32 个\n- 桃李酵母面包 · 6 个\n- 桃李蛋皮"""
        val turn = AgentReply.parse(raw)
        assertTrue(turn.truncated)
        assertTrue(turn.actions.isEmpty())
        assertFalse(turn.say.contains("{\"say\""))
        assertFalse(turn.say.contains("\\n"))
        assertTrue(turn.say.contains("\n"))
        assertTrue(turn.say.contains("桃李蛋皮"))
        assertEquals(turn.say, AgentReply.saySoFar(raw))
    }

    @Test
    fun anUnclosedUnicodeSayWithATrailingBackslashDoesNotCrash() {
        val raw = """{"say":"货\u4e2d\"""
        val turn = AgentReply.parse(raw)
        assertTrue(turn.truncated)
        assertTrue(turn.actions.isEmpty())
        assertEquals("货中", turn.say)
        assertEquals("货中", AgentReply.saySoFar(raw))
    }

    @Test
    fun anOpenBackslashAtTheEndOfAStreamDoesNotFlicker() {
        assertEquals("hello", AgentReply.saySoFar("""{"say":"hello\"""))
    }

    @Test
    fun plainKeepsBoldMarkers() {
        assertEquals("**在架共 15 种、38 个**", AgentReply.plain("**在架共 15 种、38 个**"))
        assertEquals("- **桃李酵母面包** · 6 个", AgentReply.plain("- **桃李酵母面包** · 6 个"))
    }

    @Test
    fun showAndBatchIdAcceptBareNumbers() {
        val bare = AgentReply.parse(
            """{"say":"两批","show":[1, 2],"actions":[{"op":"rename","batch_id":1,"to":"面包"}]}""",
        )
        assertEquals(listOf("1", "2"), bare.show)
        assertEquals("1", bare.actions.single().batchId)
        val quoted = AgentReply.parse("""{"say":"两批","show":["1","2"],"actions":[]}""")
        assertEquals(listOf("1", "2"), quoted.show)
    }
}
