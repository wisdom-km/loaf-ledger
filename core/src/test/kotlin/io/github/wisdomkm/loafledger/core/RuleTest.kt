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
import io.github.wisdomkm.loafledger.core.domain.ThinkGear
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
