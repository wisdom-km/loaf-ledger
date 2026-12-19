package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

data class SnapRow(
    val file: File,
    val caption: String,
    val onShelf: Int,
    val total: Int,
    val readable: Boolean,
)

private const val SAFETY =
    "换上之前会自动把现在这份账本另存为安全副本，不删已有照片，火山引擎密钥保持不变。"

@Composable
fun SnapshotRestoreSheet(
    rows: List<SnapRow>,
    onDismiss: () -> Unit,
    onRestore: (File) -> Unit,
) {
    val first = rows.indexOfFirst { it.readable }.coerceAtLeast(0)
    var picked by remember(rows) { mutableIntStateOf(first) }
    val chosen = rows.getOrNull(picked)
    LedgerSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetTitle("从本机快照回退", onDismiss)
            Text("自动保留最近 5 天，选一份先看数量再换上", color = LoafInk.InkMuted, fontSize = 13.sp)
            Column(
                Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rows.forEachIndexed { index, row ->
                    SnapLine(row, selected = row.readable && index == picked, newest = index == 0) {
                        if (row.readable) picked = index
                    }
                }
            }
            SafetyNote()
            PrimaryButton(
                "换上这份快照",
                onClick = { chosen?.let { onRestore(it.file) } },
                enabled = chosen?.readable == true,
            )
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("暂不恢复", color = LoafInk.InkMuted)
            }
        }
    }
}

@Composable
fun ZipRestoreSheet(
    onShelf: Int,
    total: Int,
    onDismiss: () -> Unit,
    onRestore: () -> Unit,
) {
    LedgerSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetTitle("换上这份账本", onDismiss)
            Text(
                "在架 $onShelf 批 · 共 $total 批",
                color = LoafInk.Ink,
                fontSize = 15.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            SafetyNote()
            PrimaryButton("换上这份账本", onClick = onRestore)
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("暂不恢复", color = LoafInk.InkMuted)
            }
        }
    }
}

@Composable
private fun SheetTitle(title: String, onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = LoafInk.Ink)
        Text("×", fontSize = 22.sp, color = LoafInk.Ink, modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp))
    }
}

@Composable
private fun SnapLine(row: SnapRow, selected: Boolean, newest: Boolean, onClick: () -> Unit) {
    val title = row.caption.removePrefix("自动快照 ").removePrefix("恢复前备份 ")
    val count = if (row.readable) "在架 ${row.onShelf} 批 · 共 ${row.total} 批" else "这份快照读不出来"
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) LoafInk.Apricot else LoafInk.Paper)
            .clickable(enabled = row.readable, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, color = LoafInk.Ink, fontWeight = FontWeight.SemiBold, style = TextStyle(fontFeatureSettings = "tnum"))
                if (newest) {
                    Text("最近", color = LoafInk.ApricotInk, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
            Text(count, color = LoafInk.InkMuted, fontSize = 13.sp, style = TextStyle(fontFeatureSettings = "tnum"))
        }
        if (selected) Text("✓", color = LoafInk.CrustPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SafetyNote() {
    Text(
        SAFETY,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LoafInk.Paper)
            .padding(12.dp),
        color = LoafInk.InkMuted,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        textAlign = TextAlign.Start,
    )
}
