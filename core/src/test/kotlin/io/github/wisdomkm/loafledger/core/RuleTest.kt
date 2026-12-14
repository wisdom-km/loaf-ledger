package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.DateText
import io.github.wisdomkm.loafledger.core.domain.Due
import io.github.wisdomkm.loafledger.core.domain.HomeBoard
import io.github.wisdomkm.loafledger.core.domain.LabelReply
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

class RuleTest {
    @Test
    fun readsAnIsoDateAndAChineseDate() {
        assertEquals(LocalDate.parse("2026-12-16"), DateText.parse("最好在 2026-12-16 前"))
        assertEquals(LocalDate.parse("2026-12-16"), DateText.parse("2026年12月16日"))
        assertNull(DateText.parse("2026-13-40"))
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
        assertEquals(listOf(Due.OVERDUE, Due.TODAY, Due.TOMORROW, Due.LATER), sections.map { it.due })
        assertEquals("b", sections[1].batches.single().id)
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
    ): StoredBatch {
        return StoredBatch(
            id = id,
            productId = "p",
            productName = id,
            expiry = expiry,
            quantity = 1,
            photoPath = "$id.jpg",
            stockedAt = Instant.parse("2026-12-14T00:00:00Z"),
            status = status,
        )
    }
}
