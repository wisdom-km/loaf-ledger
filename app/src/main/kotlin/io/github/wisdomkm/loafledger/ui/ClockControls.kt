package io.github.wisdomkm.loafledger.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ClockPanel(hour: Int, minute: Int, onHour: (Int) -> Unit, onMinute: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TimeWheel(max = 23, value = hour, onChange = onHour)
        Text(":", style = MaterialTheme.typography.headlineMedium)
        TimeWheel(max = 59, value = minute, onChange = onMinute)
    }
}

internal fun ringtoneIntent(existing: Uri?): Intent {
    return Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
    }
}

internal fun soundTitle(context: Context, sound: String): String {
    if (sound.isBlank()) return "默认铃声"
    val uri = runCatching { Uri.parse(sound) }.getOrNull() ?: return "默认铃声"
    return runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull() ?: "默认铃声"
}

private fun tick(context: Context) {
    val vibrator = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    } ?: return
    if (!vibrator.hasVibrator()) return
    if (Build.VERSION.SDK_INT >= 29) {
        vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
    } else if (Build.VERSION.SDK_INT >= 26) {
        vibrator.vibrate(VibrationEffect.createOneShot(12, 80))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(12)
    }
}

@Composable
private fun TimeWheel(max: Int, value: Int, onChange: (Int) -> Unit) {
    val context = LocalContext.current
    val span = max + 1
    val current = rememberUpdatedState(value)
    val change = rememberUpdatedState(onChange)
    val stepPx = with(LocalDensity.current) { 28.dp.toPx() }
    val ink = MaterialTheme.colorScheme.onBackground
    val line = MaterialTheme.colorScheme.primary
    fun wrap(raw: Int): Int = (raw % span + span) % span
    fun pick(next: Int) {
        val wrapped = wrap(next)
        if (wrapped == current.value) return
        tick(context)
        change.value(wrapped)
    }
    Column(
        Modifier.width(120.dp).pointerInput(max) {
            var accum = 0f
            var shown = current.value
            detectVerticalDragGestures(
                onDragStart = { shown = current.value },
            ) { _, drag ->
                accum += drag
                while (accum <= -stepPx) {
                    accum += stepPx
                    shown = wrap(shown + 1)
                    pick(shown)
                }
                while (accum >= stepPx) {
                    accum -= stepPx
                    shown = wrap(shown - 1)
                    pick(shown)
                }
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "%02d".format(wrap(value - 1)),
            color = ink.copy(alpha = 0.45f),
            fontSize = 16.sp,
            modifier = Modifier.clickable { pick(value - 1) }.padding(vertical = 2.dp),
        )
        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(line.copy(alpha = 0.45f)))
        Text(
            "%02d".format(value),
            color = ink,
            fontSize = 32.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 2.dp),
        )
        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(line.copy(alpha = 0.45f)))
        Text(
            "%02d".format(wrap(value + 1)),
            color = ink.copy(alpha = 0.45f),
            fontSize = 16.sp,
            modifier = Modifier.clickable { pick(value + 1) }.padding(vertical = 2.dp),
        )
    }
}

@Composable
fun AlarmFeel(
    sound: String,
    onSound: (String) -> Unit,
    vibrate: Boolean,
    onVibrate: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val pickSound = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.let { data ->
            if (Build.VERSION.SDK_INT >= 33) {
                data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
        }
        onSound(uri?.toString().orEmpty())
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
    val soundLabel = remember(sound) { soundTitle(context, sound) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable {
                val existing = sound.takeIf { it.isNotBlank() }?.let(Uri::parse)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                pickSound.launch(ringtoneIntent(existing))
            }.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("铃声", style = MaterialTheme.typography.titleLarge)
            Text(soundLabel, color = MaterialTheme.colorScheme.primary)
        }
        HorizontalDivider()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("振动", style = MaterialTheme.typography.titleLarge)
            Switch(checked = vibrate, onCheckedChange = onVibrate)
        }
    }
}
