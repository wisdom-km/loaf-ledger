package io.github.wisdomkm.loafledger.adapters

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import io.github.wisdomkm.loafledger.core.domain.AlarmRing
import io.github.wisdomkm.loafledger.core.domain.NextChime
import io.github.wisdomkm.loafledger.core.kernel.AppLogger
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class ShopAlarms(
    private val context: Context,
    private val logger: AppLogger,
) {
    /** Fires while this process is alive, so an open app does not wait on AlarmManager. */
    var onDue: (() -> Unit)? = null

    private val handler = Handler(Looper.getMainLooper())
    private val dueRunnable = Runnable { onDue?.invoke() }
    private val testRunnable = Runnable {
        context.sendBroadcast(Intent(context, ReminderReceiver::class.java).putExtra("test", true))
    }

    fun armNext(triggerAtMillis: Long?, keepSnoozes: Boolean = false) {
        handler.removeCallbacks(dueRunnable)
        if (!keepSnoozes) cancelSnoozes()
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        alarm.cancel(pending(0, "", "", true))
        if (triggerAtMillis == null) return
        val mode = arm(triggerAtMillis, wave = 0, text = "", sound = "", vibrate = true, clock = true)
        val wait = triggerAtMillis - System.currentTimeMillis()
        if (wait in 0..60_000L) handler.postDelayed(dueRunnable, wait.coerceAtLeast(0))
        logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "reminder_scheduled",
                requestId = UUID.randomUUID().toString(),
                module = "reminder",
                fields = mapOf(
                    "at" to triggerAtMillis.toString(),
                    "exact" to exactAllowed().toString(),
                    "mode" to mode,
                ),
            ),
        )
    }

    fun cancelSnoozes() {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        for (wave in 1..3) alarm.cancel(pending(wave, "", "", true))
    }

    fun armTest(delaySeconds: Int = AlarmRing.TEST_DELAY_SECONDS) {
        cancelTest()
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        AlarmRingBus.armToken()
        val wait = delaySeconds.coerceIn(1, 60) * 1000L
        val trigger = System.currentTimeMillis() + wait
        val intent = testPending()
        val show = launchIntent()
        val mode = when {
            exactAllowed() && show != null && runCatching {
                alarm.setAlarmClock(AlarmManager.AlarmClockInfo(trigger, show), intent)
            }.isSuccess -> "clock"
            exactAllowed() && runCatching {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, intent)
            }.isSuccess -> "exact"
            else -> {
                runCatching { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, intent) }
                "idle"
            }
        }
        handler.postDelayed(testRunnable, wait)
        logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "reminder_scheduled",
                requestId = UUID.randomUUID().toString(),
                module = "reminder",
                fields = mapOf(
                    "at" to trigger.toString(),
                    "exact" to exactAllowed().toString(),
                    "mode" to mode,
                    "test" to "true",
                ),
            ),
        )
    }

    fun cancelTest() {
        handler.removeCallbacks(testRunnable)
        AlarmRingBus.dropTest()
        context.getSystemService(AlarmManager::class.java)?.cancel(testPending())
    }

    /** One later ring. A tap on 知道了 cancels these, so they are not armed all at once. */
    fun snoozeOne(delayMinutes: Int, wave: Int, lines: List<String>, sound: String, vibrate: Boolean) {
        if (wave !in 1..3 || lines.isEmpty()) return
        val trigger = System.currentTimeMillis() + delayMinutes.coerceAtLeast(1) * 60_000L
        val mode = arm(trigger, wave, lines.joinToString("\n"), sound, vibrate, clock = true)
        logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "reminder_scheduled",
                requestId = UUID.randomUUID().toString(),
                module = "reminder",
                fields = mapOf(
                    "wave" to wave.toString(),
                    "at" to trigger.toString(),
                    "exact" to exactAllowed().toString(),
                    "mode" to mode,
                ),
            ),
        )
    }

    fun triggerAt(hour: Int, minute: Int, nowMillis: Long = System.currentTimeMillis()): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault())
        return NextChime.at(now, hour, minute).toInstant().toEpochMilli()
    }

    private fun arm(
        trigger: Long,
        wave: Int,
        text: String,
        sound: String,
        vibrate: Boolean,
        clock: Boolean,
    ): String {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return "missing"
        val intent = pending(wave, text, sound, vibrate)
        val show = launchIntent()
        if (clock && exactAllowed() && show != null) {
            val posted = runCatching {
                alarm.setAlarmClock(AlarmManager.AlarmClockInfo(trigger, show), intent)
            }.isSuccess
            if (posted) return "clock"
        }
        if (exactAllowed()) {
            val posted = runCatching {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, intent)
            }.isSuccess
            if (posted) return "exact"
        }
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, intent)
        return "idle"
    }

    private fun launchIntent(): PendingIntent? {
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        return PendingIntent.getActivity(
            context,
            7,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun exactAllowed(): Boolean {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return false
        return Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()
    }

    private fun testPending(): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).putExtra("test", true)
        return PendingIntent.getBroadcast(
            context,
            99,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun pending(wave: Int, text: String, sound: String, vibrate: Boolean): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra("wave", wave)
            .putExtra("text", text)
            .putExtra("sound", sound)
            .putExtra("vibrate", vibrate)
        return PendingIntent.getBroadcast(
            context,
            wave,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
