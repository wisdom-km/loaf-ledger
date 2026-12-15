package io.github.wisdomkm.loafledger.adapters

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import io.github.wisdomkm.loafledger.LoafApp
import io.github.wisdomkm.loafledger.core.domain.AlarmRing
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

/** Foreground alarm: looping sound, repeating vibration, lock-screen activity. */
class AlarmRingService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val stopToken = Any()
    private var wake: PowerManager.WakeLock? = null
    private var held: RingPayload? = null
    private var round = 0
    private var liveStart = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopRing(intent, startId)
            ACTION_SNOOZE -> snooze(intent, startId)
            else -> begin(intent, startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(stopToken)
        AlarmPlayer.stop()
        releaseWake()
        AlarmRingBus.publish(null)
        super.onDestroy()
    }

    private fun begin(intent: Intent?, startId: Int) {
        liveStart = startId
        val incoming = readRing(intent)
        val current = held
        if (incoming.testOnly && current != null) {
            startInFront(AlarmNotice.ringing(this, current))
            return
        }
        startInFront(AlarmNotice.ringing(this, incoming))
        if (incoming.lines.isEmpty() && !incoming.testOnly) {
            finish(startId)
            return
        }
        held = incoming
        round += 1
        val token = round
        AlarmPlayer.start(this, incoming.sound, incoming.vibrate)
        AlarmRingBus.publish(incoming.state(System.currentTimeMillis()))
        handler.removeCallbacksAndMessages(stopToken)
        handler.postDelayed({ if (token == round) timeout() }, stopToken, AlarmRing.AUTO_STOP_MS)
        holdWake()
        log(
            incoming.requestId,
            LogLevel.INFO,
            "alarm_ring_started",
            mapOf(
                "count" to incoming.lines.size.toString(),
                "wave" to incoming.wave.toString(),
                "test" to incoming.testOnly.toString(),
                "vibrate" to incoming.vibrate.toString(),
            ),
        )
    }

    private fun timeout() {
        val payload = held ?: return
        if (!payload.testOnly && AlarmRing.canSnooze(payload.wave, payload.againTimes, false)) {
            val posted = runCatching {
                graph().alarms.snoozeOne(
                    payload.againMinutes,
                    payload.wave + 1,
                    payload.lines,
                    payload.sound,
                    payload.vibrate,
                )
            }
            if (posted.isSuccess) {
                log(
                    payload.requestId,
                    LogLevel.INFO,
                    "alarm_snoozed",
                    mapOf("wave" to (payload.wave + 1).toString(), "minutes" to payload.againMinutes.toString()),
                )
            } else {
                val error = posted.exceptionOrNull()?.javaClass?.simpleName ?: "Error"
                log(payload.requestId, LogLevel.ERROR, "reminder_failed", mapOf("error" to error))
            }
        }
        if (!payload.testOnly) AlarmNotice.missed(this, payload.lines)
        log(payload.requestId, LogLevel.INFO, "alarm_stopped", mapOf("reason" to "timeout"))
        finish(liveStart)
    }

    private fun stopRing(intent: Intent?, startId: Int) {
        val payload = held ?: readRing(intent)
        val reason = intent?.getStringExtra("reason")?.takeIf { it.isNotBlank() } ?: "known"
        if (payload.testOnly) {
            runCatching { graph().alarms.cancelTest() }
        } else {
            runCatching { graph().alarms.cancelSnoozes() }
        }
        log(payload.requestId, LogLevel.INFO, "alarm_stopped", mapOf("reason" to reason))
        finish(startId)
    }

    private fun snooze(intent: Intent?, startId: Int) {
        val payload = held ?: readRing(intent)
        val next = payload.wave + 1
        if (!payload.testOnly && AlarmRing.canSnooze(payload.wave, payload.againTimes, false)) {
            val posted = runCatching {
                graph().alarms.snoozeOne(
                    payload.againMinutes,
                    next,
                    payload.lines,
                    payload.sound,
                    payload.vibrate,
                )
            }
            if (posted.isSuccess) {
                log(
                    payload.requestId,
                    LogLevel.INFO,
                    "alarm_snoozed",
                    mapOf("wave" to next.toString(), "minutes" to payload.againMinutes.toString()),
                )
            } else {
                val error = posted.exceptionOrNull()?.javaClass?.simpleName ?: "Error"
                log(payload.requestId, LogLevel.ERROR, "reminder_failed", mapOf("error" to error))
            }
        }
        finish(startId)
    }

    private fun finish(startId: Int) {
        round += 1
        handler.removeCallbacksAndMessages(stopToken)
        AlarmPlayer.stop()
        held = null
        AlarmRingBus.publish(null)
        releaseWake()
        AlarmNotice.cancelShown(this)
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf(startId)
    }

    private fun startInFront(notice: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(AlarmNotice.RING_ID, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(AlarmNotice.RING_ID, notice)
        }
    }

    private fun holdWake() {
        releaseWake()
        val power = getSystemService(PowerManager::class.java) ?: return
        val lock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "loaf:alarm")
        lock.setReferenceCounted(false)
        runCatching { lock.acquire(AlarmRing.AUTO_STOP_MS + 10_000L) }
        wake = lock
    }

    private fun releaseWake() {
        val lock = wake
        wake = null
        if (lock != null) runCatching { if (lock.isHeld) lock.release() }
    }

    private fun graph() = (application as LoafApp).graph

    private fun log(requestId: String, level: LogLevel, event: String, fields: Map<String, String>) {
        val id = requestId.ifBlank { UUID.randomUUID().toString() }
        runCatching {
            graph().logger.log(LogEvent(level = level, event = event, requestId = id, module = "reminder", fields = fields))
        }
    }

    companion object {
        const val ACTION_RING = "io.github.wisdomkm.loafledger.action.RING"
        const val ACTION_STOP = "io.github.wisdomkm.loafledger.action.STOP"
        const val ACTION_SNOOZE = "io.github.wisdomkm.loafledger.action.SNOOZE"
        val activeRing: StateFlow<RingingState?> get() = AlarmRingBus.activeRing
    }
}
