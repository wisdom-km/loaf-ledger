package io.github.wisdomkm.loafledger.adapters

import android.database.sqlite.SQLiteDatabase
import io.github.wisdomkm.loafledger.core.domain.LedgerPreview
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.BackupFormat
import io.github.wisdomkm.loafledger.core.kernel.BackupKeep
import io.github.wisdomkm.loafledger.core.kernel.FileBackup
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class LedgerFiles(
    private val filesDir: File,
    private val database: File,
    private val store: SqliteBatchStore,
    private val logger: AppLogger,
) {
    private val backups = File(filesDir, "backups")
    private val photos = File(filesDir, "photos")

    fun ensureAuto(requestId: String) {
        backups.mkdirs()
        val now = LocalDateTime.now()
        val names = backups.list()?.toList().orEmpty()
        if (!BackupKeep.hasAutoToday(names, now.format(DAY))) {
            copyDatabase(File(backups, BackupKeep.autoName(now)))
            log(LogLevel.INFO, "ledger_backup_exported", requestId, mapOf("kind" to "auto"))
        }
        BackupKeep.dropAutos(backups.list()?.toList().orEmpty()).forEach { name ->
            File(backups, name).delete()
        }
    }

    fun latestAuto(): File? = snapshots().firstOrNull { BackupKeep.caption(it.name)?.startsWith("自动快照") == true }

    fun snapshots(): List<File> {
        val names = backups.list()?.filter { BackupKeep.caption(it) != null }.orEmpty()
        return names.sortedByDescending { BackupKeep.stampOf(it).orEmpty() }.map { File(backups, it) }
    }

    fun exportZip(dest: File, requestId: String) {
        store.checkpoint()
        val onShelf = store.onShelf().size
        val total = store.all().size
        dest.parentFile?.mkdirs()
        ZipOutputStream(FileOutputStream(dest)).use { zip ->
            putFile(zip, "loaf-ledger.db", database)
            photos.listFiles()?.filter { it.isFile }?.forEach { photo ->
                putFile(zip, "photos/${photo.name}", photo)
            }
        }
        log(
            LogLevel.INFO,
            "ledger_backup_exported",
            requestId,
            mapOf("kind" to "share", "on_shelf" to onShelf.toString(), "total" to total.toString()),
        )
    }

    fun preview(file: File): LedgerPreview {
        val db = databaseOf(file) ?: return LedgerPreview(readable = false)
        return try {
            inspect(db)
        } finally {
            if (db.absolutePath != file.absolutePath && db.absolutePath != database.absolutePath) db.delete()
        }
    }

    fun restore(file: File, requestId: String): String {
        val incoming = preview(file)
        if (!incoming.readable) {
            log(LogLevel.ERROR, "ledger_backup_failed", requestId, mapOf("cause" to "unreadable"))
            return "这份备份读不出来。"
        }
        val safety = File(backups, BackupKeep.beforeRestoreName(LocalDateTime.now()))
        return store.withExclusiveLock {
            try {
                backups.mkdirs()
                copyDatabase(safety)
                BackupKeep.dropBefores(backups.list()?.toList().orEmpty()).forEach { name ->
                    File(backups, name).delete()
                }
                val extracted = databaseOf(file) ?: error("missing")
                try {
                    store.close()
                    deleteSidecars()
                    FileBackup.restoreFile(extracted, database)
                    copyPhotos(file)
                    store.rebasePhotos(photos.absolutePath)
                    store.checkpoint()
                } finally {
                    if (extracted.absolutePath != file.absolutePath && extracted.absolutePath != database.absolutePath) {
                        extracted.delete()
                    }
                }
                log(
                    LogLevel.INFO,
                    "ledger_backup_restored",
                    requestId,
                    mapOf("on_shelf" to incoming.onShelf.toString(), "total" to incoming.total.toString()),
                )
                "已换上这份账本。在架 ${incoming.onShelf} 批，一共 ${incoming.total} 批。"
            } catch (error: Exception) {
                log(LogLevel.ERROR, "ledger_backup_failed", requestId, mapOf("cause" to error.javaClass.simpleName))
                if (safety.isFile) {
                    runCatching {
                        store.close()
                        deleteSidecars()
                        FileBackup.restoreFile(safety, database)
                        store.checkpoint()
                    }
                }
                "没有恢复成。账本还是刚才那一份。"
            }
        }
    }

    private fun copyDatabase(dest: File) {
        store.checkpoint()
        FileBackup.exportFile(database, dest)
    }

    private fun deleteSidecars() {
        File(database.path + "-wal").delete()
        File(database.path + "-shm").delete()
    }

    private fun copyPhotos(zipFile: File) {
        if (!zipHeader(zipFile)) return
        photos.mkdirs()
        try {
            ZipFile(zipFile).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val entryName = entry.name
                    if (!entryName.startsWith("photos/") || entry.isDirectory || entryName.contains("..")) continue
                    val name = entryName.substringAfterLast('/')
                    if (name.isBlank()) continue
                    zip.getInputStream(entry).use { input ->
                        File(photos, name).outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
        } catch (error: Exception) {
            throw IllegalStateException("photos")
        }
    }

    private fun databaseOf(file: File): File? {
        if (!file.isFile) return null
        if (!zipHeader(file)) return file
        return try {
            ZipFile(file).use { zip ->
                val entry = zip.getEntry("loaf-ledger.db") ?: return@use null
                val temp = File.createTempFile("ledger-preview", ".db", filesDir)
                try {
                    zip.getInputStream(entry).use { input ->
                        temp.outputStream().use { output -> input.copyTo(output) }
                    }
                    temp
                } catch (error: Exception) {
                    temp.delete()
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun zipHeader(file: File): Boolean {
        if (!file.isFile) return false
        return try {
            file.inputStream().use { input ->
                val header = ByteArray(4)
                input.read(header) == 4 && BackupFormat.isZipHeader(header)
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun inspect(file: File): LedgerPreview {
        return try {
            val db = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            db.use { opened ->
                val check = opened.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    if (!cursor.moveToFirst()) "" else cursor.getString(0)
                }
                if (!check.equals("ok", ignoreCase = true)) return LedgerPreview(readable = false)
                val tables = mutableSetOf<String>()
                opened.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { cursor ->
                    while (cursor.moveToNext()) tables += cursor.getString(0)
                }
                if ("product" !in tables || "batch" !in tables) return LedgerPreview(readable = false)
                LedgerPreview(
                    readable = true,
                    onShelf = count(opened, "SELECT COUNT(*) FROM batch WHERE status = 'ON_SHELF'"),
                    total = count(opened, "SELECT COUNT(*) FROM batch"),
                )
            }
        } catch (_: Exception) {
            LedgerPreview(readable = false)
        }
    }

    private fun count(db: SQLiteDatabase, sql: String): Int {
        return db.rawQuery(sql, null).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
    }

    private fun putFile(zip: ZipOutputStream, name: String, file: File) {
        if (!file.isFile) return
        zip.putNextEntry(ZipEntry(name))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
    }

    private fun log(level: LogLevel, event: String, requestId: String, fields: Map<String, String>) {
        logger.log(LogEvent(level, event, requestId, "ledger", fields))
    }

    private companion object {
        val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")
    }
}
