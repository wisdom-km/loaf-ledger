package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.StoredBatch

@Composable
fun ReviseScreen(
    batch: StoredBatch,
    adding: Boolean,
    dateText: String,
    quantity: String,
    note: String,
    busy: Boolean,
    onDate: (String) -> Unit,
    onQuantity: (String) -> Unit,
    onSave: () -> Unit,
    onReplace: (String, String) -> Unit,
    onDenied: () -> Unit,
    onUnreadable: () -> Unit,
    showBack: Boolean = true,
    onBack: () -> Unit = {},
) {
    val front = rememberPhotoPick({ onReplace("front", it) }, onDenied, onUnreadable)
    val date = rememberPhotoPick({ onReplace("date", it) }, onDenied, onUnreadable)
    val code = rememberPhotoPick({ onReplace("barcode", it) }, onDenied, onUnreadable)
    val count = quantity.toIntOrNull()?.coerceAtLeast(1) ?: 1
    Column(Modifier.fillMaxSize().background(LoafInk.Paper).imePadding()) {
        LedgerTopBar(
            title = if (adding) "再记一批" else "修改批次",
            onBack = if (showBack) onBack else null,
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                if (adding) "还是这一种货。可以换正面，日期和个数在下面填。" else "可以换照片，也可以改到期日和个数。条码仍留着。",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            Text(batch.productName, color = LoafInk.Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "原来的到期日 ${batch.expiry}",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            if (batch.barcode.isNotBlank()) {
                Text(batch.barcode, color = LoafInk.InkMuted, fontSize = 13.sp, style = TextStyle(fontFeatureSettings = "tnum"))
            }
            GroupedSectionCard(title = "批次") {
                DateField(dateText, onDate)
                Hairline()
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("数量", modifier = Modifier.weight(1f), color = LoafInk.Ink, fontSize = 15.sp)
                    QuantityStepper(
                        quantity = count,
                        onMinus = { onQuantity((count - 1).coerceAtLeast(1).toString()) },
                        onAdd = { onQuantity((count + 1).toString()) },
                        form = true,
                        onType = { onQuantity(it.toString()) },
                    )
                }
                if (!adding) {
                    Hairline()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("提醒", modifier = Modifier.weight(1f), color = LoafInk.Ink, fontSize = 15.sp)
                        Text(
                            batch.reminderAt?.let { reminderCaption(it) } ?: "还没有闹铃",
                            color = LoafInk.InkMuted,
                            fontSize = 13.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
                if (note.isNotBlank()) {
                    Hairline()
                    Text(note, color = LoafInk.CrustPrimary, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
                }
            }
            GroupedSectionCard(title = "包装照片") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MiniShot("条码", batch.barcodePhotoPath, code)
                    MiniShot("正面", batch.namePhotoPath.ifBlank { batch.photoPath }, front)
                    MiniShot("日期", batch.photoPath, date, accent = true)
                }
            }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            PrimaryButton(if (adding) "保存这一批" else "保存修改", onClick = onSave, enabled = !busy)
        }
    }
}

@Composable
private fun DateField(value: String, onValue: (String) -> Unit) {
    val style = TextStyle(color = LoafInk.Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium).tabular()
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("到期日", color = LoafInk.InkMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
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
                    if (value.isEmpty()) Text("20261223", color = LoafInk.InkMuted, style = style)
                    inner()
                }
            },
        )
        Text("可以写 20261223", color = LoafInk.InkMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun RowScope.MiniShot(label: String, path: String, pick: PhotoPick, accent: Boolean = false) {
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        PhotoThumb(
            path,
            label,
            Modifier
                .size(72.dp)
                .border(if (accent) 1.5.dp else 1.dp, if (accent) LoafInk.PullToday else LoafInk.Hairline, shape)
                .clip(shape),
            maxPx = 720,
        )
        Text(
            label,
            color = if (accent) LoafInk.PullToday else LoafInk.InkMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            "重拍",
            color = LoafInk.CrustPrimary,
            fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = pick.camera).padding(vertical = 4.dp),
        )
        Text(
            "相册",
            color = LoafInk.CrustPrimary,
            fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = pick.album).padding(bottom = 4.dp),
        )
    }
}

@Composable
private fun Hairline() {
    HorizontalDivider(thickness = 0.5.dp, color = LoafInk.Hairline)
}
