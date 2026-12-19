package io.github.wisdomkm.loafledger.adapters

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.wisdomkm.loafledger.core.domain.ChatPalette
import io.github.wisdomkm.loafledger.core.domain.SoonWindow
import io.github.wisdomkm.loafledger.core.domain.ThinkGear
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import kotlinx.coroutines.flow.first
import java.util.UUID

data class ArkSettings(
    val baseUrl: String = "",
    val model: String = "",
    val apiKey: String = "",
    val thinkingDisabled: Boolean = true,
    val thinkGear: String = ThinkGear.LOW,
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

data class ChatColors(
    val userBubble: String = ChatPalette.cleanUser(null),
    val replyBubble: String = ChatPalette.cleanReply(null),
) {
    fun cleaned(): ChatColors {
        return ChatColors(ChatPalette.cleanUser(userBubble), ChatPalette.cleanReply(replyBubble))
    }
}

data class ShopClock(
    val hour: Int = 21,
    val minute: Int = 0,
    val vibrate: Boolean = true,
    val againMinutes: Int = 5,
    val againTimes: Int = 3,
    val sound: String = "",
) {
    fun cleaned(): ShopClock {
        return copy(
            hour = hour.coerceIn(0, 23),
            minute = minute.coerceIn(0, 59),
            againMinutes = if (againMinutes in GAPS) againMinutes else 5,
            againTimes = againTimes.coerceIn(1, 3),
            sound = sound.trim(),
        )
    }

    companion object {
        val GAPS = listOf(5, 10, 15)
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
            thinkingDisabled = prefs[THINKING] ?: true,
            thinkGear = ThinkGear.stored(prefs[GEAR]),
        )
    }

    suspend fun write(settings: ArkSettings) {
        context.settingsStore.edit { prefs ->
            prefs[BASE] = settings.baseUrl.trim()
            prefs[MODEL] = settings.model.trim()
            prefs[KEY] = settings.apiKey.trim()
            prefs[THINKING] = settings.thinkingDisabled
            prefs[GEAR] = ThinkGear.stored(settings.thinkGear)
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
                    "thinking_off" to settings.thinkingDisabled.toString(),
                    "think_gear" to ThinkGear.stored(settings.thinkGear),
                ),
            ),
        )
    }

    suspend fun remindersPrepared(): Boolean {
        return context.settingsStore.data.first()[PREPARED] == true
    }

    suspend fun markRemindersPrepared() {
        context.settingsStore.edit { prefs -> prefs[PREPARED] = true }
    }

    suspend fun soundsPrepared(): Boolean {
        return context.settingsStore.data.first()[SOUNDS] == true
    }

    suspend fun markSoundsPrepared() {
        context.settingsStore.edit { prefs -> prefs[SOUNDS] = true }
    }

    suspend fun readClock(): ShopClock {
        val prefs = context.settingsStore.data.first()
        return ShopClock(
            hour = prefs[HOUR] ?: 21,
            minute = prefs[MINUTE] ?: 0,
            vibrate = prefs[VIBRATE] ?: true,
            againMinutes = prefs[AGAIN_MINUTES] ?: 5,
            againTimes = prefs[AGAIN_TIMES] ?: 3,
            sound = prefs[SOUND].orEmpty(),
        ).cleaned()
    }

    suspend fun readSoonDays(): Int {
        val stored = context.settingsStore.data.first()[SOON] ?: SoonWindow.DEFAULT
        return SoonWindow.clean(stored)
    }

    suspend fun writeSoonDays(days: Int) {
        val saved = SoonWindow.clean(days)
        context.settingsStore.edit { prefs -> prefs[SOON] = saved }
        logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "soon_window_saved",
                requestId = null,
                module = "settings",
                fields = mapOf("soon_days" to saved.toString()),
            ),
        )
    }

    suspend fun writeClock(clock: ShopClock) {
        val saved = clock.cleaned()
        context.settingsStore.edit { prefs ->
            prefs[HOUR] = saved.hour
            prefs[MINUTE] = saved.minute
            prefs[VIBRATE] = saved.vibrate
            prefs[AGAIN_MINUTES] = saved.againMinutes
            prefs[AGAIN_TIMES] = saved.againTimes
            prefs[SOUND] = saved.sound
        }
        logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "clock_saved",
                requestId = null,
                module = "settings",
                fields = mapOf(
                    "hour" to saved.hour.toString(),
                    "minute" to saved.minute.toString(),
                    "vibrate" to saved.vibrate.toString(),
                    "again_minutes" to saved.againMinutes.toString(),
                    "again_times" to saved.againTimes.toString(),
                    "sound_set" to saved.sound.isNotBlank().toString(),
                ),
            ),
        )
    }

    private companion object {
        val BASE = stringPreferencesKey("base_url")
        val MODEL = stringPreferencesKey("model")
        val KEY = stringPreferencesKey("api_key")
        val THINKING = booleanPreferencesKey("thinking_disabled")
        val GEAR = stringPreferencesKey("think_gear")
        val HOUR = intPreferencesKey("reminder_hour")
        val MINUTE = intPreferencesKey("reminder_minute")
        val VIBRATE = booleanPreferencesKey("reminder_vibrate")
        val AGAIN_MINUTES = intPreferencesKey("reminder_again_minutes")
        val AGAIN_TIMES = intPreferencesKey("reminder_again_times")
        val SOUND = stringPreferencesKey("reminder_sound")
        val PREPARED = booleanPreferencesKey("reminders_prepared")
        val SOUNDS = booleanPreferencesKey("reminder_sounds_prepared")
        val SOON = intPreferencesKey("soon_days")
        val EXACT_ASKED = booleanPreferencesKey("exact_alarm_asked")
        val CHAT_USER = stringPreferencesKey("chat_user_bubble")
        val CHAT_REPLY = stringPreferencesKey("chat_reply_bubble")
        val SHOW_BACK = booleanPreferencesKey("show_secondary_back")
    }

    suspend fun readShowSecondaryBack(): Boolean {
        return context.settingsStore.data.first()[SHOW_BACK] ?: true
    }

    suspend fun writeShowSecondaryBack(show: Boolean) {
        context.settingsStore.edit { prefs -> prefs[SHOW_BACK] = show }
        logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "secondary_back_saved",
                requestId = null,
                module = "settings",
                fields = mapOf("show" to show.toString()),
            ),
        )
    }

    suspend fun readChatColors(): ChatColors {
        val prefs = context.settingsStore.data.first()
        return ChatColors(prefs[CHAT_USER].orEmpty(), prefs[CHAT_REPLY].orEmpty()).cleaned()
    }

    suspend fun writeChatColors(colors: ChatColors) {
        val saved = colors.cleaned()
        context.settingsStore.edit { prefs ->
            prefs[CHAT_USER] = saved.userBubble
            prefs[CHAT_REPLY] = saved.replyBubble
        }
        logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "chat_palette_saved",
                requestId = UUID.randomUUID().toString(),
                module = "settings",
                fields = mapOf("user" to saved.userBubble, "reply" to saved.replyBubble),
            ),
        )
    }

    suspend fun exactAlarmAsked(): Boolean {
        return context.settingsStore.data.first()[EXACT_ASKED] == true
    }

    suspend fun markExactAlarmAsked() {
        context.settingsStore.edit { prefs -> prefs[EXACT_ASKED] = true }
    }
}
