package io.github.wisdomkm.loafledger.adapters

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.wisdomkm.loafledger.R
import io.github.wisdomkm.loafledger.core.domain.AlarmRing
import io.github.wisdomkm.loafledger.ui.AlarmActivity

/** Alarm notifications. The ringing channel is silent so it does not fight the looping player. */
internal object AlarmNotice {
    const val RING_CHANNEL = "due-ring-v2"
    const val RING_ID = 3
    const val MISSED_ID = 2
    private const val FALLBACK_ID = 4

    fun ringing(context: Context, payload: RingPayload): Notification {
        ensureSilent(context)
        val state = payload.state(System.currentTimeMillis())
        val open = activityPending(context, payload, 40)
        val stop = servicePending(context, AlarmRingService.ACTION_STOP, 41, payload, "known")
        val title = "留期 · ${AlarmRing.title(payload.testOnly)}"
        val summary = AlarmRing.summary(payload.lines, payload.testOnly)
        val body = payload.lines.joinToString("\n").ifBlank { summary }
        val compact = RemoteViews(context.packageName, R.layout.notice_alarm_compact)
        val expanded = RemoteViews(context.packageName, R.layout.notice_alarm_expanded)
        compact.setTextViewText(R.id.alarm_title, title)
        compact.setTextViewText(R.id.alarm_body, summary)
        expanded.setTextViewText(R.id.alarm_title, title)
        expanded.setTextViewText(R.id.alarm_body, body)
        compact.setOnClickPendingIntent(R.id.alarm_btn_stop, stop)
        expanded.setOnClickPendingIntent(R.id.alarm_btn_stop, stop)
        if (state.canSnooze) {
            val snooze = servicePending(context, AlarmRingService.ACTION_SNOOZE, 42, payload, "")
            expanded.setViewVisibility(R.id.alarm_btn_snooze, View.VISIBLE)
            expanded.setTextViewText(R.id.alarm_btn_snooze, "${payload.againMinutes}分钟后再响")
            expanded.setOnClickPendingIntent(R.id.alarm_btn_snooze, snooze)
        } else {
            expanded.setViewVisibility(R.id.alarm_btn_snooze, View.GONE)
        }
        val builder = NotificationCompat.Builder(context, RING_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_mark)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(compact)
            .setCustomBigContentView(expanded)
            .setColor(ContextCompat.getColor(context, R.color.alarm_stop_fill))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setFullScreenIntent(open, true)
            .setContentIntent(open)
        return builder.build()
    }

    fun missed(context: Context, lines: List<String>) {
        ensureSilent(context)
        val text = AlarmRing.missedText(lines)
        val notice = NotificationCompat.Builder(context, RING_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_mark)
            .setContentTitle("留期 · 错过提醒")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setOngoing(false)
            .setContentIntent(launchPending(context))
            .build()
        context.getSystemService(NotificationManager::class.java)?.notify(MISSED_ID, notice)
    }

    fun fallback(context: Context, payload: RingPayload): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        val sound = alarmUri(payload.sound)
        ensureFallback(context, sound, payload.vibrate)
        val open = activityPending(context, payload, 44)
        val notice = NotificationCompat.Builder(context, fallbackChannel(sound, payload.vibrate))
            .setSmallIcon(R.drawable.ic_stat_mark)
            .setContentTitle("留期 · ${AlarmRing.title(payload.testOnly)}")
            .setContentText(AlarmRing.summary(payload.lines, payload.testOnly))
            .setStyle(NotificationCompat.BigTextStyle().bigText(payload.lines.joinToString("\n")))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOngoing(false)
            .setFullScreenIntent(open, true)
            .setContentIntent(open)
            .setColor(ContextCompat.getColor(context, R.color.alarm_stop_fill))
            .setSound(sound)
            .setVibrate(if (payload.vibrate) AlarmRing.VIBRATE_PULSE else longArrayOf(0))
            .build()
        manager.notify(FALLBACK_ID, notice)
        return true
    }

    fun cancelShown(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(RING_ID)
        manager.cancel(FALLBACK_ID)
    }

    private fun ensureSilent(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(RING_CHANNEL, "到期闹钟", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "锁屏全屏闹钟。声音和震动由闹钟自己循环播放。"
        channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        channel.setSound(null, null)
        channel.enableVibration(false)
        manager.createNotificationChannel(channel)
    }

    private fun ensureFallback(context: Context, sound: Uri, vibrate: Boolean) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            fallbackChannel(sound, vibrate),
            "到期提醒",
            NotificationManager.IMPORTANCE_HIGH,
        )
        channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        channel.enableVibration(vibrate)
        if (vibrate) channel.vibrationPattern = AlarmRing.VIBRATE_PULSE
        channel.setSound(
            sound,
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        manager.createNotificationChannel(channel)
    }

    private fun fallbackChannel(sound: Uri, vibrate: Boolean): String {
        val key = "$vibrate|$sound"
        var hash = 17
        key.forEach { hash = 31 * hash + it.code }
        return "due-ring-fallback-${hash.toUInt().toString(16)}"
    }

    private fun alarmUri(stored: String): Uri {
        val custom = stored.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        return custom
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: Settings.System.DEFAULT_ALARM_ALERT_URI
            ?: Uri.EMPTY
    }

    private fun activityPending(context: Context, payload: RingPayload, requestCode: Int): PendingIntent {
        val open = Intent(context, AlarmActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        copy(open, payload)
        return PendingIntent.getActivity(
            context,
            requestCode,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun servicePending(
        context: Context,
        action: String,
        requestCode: Int,
        payload: RingPayload,
        reason: String,
    ): PendingIntent {
        val intent = Intent(context, AlarmRingService::class.java).setAction(action)
        if (reason.isNotBlank()) intent.putExtra("reason", reason)
        copy(intent, payload)
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun launchPending(context: Context): PendingIntent? {
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        return PendingIntent.getActivity(
            context,
            43,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun copy(intent: Intent, payload: RingPayload) {
        intent.putStringArrayListExtra("lines", ArrayList(payload.lines))
            .putExtra("sound", payload.sound)
            .putExtra("vibrate", payload.vibrate)
            .putExtra("wave", payload.wave)
            .putExtra("againMinutes", payload.againMinutes)
            .putExtra("againTimes", payload.againTimes)
            .putExtra("testOnly", payload.testOnly)
            .putExtra("requestId", payload.requestId)
    }
}
