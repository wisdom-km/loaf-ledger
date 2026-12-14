package io.github.wisdomkm.loafledger.adapters

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import io.github.wisdomkm.loafledger.core.application.BatchStore
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.Instant
import java.time.LocalDate

class SqliteBatchStore(context: Context) : BatchStore {
    private val helper = Helper(context)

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
        queryOne(
            """
            SELECT $COLUMNS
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
        val values = ContentValues().apply { put("name", name) }
        val changed = helper.writableDatabase.update(
            "batch",
            values,
            "id = ?",
            arrayOf(batchId),
        )
        if (changed == 0) null else findById(batchId)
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

    override fun all(): List<StoredBatch> = synchronized(helper) {
        val rows = mutableListOf<StoredBatch>()
        helper.readableDatabase.rawQuery(
            "SELECT $COLUMNS FROM batch b JOIN product p ON p.id = b.product_id ORDER BY b.expiry, b.stocked_at",
            emptyArray(),
        ).use { cursor ->
            while (cursor.moveToNext()) rows += read(cursor)
        }
        rows
    }

    private fun findById(batchId: String): StoredBatch? {
        return queryOne(
            "SELECT $COLUMNS FROM batch b JOIN product p ON p.id = b.product_id WHERE b.id = ?",
            arrayOf(batchId),
        )
    }

    private fun queryOne(sql: String, args: Array<String>): StoredBatch? {
        helper.readableDatabase.rawQuery(sql, args).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return read(cursor)
        }
    }

    private fun read(cursor: Cursor): StoredBatch {
        return StoredBatch(
            id = cursor.getString(0),
            productId = cursor.getString(1),
            productName = cursor.getString(2),
            expiry = LocalDate.parse(cursor.getString(3)),
            quantity = cursor.getInt(4),
            photoPath = cursor.getString(5),
            namePhotoPath = cursor.getString(8),
            stockedAt = Instant.parse(cursor.getString(6)),
            status = ShelfStatus.valueOf(cursor.getString(7)),
            reminderAt = if (cursor.isNull(9)) null else Instant.parse(cursor.getString(9)),
            reminderSent = cursor.getInt(10) == 1,
            reminderSound = cursor.getString(11).orEmpty(),
            reminderVibrate = cursor.getInt(12) == 1,
            barcode = cursor.getString(13).orEmpty(),
            barcodePhotoPath = cursor.getString(14).orEmpty(),
        )
    }

    private class Helper(context: Context) : SQLiteOpenHelper(context, "loaf-ledger.db", null, 5) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE product (
                  id TEXT PRIMARY KEY NOT NULL,
                  name TEXT NOT NULL UNIQUE
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE batch (
                  id TEXT PRIMARY KEY NOT NULL,
                  product_id TEXT NOT NULL,
                  expiry TEXT NOT NULL,
                  quantity INTEGER NOT NULL,
                  photo_path TEXT NOT NULL,
                  name_photo_path TEXT NOT NULL DEFAULT '',
                  stocked_at TEXT NOT NULL,
                  status TEXT NOT NULL,
                  reminder_at TEXT,
                  reminder_sent INTEGER NOT NULL DEFAULT 0,
                  reminder_sound TEXT NOT NULL DEFAULT '',
                  reminder_vibrate INTEGER NOT NULL DEFAULT 1,
                  barcode TEXT NOT NULL DEFAULT '',
                  barcode_photo_path TEXT NOT NULL DEFAULT ''
                )
                """.trimIndent(),
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) {
                db.execSQL("ALTER TABLE batch ADD COLUMN name_photo_path TEXT NOT NULL DEFAULT ''")
            }
            if (oldVersion < 3) {
                db.execSQL("ALTER TABLE batch ADD COLUMN reminder_at TEXT")
                db.execSQL("ALTER TABLE batch ADD COLUMN reminder_sent INTEGER NOT NULL DEFAULT 0")
            }
            if (oldVersion < 4) {
                db.execSQL("ALTER TABLE batch ADD COLUMN reminder_sound TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE batch ADD COLUMN reminder_vibrate INTEGER NOT NULL DEFAULT 1")
            }
            if (oldVersion < 5) {
                db.execSQL("ALTER TABLE batch ADD COLUMN barcode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE batch ADD COLUMN barcode_photo_path TEXT NOT NULL DEFAULT ''")
            }
            if (oldVersion > 5 || newVersion > 5) {
                throw IllegalStateException("no migration from $oldVersion to $newVersion")
            }
        }
    }

    private companion object {
        const val COLUMNS =
            "b.id, b.product_id, p.name, b.expiry, b.quantity, b.photo_path, b.stocked_at, b.status, b.name_photo_path, b.reminder_at, b.reminder_sent, b.reminder_sound, b.reminder_vibrate, b.barcode, b.barcode_photo_path"
    }
}
