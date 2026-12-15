package io.github.wisdomkm.loafledger.adapters

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel

internal enum class RingStart { Started, FellBack, Failed }

internal fun notificationBlock(context: Context): String? {
    val manager = context.getSystemService(NotificationManager::class.java)
    return when {
        manager == null -> "manager"
        Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED -> "permission"
        !manager.areNotificationsEnabled() -> "disabled"
        else -> null
    }
}

internal fun startAlarmRing(
    context: Context,
    graph: AppGraph,
    requestId: String,
    lines: List<String>,
    sound: String,
    vibrate: Boolean,
    wave: Int,
    againMinutes: Int,
    againTimes: Int,
    testOnly: Boolean,
): RingStart {
    val payload = RingPayload(
        lines = lines,
        sound = sound,
        vibrate = vibrate,
        wave = wave,
        againMinutes = againMinutes.coerceAtLeast(1),
        againTimes = againTimes.coerceIn(1, 3),
        testOnly = testOnly,
        requestId = requestId,
    )
    val intent = Intent(context, AlarmRingService::class.java).setAction(AlarmRingService.ACTION_RING)
    intent.putStringArrayListExtra("lines", ArrayList(lines))
        .putExtra("sound", payload.sound)
        .putExtra("vibrate", payload.vibrate)
        .putExtra("wave", payload.wave)
        .putExtra("againMinutes", payload.againMinutes)
        .putExtra("againTimes", payload.againTimes)
        .putExtra("testOnly", payload.testOnly)
        .putExtra("requestId", payload.requestId)
    val started = runCatching { ContextCompat.startForegroundService(context, intent) }
    if (started.isSuccess) return RingStart.Started
    val error = started.exceptionOrNull()
    if (error != null && error !is IllegalStateException && error !is SecurityException) throw error
    graph.logger.log(
        LogEvent(
            level = LogLevel.ERROR,
            event = "alarm_service_fallback",
            requestId = requestId,
            module = "reminder",
            fields = mapOf("reason" to (error?.javaClass?.simpleName ?: "start")),
        ),
    )
    val posted = runCatching { AlarmNotice.fallback(context, payload) }.getOrDefault(false)
    return if (posted) RingStart.FellBack else RingStart.Failed
}
