package io.github.wisdomkm.loafledger.core.kernel

/** Zip files are recognized by their header, never by the file name. */
object BackupFormat {
    fun isZipHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        if (bytes[0] != 0x50.toByte() || bytes[1] != 0x4B.toByte()) return false
        val local = bytes[2] == 0x03.toByte() && bytes[3] == 0x04.toByte()
        val empty = bytes[2] == 0x05.toByte() && bytes[3] == 0x06.toByte()
        return local || empty
    }
}
