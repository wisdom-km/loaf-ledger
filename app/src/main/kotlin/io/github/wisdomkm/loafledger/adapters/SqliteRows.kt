package io.github.wisdomkm.loafledger.adapters

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.Instant
import java.time.LocalDate

/** Shared batch row reads. Callers already hold the store lock. */
internal object SqliteRows {
    const val COLUMNS =
        "b.id, b.product_id, p.name, b.expiry, b.quantity, b.photo_path, b.stocked_at, b.status, " +
            "b.name_photo_path, b.reminder_at, b.reminder_sent, b.reminder_sound, b.reminder_vibrate, " +
            "b.barcode, b.barcode_photo_path"

    fun queryAll(db: SQLiteDatabase, sql: String, args: Array<String>?): List<StoredBatch> {
        val rows = mutableListOf<StoredBatch>()
        db.rawQuery(sql, args).use { cursor ->
            while (cursor.moveToNext()) rows += read(cursor)
        }
        return rows
    }

    fun queryOne(db: SQLiteDatabase, sql: String, args: Array<String>?): StoredBatch? {
        return db.rawQuery(sql, args).use { cursor ->
            if (!cursor.moveToFirst()) null else read(cursor)
        }
    }

    fun lookup(db: SQLiteDatabase, batchId: String): StoredBatch? {
        return queryOne(
            db,
            "SELECT $COLUMNS FROM batch b JOIN product p ON p.id = b.product_id WHERE b.id = ?",
            arrayOf(batchId),
        )
    }

    fun lookupProduct(db: SQLiteDatabase, name: String): String? {
        return db.query("product", arrayOf("id"), "name = ?", arrayOf(name), null, null, null, "1").use { cursor ->
            if (!cursor.moveToFirst()) null else cursor.getString(0)
        }
    }

    fun read(cursor: Cursor): StoredBatch {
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
}
