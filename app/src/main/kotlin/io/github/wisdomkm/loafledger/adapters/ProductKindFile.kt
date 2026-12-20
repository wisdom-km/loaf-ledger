package io.github.wisdomkm.loafledger.adapters

import io.github.wisdomkm.loafledger.core.domain.NameText
import io.github.wisdomkm.loafledger.core.domain.ShelfKinds
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID

/** Normalized product name to a shelf category. Kept beside the database, never in a log line. */
class ProductKindFile(filesDir: File, private val logger: AppLogger) {
    private val file = File(filesDir, "product-kinds.json")
    private val gate = Any()
    private var writable = true

    fun load(): Map<String, String> = synchronized(gate) { read() }

    fun put(name: String, category: String) = synchronized(gate) {
        val key = NameText.normalize(name)
        if (key.isEmpty() || category !in ShelfKinds.ALL_CATEGORIES) return
        if (!writable) {
            failed(IllegalStateException("ProductKindBlocked"))
            return
        }
        val next = read().toMutableMap()
        next[key] = category
        write(next)
    }

    fun forget(name: String) = synchronized(gate) {
        if (!writable) return
        val key = NameText.normalize(name)
        if (key.isEmpty()) return
        val next = read().toMutableMap()
        if (next.remove(key) != null) write(next)
    }

    fun rename(from: String, to: String) = synchronized(gate) {
        if (!writable) return
        val oldKey = NameText.normalize(from)
        val newKey = NameText.normalize(to)
        if (oldKey.isEmpty() || newKey.isEmpty() || oldKey == newKey) return
        val next = read().toMutableMap()
        val category = next.remove(oldKey) ?: return
        next[newKey] = category
        write(next)
    }

    private fun read(): Map<String, String> {
        if (!file.isFile) return emptyMap()
        return try {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val category = obj.optString(key, "")
                    if (key.isNotBlank() && category in ShelfKinds.ALL_CATEGORIES) put(key, category)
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
            map.forEach { (key, category) -> obj.put(key, category) }
            val dir = file.parentFile ?: throw IOException("ProductKindDir")
            if (!dir.isDirectory && !dir.mkdirs()) throw IOException("ProductKindDir")
            val tmp = File(dir, "product-kinds.json.tmp")
            tmp.writeText(obj.toString(), Charsets.UTF_8)
            if (file.exists() && !file.delete()) throw IOException("ProductKindReplace")
            if (!tmp.renameTo(file)) throw IOException("ProductKindReplace")
        } catch (error: Exception) {
            failed(error)
        }
    }

    private fun quarantine(): Boolean {
        val bad = File(file.parentFile, "product-kinds.json.bad")
        if (bad.exists()) return false
        return file.renameTo(bad)
    }

    private fun failed(error: Exception) {
        logger.log(
            LogEvent(
                level = LogLevel.ERROR,
                event = "product_kind_failed",
                requestId = UUID.randomUUID().toString(),
                module = "shelf",
                fields = mapOf("cause" to error.javaClass.simpleName),
            ),
        )
    }
}
