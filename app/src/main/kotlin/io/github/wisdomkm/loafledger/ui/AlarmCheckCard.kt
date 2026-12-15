package io.github.wisdomkm.loafledger.ui

import android.content.Intent
import android.media.AudioManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.wisdomkm.loafledger.LoafApp
import io.github.wisdomkm.loafledger.adapters.AlarmNotice
import io.github.wisdomkm.loafledger.adapters.AlarmRingService
import io.github.wisdomkm.loafledger.core.domain.AlarmGuide
import io.github.wisdomkm.loafledger.core.domain.AlarmRing
import io.github.wisdomkm.loafledger.core.domain.PhoneBrand
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import kotlinx.coroutines.delay
import java.util.UUID

@Composable
fun AlarmCheckCard() {
    val context = LocalContext.current
    val life = LocalLifecycleOwner.current
    var checks by remember { mutableStateOf(readChecks(context)) }
    DisposableEffect(life) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) checks = readChecks(context)
        }
        life.lifecycle.addObserver(observer)
        onDispose { life.lifecycle.removeObserver(observer) }
    }
    var until by remember { mutableStateOf(0L) }
    var now by remember { mutableStateOf(0L) }
    LaunchedEffect(until) {
        if (until == 0L) return@LaunchedEffect
        while (System.currentTimeMillis() < until) {
            now = System.currentTimeMillis()
            delay(200)
        }
        now = until
    }
    val left = if (until == 0L) -1 else ((until - now).coerceAtLeast(0) + 999) / 1000
    val muted = remember(now, checks) { alarmVolumeZero(context) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (muted) {
            Text(
                "手机当前闹钟音量为 0，请按侧边音量键调大闹钟音量",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Text("闹钟", style = MaterialTheme.typography.titleLarge)
        Button(
            onClick = {
                val app = context.applicationContext as? LoafApp ?: return@Button
                app.graph.alarms.armTest(AlarmRing.TEST_DELAY_SECONDS)
                val started = System.currentTimeMillis()
                now = started
                until = started + AlarmRing.TEST_DELAY_SECONDS * 1000L
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("测试闹钟（5 秒后响）") }
        if (left >= 0) {
            Text(
                if (left > 0) {
                    "$left 秒后响铃，现在按电源键锁屏即可测试亮屏、响铃与震动"
                } else {
                    "已到点。若没有响，看下面的权限。"
                },
            )
        }
        TextButton(
            onClick = {
                stopRingNow(context)
                until = 0L
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("立刻停止响铃") }
        Text("闹钟权限自检", style = MaterialTheme.typography.titleLarge)
        CheckRow("通知开关", checks.notifications, "查看通知管理") { openNotificationSettings(context) }
        CheckRow("准时闹钟", checks.exact) { openExactAlarmSettings(context) }
        if (Build.VERSION.SDK_INT >= 34) {
            CheckRow("锁屏全屏弹窗", checks.fullScreen) { openFullScreenSettings(context) }
        }
        CheckRow("后台电池无限制", checks.battery) { openBatterySettings(context) }
        BrandCard()
    }
}

@Composable
private fun BrandCard() {
    val context = LocalContext.current
    val brand = AlarmGuide.detectBrand(Build.MANUFACTURER, Build.BRAND)
    val heading = when (brand) {
        PhoneBrand.XIAOMI -> "小米 / 澎湃 OS 必开项"
        PhoneBrand.OPPO -> "OPPO / ColorOS 必开项"
        PhoneBrand.OTHER -> "后台保活"
    }
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, tonalElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(heading, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            AlarmGuide.steps(brand).forEach { step -> Text(step) }
            when (brand) {
                PhoneBrand.XIAOMI -> {
                    Button(onClick = { openXiaomiPermissions(context) }, modifier = Modifier.fillMaxWidth()) {
                        Text("打开小米权限设置")
                    }
                    Button(onClick = { openXiaomiAutostart(context) }, modifier = Modifier.fillMaxWidth()) {
                        Text("打开自启动管理")
                    }
                }
                PhoneBrand.OPPO -> {
                    Button(onClick = { openOppoBackground(context) }, modifier = Modifier.fillMaxWidth()) {
                        Text("打开 OPPO 后台/自启动")
                    }
                }
                PhoneBrand.OTHER -> Unit
            }
            TextButton(onClick = { openAppDetails(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("打开应用详情")
            }
        }
    }
}

@Composable
private fun CheckRow(
    label: String,
    allowed: Boolean,
    allowedLabel: String? = null,
    onOpen: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        if (allowed) Text("已允许")
        if (!allowed || allowedLabel != null) {
            TextButton(onClick = onOpen) { Text(if (allowed) allowedLabel ?: "去开启" else "去开启") }
        }
    }
}

private fun stopRingNow(context: android.content.Context) {
    val app = context.applicationContext as? LoafApp
    app?.graph?.alarms?.cancelTest()
    app?.graph?.alarms?.cancelSnoozes()
    AlarmNotice.cancelShown(context)
    val ringing = AlarmRingService.activeRing.value ?: return
    val started = runCatching {
        context.startService(
            Intent(context, AlarmRingService::class.java)
                .setAction(AlarmRingService.ACTION_STOP)
                .putExtra("reason", "known")
                .putExtra("testOnly", ringing.testOnly)
                .putExtra("wave", ringing.wave)
                .putExtra("againMinutes", ringing.againMinutes)
                .putExtra("requestId", ringing.requestId),
        )
    }
    if (started.isSuccess) return
    val error = started.exceptionOrNull()?.javaClass?.simpleName ?: "Error"
    val graph = app?.graph ?: return
    val id = ringing.requestId.ifBlank { UUID.randomUUID().toString() }
    val logged = runCatching {
        graph.logger.log(
            LogEvent(
                level = LogLevel.ERROR,
                event = "alarm_stopped",
                requestId = id,
                module = "reminder",
                fields = mapOf("error" to error),
            ),
        )
    }
    if (logged.isFailure) return
}

private fun alarmVolumeZero(context: android.content.Context): Boolean {
    val manager = context.getSystemService(AudioManager::class.java) ?: return false
    return manager.getStreamVolume(AudioManager.STREAM_ALARM) == 0
}

private fun readChecks(context: android.content.Context): Checks {
    return Checks(
        notifications = notificationsAllowed(context),
        exact = exactAlarmsAllowed(context),
        fullScreen = fullScreenIntentAllowed(context),
        battery = batteryUnrestricted(context),
    )
}

private data class Checks(
    val notifications: Boolean,
    val exact: Boolean,
    val fullScreen: Boolean,
    val battery: Boolean,
)
