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
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderPlanTest {
    @Test
    fun readsAShopClockAndRollsPastTimesToTheNextDay() {
        assertEquals(21 to 0, ClockText.parse("21:00"))
        assertEquals(9 to 5, ClockText.parse("9:05"))
        assertNull(ClockText.parse("24:00"))
        val zone = ZoneId.of("Asia/Shanghai")
        val early = ZonedDateTime.of(2026, 12, 14, 20, 0, 0, 0, zone)
        val late = ZonedDateTime.of(2026, 12, 14, 21, 0, 0, 0, zone)
        assertEquals(14, NextChime.at(early, 21, 0).dayOfMonth)
        assertEquals(15, NextChime.at(late, 21, 0).dayOfMonth)
    }

    @Test
    fun plansTheEveningBeforeExpiry() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = ZonedDateTime.of(LocalDate.parse("2026-12-14"), LocalTime.of(12, 0), zone)
        val at = ReminderWhen.plan(LocalDate.parse("2026-12-17"), now, 20, 0)
        assertEquals(
            ZonedDateTime.of(LocalDate.parse("2026-12-16"), LocalTime.of(20, 0), zone).toInstant(),
            at,
        )
    }

    @Test
    fun usesTheExpiryDayWhenTheEveningBeforeHasPassed() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = ZonedDateTime.of(LocalDate.parse("2026-12-16"), LocalTime.of(21, 0), zone)
        val at = ReminderWhen.plan(LocalDate.parse("2026-12-17"), now, 20, 0)
        assertEquals(
            ZonedDateTime.of(LocalDate.parse("2026-12-17"), LocalTime.of(20, 0), zone).toInstant(),
            at,
        )
        val later = ZonedDateTime.of(LocalDate.parse("2026-12-18"), LocalTime.of(9, 0), zone)
        assertNull(ReminderWhen.plan(LocalDate.parse("2026-12-17"), later, 20, 0))
    }

    @Test
    fun readsAReminderTheAssistantWrote() {
        val turn = AgentReply.parse(
            """{"say":"已定在16日20:00","actions":[{"op":"set_reminder","batch_id":"cake","at":"2026-12-16T20:00"}]}""",
        )
        assertEquals("已定在16日20:00", turn.say)
        assertEquals("set_reminder", turn.actions.single().op)
        assertEquals("cake", turn.actions.single().batchId)
        val talk = AgentReply.parse("蛋糕明天到期，要不要改提醒？")
        assertTrue(talk.actions.isEmpty())
        assertEquals("蛋糕明天到期，要不要改提醒？", talk.say)
    }

    @Test
    fun saysToPullTheGoodsTheDayBefore() {
        val row = batch("pear", LocalDate.parse("2026-12-20"), productName = "炖梨").copy(quantity = 3)
        val dayBefore = LocalDate.parse("2026-12-19")
        assertEquals("3 个需要下架", ReminderPlan.action(row, dayBefore))
        assertEquals("炖梨，3 个需要下架", ReminderPlan.line(row, dayBefore))
        assertEquals("这一天要下架 3 个", ReminderPlan.pullHeading(listOf(row)))
        assertEquals("今天要下架 3 个", ReminderPlan.pullHeading(listOf(row), today = true))
        assertEquals("3 个今天到期，需要下架", ReminderPlan.action(row, row.expiry))
        assertEquals("3 个已经过期，需要下架", ReminderPlan.action(row, row.expiry.plusDays(1)))
        val early = batch("cake", LocalDate.parse("2026-12-25"), productName = "蛋糕")
        assertEquals("1 个，12月25日到期，需要下架", ReminderPlan.action(early, LocalDate.parse("2026-12-19")))
    }

    @Test
    fun notifiesAReminderOnceItIsDue() {
        val dueAt = Instant.parse("2026-12-16T12:00:00Z")
        val row = batch("cake", LocalDate.parse("2026-12-17"), productName = "蛋糕")
            .copy(reminderAt = dueAt, reminderSent = false)
        assertEquals(1, ReminderPlan.pending(listOf(row), dueAt).size)
        assertNull(ReminderPlan.upcoming(listOf(row), dueAt))
        val waiting = row.copy(reminderAt = Instant.parse("2026-12-16T13:00:00Z"))
        assertTrue(ReminderPlan.pending(listOf(waiting), dueAt).isEmpty())
        assertEquals(waiting.reminderAt, ReminderPlan.upcoming(listOf(waiting), dueAt))
        val sent = row.copy(reminderSent = true)
        val later = row.copy(id = "later", reminderAt = Instant.parse("2026-12-16T13:00:00Z"))
        val tomorrow = row.copy(id = "tomorrow", reminderAt = Instant.parse("2026-12-17T00:30:00Z"))
        val gone = row.copy(id = "gone", status = ShelfStatus.REMOVED)
        val quiet = batch("quiet", LocalDate.parse("2026-12-17"), productName = "面包")
        val open = ReminderPlan.arrived(listOf(sent, later, tomorrow, gone, quiet), dueAt, ZoneId.of("UTC"))
        assertEquals(listOf("cake", "later"), open.map { it.id })
        assertTrue(ReminderPlan.pending(listOf(sent), dueAt).isEmpty())
        assertTrue(ReminderPlan.pending(listOf(later), dueAt).isEmpty())
        val shanghai = ZoneId.of("Asia/Shanghai")
        val at1305 = Instant.parse("2026-12-15T05:05:00Z")
        val pear = batch("pear", LocalDate.parse("2026-12-16"), productName = "炖梨")
            .copy(reminderAt = Instant.parse("2026-12-14T20:25:00Z"))
        val cakeLater = batch("cake", LocalDate.parse("2026-12-16"), productName = "蛋糕")
            .copy(quantity = 2, reminderAt = Instant.parse("2026-12-15T06:00:00Z"))
        val nextWeek = batch("next", LocalDate.parse("2026-12-20"), productName = "炖梨")
            .copy(reminderAt = Instant.parse("2026-12-19T13:00:00Z"))
        val listed = ReminderPlan.arrived(listOf(pear, cakeLater, nextWeek), at1305, shanghai)
        assertEquals(listOf("pear", "cake"), listed.map { it.id })
        assertTrue(ReminderPlan.pending(listOf(cakeLater), at1305).isEmpty())
        assertTrue(ReminderPlan.opens(PullVisit.START))
        assertTrue(ReminderPlan.opens(PullVisit.CLOCK))
        assertFalse(ReminderPlan.opens(PullVisit.RETURN))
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
