package io.github.wisdomkm.loafledger.adapters

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import okio.BufferedSource

internal data class StreamOutcome(
    val content: String,
    val reasoning: String,
    val finishReason: String = "",
)

internal object ArkStream {
    fun events(source: BufferedSource, onPiece: (String, String) -> Unit): StreamOutcome {
        val gate = PieceGate(onPiece)
        val reasoning = StringBuilder()
        val content = StringBuilder()
        val finish = StringBuilder()
        while (true) {
            val line = source.readUtf8Line() ?: break
            take(line, reasoning, content, finish, gate)
        }
        gate.emit(reasoning, content, force = true)
        return StreamOutcome(content.toString(), reasoning.toString().trim(), finish.toString())
    }

    fun events(text: String, onPiece: (String, String) -> Unit): StreamOutcome {
        val gate = PieceGate(onPiece)
        val reasoning = StringBuilder()
        val content = StringBuilder()
        val finish = StringBuilder()
        text.lineSequence().forEach { take(it, reasoning, content, finish, gate) }
        gate.emit(reasoning, content, force = true)
        return StreamOutcome(content.toString(), reasoning.toString().trim(), finish.toString())
    }

    fun message(text: String): StreamOutcome {
        val choice = JSONObject(text).getJSONArray("choices").getJSONObject(0)
        val message = choice.getJSONObject("message")
        val reasoning = stringField(message, "reasoning_content").ifEmpty { stringField(message, "reasoning") }
        return StreamOutcome(contentOf(message), reasoning.trim(), stringField(choice, "finish_reason"))
    }

    private fun take(
        line: String,
        reasoning: StringBuilder,
        content: StringBuilder,
        finish: StringBuilder,
        gate: PieceGate,
    ) {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed == "data: [DONE]" || trimmed == "[DONE]") return
        val payload = if (trimmed.startsWith("data:")) trimmed.removePrefix("data:").trim() else return
        if (payload == "[DONE]" || !payload.startsWith("{")) return
        try {
            val choice = JSONObject(payload).optJSONArray("choices")?.optJSONObject(0) ?: return
            val reason = stringField(choice, "finish_reason")
            if (reason.isNotEmpty()) {
                finish.clear()
                finish.append(reason)
            }
            val delta = choice.optJSONObject("delta") ?: choice.optJSONObject("message") ?: return
            val moreReason = stringField(delta, "reasoning_content").ifEmpty { stringField(delta, "reasoning") }
            val moreContent = stringField(delta, "content")
            if (moreReason.isEmpty() && moreContent.isEmpty()) return
            reasoning.append(moreReason)
            content.append(moreContent)
            gate.emit(reasoning, content, force = false)
        } catch (_: JSONException) {
            return
        }
    }

    private fun stringField(json: JSONObject, key: String): String {
        if (!json.has(key) || json.isNull(key)) return ""
        val value = json.get(key)
        return if (value is String) value else ""
    }

    private fun contentOf(message: JSONObject): String {
        if (!message.has("content") || message.isNull("content")) return ""
        return when (val content = message.get("content")) {
            is String -> content
            is JSONArray -> buildString {
                for (index in 0 until content.length()) {
                    val part = content.optJSONObject(index) ?: continue
                    append(part.optString("text"))
                }
            }
            else -> content.toString()
        }
    }
}

private class PieceGate(private val onPiece: (String, String) -> Unit) {
    private var last = 0L

    fun emit(reasoning: StringBuilder, content: StringBuilder, force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - last < 70L) return
        last = now
        onPiece(reasoning.toString(), content.toString())
    }
}
