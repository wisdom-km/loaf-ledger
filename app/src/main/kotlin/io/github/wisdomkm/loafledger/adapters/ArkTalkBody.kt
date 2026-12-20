package io.github.wisdomkm.loafledger.adapters

import io.github.wisdomkm.loafledger.assistant.TalkPrompt
import io.github.wisdomkm.loafledger.core.domain.ThinkGear
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** Chat completion body: a static system message plus one dynamic user message. */
internal object ArkTalkBody {
    private val JSON = "application/json; charset=utf-8".toMediaType()

    fun messages(prompt: TalkPrompt): JSONArray {
        return JSONArray()
            .put(JSONObject().put("role", "system").put("content", prompt.system))
            .put(JSONObject().put("role", "user").put("content", prompt.user))
    }

    fun exchange(
        client: OkHttpClient,
        settings: ArkSettings,
        prompt: TalkPrompt,
        sendThinkingOff: Boolean,
        effort: String,
        stream: Boolean,
        onPiece: (reasoning: String, content: String) -> Unit,
    ): TalkResult {
        val body = JSONObject()
            .put("model", settings.model.trim())
            .put("messages", messages(prompt))
            .put("temperature", 0.2)
            .put("max_tokens", if (sendThinkingOff) 3072 else ThinkGear.tokens(settings.thinkGear))
            .put("thinking", JSONObject().put("type", if (sendThinkingOff) "disabled" else "enabled"))
        if (!sendThinkingOff && effort.isNotBlank()) body.put("reasoning_effort", effort)
        if (stream) body.put("stream", true)
        val request = try {
            Request.Builder()
                .url(settings.endpoint())
                .header("Authorization", "Bearer ${settings.apiKey.trim()}")
                .post(body.toString().toRequestBody(JSON))
                .build()
        } catch (error: IllegalArgumentException) {
            return TalkResult(0, "", "", error, "")
        }
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return TalkResult(response.code, "", "", IOException("http"), "")
                val type = response.header("Content-Type").orEmpty()
                val payload = response.body ?: return TalkResult(response.code, "", "", IOException("empty"), "")
                if (type.contains("event-stream")) {
                    outcome(response.code, ArkStream.events(payload.source(), onPiece))
                } else {
                    val text = payload.string()
                    if (text.trimStart().startsWith("data:")) {
                        outcome(response.code, ArkStream.events(text, onPiece))
                    } else {
                        try {
                            val parsed = ArkStream.message(text)
                            if (parsed.content.isNotEmpty() || parsed.reasoning.isNotEmpty()) {
                                onPiece(parsed.reasoning, parsed.content)
                            }
                            outcome(response.code, parsed)
                        } catch (error: JSONException) {
                            TalkResult(response.code, "", "", error, "")
                        }
                    }
                }
            }
        } catch (error: IOException) {
            TalkResult(0, "", "", error, "")
        }
    }

    private fun outcome(code: Int, parsed: StreamOutcome): TalkResult {
        return TalkResult(code, parsed.content, parsed.reasoning, null, parsed.finishReason)
    }
}
