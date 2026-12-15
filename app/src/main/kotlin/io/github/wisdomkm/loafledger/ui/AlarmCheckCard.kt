package io.github.wisdomkm.loafledger.ui

import android.content.Intent
import android.media.AudioManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var refresh by remember { mutableIntStateOf(0) }
    DisposableEffect(life) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                checks = readChecks(context)
                refresh++
            }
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
    val muted = remember(refresh, now) { alarmVolumeZero(context) }
    val showFull = Build.VERSION.SDK_INT >= 34
    val missing = listOf(checks.notifications, checks.exact, checks.battery)
        .count { !it } + if (showFull && !checks.fullScreen) 1 else 0
    val allAllowed = missing == 0
    var guideOpen by remember { mutableStateOf(!allAllowed) }
    SettingsSection(title = "闹钟与提醒") {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            if (muted) {
                Text(
                    "手机闹钟音量为 0，请按侧边音量键调大",
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            } else {
                val tone = if (allAllowed) SettingsReady else MaterialTheme.colorScheme.error
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(tone, CircleShape))
                    Text(
                        if (allAllowed) "闹钟权限已就绪" else "还有 $missing 项权限待开启",
                        modifier = Modifier.padding(start = 8.dp),
                        color = tone,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        val app = context.applicationContext as? LoafApp ?: return@Button
                        app.graph.alarms.armTest(AlarmRing.TEST_DELAY_SECONDS)
                        val started = System.currentTimeMillis()
                        now = started
                        until = started + AlarmRing.TEST_DELAY_SECONDS * 1000L
                    },
                    modifier = Modifier.weight(1.4f).height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Text("测试闹钟（5 秒后响）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        stopRingNow(context)
                        until = 0L
                    },
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text("停止响铃", fontSize = 14.sp, maxLines = 1)
                }
            }
        }
        if (left >= 0) {
            Text(
                if (left > 0) {
                    "$left 秒后响铃，现在按电源键锁屏即可测试亮屏、响铃与震动"
                } else {
                    "已到点。若没有响，看下面的权限。"
                },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SettingsDivider()
        PermissionLine("通知开关", checks.notifications, alwaysChevron = true) { openNotificationSettings(context) }
        SettingsDivider()
        PermissionLine("准时闹钟", checks.exact) { openExactAlarmSettings(context) }
        SettingsDivider()
        if (showFull) {
            PermissionLine("锁屏全屏弹窗", checks.fullScreen) { openFullScreenSettings(context) }
            SettingsDivider()
        }
        PermissionLine("后台电池无限制", checks.battery) { openBatterySettings(context) }
        SettingsDivider()
        BrandGuide(guideOpen) { guideOpen = !guideOpen }
    }
}

@Composable
private fun PermissionLine(
    label: String,
    allowed: Boolean,
    alwaysChevron: Boolean = false,
    onOpen: () -> Unit,
) {
    val tone = if (allowed) SettingsReady else MaterialTheme.colorScheme.error
    val trailing = when {
        allowed && alwaysChevron -> "已开启 ›"
        allowed -> "已开启"
        else -> "去开启 ›"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(trailing, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = tone)
    }
}

@Composable
private fun BrandGuide(open: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    val brand = AlarmGuide.detectBrand(Build.MANUFACTURER, Build.BRAND)
    val heading = when (brand) {
        PhoneBrand.XIAOMI -> "小米 / 澎湃 OS 必开项"
        PhoneBrand.OPPO -> "OPPO / ColorOS 必开项"
        PhoneBrand.OTHER -> "后台保活步骤"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            heading,
            modifier = Modifier.weight(1f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            if (open) "收起 ▴" else "展开 ▾",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (!open) return
    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AlarmGuide.steps(brand).forEachIndexed { index, step ->
            Text(
                "${index + 1}. $step",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (brand) {
                    PhoneBrand.XIAOMI -> {
                        SoftButton("打开小米权限设置") { openXiaomiPermissions(context) }
                        SoftButton("打开自启动管理") { openXiaomiAutostart(context) }
                    }
                    PhoneBrand.OPPO -> SoftButton("打开 OPPO 后台/自启动") { openOppoBackground(context) }
                    PhoneBrand.OTHER -> Unit
                }
                OutlinedButton(
                    onClick = { openAppDetails(context) },
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Text("应用详情", fontSize = 13.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SoftButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            contentColor = MaterialTheme.colorScheme.primary,
        ),
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
