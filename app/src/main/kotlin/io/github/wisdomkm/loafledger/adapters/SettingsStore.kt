package io.github.wisdomkm.loafledger.adapters

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import kotlinx.coroutines.flow.first

data class ArkSettings(
    val baseUrl: String = "",
    val model: String = "",
    val apiKey: String = "",
) {
    val ready: Boolean
        get() = baseUrl.isNotBlank() && model.isNotBlank() && apiKey.isNotBlank()

    fun endpoint(): String {
        var value = baseUrl.trim().trimEnd('/')
        if (value.endsWith("/chat/completions")) {
            value = value.removeSuffix("/chat/completions").trimEnd('/')
        }
        return "$value/chat/completions"
    }
}

private val Context.settingsStore by preferencesDataStore(name = "ark_settings")

class SettingsStore(
    private val context: Context,
    private val logger: AppLogger,
) {
    suspend fun read(): ArkSettings {
        val prefs = context.settingsStore.data.first()
        return ArkSettings(
            baseUrl = prefs[BASE].orEmpty(),
            model = prefs[MODEL].orEmpty(),
            apiKey = prefs[KEY].orEmpty(),
        )
    }

    suspend fun write(settings: ArkSettings) {
        context.settingsStore.edit { prefs ->
            prefs[BASE] = settings.baseUrl.trim()
            prefs[MODEL] = settings.model.trim()
            prefs[KEY] = settings.apiKey.trim()
        }
        logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "settings_saved",
                requestId = null,
                module = "settings",
                fields = mapOf(
                    "base_set" to settings.baseUrl.isNotBlank().toString(),
                    "model_set" to settings.model.isNotBlank().toString(),
                    "key_set" to settings.apiKey.isNotBlank().toString(),
                ),
            ),
        )
    }

    private companion object {
        val BASE = stringPreferencesKey("base_url")
        val MODEL = stringPreferencesKey("model")
        val KEY = stringPreferencesKey("api_key")
    }
}
