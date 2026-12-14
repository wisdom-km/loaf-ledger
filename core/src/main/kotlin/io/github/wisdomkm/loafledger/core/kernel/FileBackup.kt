package io.github.wisdomkm.loafledger.core.kernel

import java.io.File

object FileBackup {
    fun exportFile(from: File, to: File) {
        require(from.isFile) { "missing source" }
        to.parentFile?.mkdirs()
        from.copyTo(to, overwrite = true)
    }

    fun restoreFile(backup: File, target: File) {
        exportFile(backup, target)
    }
}
