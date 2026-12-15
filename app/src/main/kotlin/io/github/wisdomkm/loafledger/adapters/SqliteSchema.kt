package io.github.wisdomkm.loafledger.adapters

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Schema version stays 5 so an older APK can still open this file. */
internal class LedgerHelper(context: Context) : SQLiteOpenHelper(context, "loaf-ledger.db", null, 5) {
    override fun onConfigure(db: SQLiteDatabase) {
        db.enableWriteAheadLogging()
    }

    override fun onOpen(db: SQLiteDatabase) {
        if (db.isReadOnly) return
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_batch_product_id ON batch(product_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_batch_status_expiry ON batch(status, expiry, stocked_at)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_batch_barcode ON batch(barcode)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_batch_reminder ON batch(status, reminder_sent, reminder_at)")
    }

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
