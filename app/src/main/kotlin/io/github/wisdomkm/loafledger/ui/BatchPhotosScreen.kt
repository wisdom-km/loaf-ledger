package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.StoredBatch

@Composable
fun BatchPhotosScreen(
    batch: StoredBatch,
    onZoom: (String) -> Unit,
    onRemind: (StoredBatch) -> Unit,
    onReplace: (String, String) -> Unit,
    onDenied: () -> Unit,
    onUnreadable: () -> Unit,
    showBack: Boolean = true,
    onBack: () -> Unit = {},
) {
    val front = rememberPhotoPick({ onReplace("front", it) }, onDenied, onUnreadable)
    val date = rememberPhotoPick({ onReplace("date", it) }, onDenied, onUnreadable)
    val code = rememberPhotoPick({ onReplace("barcode", it) }, onDenied, onUnreadable)
    val dateZoom = if (batch.namePhotoPath.isBlank()) "照片" else "日期"
    Column(Modifier.fillMaxSize().background(LoafInk.Paper)) {
        LedgerTopBar(title = "包装照片", onBack = if (showBack) onBack else null)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "${batch.productName} · 到期 ${batch.expiry}",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            Text(
                batch.reminderAt?.let { reminderCaption(it) } ?: "提醒",
                color = LoafInk.CrustPrimary,
                fontSize = 13.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier.clickable { onRemind(batch) },
            )
            if (batch.barcode.isNotBlank()) {
                Text(
                    "条码已记下。下次再拍这个码，会沿用品名和正面。",
                    color = LoafInk.InkMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
            PhotoBlock(accent = false) {
                ShotBody("条码", batch.barcode, if (batch.barcode.isBlank()) LoafInk.InkMuted else LoafInk.Ready, batch.barcodePhotoPath, "条码", code, onZoom)
            }
            PhotoBlock(accent = false) {
                ShotBody("正面", "", LoafInk.InkMuted, batch.namePhotoPath, "商品名", front, onZoom)
            }
            PhotoBlock(accent = true) {
                ShotBody("日期", "核对打码", LoafInk.PullToday, batch.photoPath, dateZoom, date, onZoom)
            }
            Text(
                "照片只存在这台手机里，\n不会上传。",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PhotoBlock(accent: Boolean, content: @Composable ColumnScope.() -> Unit) {
    if (accent) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LoafInk.Card)
                .border(1.5.dp, LoafInk.PullToday, RoundedCornerShape(16.dp)),
            content = content,
        )
    } else {
        GroupedSectionCard(content = content)
    }
}

@Composable
private fun ShotBody(
    title: String,
    hint: String,
    hintColor: Color,
    path: String,
    zoomLabel: String,
    pick: PhotoPick,
    onZoom: (String) -> Unit,
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f), color = LoafInk.Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (hint.isNotBlank()) {
                Text(
                    hint,
                    color = hintColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PhotoThumb(
                path,
                title,
                Modifier.size(88.dp).clip(RoundedCornerShape(12.dp)).clickable { onZoom(zoomLabel) },
                maxPx = 720,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShotAction("放大", LoafInk.Apricot) { onZoom(zoomLabel) }
                ShotAction("重拍", LoafInk.StepperFill, pick.camera)
                ShotAction("从相册换", LoafInk.StepperFill, pick.album)
            }
        }
    }
}

@Composable
private fun ShotAction(text: String, wash: Color, onClick: () -> Unit) {
    Text(
        text,
        color = LoafInk.Ink,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(wash)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
