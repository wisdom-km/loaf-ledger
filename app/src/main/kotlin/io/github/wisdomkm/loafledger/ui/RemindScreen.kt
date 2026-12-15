package io.github.wisdomkm.loafledger.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import io.github.wisdomkm.loafledger.adapters.ShopClock
import io.github.wisdomkm.loafledger.core.domain.ReminderWhen
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.ZoneId
import java.time.ZonedDateTime

@Composable
fun RemindScreen(
    batch: StoredBatch,
    message: String,
    loadClock: suspend () -> ShopClock,
    onSave: (String, Int, Int, String, Boolean) -> Unit,
    onClear: () -> Unit,
) {
    var hour by remember { mutableIntStateOf(21) }
    var minute by remember { mutableIntStateOf(0) }
    var dateText by remember { mutableStateOf("") }
    var sound by remember { mutableStateOf("") }
    var vibrate by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        onSave(dateText, hour, minute, sound, vibrate)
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
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(batch.productName, style = MaterialTheme.typography.headlineMedium)
        Text(
            "到期 ${batch.expiry}  ·  ${batch.quantity} 个",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (message.isNotBlank()) Text(message, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
        SettingsSection(title = "提醒日期与钟点") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (batch.reminderAt != null) {
                        "改日期和钟点，然后保存。卖完或下架之后就不再响。"
                    } else {
                        "还没有闹铃。填好日期和钟点，就是给这一批加上一条。"
                    },
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    dateText,
                    { dateText = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("提醒日") },
                    placeholder = { Text("20261216") },
                    supportingText = { Text("也可以写成 2026-12-16") },
                    singleLine = true,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                )
                ClockPanel(hour = hour, minute = minute, onHour = { hour = it }, onMinute = { minute = it })
            }
        }
        SettingsSection(title = "铃声与振动") {
            AlarmFeel(sound = sound, onSound = { sound = it }, vibrate = vibrate, onVibrate = { vibrate = it })
        }
        Button(
            onClick = {
                val needsNotify = Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                if (needsNotify) {
                    askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    onSave(dateText, hour, minute, sound, vibrate)
                }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text(if (batch.reminderAt != null) "保存这个提醒" else "记下这个提醒") }
        if (batch.reminderAt != null) {
            TextButton(
                onClick = onClear,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("取消这个闹铃") }
        }
    }
}
