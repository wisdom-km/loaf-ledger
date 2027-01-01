package io.github.wisdomkm.loafledger.core.kernel

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

object FileBackup {
    const val BUFFER_BYTES = 65536

    fun exportFile(from: File, to: File) {
        require(from.isFile) { "missing source" }
        replaceAtomic(to) { out ->
            from.inputStream().use { input -> input.copyTo(out, BUFFER_BYTES) }
        }
    }

    fun restoreFile(backup: File, target: File) {
        exportFile(backup, target)
    }

    fun writeTextAtomic(target: File, text: String) {
        replaceAtomic(target) { out -> out.write(text.toByteArray(Charsets.UTF_8)) }
    }

    /** Writes to a sibling .tmp, fsyncs, backs up existing to .old, then renames into place. */
    fun replaceAtomic(target: File, write: (OutputStream) -> Unit) {
        val dir = target.parentFile ?: throw IOException("missing parent dir")
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("cannot create dir")
        val tmp = File(dir, "${target.name}.tmp")
        val old = File(dir, "${target.name}.old")
        try {
            FileOutputStream(tmp).use { out ->
                write(out)
                out.flush()
                runCatching { out.fd.sync() }
            }
        } catch (error: Exception) {
            tmp.delete()
            throw error
        }
        if (old.exists() && !old.delete()) {
            tmp.delete()
            throw IOException("cannot clear old backup")
        }
        val movedOld = target.exists()
        if (movedOld && !target.renameTo(old)) {
            tmp.delete()
            throw IOException("cannot stage existing file")
        }
        if (!tmp.renameTo(target)) {
            if (movedOld && old.exists()) old.renameTo(target)
            tmp.delete()
            throw IOException("cannot replace target file")
        }
        if (old.exists()) old.delete()
    }

    /** Moves a unreadable file aside with a timestamp so repeated corruption never bricks writes. */
    fun quarantineBad(target: File, keep: Int = 3): Boolean {
        if (!target.exists()) return true
        val dir = target.parentFile ?: return false
        val stamp = System.currentTimeMillis()
        var bad = File(dir, "${target.name}.bad.$stamp")
        var suffix = 1
        while (bad.exists()) {
            bad = File(dir, "${target.name}.bad.$stamp-$suffix")
            suffix += 1
        }
        if (!target.renameTo(bad)) return false
        val prefix = "${target.name}.bad"
        val stale = dir.listFiles()
            ?.filter { it.isFile && (it.name == prefix || it.name.startsWith("$prefix.")) }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(keep.coerceAtLeast(1))
            .orEmpty()
        stale.forEach { it.delete() }
        return true
    }
}
