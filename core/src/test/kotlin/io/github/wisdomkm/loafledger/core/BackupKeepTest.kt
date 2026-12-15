package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.kernel.BackupKeep
import io.github.wisdomkm.loafledger.core.kernel.FileBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.time.LocalDateTime

class BackupKeepTest {
    @Test
    fun oneAutoPerDayAndTheNewestFiveDaysStay() {
        val names = listOf(
            "auto-20261215-090000.db",
            "auto-20261215-180000.db",
            "auto-20261214-010000.db",
            "auto-20261213-010000.db",
            "auto-20261212-010000.db",
            "auto-20261211-010000.db",
            "auto-20261210-010000.db",
            "notes.txt",
        )
        assertTrue(BackupKeep.hasAutoToday(names, "20261215"))
        assertFalse(BackupKeep.hasAutoToday(names, "20261216"))
        assertEquals("auto-20261215-120000.db", BackupKeep.autoName(LocalDateTime.parse("2026-12-15T12:00:00")))
        val drop = BackupKeep.dropAutos(names)
        assertTrue(drop.contains("auto-20261215-090000.db"))
        assertTrue(drop.contains("auto-20261210-010000.db"))
        assertFalse(drop.contains("auto-20261215-180000.db"))
        assertFalse(drop.contains("notes.txt"))
    }

    @Test
    fun onlyTheNewestFiveSafetyCopiesStay() {
        val names = (1..7).map { "before-restore-2026121$it-120000.db" }
        assertEquals(
            listOf("before-restore-20261211-120000.db", "before-restore-20261212-120000.db"),
            BackupKeep.dropBefores(names),
        )
        assertEquals(
            "before-restore-20261215-120000.db",
            BackupKeep.beforeRestoreName(LocalDateTime.parse("2026-12-15T12:00:00")),
        )
    }

    @Test
    fun stampOfSortsANewerAutoAheadOfAnOlderSafetyCopy() {
        assertEquals("20261215-090000", BackupKeep.stampOf("auto-20261215-090000.db"))
        assertEquals("20261210-180000", BackupKeep.stampOf("before-restore-20261210-180000.db"))
        assertNull(BackupKeep.stampOf("notes.txt"))
        val names = listOf(
            "before-restore-20261210-180000.db",
            "auto-20261215-090000.db",
            "auto-20261214-010000.db",
            "before-restore-20261215-120000.db",
        )
        val ordered = names.sortedByDescending { BackupKeep.stampOf(it).orEmpty() }
        assertEquals(
            listOf(
                "before-restore-20261215-120000.db",
                "auto-20261215-090000.db",
                "auto-20261214-010000.db",
                "before-restore-20261210-180000.db",
            ),
            ordered,
        )
    }

    @Test
    fun aSafetyCopyCanPutTheLiveFileBack() {
        val dir = Files.createTempDirectory("loaf-rollback").toFile()
        val live = dir.resolve("loaf-ledger.db")
        live.writeText("live")
        val safety = dir.resolve("backups/before-restore-20261215-120000.db")
        FileBackup.exportFile(live, safety)
        live.writeText("incoming")
        FileBackup.restoreFile(safety, live)
        assertEquals("live", live.readText())
    }
}
