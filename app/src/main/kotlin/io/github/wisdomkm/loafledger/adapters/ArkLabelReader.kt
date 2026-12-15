package io.github.wisdomkm.loafledger.adapters

import android.util.Base64
import io.github.wisdomkm.loafledger.core.domain.LabelReply
import io.github.wisdomkm.loafledger.core.domain.ProductCodes
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class LabelRead(
    val name: String,
    val expiryText: String,
    val note: String,
    val barcode: String = "",
)

/** What the assistant model returned. Reasoning is not logged. */
data class ModelReply(val content: String = "", val reasoning: String = "", val reached: Boolean = false)

class ArkLabelReader(
    private val photos: PhotoFiles,
    private val settings: SettingsStore,
    private val logger: AppLogger,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(60, TimeUnit.SECONDS)
        .build(),
) {
    private val talkClient = client.newBuilder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()
    suspend fun readName(path: String, requestId: String): LabelRead {
        return readShot(path, requestId, shot = "name", prompt = NAME_PROMPT, take = Take.NAME)
    }

    suspend fun readDate(path: String, requestId: String): LabelRead {
        return readShot(path, requestId, shot = "date", prompt = DATE_PROMPT, take = Take.DATE)
    }

    suspend fun readBarcode(path: String, requestId: String): LabelRead {
        return readShot(path, requestId, shot = "barcode", prompt = BARCODE_PROMPT, take = Take.BARCODE)
    }

    suspend fun complete(prompt: String, requestId: String): ModelReply {
        val current = settings.read()
        if (!current.ready) return ModelReply()
        val started = System.nanoTime()
        var response = talk(current, prompt, sendThinkingOff = false)
        if (response.code == 400 || response.code == 0) {
            log(
                LogLevel.WARN,
                "agent_retry",
                requestId,
                mapOf(
                    "http" to response.code.toString(),
                    "drop" to "thinking",
                    "cause" to response.error?.javaClass?.simpleName.orEmpty(),
                    "duration_ms" to millisSince(started),
                ),
            )
            response = talk(current, prompt, sendThinkingOff = true)
        }
        if (response.error != null || response.code !in 200..299) {
            log(
                LogLevel.ERROR,
                "agent_failed",
                requestId,
                mapOf(
                    "http" to response.code.toString(),
                    "cause" to response.error?.javaClass?.simpleName.orEmpty(),
                    "duration_ms" to millisSince(started),
                ),
            )
            return ModelReply()
        }
        return ModelReply(response.content, response.reasoning, reached = true)
    }

    suspend fun probe(draft: ArkSettings, requestId: String): String {
        if (!draft.ready) return "先填地址、模型和密钥。"
        val started = System.nanoTime()
        val response = send(draft, "ping", imageUrl = null, requestId = requestId, event = "probe_retry")
        val millis = ((System.nanoTime() - started) / 1_000_000L).toString()
        if (response.error != null || response.code !in 200..299) {
            log(
                LogLevel.ERROR,
                "probe_failed",
                requestId,
                mapOf("http" to response.code.toString(), "duration_ms" to millis),
            )
            return probeNote(response.code, requestId)
        }
        log(LogLevel.INFO, "probe_done", requestId, mapOf("http" to response.code.toString(), "duration_ms" to millis))
        return "通了。编号 $requestId"
    }

    private enum class Take { NAME, DATE, BARCODE }

    private suspend fun readShot(
        path: String,
        requestId: String,
        shot: String,
        prompt: String,
        take: Take,
    ): LabelRead {
        val current = settings.read()
        if (!current.ready) {
            log(LogLevel.WARN, "label_read_skipped", requestId, mapOf("reason" to "settings_missing", "shot" to shot))
            return LabelRead("", "", "还没有填写火山引擎的地址、模型和密钥。可以先手填。")
        }
        val started = System.nanoTime()
        val bytes = try {
            photos.jpegBytes(path)
        } catch (error: IOException) {
            log(LogLevel.ERROR, "label_read_failed", requestId, mapOf("reason" to "photo", "shot" to shot))
            return LabelRead("", "", "照片读不出来，请重拍。编号 $requestId")
        }
        val image = "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        val response = send(current, prompt, image, requestId, "label_read_retry")
        val millis = ((System.nanoTime() - started) / 1_000_000L).toString()
        if (response.error != null || response.code !in 200..299) {
            log(
                LogLevel.ERROR,
                "label_read_failed",
                requestId,
                mapOf("reason" to "http_${response.code}", "shot" to shot, "duration_ms" to millis),
            )
            val note = if (response.code == 401 || response.code == 403) {
                "密钥或地址被拒绝。请到设置里检查。编号 $requestId"
            } else {
                "没认出来，请手填。编号 $requestId"
            }
            return LabelRead("", "", note)
        }
        val parsed = LabelReply.parse(response.content)
        val value = when (take) {
            Take.NAME -> parsed.name
            Take.DATE -> parsed.expiryText
            Take.BARCODE -> ProductCodes.normalize(parsed.barcode)
        }
        log(
            LogLevel.INFO,
            "label_read_done",
            requestId,
            mapOf(
                "shot" to shot,
                "duration_ms" to millis,
                "name_present" to (take == Take.NAME && value.isNotEmpty()).toString(),
                "date_present" to (take == Take.DATE && value.isNotEmpty()).toString(),
                "barcode_present" to (take == Take.BARCODE && value.isNotEmpty()).toString(),
            ),
        )
        val missing = if (take == Take.BARCODE) "没认出条码。可以重拍，或核对时手填。编号 $requestId" else "这张没有认全，请改对再入库。编号 $requestId"
        val note = if (value.isEmpty()) missing else ""
        return LabelRead(
            name = if (take == Take.NAME) value else "",
            expiryText = if (take == Take.DATE) value else "",
            note = note,
            barcode = if (take == Take.BARCODE) value else "",
        )
    }

    private fun talk(settings: ArkSettings, prompt: String, sendThinkingOff: Boolean): HttpRead {
        val body = JSONObject()
            .put("model", settings.model.trim())
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
            .put("temperature", 0.2)
            .put("max_tokens", if (sendThinkingOff) 900 else 4096)
            .put("thinking", JSONObject().put("type", if (sendThinkingOff) "disabled" else "enabled"))
        val request = Request.Builder()
            .url(settings.endpoint())
            .header("Authorization", "Bearer ${settings.apiKey.trim()}")
            .post(body.toString().toRequestBody(JSON))
            .build()
        return try {
            talkClient.newCall(request).execute().use { response ->
                val textBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) return HttpRead(response.code, "", "", IOException("http"))
                try {
                    val message = JSONObject(textBody).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
                    HttpRead(response.code, contentOf(message), message.optString("reasoning_content").trim(), null)
                } catch (error: JSONException) {
                    HttpRead(response.code, "", "", error)
                }
            }
        } catch (error: IOException) {
            HttpRead(0, "", "", error)
        }
    }

    private fun send(
        settings: ArkSettings,
        prompt: String,
        imageUrl: String?,
        requestId: String,
        event: String,
    ): HttpRead {
        var thinkingOff = settings.thinkingDisabled
        var strict = true
        var response = post(settings, prompt, imageUrl, strict, thinkingOff)
        if (response.code != 400) return response
        log(LogLevel.WARN, event, requestId, mapOf("http" to "400", "drop" to "strict"))
        strict = false
        response = post(settings, prompt, imageUrl, strict, thinkingOff)
        if (response.code != 400 || !thinkingOff) return response
        log(LogLevel.WARN, event, requestId, mapOf("http" to "400", "drop" to "thinking"))
        return post(settings, prompt, imageUrl, strict = false, sendThinkingOff = false)
    }

    private fun post(
        settings: ArkSettings,
        prompt: String,
        imageUrl: String?,
        strict: Boolean,
        sendThinkingOff: Boolean,
    ): HttpRead {
        val message = JSONObject().put("role", "user")
        if (imageUrl == null) {
            message.put("content", prompt)
        } else {
            val content = JSONArray().put(JSONObject().put("type", "text").put("text", prompt))
            content.put(
                JSONObject()
                    .put("type", "image_url")
                    .put("image_url", JSONObject().put("url", imageUrl)),
            )
            message.put("content", content)
        }
        val body = JSONObject()
            .put("model", settings.model.trim())
            .put("messages", JSONArray().put(message))
        if (strict && imageUrl != null) {
            body.put("temperature", 0.2)
            body.put("response_format", JSONObject().put("type", "json_object"))
        } else if (strict) {
            body.put("max_tokens", 8)
        }
        if (sendThinkingOff) {
            body.put("thinking", JSONObject().put("type", "disabled"))
        }
        val request = Request.Builder()
            .url(settings.endpoint())
            .header("Authorization", "Bearer ${settings.apiKey.trim()}")
            .post(body.toString().toRequestBody(JSON))
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                val textBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) return HttpRead(response.code, "", error = IOException("http"))
                val reply = try {
                    assistantText(textBody)
                } catch (error: JSONException) {
                    return HttpRead(response.code, "", error = error)
                }
                HttpRead(response.code, reply, error = null)
            }
        } catch (error: IOException) {
            HttpRead(0, "", error = error)
        }
    }

    private fun assistantText(raw: String): String {
        val message = JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
        return contentOf(message)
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

    private fun probeNote(code: Int, requestId: String): String {
        val reason = when (code) {
            0 -> "网络没连上"
            401, 403 -> "密钥或地址被拒绝"
            404 -> "模型 ID 或地址不对"
            400 -> "地址能连上，但模型拒绝了这次测试"
            429 -> "请求太频繁，请稍后再试"
            else -> "没有通（HTTP $code）"
        }
        return "$reason。编号 $requestId"
    }

    private fun millisSince(started: Long): String {
        return ((System.nanoTime() - started) / 1_000_000L).toString()
    }

    private fun log(level: LogLevel, event: String, requestId: String, fields: Map<String, String>) {
        logger.log(LogEvent(level, event, requestId, "ark", fields))
    }

    private data class HttpRead(
        val code: Int,
        val content: String,
        val reasoning: String = "",
        val error: Exception?,
    )

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
        const val NAME_PROMPT =
            "看这张商品包装上的名称。只返回 JSON：{\"name\":\"品名\"}。看不清就留空字符串。不要编造，不要写日期。"
        const val DATE_PROMPT =
            "看这张商品包装上的到期日。只返回 JSON：{\"expiry\":\"YYYY-MM-DD\"}。看不清就留空字符串。不要编造，不要写品名。"
        const val BARCODE_PROMPT =
            "看这张照片上的商品条码。只返回 JSON：{\"barcode\":\"条码上的数字\"}。看不清就留空字符串。不要编造，不要写品名和日期。"
    }
}
