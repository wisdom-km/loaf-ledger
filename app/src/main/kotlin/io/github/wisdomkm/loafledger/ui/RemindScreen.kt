package io.github.wisdomkm.loafledger.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.wisdomkm.loafledger.adapters.ShopClock
import io.github.wisdomkm.loafledger.core.domain.DateText
import io.github.wisdomkm.loafledger.core.domain.ReminderWhen
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@Composable
fun RemindScreen(
    batch: StoredBatch,
    message: String,
    loadClock: suspend () -> ShopClock,
    onSave: (String, Int, Int, String, Boolean) -> Unit,
    onClear: () -> Unit,
    showBack: Boolean = true,
    onBack: () -> Unit = {},
) {
    var hour by remember { mutableIntStateOf(21) }
    var minute by remember { mutableIntStateOf(0) }
    var dateText by remember { mutableStateOf("") }
    var sound by remember { mutableStateOf("") }
    var vibrate by remember { mutableStateOf(true) }
    var armed by remember(batch.id) { mutableStateOf(true) }
    val context = LocalContext.current
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (armed) onSave(dateText, hour, minute, sound, vibrate) else onClear()
    }
    LaunchedEffect(batch.id) {
        val clock = loadClock()
        val zone = ZoneId.systemDefault()
        val existing = batch.reminderAt?.atZone(zone)
        if (existing != null) {
            hour = existing.hour
            minute = existing.minute
            dateText = "%04d%02d%02d".format(existing.year, existing.monthValue, existing.dayOfMonth)
            sound = batch.reminderSound
            vibrate = batch.reminderVibrate
        } else {
            hour = clock.hour
            minute = clock.minute
            sound = clock.sound
            vibrate = clock.vibrate
            val planned = ReminderWhen.plan(batch.expiry, ZonedDateTime.now(), clock.hour, clock.minute)
            val day = planned?.atZone(zone)?.toLocalDate() ?: batch.expiry
            dateText = "%04d%02d%02d".format(day.year, day.monthValue, day.dayOfMonth)
        }
    }
    val life = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(life) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        life.lifecycle.addObserver(observer)
        onDispose { life.lifecycle.removeObserver(observer) }
    }
    val hint = if (tick >= 0) permitHint(context) else null
    fun save() {
        if (!armed) {
            onClear()
            return
        }
        val needsNotify = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsNotify) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS) else onSave(dateText, hour, minute, sound, vibrate)
    }
    Column(Modifier.fillMaxSize().background(LoafInk.Paper).imePadding()) {
        LedgerTopBar(title = "提醒设置", onBack = if (showBack) onBack else null)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(batch.productName, color = LoafInk.Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "到期 ${batch.expiry}  ·  ${batch.quantity} 个",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            if (message.isNotBlank()) Text(message, color = LoafInk.CrustPrimary, fontSize = 13.sp)
            if (hint != null) {
                Text(
                    hint.text,
                    color = LoafInk.PullToday,
                    fontSize = 13.sp,
                    maxLines = 1,
                    modifier = Modifier.fillMaxWidth().clickable { hint.open(context) },
                )
            }
            Text(
                if (batch.reminderAt != null) "改日期和钟点，然后保存。卖完或下架之后就不再响。" else "还没有闹铃。填好日期和钟点，就是给这一批加上一条。",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            GroupedSectionCard(title = "提醒时间") {
                SwitchRow("开启到期提醒", armed) { armed = it }
                Column(Modifier.fillMaxWidth().alpha(if (armed) 1f else 0.4f)) {
                    Hairline()
                    LeadChips(batch.expiry, dateText) { dateText = it }
                    Hairline()
                    RemindDate(dateText) { dateText = it }
                    Hairline()
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("提醒时刻", color = LoafInk.Ink, fontSize = 15.sp)
                        QuickHours(hour, minute) { pickedHour, pickedMinute ->
                            hour = pickedHour
                            minute = pickedMinute
                        }
                        ClockPanel(hour = hour, minute = minute, onHour = { hour = it }, onMinute = { minute = it })
                        val shownDate = DateText.parse(dateText)?.toString() ?: dateText
                        Text(
                            "这一批将在 $shownDate %02d:%02d 提醒".format(hour, minute),
                            color = LoafInk.InkMuted,
                            fontSize = 13.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
            GroupedSectionCard(title = "响铃方式") {
                AlarmFeel(sound = sound, onSound = { sound = it }, vibrate = vibrate, onVibrate = { vibrate = it })
            }
            if (batch.reminderAt != null) {
                Text(
                    "取消这个闹铃",
                    color = LoafInk.Overdue,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(onClick = onClear).padding(vertical = 8.dp),
                )
            }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            PrimaryButton("保存提醒", onClick = { save() })
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), color = LoafInk.Ink, fontSize = 15.sp)
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun RemindDate(value: String, onValue: (String) -> Unit) {
    val style = TextStyle(color = LoafInk.Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium).tabular()
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("提醒日", color = LoafInk.InkMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        BasicTextField(
            value = value,
            onValueChange = onValue,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            singleLine = true,
            textStyle = style,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            cursorBrush = SolidColor(LoafInk.CrustPrimary),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text("20261216", color = LoafInk.InkMuted, style = style)
                    inner()
                }
            },
        )
        Text("也可以写成 2026-12-16", color = LoafInk.InkMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun LeadChips(expiry: LocalDate, dateText: String, onPick: (String) -> Unit) {
    val parsed = DateText.parse(dateText)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(0 to "当天", 1 to "前 1 天", 2 to "前 2 天").forEach { (back, label) ->
            val day = expiry.minusDays(back.toLong())
            val on = parsed == day
            Text(
                label,
                color = if (on) LoafInk.ApricotInk else LoafInk.Ink,
                fontSize = 13.sp,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (on) LoafInk.Apricot else LoafInk.StepperFill)
                    .clickable { onPick("%04d%02d%02d".format(day.year, day.monthValue, day.dayOfMonth)) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun Hairline() {
    HorizontalDivider(thickness = 0.5.dp, color = LoafInk.Hairline)
}

private data class PermitHint(val text: String, val open: (Context) -> Unit)

private fun permitHint(context: Context): PermitHint? {
    return when {
        !notificationsAllowed(context) -> PermitHint("通知还没开，点此去检查", ::openNotificationSettings)
        !exactAlarmsAllowed(context) -> PermitHint("准时闹钟还没开，点此去检查", ::openExactAlarmSettings)
        !fullScreenIntentAllowed(context) -> PermitHint("锁屏全屏弹窗未授权，点此前往检查", ::openFullScreenSettings)
        else -> null
    }
}
