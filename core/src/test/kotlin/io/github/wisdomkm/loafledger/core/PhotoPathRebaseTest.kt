package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.kernel.PhotoPathRebase
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class PhotoPathRebaseTest {
    @Test
    fun anotherUsersPhotoDirIsRewrittenOntoThisPhone() {
        val stored = "/data/user/999/io.github.wisdomkm.loafledger/files/photos/a.jpg"
        val current = "/data/user/0/io.github.wisdomkm.loafledger/files/photos"
        assertEquals("$current/a.jpg", PhotoPathRebase.rebase(stored, current))
    }

    @Test
    fun aFileThatAlreadySitsInTheTargetDirIsRewritten() {
        val dir = File.createTempFile("photos", "dir")
        dir.delete()
        dir.mkdirs()
        File(dir, "b.jpg").writeBytes(byteArrayOf(1))
        val stored = "/sdcard/import/b.jpg"
        assertEquals(dir.absolutePath.trimEnd('/', '\\') + "/b.jpg", PhotoPathRebase.rebase(stored, dir.absolutePath))
        dir.listFiles()?.forEach { it.delete() }
        dir.delete()
    }

    @Test
    fun aBlankPathAndAnUnknownFileStayPut() {
        assertEquals("", PhotoPathRebase.rebase("", "/data/user/0/files/photos"))
        assertEquals("/tmp/note.txt", PhotoPathRebase.rebase("/tmp/note.txt", "/data/user/0/files/photos"))
    }
}
