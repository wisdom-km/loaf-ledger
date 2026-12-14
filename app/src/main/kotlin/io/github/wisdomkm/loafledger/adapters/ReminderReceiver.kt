package io.github.wisdomkm.loafledger.adapters

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.wisdomkm.loafledger.LoafApp
import io.github.wisdomkm.loafledger.R
import io.github.wisdomkm.loafledger.core.domain.ReminderPlan
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        Thread {
            try {
                scheduleFromStore(context.applicationContext)
            } finally {
                pending.finish()
            }
        }.start()
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appContext = context.applicationContext
        val wave = intent.getIntExtra("wave", 0)
        val preset = intent.getStringExtra("text").orEmpty()
        val sound = intent.getStringExtra("sound").orEmpty()
        val vibrate = intent.getBooleanExtra("vibrate", true)
        Thread {
            try {
                deliverReminder(appContext, wave, preset, sound, vibrate)
            } finally {
                pending.finish()
            }
        }.start()
    }
}

/** Posts the due reminder and arms the next one. Safe to call from the open app and from the alarm. */
fun deliverReminder(
    context: Context,
    wave: Int = 0,
    preset: String = "",
    soundExtra: String = "",
    vibrateExtra: Boolean = true,
) {
    val appContext = context.applicationContext
    val graph = (appContext as LoafApp).graph
    val requestId = UUID.randomUUID().toString()
    try {
        val clock = runBlocking { graph.settings.readClock() }
        if (wave > 0 && preset.isNotBlank()) {
            showReminder(appContext, listOf(preset), graph, requestId, vibrateExtra, wave, alarmSound(soundExtra))
        } else {
            val now = Instant.now()
            val today = LocalDate.now()
            val due = ReminderPlan.pending(graph.store.all(), now)
            val lines = due.map { ReminderPlan.line(it, today) }
            val sound = due.firstOrNull()?.reminderSound.orEmpty()
            val vibrate = due.isEmpty() || due.any { it.reminderVibrate }
            val posted = showReminder(appContext, lines, graph, requestId, vibrate, wave, alarmSound(sound))
            if (lines.isNotEmpty()) graph.noteArrived()
            if (lines.isNotEmpty() && !posted) return
            due.forEach { graph.shelf.markReminderSent(it.id) }
            if (lines.isNotEmpty()) {
                graph.alarms.snooze(clock, System.currentTimeMillis(), lines.joinToString("\n"), sound, vibrate)
            }
            armFromStore(graph)
        }
    } catch (error: Exception) {
        graph.logger.log(
            LogEvent(
                level = LogLevel.ERROR,
                event = "reminder_failed",
                requestId = requestId,
                module = "reminder",
                fields = mapOf("error" to error.javaClass.simpleName),
            ),
        )
    }
}

private fun scheduleFromStore(context: Context) {
    armFromStore((context as LoafApp).graph)
}

private fun armFromStore(graph: io.github.wisdomkm.loafledger.composition.AppGraph) {
    val now = Instant.now()
    val rows = graph.store.all()
    val due = ReminderPlan.pending(rows, now)
    val upcoming = ReminderPlan.upcoming(rows, now)
    val at = when {
        due.isNotEmpty() -> now.plusSeconds(2).toEpochMilli()
        upcoming != null -> upcoming.toEpochMilli()
        else -> null
    }
    graph.alarms.armNext(at)
}

private fun showReminder(
    context: Context,
    lines: List<String>,
    graph: io.github.wisdomkm.loafledger.composition.AppGraph,
    requestId: String,
    vibrate: Boolean,
    wave: Int,
    ringtone: android.net.Uri,
): Boolean {
    graph.logger.log(
        LogEvent(
            level = LogLevel.INFO,
            event = "reminder_fired",
            requestId = requestId,
            module = "reminder",
            fields = mapOf("count" to lines.size.toString(), "wave" to wave.toString()),
        ),
    )
    if (lines.isEmpty()) return false
    val manager = context.getSystemService(NotificationManager::class.java)
    val blocked = when {
        manager == null -> "manager"
        Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED -> "permission"
        !manager.areNotificationsEnabled() -> "disabled"
        else -> ""
    }
    if (manager == null || blocked.isNotEmpty()) {
        graph.logger.log(
            LogEvent(
                level = LogLevel.ERROR,
                event = "reminder_blocked",
                requestId = requestId,
                module = "reminder",
                fields = mapOf("reason" to blocked.ifBlank { "manager" }),
            ),
        )
        return false
    }
    val sound = ringtone
    val pulse = longArrayOf(0, 500, 200, 500, 200, 800)
    if (Build.VERSION.SDK_INT >= 26) {
        manager.deleteNotificationChannel("due")
        val channel = NotificationChannel("due-alarm", "到期提醒", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "到点在通知栏提醒，并按闹钟响铃、震动。"
        channel.enableVibration(vibrate)
        if (vibrate) channel.vibrationPattern = pulse
        channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        channel.setSound(
            sound,
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        manager.createNotificationChannel(channel)
    }
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
    val open = launch?.let {
        PendingIntent.getActivity(
            context,
            1,
            it,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
    val notice = NotificationCompat.Builder(context, "due-alarm")
        .setSmallIcon(R.drawable.ic_stat_mark)
        .setContentTitle("留期")
        .setContentText(lines.firstOrNull().orEmpty())
        .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setSound(sound)
        .setVibrate(if (vibrate) pulse else longArrayOf(0))
        .setAutoCancel(true)
        .setContentIntent(open)
        .build()
    manager.notify(1, notice)
    return true
}

private fun alarmSound(stored: String): android.net.Uri {
    val custom = stored.takeIf { it.isNotBlank() }?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }
    return custom
        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
}
