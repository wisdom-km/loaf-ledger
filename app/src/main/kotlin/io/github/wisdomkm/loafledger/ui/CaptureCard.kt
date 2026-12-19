package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CaptureCard(
    capture: CaptureStep,
    busy: Boolean,
    onCamera: () -> Unit,
    onAlbum: () -> Unit,
    onAlbumMany: () -> Unit,
    onReview: () -> Unit,
    onDismiss: () -> Unit,
) {
    val steps = listOf(
        CaptureKind.Barcode to "条码",
        CaptureKind.Front to "正面",
        CaptureKind.Date to "日期",
    )
    val order = listOf(CaptureKind.Barcode, CaptureKind.Front, CaptureKind.Date)
    val here = order.indexOf(capture.kind)
    LedgerSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("拍照入库", modifier = Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text("×", fontSize = 22.sp, modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                steps.forEachIndexed { index, (_, label) ->
                    val ready = capture.ready
                    val done = !ready && index < here
                    val current = index == here && !ready
                    val mark = when {
                        ready || done -> "✓ "
                        else -> ""
                    }
                    Text(
                        mark + label,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                when {
                                    ready || done -> LoafInk.ReadyWash
                                    current -> LoafInk.Apricot
                                    else -> LoafInk.StepperFill
                                },
                            )
                            .padding(vertical = 8.dp),
                        color = when {
                            ready || done -> LoafInk.Ready
                            current -> LoafInk.ApricotInk
                            else -> LoafInk.InkMuted
                        },
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Text(capture.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(
                if (busy) "正在识别这一张" else capture.detail,
                color = LoafInk.InkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!capture.ready) {
                PrimaryButton(if (busy) "请稍等" else "拍照", onClick = onCamera, enabled = !busy)
                OutlineCapsule("从相册选择", onClick = onAlbum, modifier = Modifier.fillMaxWidth())
                OutlineCapsule("从相册批量选择", onClick = onAlbumMany, modifier = Modifier.fillMaxWidth())
            }
            PrimaryButton(
                "开始核对",
                onClick = onReview,
                enabled = capture.ready && !busy,
            )
        }
    }
}
