package io.github.wisdomkm.loafledger.adapters

import io.github.wisdomkm.loafledger.core.domain.PullCauses
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID

/** batchId to expired|sold. Not in the ledger database, and never logs names or barcodes. */
class PullReasonFile(filesDir: File, private val logger: AppLogger) {
    private val file = File(filesDir, "pull-reasons.json")
    private val gate = Any()
    private var writable = true

    fun load(): Map<String, String> = synchronized(gate) { read() }

    fun put(batchId: String, token: String) = synchronized(gate) {
        val cause = PullCauses.parse(token) ?: return
        if (batchId.isBlank()) return
        if (!writable) {
            failed(IllegalStateException("PullReasonBlocked"))
            return
        }
        val next = read().toMutableMap()
        val stamp = PullCauses.atMillis(token) ?: System.currentTimeMillis()
        next[batchId] = PullCauses.token(cause) + "|" + stamp
        write(next)
    }

    fun forget(batchId: String) = synchronized(gate) {
        if (!writable) return
        val next = read().toMutableMap()
        if (next.remove(batchId) != null) write(next)
    }

    fun clear() = synchronized(gate) {
        if (!writable) return
        write(emptyMap())
    }

    private fun read(): Map<String, String> {
        if (!file.isFile) return emptyMap()
        return try {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val token = obj.optString(key, "")
                    if (key.isNotBlank() && PullCauses.parse(token) != null) put(key, token)
                }
            }
        } catch (error: Exception) {
            failed(error)
            writable = quarantine()
            emptyMap()
        }
    }

    private fun write(map: Map<String, String>) {
        try {
            val obj = JSONObject()
            map.forEach { (id, token) -> obj.put(id, token) }
            val dir = file.parentFile ?: throw IOException("PullReasonDir")
            if (!dir.isDirectory && !dir.mkdirs()) throw IOException("PullReasonDir")
            val tmp = File(dir, "pull-reasons.json.tmp")
            tmp.writeText(obj.toString(), Charsets.UTF_8)
            if (file.exists() && !file.delete()) throw IOException("PullReasonReplace")
            if (!tmp.renameTo(file)) throw IOException("PullReasonReplace")
        } catch (error: Exception) {
            failed(error)
        }
    }

    private fun quarantine(): Boolean {
        val bad = File(file.parentFile, "pull-reasons.json.bad")
        if (bad.exists()) return false
        return file.renameTo(bad)
    }

    private fun failed(error: Exception) {
        logger.log(
            LogEvent(
                level = LogLevel.ERROR,
                event = "pull_reason_failed",
                requestId = UUID.randomUUID().toString(),
                module = "shelf",
                fields = mapOf("cause" to error.javaClass.simpleName),
            ),
        )
    }
}
