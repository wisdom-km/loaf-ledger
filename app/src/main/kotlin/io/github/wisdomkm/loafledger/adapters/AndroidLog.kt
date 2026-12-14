package io.github.wisdomkm.loafledger.adapters

import android.util.Log
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import io.github.wisdomkm.loafledger.core.kernel.LogLine
import java.io.File
import java.time.OffsetDateTime

class AndroidLog(private val file: File) : AppLogger {
    override fun log(event: LogEvent) {
        val line = LogLine.format(OffsetDateTime.now().toString(), event)
        when (event.level) {
            LogLevel.ERROR -> Log.e(TAG, line)
            LogLevel.WARN -> Log.w(TAG, line)
            LogLevel.INFO -> Log.i(TAG, line)
            LogLevel.DEBUG -> Log.d(TAG, line)
        }
        synchronized(file) {
            file.parentFile?.mkdirs()
            if (file.exists() && file.length() > MAX_BYTES) {
                val older = File(file.parentFile, file.name + ".1")
                if (older.exists() && !older.delete()) {
                    Log.w(TAG, "level=WARN event=log_rotate_failed request_id=- module=log")
                } else if (!file.renameTo(older)) {
                    Log.w(TAG, "level=WARN event=log_rotate_failed request_id=- module=log")
                }
            }
            file.appendText(line + "\n", Charsets.UTF_8)
        }
    }

    private companion object {
        const val TAG = "LoafLedger"
        const val MAX_BYTES = 1_000_000L
    }
}
