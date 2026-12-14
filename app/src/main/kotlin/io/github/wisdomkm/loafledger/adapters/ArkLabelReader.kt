package io.github.wisdomkm.loafledger.adapters

import android.util.Base64
import io.github.wisdomkm.loafledger.core.domain.LabelReply
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class LabelRead(
    val name: String,
    val expiryText: String,
    val note: String,
)

class ArkLabelReader(
    private val photos: PhotoFiles,
    private val settings: SettingsStore,
    private val logger: AppLogger,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(60, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun read(path: String, requestId: String): LabelRead {
        val current = settings.read()
        if (!current.ready) {
            log(LogLevel.WARN, "label_read_skipped", requestId, mapOf("reason" to "settings_missing"))
            return LabelRead("", "", "还没有填写火山引擎的地址、模型和密钥。可以先手填。")
        }
        val started = System.nanoTime()
        val bytes = try {
            photos.jpegBytes(path)
        } catch (error: IOException) {
            log(LogLevel.ERROR, "label_read_failed", requestId, mapOf("reason" to "photo"))
            return LabelRead("", "", "照片读不出来，请重拍。编号 $requestId")
        }
        val image = "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        val strict = post(current, image, strict = true)
        val response = if (strict.code == 400) {
            log(LogLevel.WARN, "label_read_retry", requestId, mapOf("http" to "400"))
            post(current, image, strict = false)
        } else {
            strict
        }
        val millis = ((System.nanoTime() - started) / 1_000_000L).toString()
        if (response.error != null || response.code !in 200..299) {
            val reason = if (response.code == 401) "http_401" else "http_${response.code}"
            log(LogLevel.ERROR, "label_read_failed", requestId, mapOf("reason" to reason, "duration_ms" to millis))
            val note = if (response.code == 401) {
                "密钥或地址被拒绝。请检查设置。编号 $requestId"
            } else {
                "识别失败，请手填品名和日期。编号 $requestId"
            }
            return LabelRead("", "", note)
        }
        val parsed = LabelReply.parse(response.content)
        log(
            LogLevel.INFO,
            "label_read_done",
            requestId,
            mapOf(
                "duration_ms" to millis,
                "name_present" to parsed.name.isNotEmpty().toString(),
                "date_present" to parsed.expiryText.isNotEmpty().toString(),
            ),
        )
        val note = if (parsed.name.isEmpty() || parsed.expiryText.isEmpty()) {
            "没有认全，请改对再入库。编号 $requestId"
        } else {
            ""
        }
        return LabelRead(parsed.name, parsed.expiryText, note)
    }

    private fun post(settings: ArkSettings, imageUrl: String, strict: Boolean): HttpRead {
        val text = JSONObject()
            .put("type", "text")
            .put(
                "text",
                "看这张面包包装。只返回 JSON：" +
                    """{"name":"品名","expiry":"YYYY-MM-DD"}""" +
                    "。看不清就留空字符串。不要编造。",
            )
        val image = JSONObject()
            .put("type", "image_url")
            .put("image_url", JSONObject().put("url", imageUrl))
        val body = JSONObject()
            .put("model", settings.model.trim())
            .put(
                "messages",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", JSONArray().put(text).put(image)),
                ),
            )
        if (strict) {
            body.put("temperature", 0.2)
            body.put("response_format", JSONObject().put("type", "json_object"))
        }
        val request = Request.Builder()
            .url(settings.endpoint())
            .header("Authorization", "Bearer ${settings.apiKey.trim()}")
            .post(body.toString().toRequestBody(JSON))
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                val textBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) return HttpRead(response.code, "", IOException("http"))
                val content = try {
                    JSONObject(textBody)
                        .getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .optString("content")
                } catch (error: org.json.JSONException) {
                    return HttpRead(response.code, "", error)
                }
                HttpRead(response.code, content, null)
            }
        } catch (error: IOException) {
            HttpRead(0, "", error)
        }
    }

    private fun log(level: LogLevel, event: String, requestId: String, fields: Map<String, String>) {
        logger.log(LogEvent(level, event, requestId, "ark", fields))
    }

    private data class HttpRead(val code: Int, val content: String, val error: Exception?)

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
