package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun DefaultClockSheet(
    hour: Int,
    minute: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit,
) {
    var draftHour by remember(hour) { mutableIntStateOf(hour) }
    var draftMinute by remember(minute) { mutableIntStateOf(minute) }
    val clock = "%02d:%02d".format(draftHour, draftMinute)
    LedgerSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "默认新货提醒时间",
                    modifier = Modifier.weight(1f),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LoafInk.Ink,
                )
                Text("×", fontSize = 22.sp, color = LoafInk.Ink, modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp))
            }
            Text(
                "仅影响之后新入库的货，已记下的不动",
                modifier = Modifier.fillMaxWidth(),
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
            )
            QuickHours(draftHour, draftMinute) { pickedHour, pickedMinute ->
                draftHour = pickedHour
                draftMinute = pickedMinute
            }
            ClockPanel(hour = draftHour, minute = draftMinute, onHour = { draftHour = it }, onMinute = { draftMinute = it })
            Text(
                "新入库商品将在到期前一天 $clock 响铃提醒",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            PrimaryButton("保存时间", onClick = { onSave(draftHour, draftMinute) })
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("暂不修改", color = LoafInk.InkMuted)
            }
        }
    }
}
