package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.kernel.BackupFormat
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
}
