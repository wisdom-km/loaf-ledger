package io.github.wisdomkm.loafledger.core.kernel

/** Zip files are recognized by their header, never by the file name. */
object BackupFormat {
    const val EXTENSION = ".loaf"

    fun exportName(day: String): String = "loaf-ledger-$day$EXTENSION"

    fun isZipHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        if (bytes[0] != 0x50.toByte() || bytes[1] != 0x4B.toByte()) return false
        val local = bytes[2] == 0x03.toByte() && bytes[3] == 0x04.toByte()
        val empty = bytes[2] == 0x05.toByte() && bytes[3] == 0x06.toByte()
        return local || empty
    }

    /** File names still referenced by a batch. Blank paths are dropped. `/` and `\\` both count. */
    fun referencedPhotoNames(paths: Iterable<String>): Set<String> {
        val names = LinkedHashSet<String>()
        for (path in paths) {
            val trimmed = path.trim()
            if (trimmed.isEmpty()) continue
            val name = trimmed.substringAfterLast('/').substringAfterLast('\\').trim()
            if (name.isEmpty()) continue
            names.add(name)
        }
        return names
    }
}
