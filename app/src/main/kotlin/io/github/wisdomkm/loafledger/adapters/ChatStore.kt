package io.github.wisdomkm.loafledger.adapters

import io.github.wisdomkm.loafledger.core.domain.ChatSession
import io.github.wisdomkm.loafledger.core.domain.SavedCard
import io.github.wisdomkm.loafledger.core.domain.SavedMessage
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID

/** Chat sessions beside the ledger database. A failed read is not overwritten. */
class ChatStore(filesDir: File, private val logger: AppLogger) {
    private val file = File(filesDir, "chats/sessions.json")
    private val gate = Any()
    private var writable = true

    fun load(): List<ChatSession> = synchronized(gate) {
        if (!file.exists()) return emptyList()
        try {
            decode(file.readText(Charsets.UTF_8))
        } catch (error: Exception) {
            failed(error)
            writable = quarantine()
            emptyList()
        }
    }

    fun save(sessions: List<ChatSession>) = synchronized(gate) {
        if (!writable) {
            failed(IllegalStateException("ChatStoreBlocked"))
            return
        }
        try {
            writeAtomically(encode(sessions))
        } catch (error: Exception) {
            failed(error)
        }
    }

    private fun quarantine(): Boolean {
        val bad = File(file.parentFile, "sessions.json.bad")
        if (bad.exists()) return false
        return file.renameTo(bad)
    }

    private fun writeAtomically(text: String) {
        val dir = file.parentFile ?: throw IOException("ChatStoreDir")
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("ChatStoreDir")
        val tmp = File(dir, "sessions.json.tmp")
        tmp.writeText(text, Charsets.UTF_8)
        val old = File(dir, "sessions.json.old")
        if (old.exists() && !old.delete()) throw IOException("ChatStoreReplace")
        if (file.exists() && !file.renameTo(old)) throw IOException("ChatStoreReplace")
        if (!tmp.renameTo(file)) {
            if (old.exists()) old.renameTo(file)
            throw IOException("ChatStoreReplace")
        }
        if (old.exists()) old.delete()
    }

    private fun failed(error: Exception) {
        logger.log(
            LogEvent(
                level = LogLevel.ERROR,
                event = "chat_store_failed",
                requestId = UUID.randomUUID().toString(),
                module = "chat",
                fields = mapOf("cause" to error.javaClass.simpleName),
            ),
        )
    }

    private fun encode(sessions: List<ChatSession>): String {
        val array = JSONArray()
        sessions.forEach { session ->
            val messages = JSONArray()
            session.messages.forEach { message ->
                val cards = JSONArray()
                message.cards.forEach { card ->
                    cards.put(
                        JSONObject()
                            .put("name", card.name)
                            .put("expiry", card.expiry)
                            .put("quantity", card.quantity)
                            .put("photo", card.photo),
                    )
                }
                messages.put(
                    JSONObject()
                        .put("id", message.id)
                        .put("mine", message.mine)
                        .put("text", message.text)
                        .put("thought", message.thought)
                        .put("cards", cards)
                        .put("createdAtMillis", message.createdAtMillis)
                        .put("thoughtSeconds", message.thoughtSeconds),
                )
            }
            array.put(
                JSONObject()
                    .put("id", session.id)
                    .put("title", session.title)
                    .put("updatedAtMillis", session.updatedAtMillis)
                    .put("messages", messages),
            )
        }
        return array.toString()
    }

    private fun decode(raw: String): List<ChatSession> {
        val array = JSONArray(raw)
        return List(array.length()) { index ->
            val session = array.getJSONObject(index)
            ChatSession(
                id = session.getString("id"),
                title = session.optString("title", "新对话"),
                updatedAtMillis = session.optLong("updatedAtMillis"),
                messages = decodeMessages(session.optJSONArray("messages")),
            )
        }
    }

    private fun decodeMessages(array: JSONArray?): List<SavedMessage> {
        if (array == null) return emptyList()
        return List(array.length()) { index ->
            val message = array.getJSONObject(index)
            SavedMessage(
                id = message.optString("id"),
                mine = message.optBoolean("mine"),
                text = message.optString("text"),
                thought = message.optString("thought"),
                cards = decodeCards(message.optJSONArray("cards")),
                createdAtMillis = message.optLong("createdAtMillis"),
                thoughtSeconds = message.optInt("thoughtSeconds"),
            )
        }
    }

    private fun decodeCards(array: JSONArray?): List<SavedCard> {
        if (array == null) return emptyList()
        return List(array.length()) { index ->
            val card = array.getJSONObject(index)
            SavedCard(
                name = card.optString("name"),
                expiry = card.optString("expiry"),
                quantity = card.optInt("quantity"),
                photo = card.optString("photo"),
            )
        }
    }
}
