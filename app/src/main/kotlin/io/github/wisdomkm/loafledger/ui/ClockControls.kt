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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ClockPanel(hour: Int, minute: Int, onHour: (Int) -> Unit, onMinute: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TimeWheel(max = 23, value = hour, onChange = onHour)
        Text(
            ":",
            color = LoafInk.Ink,
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
        TimeWheel(max = 59, value = minute, onChange = onMinute)
    }
}

@Composable
fun QuickHours(hour: Int, minute: Int, onPick: (Int, Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(9 to 0, 18 to 0, 21 to 0).forEach { (pickedHour, pickedMinute) ->
            val selected = hour == pickedHour && minute == pickedMinute
            Text(
                "%02d:%02d".format(pickedHour, pickedMinute),
                color = if (selected) LoafInk.ApricotInk else LoafInk.Ink,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier
                    .heightIn(min = 32.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) LoafInk.Apricot else LoafInk.StepperFill)
                    .clickable { onPick(pickedHour, pickedMinute) }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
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
    val ink = LoafInk.Ink
    val line = LoafInk.CrustPrimary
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
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.clickable { pick(value - 1) }.padding(vertical = 2.dp),
        )
        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(line.copy(alpha = 0.45f)))
        Text(
            "%02d".format(value),
            color = ink,
            fontSize = 32.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.padding(vertical = 2.dp),
        )
        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(line.copy(alpha = 0.45f)))
        Text(
            "%02d".format(wrap(value + 1)),
            color = ink.copy(alpha = 0.45f),
            fontSize = 16.sp,
            style = TextStyle(fontFeatureSettings = "tnum"),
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
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                val existing = sound.takeIf { it.isNotBlank() }?.let(Uri::parse)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                pickSound.launch(ringtoneIntent(existing))
            }.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("铃声", color = LoafInk.Ink, fontSize = 15.sp)
            Text(
                soundLabel,
                modifier = Modifier.weight(1f).padding(start = 12.dp),
                color = LoafInk.CrustPrimary,
                fontSize = 13.sp,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = LoafInk.Hairline)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("振动", modifier = Modifier.weight(1f), color = LoafInk.Ink, fontSize = 15.sp)
            Switch(checked = vibrate, onCheckedChange = onVibrate)
        }
    }
}
