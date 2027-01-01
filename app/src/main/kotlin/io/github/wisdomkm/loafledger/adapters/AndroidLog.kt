package io.github.wisdomkm.loafledger.adapters

import android.util.Log
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.FileBackup
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import io.github.wisdomkm.loafledger.core.kernel.LogLine
import io.github.wisdomkm.loafledger.core.kernel.LogRetention
import java.io.File
import java.io.RandomAccessFile
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.concurrent.Executors

class AndroidLog(private val dir: File) : AppLogger {
    private val queue = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "loaf-log").apply { isDaemon = true }
    }
    private var swept: LocalDate? = null

    override fun log(event: LogEvent) {
        val line = LogLine.format(OffsetDateTime.now().toString(), event)
        when (event.level) {
            LogLevel.ERROR -> Log.e(TAG, line)
            LogLevel.WARN -> Log.w(TAG, line)
            LogLevel.INFO -> Log.i(TAG, line)
            LogLevel.DEBUG -> Log.d(TAG, line)
        }
        queue.execute { runCatching { write(line) } }
    }

    /** Synchronous redacted crash line for the default uncaught handler, so exported logs keep crashes. */
    fun logCrashSync(threadName: String, errorClass: String) {
        runCatching {
            val event = LogEvent(
                level = LogLevel.ERROR,
                event = "uncaught",
                requestId = null,
                module = "app",
                fields = mapOf("thread" to threadName, "error" to errorClass),
            )
            val line = LogLine.format(OffsetDateTime.now().toString(), event)
            dir.mkdirs()
            File(dir, "loaf-ledger-${LocalDate.now()}.log").appendText(line + "\n", Charsets.UTF_8)
        }
    }

    private fun write(line: String) {
        val today = LocalDate.now()
        if (swept != today) {
            dir.mkdirs()
            val names = dir.list()?.toList().orEmpty()
            LogRetention.expiredFiles(names, today).forEach { name -> File(dir, name).delete() }
            swept = today
        }
        dir.mkdirs()
        val file = File(dir, "loaf-ledger-$today.log")
        if (file.exists() && file.length() > MAX_BYTES) trim(file)
        file.appendText(line + "\n", Charsets.UTF_8)
    }

    private fun trim(file: File) {
        val length = file.length()
        val start = (length - KEEP_BYTES).coerceAtLeast(0L)
        val tail = RandomAccessFile(file, "r").use { access ->
            access.seek(start)
            val bytes = ByteArray((access.length() - start).toInt())
            access.readFully(bytes)
            val text = String(bytes, Charsets.UTF_8)
            if (start == 0L) text else text.substringAfter('\n', "")
        }
        FileBackup.writeTextAtomic(file, tail)
    }

    private companion object {
        const val TAG = "LoafLedger"
        const val MAX_BYTES = 512L * 1024L
        const val KEEP_BYTES = 256L * 1024L
    }
}
