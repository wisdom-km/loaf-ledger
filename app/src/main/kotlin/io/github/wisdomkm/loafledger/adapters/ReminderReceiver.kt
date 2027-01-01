package io.github.wisdomkm.loafledger.adapters

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.wisdomkm.loafledger.LoafApp
import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.domain.ReminderPlan
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in REARM_ACTIONS) return
        val pending = goAsync()
        Thread {
            try {
                scheduleFromStore(context.applicationContext)
            } finally {
                pending.finish()
            }
        }.start()
    }

    private companion object {
        val REARM_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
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
        val testOnly = intent.getBooleanExtra("test", false)
        Thread {
            try {
                deliverReminder(appContext, wave, preset, sound, vibrate, testOnly)
            } finally {
                pending.finish()
            }
        }.start()
    }
}

private val deliveryGate = Any()

/** Posts the due alarm and arms the next one. Safe to call from the open app and from the alarm. */
fun deliverReminder(
    context: Context,
    wave: Int = 0,
    preset: String = "",
    soundExtra: String = "",
    vibrateExtra: Boolean = true,
    testOnly: Boolean = false,
) {
    synchronized(deliveryGate) {
        deliverLocked(context, wave, preset, soundExtra, vibrateExtra, testOnly)
    }
}

private fun deliverLocked(
    context: Context,
    wave: Int,
    preset: String,
    soundExtra: String,
    vibrateExtra: Boolean,
    testOnly: Boolean,
) {
    val appContext = context.applicationContext
    val graph = (appContext as LoafApp).graph
    val requestId = UUID.randomUUID().toString()
    try {
        if (testOnly) {
            if (!AlarmRingBus.claimTest()) return
            startAlarmRing(
                context = appContext,
                graph = graph,
                requestId = requestId,
                lines = listOf("测试闹钟：亮屏弹窗、持续响铃和震动都已生效"),
                sound = "",
                vibrate = true,
                wave = 0,
                againMinutes = 5,
                againTimes = 1,
                testOnly = true,
            )
            return
        }
        val clock = runBlocking { graph.settings.readClock() }.cleaned()
        if (wave > 0 && preset.isNotBlank()) {
            deliverPreset(
                appContext, graph, requestId, wave, preset, soundExtra, vibrateExtra,
                clock.againMinutes, clock.againTimes,
            )
            return
        }
        deliverDue(appContext, graph, requestId, clock.againMinutes, clock.againTimes)
    } catch (error: Exception) {
        note(graph, LogLevel.ERROR, "reminder_failed", requestId, mapOf("error" to error.javaClass.simpleName))
    }
}

private fun deliverPreset(
    context: Context,
    graph: AppGraph,
    requestId: String,
    wave: Int,
    preset: String,
    sound: String,
    vibrate: Boolean,
    againMinutes: Int,
    againTimes: Int,
) {
    val lines = preset.split('\n').filter { it.isNotBlank() }
    note(graph, LogLevel.INFO, "reminder_fired", requestId, mapOf("count" to lines.size.toString(), "wave" to wave.toString()))
    if (lines.isEmpty()) return
    val blocked = notificationBlock(context)
    if (blocked != null) {
        note(graph, LogLevel.ERROR, "reminder_blocked", requestId, mapOf("reason" to blocked))
        armFromStore(graph, keepSnoozes = true)
        return
    }
    startAlarmRing(context, graph, requestId, lines, sound, vibrate, wave, againMinutes, againTimes, false)
}

private fun deliverDue(
    context: Context,
    graph: AppGraph,
    requestId: String,
    againMinutes: Int,
    againTimes: Int,
) {
    val now = Instant.now()
    val window = graph.store.nextReminderWindow(now)
    val due = window.due
    val lines = due.map { ReminderPlan.line(it, LocalDate.now()) }
    note(graph, LogLevel.INFO, "reminder_fired", requestId, mapOf("count" to lines.size.toString(), "wave" to "0"))
    if (lines.isEmpty()) {
        armFromStore(graph, keepSnoozes = true)
        return
    }
    val blocked = notificationBlock(context)
    if (blocked != null) {
        graph.noteArrived()
        note(graph, LogLevel.ERROR, "reminder_blocked", requestId, mapOf("reason" to blocked))
        graph.alarms.armNext(window.nextAt?.toEpochMilli(), keepSnoozes = true)
        return
    }
    val sound = due.firstOrNull()?.reminderSound.orEmpty()
    val vibrate = due.any { it.reminderVibrate }
    val started = startAlarmRing(
        context, graph, requestId, lines, sound, vibrate, 0, againMinutes, againTimes, false,
    )
    if (started == RingStart.Failed) {
        graph.alarms.armNext(window.nextAt?.toEpochMilli(), keepSnoozes = true)
        return
    }
    graph.noteArrived()
    due.forEach { graph.shelf.markReminderSent(it.id) }
    armFromStore(graph, keepSnoozes = true)
}

private fun scheduleFromStore(context: Context) {
    armFromStore((context as LoafApp).graph, keepSnoozes = false)
}

private fun armFromStore(graph: AppGraph, keepSnoozes: Boolean) {
    val now = Instant.now()
    val window = graph.store.nextReminderWindow(now)
    val nextAt = window.nextAt
    val at = when {
        window.due.isNotEmpty() -> now.plusSeconds(2).toEpochMilli()
        nextAt != null -> nextAt.toEpochMilli()
        else -> null
    }
    graph.alarms.armNext(at, keepSnoozes)
}

private fun note(
    graph: AppGraph,
    level: LogLevel,
    event: String,
    requestId: String,
    fields: Map<String, String>,
) {
    graph.logger.log(LogEvent(level = level, event = event, requestId = requestId, module = "reminder", fields = fields))
}
