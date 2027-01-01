package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.kernel.BackupFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFormatTest {
    @Test
    fun zipMagicIsTrueEvenWhenTheFileNameIsNotZip() {
        val local = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00)
        val empty = byteArrayOf(0x50, 0x4B, 0x05, 0x06, 0x00, 0x00)
        assertTrue(BackupFormat.isZipHeader(local))
        assertTrue(BackupFormat.isZipHeader(empty))
    }

    @Test
    fun aSqliteHeaderOrAShortHeaderIsNotAZip() {
        assertFalse(BackupFormat.isZipHeader("SQLite format 3".toByteArray()))
        assertFalse(BackupFormat.isZipHeader(byteArrayOf(0x50, 0x4B, 0x00, 0x00)))
        assertFalse(BackupFormat.isZipHeader(byteArrayOf(0x50, 0x4B)))
    }

    @Test
    fun exportNameUsesLoafAndTheSameMagicAcceptsZipBytes() {
        assertEquals("loaf-ledger-20261220.loaf", BackupFormat.exportName("20261220"))
        assertEquals(".loaf", BackupFormat.EXTENSION)
        val magic = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
        assertTrue(BackupFormat.isZipHeader(magic))
        assertTrue(BackupFormat.exportName("20261220").endsWith(BackupFormat.EXTENSION))
        assertFalse(BackupFormat.exportName("20261220").endsWith(".zip"))
    }

    @Test
    fun referencedPhotoNamesDropsBlanksAndKeepsTheLastSegment() {
        assertEquals(emptySet<String>(), BackupFormat.referencedPhotoNames(emptyList()))
        assertEquals(emptySet<String>(), BackupFormat.referencedPhotoNames(listOf("", "   ", "/", "\\")))
        val android = "/data/user/0/io.github.wisdomkm.loafledger/files/photos/front.jpg"
        val windows = "C:\\Users\\shop\\photos\\date.jpg"
        val names = BackupFormat.referencedPhotoNames(listOf(android, windows, windows, "barcode.jpg"))
        assertEquals(setOf("front.jpg", "date.jpg", "barcode.jpg"), names)
    }

    @Test
    fun replaceAtomicKeepsExistingContentWhenWriteFailsAndQuarantineRotatesBadFiles() {
        val dir = java.nio.file.Files.createTempDirectory("loaf-atomic-test").toFile()
        try {
            val target = java.io.File(dir, "ledger.json")
            io.github.wisdomkm.loafledger.core.kernel.FileBackup.writeTextAtomic(target, "{\"v\":1}")
            assertEquals("{\"v\":1}", target.readText())
            runCatching {
                io.github.wisdomkm.loafledger.core.kernel.FileBackup.replaceAtomic(target) { out ->
                    out.write("half".toByteArray())
                    throw java.io.IOException("disk full")
                }
            }
            assertEquals("{\"v\":1}", target.readText())
            assertFalse(java.io.File(dir, "ledger.json.tmp").exists())
            assertFalse(java.io.File(dir, "ledger.json.old").exists())
            repeat(4) { round ->
                target.writeText("broken-$round")
                assertTrue(io.github.wisdomkm.loafledger.core.kernel.FileBackup.quarantineBad(target, keep = 2))
                assertFalse(target.exists())
            }
            val badFiles = dir.listFiles()?.filter { it.name.startsWith("ledger.json.bad") }.orEmpty()
            assertEquals(2, badFiles.size)
        } finally {
            dir.deleteRecursively()
        }
    }
}
