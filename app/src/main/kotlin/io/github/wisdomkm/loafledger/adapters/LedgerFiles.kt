package io.github.wisdomkm.loafledger.adapters

import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import io.github.wisdomkm.loafledger.core.domain.LedgerPreview
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.BackupFormat
import io.github.wisdomkm.loafledger.core.kernel.BackupKeep
import io.github.wisdomkm.loafledger.core.kernel.FileBackup
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class LedgerFiles(
    private val filesDir: File,
    private val cacheDir: File,
    private val database: File,
    private val store: SqliteBatchStore,
    private val logger: AppLogger,
) {
    private val backups = File(filesDir, "backups")
    private val photos = File(filesDir, "photos")
    private val thumbs = File(filesDir, "thumbs")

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
        cacheDir.mkdirs()
        val dbSnap = File.createTempFile("ledger-snap", ".db", cacheDir)
        try {
            val batches = store.withExclusiveLock {
                store.checkpoint()
                val all = store.all()
                FileBackup.exportFile(database, dbSnap)
                all
            }
            val onShelf = batches.count { it.status == ShelfStatus.ON_SHELF }
            val total = batches.size
            val paths = ArrayList<String>(batches.size * 3)
            for (batch in batches) {
                paths.add(batch.photoPath)
                paths.add(batch.namePhotoPath)
                paths.add(batch.barcodePhotoPath)
            }
            val needed = BackupFormat.referencedPhotoNames(paths)
            dest.parentFile?.mkdirs()
            ZipOutputStream(FileOutputStream(dest)).use { zip ->
                zip.setLevel(Deflater.BEST_SPEED)
                putFile(zip, "loaf-ledger.db", dbSnap)
                photos.listFiles()?.forEach { photo ->
                    if (photo.isFile && photo.name in needed) putPackedPhoto(zip, photo, requestId)
                }
                putFile(zip, "pull-reasons.json", File(filesDir, "pull-reasons.json"))
                putFile(zip, "product-kinds.json", File(filesDir, "product-kinds.json"))
            }
            log(
                LogLevel.INFO,
                "ledger_backup_exported",
                requestId,
                mapOf("kind" to "share", "on_shelf" to onShelf.toString(), "total" to total.toString()),
            )
        } finally {
            dbSnap.delete()
        }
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
                copyDatabaseLocked(safety)
                BackupKeep.dropBefores(backups.list()?.toList().orEmpty()).forEach { name ->
                    File(backups, name).delete()
                }
                val extracted = databaseOf(file) ?: error("missing")
                try {
                    store.close()
                    deleteSidecars()
                    FileBackup.restoreFile(extracted, database)
                    copyPhotos(file)
                    clearThumbs()
                    store.rebasePhotos(photos.absolutePath)
                    store.checkpoint()
                    applySidecarJson(file, "pull-reasons.json", requestId, "pull_reason_failed")
                    applySidecarJson(file, "product-kinds.json", requestId, "product_kind_failed")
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
        store.withExclusiveLock { copyDatabaseLocked(dest) }
    }

    private fun copyDatabaseLocked(dest: File) {
        store.checkpoint()
        FileBackup.exportFile(database, dest)
    }

    private fun deleteSidecars() {
        File(database.path + "-wal").delete()
        File(database.path + "-shm").delete()
    }

    private fun clearThumbs() {
        thumbs.listFiles()?.forEach { file -> if (file.isFile) file.delete() }
    }

    private fun applySidecarJson(source: File, filename: String, requestId: String, event: String) {
        if (!zipHeader(source)) return
        try {
            ZipFile(source).use { zip ->
                val entry = zip.getEntry(filename) ?: return
                if (entry.isDirectory) return
                val dest = File(filesDir, filename)
                FileBackup.replaceAtomic(dest) { output ->
                    zip.getInputStream(entry).use { input -> copyCapped(input, output, MAX_SIDECAR_BYTES) }
                }
            }
        } catch (error: Exception) {
            log(LogLevel.ERROR, event, requestId, mapOf("cause" to error.javaClass.simpleName))
        }
    }

    private fun copyPhotos(zipFile: File) {
        if (!zipHeader(zipFile)) return
        photos.mkdirs()
        try {
            var remaining = MAX_PHOTOS_BYTES
            ZipFile(zipFile).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val entryName = entry.name
                    if (!entryName.startsWith("photos/") || entry.isDirectory || entryName.contains("..")) continue
                    val name = entryName.substringAfterLast('/')
                    if (name.isBlank()) continue
                    val wrote = zip.getInputStream(entry).use { input ->
                        File(photos, name).outputStream().use { output -> copyCapped(input, output, remaining) }
                    }
                    remaining -= wrote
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
            cacheDir.mkdirs()
            ZipFile(file).use { zip ->
                val entry = zip.getEntry("loaf-ledger.db") ?: return@use null
                val temp = File.createTempFile("ledger-preview", ".db", cacheDir)
                try {
                    zip.getInputStream(entry).use { input ->
                        temp.outputStream().use { output -> copyCapped(input, output, MAX_DB_BYTES) }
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

    private fun copyCapped(input: InputStream, output: OutputStream, maxBytes: Long): Long {
        val buf = ByteArray(FileBackup.BUFFER_BYTES)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read < 0) break
            total += read
            if (total > maxBytes) error("BackupTooLarge")
            output.write(buf, 0, read)
        }
        return total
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
                val version = count(opened, "PRAGMA user_version")
                if (version !in 1..MAX_SCHEMA_VERSION) return LedgerPreview(readable = false)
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

    private fun putPackedPhoto(zip: ZipOutputStream, photo: File, requestId: String) {
        val entry = "photos/${photo.name}"
        if (photo.length() <= PHOTO_PACK_LIMIT) {
            putFile(zip, entry, photo)
            return
        }
        val slim = runCatching { jpegBytesForZip(photo) }.onFailure { error ->
            log(LogLevel.WARN, "ledger_photo_fallback", requestId, mapOf("cause" to error.javaClass.simpleName))
        }.getOrNull()
        if (slim == null) {
            putFile(zip, entry, photo)
            return
        }
        zip.putNextEntry(ZipEntry(entry))
        zip.write(slim)
        zip.closeEntry()
    }

    private fun jpegBytesForZip(photo: File): ByteArray {
        val decoded = PhotoBitmap.decode(photo.absolutePath, 1600, Bitmap.Config.ARGB_8888) ?: error("Decode")
        val turned = try {
            PhotoBitmap.turn(decoded, photo.absolutePath)
        } catch (error: Exception) {
            if (!decoded.isRecycled) decoded.recycle()
            throw error
        }
        return try {
            val buffer = ByteArrayOutputStream()
            if (!turned.compress(Bitmap.CompressFormat.JPEG, 82, buffer)) error("Compress")
            buffer.toByteArray()
        } finally {
            if (!turned.isRecycled) turned.recycle()
        }
    }

    private fun putFile(zip: ZipOutputStream, name: String, file: File) {
        if (!file.isFile) return
        zip.putNextEntry(ZipEntry(name))
        file.inputStream().use { it.copyTo(zip, FileBackup.BUFFER_BYTES) }
        zip.closeEntry()
    }

    private fun log(level: LogLevel, event: String, requestId: String, fields: Map<String, String>) {
        logger.log(LogEvent(level, event, requestId, "ledger", fields))
    }

    private companion object {
        val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")
        const val PHOTO_PACK_LIMIT = 512 * 1024L
        const val MAX_SCHEMA_VERSION = 5
        const val MAX_DB_BYTES = 128L * 1024L * 1024L
        const val MAX_PHOTOS_BYTES = 512L * 1024L * 1024L
        const val MAX_SIDECAR_BYTES = 8L * 1024L * 1024L
    }
}
