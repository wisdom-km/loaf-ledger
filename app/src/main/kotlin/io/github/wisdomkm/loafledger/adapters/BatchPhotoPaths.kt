package io.github.wisdomkm.loafledger.adapters

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import io.github.wisdomkm.loafledger.core.kernel.PhotoPathRebase

/** Rewrite stored photo paths onto this phone after a ledger restore. */
internal object BatchPhotoPaths {
    private val columns = listOf("photo_path", "name_photo_path", "barcode_photo_path")

    fun rebase(db: SQLiteDatabase, photosDir: String) {
        db.beginTransaction()
        try {
            for (column in columns) {
                val changes = mutableListOf<Pair<String, String>>()
                db.rawQuery("SELECT id, $column FROM batch", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getString(0) ?: continue
                        val stored = cursor.getString(1).orEmpty()
                        val next = PhotoPathRebase.rebase(stored, photosDir)
                        if (next != stored) changes += id to next
                    }
                }
                val values = ContentValues()
                for ((id, path) in changes) {
                    values.clear()
                    values.put(column, path)
                    db.update("batch", values, "id = ?", arrayOf(id))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
