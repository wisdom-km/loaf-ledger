package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.application.ShelfEdit
import io.github.wisdomkm.loafledger.core.domain.AgentReply
import io.github.wisdomkm.loafledger.core.domain.BatchPick
import io.github.wisdomkm.loafledger.core.domain.ClockText
import io.github.wisdomkm.loafledger.core.domain.ReminderWhen
import io.github.wisdomkm.loafledger.core.domain.DateText
import io.github.wisdomkm.loafledger.core.domain.KnownNames
import io.github.wisdomkm.loafledger.core.domain.Due
import io.github.wisdomkm.loafledger.core.domain.HomeBoard
import io.github.wisdomkm.loafledger.core.domain.ShelfAnswer
import io.github.wisdomkm.loafledger.core.domain.ShelfSlice
import io.github.wisdomkm.loafledger.core.domain.ShelfBrief
import io.github.wisdomkm.loafledger.core.domain.ShelfQuestion
import io.github.wisdomkm.loafledger.core.domain.SoonWindow
import io.github.wisdomkm.loafledger.core.domain.LabelReply
import io.github.wisdomkm.loafledger.core.domain.MonthBoard
import io.github.wisdomkm.loafledger.core.domain.ProductCodes
import io.github.wisdomkm.loafledger.core.domain.NextChime
import io.github.wisdomkm.loafledger.core.domain.ProductBoard
import io.github.wisdomkm.loafledger.core.domain.PullVisit
import io.github.wisdomkm.loafledger.core.domain.ReminderPlan
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.kernel.FileBackup
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import io.github.wisdomkm.loafledger.core.kernel.LogLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class RuleTest {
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
    fun groupsOnShelfBatchesAroundToday() {
        val today = LocalDate.parse("2026-12-14")
        val sections = HomeBoard.sections(
            listOf(
                batch("a", today.minusDays(1)),
                batch("b", today),
                batch("c", today.plusDays(1)),
                batch("d", today.plusDays(4)),
                batch("e", today, status = ShelfStatus.REMOVED),
            ),
            today,
        )
        assertEquals(listOf(Due.OVERDUE, Due.TODAY, Due.SOON, Due.LATER), sections.map { it.due })
        assertEquals("b", sections[1].batches.single().id)
        assertEquals(Due.LATER, HomeBoard.dueOf(today.plusDays(4), today, 3))
        assertEquals(Due.SOON, HomeBoard.dueOf(today.plusDays(3), today, 3))
        assertEquals(Due.LATER, HomeBoard.dueOf(today.plusDays(2), today, 1))
    }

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

    @Test
    fun marksOnlyTheDaysThatStillHaveStock() {
        val today = LocalDate.parse("2026-12-17")
        val marks = MonthBoard.marks(
            2026,
            12,
            listOf(
                batch("a", today),
                batch("b", today),
                batch("c", today.plusDays(1)),
                batch("gone", today, status = ShelfStatus.REMOVED),
                batch("other", LocalDate.parse("2027-01-02")),
            ),
        )
        assertEquals(31, marks.size)
        assertEquals(2, marks.first { it.date == today }.count)
        assertEquals(1, marks.first { it.date == today.plusDays(1) }.count)
        assertEquals(listOf("a", "b"), MonthBoard.on(today, listOf(batch("b", today), batch("a", today))).map { it.id })
    }

    @Test
    fun listsEachExpiryUnderTheSameProductName() {
        val today = LocalDate.parse("2026-12-14")
        val rows = ProductBoard.of(
            "蛋糕",
            listOf(
                batch("later", today.plusDays(3), productName = "蛋糕"),
                batch("milk", today, productName = "牛奶"),
                batch("gone", today.plusDays(1), productName = "蛋糕", status = ShelfStatus.REMOVED),
                batch("today", today, productName = "蛋糕"),
            ),
        )
        assertEquals(listOf("today", "later"), rows.map { it.id })
    }

    @Test
    fun mentionsOverdueTodayAndTomorrowOnly() {
        val today = LocalDate.parse("2026-12-14")
        val mentioned = ReminderPlan.mention(
            listOf(
                batch("late", today.minusDays(2)),
                batch("today", today),
                batch("tomorrow", today.plusDays(1)),
                batch("later", today.plusDays(3)),
                batch("gone", today, status = ShelfStatus.REMOVED),
            ),
            today,
        )
        assertEquals(listOf("late", "today", "tomorrow"), mentioned.map { it.id })
    }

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
    fun dropsSecretFieldsFromALogLine() {
        val line = LogLine.format(
            "2026-12-14T00:00:00Z",
            LogEvent(
                level = LogLevel.ERROR,
                event = "label_read_failed",
                requestId = "req-9",
                module = "ark",
                fields = mapOf("apiKey" to "secret-value", "http" to "401"),
            ),
        )
        assertTrue(line.contains("request_id=req-9"))
        assertTrue(line.contains("http=401"))
        assertFalse(line.contains("secret-value"))
        assertFalse(line.contains("apiKey"))
    }

    @Test
    fun sellingTheLastOneClearsTheShelf() {
        val store = MemoryBatchStore()
        val shelf = ShelfEdit(store, MemoryLogger())
        val last = batch("cake", LocalDate.parse("2026-12-17"), productName = "蛋糕")
        store.insert(last)
        assertNull(shelf.sellOne(last.id, 1, "req-last"))
        assertEquals(ShelfStatus.REMOVED, store.all().single().status)
        val several = last.copy(id = "more", quantity = 3)
        store.insert(several)
        assertNull(shelf.sellOne(several.id, 3, "req-more"))
        assertEquals(2, store.all().first { it.id == "more" }.quantity)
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
    fun hidesTheBatchIdFromTheShopkeeper() {
        val raw = "在架没有面包；17 号到期的是蛋糕（id=aa9140e6-812b-4c8c-8bfe-5fb1f48e6812），已设 16 号 20:00。"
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

    @Test
    fun asksWhichDayWhenTwoBatchesShareAName() {
        val rows = listOf(
            batch("a", LocalDate.parse("2026-12-17"), productName = "蛋糕"),
            batch("b", LocalDate.parse("2026-12-25"), productName = "蛋糕"),
            batch("c", LocalDate.parse("2026-12-20"), productName = "草莓蛋糕"),
            batch("d", LocalDate.parse("2026-12-17"), productName = "蛋糕"),
        )
        val many = BatchPick.match(rows.filter { it.id != "d" }, "蛋糕", null)
        assertTrue(many is BatchPick.Match.Many)
        assertEquals(
            listOf(LocalDate.parse("2026-12-17"), LocalDate.parse("2026-12-25")),
            (many as BatchPick.Match.Many).dates,
        )
        val one = BatchPick.match(rows, "蛋糕", LocalDate.parse("2026-12-25"))
        assertEquals("b", (one as BatchPick.Match.One).batch.id)
        assertTrue(BatchPick.match(rows, "面包", null) is BatchPick.Match.None)
        val berry = BatchPick.match(rows, "草莓蛋糕", null)
        assertEquals("c", (berry as BatchPick.Match.One).batch.id)
        val sameDay = BatchPick.match(rows.filter { it.id != "b" }, "蛋糕", LocalDate.parse("2026-12-17"))
        assertTrue(sameDay is BatchPick.Match.SameDay)
        assertEquals(2, (sameDay as BatchPick.Match.SameDay).count)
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

    @Test
    fun restoresAFileAfterTheOriginalIsDeleted() {
        val dir = Files.createTempDirectory("loaf-backup").toFile()
        val source = dir.resolve("ledger.bin")
        source.writeText("batch-1")
        val backup = dir.resolve("backup/ledger.bin")
        FileBackup.exportFile(source, backup)
        source.delete()
        FileBackup.restoreFile(backup, source)
        assertEquals("batch-1", source.readText())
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
