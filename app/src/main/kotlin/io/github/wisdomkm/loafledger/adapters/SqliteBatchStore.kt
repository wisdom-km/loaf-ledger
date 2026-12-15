package io.github.wisdomkm.loafledger.adapters

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import io.github.wisdomkm.loafledger.core.application.BatchStore
import io.github.wisdomkm.loafledger.core.domain.ProductCodes
import io.github.wisdomkm.loafledger.core.domain.ReminderWindow
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.Instant
import java.time.LocalDate

class SqliteBatchStore(context: Context) : BatchStore {
    private val helper = LedgerHelper(context)

    override fun productId(name: String): String? = synchronized(helper) {
        helper.readableDatabase.query(
            "product",
            arrayOf("id"),
            "name = ?",
            arrayOf(name),
            null,
            null,
            null,
            "1",
        ).use { cursor ->
            if (!cursor.moveToFirst()) null else cursor.getString(0)
        }
    }

    override fun findOnShelf(name: String, expiry: LocalDate): StoredBatch? = synchronized(helper) {
        SqliteRows.queryOne(helper.readableDatabase, 
            """
            SELECT ${SqliteRows.COLUMNS}
            FROM batch b JOIN product p ON p.id = b.product_id
            WHERE p.name = ? AND b.expiry = ? AND b.status = ?
            ORDER BY b.stocked_at ASC
            LIMIT 1
            """.trimIndent(),
            arrayOf(name, expiry.toString(), ShelfStatus.ON_SHELF.name),
        )
    }

    override fun insert(batch: StoredBatch) = synchronized(helper) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val product = ContentValues().apply {
                put("id", batch.productId)
                put("name", batch.productName)
            }
            db.insertWithOnConflict("product", null, product, SQLiteDatabase.CONFLICT_IGNORE)
            val row = ContentValues().apply {
                put("id", batch.id)
                put("product_id", batch.productId)
                put("expiry", batch.expiry.toString())
                put("quantity", batch.quantity)
                put("photo_path", batch.photoPath)
                put("name_photo_path", batch.namePhotoPath)
                put("stocked_at", batch.stockedAt.toString())
                put("status", batch.status.name)
                put("reminder_at", batch.reminderAt?.toString())
                put("reminder_sent", if (batch.reminderSent) 1 else 0)
                put("reminder_sound", batch.reminderSound)
                put("reminder_vibrate", if (batch.reminderVibrate) 1 else 0)
                put("barcode", batch.barcode)
                put("barcode_photo_path", batch.barcodePhotoPath)
            }
            db.insertOrThrow("batch", null, row)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun addQuantity(
        batchId: String,
        add: Int,
        photoPath: String,
        namePhotoPath: String,
        barcode: String,
        barcodePhotoPath: String,
    ): StoredBatch? = synchronized(helper) {
        val current = findById(batchId) ?: return null
        if (current.status != ShelfStatus.ON_SHELF) return null
        val values = ContentValues().apply {
            put("quantity", current.quantity + add)
            put("photo_path", photoPath)
            put("name_photo_path", namePhotoPath)
            put("barcode", barcode.ifBlank { current.barcode })
            put("barcode_photo_path", barcodePhotoPath.ifBlank { current.barcodePhotoPath })
        }
        val changed = helper.writableDatabase.update(
            "batch",
            values,
            "id = ? AND status = ?",
            arrayOf(batchId, ShelfStatus.ON_SHELF.name),
        )
        if (changed == 0) null else findById(batchId)
    }

    override fun setName(batchId: String, name: String): StoredBatch? = synchronized(helper) {
        val current = findById(batchId) ?: return null
        if (current.productName == name) return current
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val existing = productId(name)
            if (existing == null) {
                val values = ContentValues().apply { put("name", name) }
                db.update("product", values, "id = ?", arrayOf(current.productId))
            } else if (existing != current.productId) {
                val values = ContentValues().apply { put("product_id", existing) }
                db.update("batch", values, "id = ?", arrayOf(batchId))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        findById(batchId)
    }

    override fun setPhoto(batchId: String, slot: String, path: String): StoredBatch? = synchronized(helper) {
        if (path.isBlank()) return null
        val current = findById(batchId) ?: return null
        val db = helper.writableDatabase
        val values = ContentValues()
        val where: String
        val args: Array<String>
        when (slot) {
            "front" -> {
                values.put("name_photo_path", path)
                where = "product_id = ?"
                args = arrayOf(current.productId)
            }
            "date" -> {
                values.put("photo_path", path)
                where = "id = ?"
                args = arrayOf(batchId)
            }
            "barcode" -> {
                values.put("barcode_photo_path", path)
                where = "id = ?"
                args = arrayOf(batchId)
            }
            else -> return null
        }
        db.update("batch", values, where, args)
        findById(batchId)
    }

    override fun setExpiryAndQuantity(batchId: String, expiry: LocalDate, quantity: Int): StoredBatch? =
        synchronized(helper) {
            val values = ContentValues().apply {
                put("expiry", expiry.toString())
                put("quantity", quantity)
            }
            val changed = helper.writableDatabase.update(
                "batch",
                values,
                "id = ? AND status = ?",
                arrayOf(batchId, ShelfStatus.ON_SHELF.name),
            )
            if (changed == 0) null else findById(batchId)
        }

    override fun setQuantity(batchId: String, quantity: Int): StoredBatch? = synchronized(helper) {
        val db = helper.writableDatabase
        val values = ContentValues().apply { put("quantity", quantity) }
        val changed = db.update(
            "batch",
            values,
            "id = ? AND status = ?",
            arrayOf(batchId, ShelfStatus.ON_SHELF.name),
        )
        if (changed == 0) null else findById(batchId)
    }

    override fun setReminder(
        batchId: String,
        at: Instant?,
        sent: Boolean,
        sound: String,
        vibrate: Boolean,
    ): StoredBatch? = synchronized(helper) {
        val db = helper.writableDatabase
        val values = ContentValues().apply {
            if (at == null) putNull("reminder_at") else put("reminder_at", at.toString())
            put("reminder_sent", if (sent) 1 else 0)
            put("reminder_sound", sound)
            put("reminder_vibrate", if (vibrate) 1 else 0)
        }
        val changed = db.update("batch", values, "id = ?", arrayOf(batchId))
        if (changed == 0) null else findById(batchId)
    }

    override fun markRemoved(batchId: String): StoredBatch? = synchronized(helper) {
        val db = helper.writableDatabase
        val values = ContentValues().apply { put("status", ShelfStatus.REMOVED.name) }
        val changed = db.update("batch", values, "id = ?", arrayOf(batchId))
        if (changed == 0) null else findById(batchId)
    }

    override fun clearRemoved(): Int = synchronized(helper) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val deleted = db.delete("batch", "status = ?", arrayOf(ShelfStatus.REMOVED.name))
            db.execSQL("DELETE FROM product WHERE id NOT IN (SELECT DISTINCT product_id FROM batch)")
            db.setTransactionSuccessful()
            deleted
        } finally {
            db.endTransaction()
        }
    }

    override fun recentRemoved(limit: Int): List<StoredBatch> = synchronized(helper) {
        SqliteRows.queryAll(helper.readableDatabase, 
            """
            SELECT ${SqliteRows.COLUMNS} FROM batch b JOIN product p ON p.id = b.product_id
            WHERE b.status = ? ORDER BY b.stocked_at DESC LIMIT ?
            """.trimIndent(),
            arrayOf(ShelfStatus.REMOVED.name, limit.coerceAtLeast(1).toString()),
        )
    }

    override fun restoreToShelf(batchId: String): StoredBatch? = synchronized(helper) {
        val values = ContentValues().apply {
            put("status", ShelfStatus.ON_SHELF.name)
            put("reminder_sent", 0)
        }
        val changed = helper.writableDatabase.update(
            "batch",
            values,
            "id = ? AND status = ?",
            arrayOf(batchId, ShelfStatus.REMOVED.name),
        )
        if (changed == 0) null else findById(batchId)
    }

    fun <T> withExclusiveLock(block: () -> T): T = synchronized(helper) { block() }

    fun rebasePhotos(photosDir: String) = synchronized(helper) {
        BatchPhotoPaths.rebase(helper.writableDatabase, photosDir)
    }

    override fun all(): List<StoredBatch> = synchronized(helper) {
        SqliteRows.queryAll(
            helper.readableDatabase,
            "SELECT ${SqliteRows.COLUMNS} FROM batch b JOIN product p ON p.id = b.product_id ORDER BY b.expiry, b.stocked_at",
            null,
        )
    }

    override fun findById(batchId: String): StoredBatch? = synchronized(helper) {
        SqliteRows.queryOne(helper.readableDatabase, 
            "SELECT ${SqliteRows.COLUMNS} FROM batch b JOIN product p ON p.id = b.product_id WHERE b.id = ?",
            arrayOf(batchId),
        )
    }

    override fun onShelf(): List<StoredBatch> = synchronized(helper) {
        SqliteRows.queryAll(helper.readableDatabase, 
            """
            SELECT ${SqliteRows.COLUMNS} FROM batch b JOIN product p ON p.id = b.product_id
            WHERE b.status = ? ORDER BY b.expiry, b.stocked_at
            """.trimIndent(),
            arrayOf(ShelfStatus.ON_SHELF.name),
        )
    }

    override fun latestByBarcode(code: String): StoredBatch? = synchronized(helper) {
        val key = ProductCodes.normalize(code)
        if (key.isEmpty()) return null
        SqliteRows.queryOne(helper.readableDatabase, 
            """
            SELECT ${SqliteRows.COLUMNS} FROM batch b JOIN product p ON p.id = b.product_id
            WHERE b.barcode = ? ORDER BY b.stocked_at DESC LIMIT 1
            """.trimIndent(),
            arrayOf(key),
        )
    }

    override fun findOnShelfByBarcode(code: String, expiry: LocalDate): StoredBatch? = synchronized(helper) {
        val key = ProductCodes.normalize(code)
        if (key.isEmpty()) return null
        SqliteRows.queryOne(helper.readableDatabase, 
            """
            SELECT ${SqliteRows.COLUMNS} FROM batch b JOIN product p ON p.id = b.product_id
            WHERE b.barcode = ? AND b.expiry = ? AND b.status = ?
            ORDER BY b.stocked_at ASC LIMIT 1
            """.trimIndent(),
            arrayOf(key, expiry.toString(), ShelfStatus.ON_SHELF.name),
        )
    }

    override fun nextReminderWindow(now: Instant): ReminderWindow = synchronized(helper) {
        val upper = ReminderWindow.sqlUpper(now)
        val near = SqliteRows.queryAll(helper.readableDatabase, 
            """
            SELECT ${SqliteRows.COLUMNS} FROM batch b JOIN product p ON p.id = b.product_id
            WHERE b.status = ? AND b.reminder_sent = 0 AND b.reminder_at IS NOT NULL AND b.reminder_at <= ?
            ORDER BY b.reminder_at
            """.trimIndent(),
            arrayOf(ShelfStatus.ON_SHELF.name, upper),
        )
        val later = SqliteRows.queryOne(helper.readableDatabase, 
            """
            SELECT ${SqliteRows.COLUMNS} FROM batch b JOIN product p ON p.id = b.product_id
            WHERE b.status = ? AND b.reminder_sent = 0 AND b.reminder_at IS NOT NULL AND b.reminder_at > ?
            ORDER BY b.reminder_at ASC LIMIT 1
            """.trimIndent(),
            arrayOf(ShelfStatus.ON_SHELF.name, upper),
        )
        ReminderWindow.partition(if (later == null) near else near + later, now)
    }

    override fun rowsNamed(name: String): List<StoredBatch> = synchronized(helper) {
        SqliteRows.queryAll(helper.readableDatabase, 
            "SELECT ${SqliteRows.COLUMNS} FROM batch b JOIN product p ON p.id = b.product_id WHERE p.name = ?",
            arrayOf(name),
        )
    }

    override fun productNames(): List<String> = synchronized(helper) {
        val names = mutableListOf<String>()
        helper.readableDatabase.rawQuery("SELECT name FROM product", null).use { cursor ->
            while (cursor.moveToNext()) names += cursor.getString(0)
        }
        names
    }

    override fun rowsCoded(code: String): List<StoredBatch> = synchronized(helper) {
        val key = ProductCodes.normalize(code)
        if (key.isEmpty()) return emptyList()
        SqliteRows.queryAll(helper.readableDatabase, 
            "SELECT ${SqliteRows.COLUMNS} FROM batch b JOIN product p ON p.id = b.product_id WHERE b.barcode = ?",
            arrayOf(key),
        )
    }

    override fun renameAll(targetIds: Set<String>, newName: String): Int = synchronized(helper) {
        if (newName.isEmpty() || targetIds.isEmpty()) return 0
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val todo = targetIds.mapNotNull { SqliteRows.lookup(db, it) }.filter { it.productName != newName }
            var anchor = SqliteRows.lookupProduct(db, newName)
            for (current in todo) {
                if (anchor == null) {
                    val values = ContentValues().apply { put("name", newName) }
                    db.update("product", values, "id = ?", arrayOf(current.productId))
                    anchor = current.productId
                } else if (current.productId != anchor) {
                    val values = ContentValues().apply { put("product_id", anchor) }
                    db.update("batch", values, "id = ?", arrayOf(current.id))
                }
            }
            db.execSQL("DELETE FROM product WHERE id NOT IN (SELECT DISTINCT product_id FROM batch)")
            db.setTransactionSuccessful()
            todo.size
        } finally {
            db.endTransaction()
        }
    }

    fun checkpoint() = synchronized(helper) {
        helper.writableDatabase.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { cursor ->
            cursor.moveToFirst()
        }
    }

    fun close() = synchronized(helper) {
        helper.close()
    }

}
