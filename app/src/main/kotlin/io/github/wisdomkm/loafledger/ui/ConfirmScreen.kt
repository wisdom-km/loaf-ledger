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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.NameText
import io.github.wisdomkm.loafledger.core.domain.OpenBatch
import io.github.wisdomkm.loafledger.core.domain.ShelfKinds

@Composable
fun ConfirmScreen(
    namePhotoPath: String,
    datePhotoPath: String,
    name: String,
    expiryText: String,
    quantity: String,
    note: String,
    barcode: String,
    barcodePhotoPath: String,
    merge: OpenBatch?,
    category: String = "",
    kindOverrides: Map<String, String> = emptyMap(),
    onCategory: (String) -> Unit = {},
    onName: (String) -> Unit,
    onExpiry: (String) -> Unit,
    onQuantity: (String) -> Unit,
    onBarcode: (String) -> Unit,
    onSave: () -> Unit,
    onMerge: (Boolean) -> Unit,
    onReplace: (String, String) -> Unit,
    onDenied: () -> Unit,
    onUnreadable: () -> Unit,
    busy: Boolean = false,
    onZoom: (String) -> Unit = {},
    showBack: Boolean = true,
    onBack: () -> Unit = {},
) {
    val front = rememberPhotoPick({ onReplace("front", it) }, onDenied, onUnreadable)
    val date = rememberPhotoPick({ onReplace("date", it) }, onDenied, onUnreadable)
    val code = rememberPhotoPick({ onReplace("barcode", it) }, onDenied, onUnreadable)
    val count = quantity.toIntOrNull()?.coerceAtLeast(1) ?: 1
    var kindOpen by remember { mutableStateOf(false) }
    val savedKind = kindOverrides[NameText.normalize(name)]
    val shownKind = category.ifBlank { savedKind ?: ShelfKinds.autoKind(name) }
    val pickedHere = category.isNotBlank()
    val alreadyManual = !pickedHere && savedKind != null
    val kindLabel = when {
        !pickedHere && !alreadyManual && shownKind == "其他" -> "其他 · 点此选分类 ›"
        !pickedHere && !alreadyManual -> "$shownKind（自动）›"
        else -> "$shownKind ›"
    }
    if (kindOpen) {
        ProductKindSheet(
            current = shownKind,
            autoKind = ShelfKinds.autoKind(name),
            manual = pickedHere,
            onPick = {
                kindOpen = false
                onCategory(it)
            },
            onResetAuto = {
                kindOpen = false
                onCategory("")
            },
            onDismiss = { kindOpen = false },
        )
    }
    Column(Modifier.fillMaxSize().background(LoafInk.Paper).imePadding()) {
        LedgerTopBar(
            title = "核对入库",
            onBack = if (showBack) onBack else null,
            trailing = {
                Text(
                    "3/3 确认",
                    color = LoafInk.ApricotInk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(LoafInk.Apricot)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            },
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ConfirmNoteBar(note)
            GroupedSectionCard(title = "包装照片") {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ShotColumn("条码", barcodePhotoPath, "条码", code, onZoom)
                    ShotColumn("正面", namePhotoPath, "商品名", front, onZoom)
                    ShotColumn("日期", datePhotoPath, "日期", date, onZoom, accent = true)
                }
            }
            GroupedSectionCard(title = "商品与批次信息") {
                PlainField("品名", name, onName)
                Hairline()
                ProductKindRow(kindLabel, { kindOpen = true }, minHeight = 48.dp)
                Hairline()
                PlainField(
                    "到期日",
                    expiryText,
                    onExpiry,
                    hint = "也可以写成 2026-12-17",
                    placeholder = "20261217",
                    tabular = true,
                    keyboard = KeyboardType.Number,
                )
                Hairline()
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("这一批数量", modifier = Modifier.weight(1f), color = LoafInk.Ink, fontSize = 15.sp)
                    QuantityStepper(
                        quantity = count,
                        onMinus = { onQuantity((count - 1).coerceAtLeast(1).toString()) },
                        onAdd = { onQuantity((count + 1).toString()) },
                        form = true,
                        onType = { onQuantity(it.toString()) },
                    )
                }
                Hairline()
                PlainField("条码", barcode, onBarcode, tabular = true, keyboard = KeyboardType.Number)
            }
            if (merge != null) {
                MergeAsk(merge, busy, onMerge, note)
            }
            Text(
                "条码会记下。下次再拍这个码，沿用品名和正面。",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            PrimaryButton("确认入库", onClick = onSave, enabled = !busy)
        }
    }
}

@Composable
private fun RowScope.ShotColumn(
    label: String,
    path: String,
    zoom: String,
    pick: PhotoPick,
    onZoom: (String) -> Unit,
    accent: Boolean = false,
) {
    val shape = RoundedCornerShape(12.dp)
    val ink = if (accent) LoafInk.PullToday else LoafInk.InkMuted
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        PhotoThumb(
            path,
            label,
            Modifier
                .fillMaxWidth()
                .height(96.dp)
                .border(if (accent) 1.5.dp else 1.dp, if (accent) LoafInk.PullToday else LoafInk.Hairline, shape)
                .clip(shape)
                .clickable { onZoom(zoom) },
            maxPx = 720,
        )
        Text(label, color = ink, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
        Text(
            "重拍",
            color = LoafInk.CrustPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.clickable(onClick = pick.camera).padding(vertical = 4.dp),
        )
        Text(
            "相册",
            color = LoafInk.CrustPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable(onClick = pick.album).padding(bottom = 4.dp),
        )
    }
}

@Composable
private fun PlainField(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    hint: String = "",
    placeholder: String = "",
    tabular: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
) {
    val style = TextStyle(color = LoafInk.Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium).let {
        if (tabular) it.tabular() else it
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(label, color = LoafInk.InkMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        BasicTextField(
            value = value,
            onValueChange = onValue,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            singleLine = true,
            textStyle = style,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            cursorBrush = SolidColor(LoafInk.CrustPrimary),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, color = LoafInk.InkMuted, style = style)
                    }
                    inner()
                }
            },
        )
        if (hint.isNotBlank()) {
            Text(hint, color = LoafInk.InkMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun ConfirmNoteBar(note: String) {
    if (note.isBlank()) return
    if (noteLooksWrong(note)) {
        Text(note, color = LoafInk.Ink, fontSize = 13.sp, lineHeight = 18.sp)
        return
    }
    Text(
        note,
        color = LoafInk.Ready,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LoafInk.ReadyWash)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}

@Composable
private fun MergeAsk(merge: OpenBatch, busy: Boolean, onMerge: (Boolean) -> Unit, note: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!note.contains("加上去")) {
            Text(
                "这批已经有 ${merge.quantity} 个。加上去，还是另开一批？",
                color = LoafInk.Ink,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MergeChoice("加上去", filled = true, enabled = !busy, onClick = { onMerge(true) }, modifier = Modifier.weight(1f))
            MergeChoice("另开一批", filled = false, enabled = !busy, onClick = { onMerge(false) }, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun MergeChoice(text: String, filled: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        color = when {
            !enabled -> LoafInk.InkMuted
            filled -> LoafInk.ApricotInk
            else -> LoafInk.Ink
        },
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (filled && enabled) LoafInk.Apricot else LoafInk.Card)
            .border(1.dp, LoafInk.Hairline, RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
    )
}

@Composable
private fun Hairline() {
    HorizontalDivider(thickness = 0.5.dp, color = LoafInk.Hairline)
}

private fun noteLooksWrong(note: String): Boolean {
    val marks = listOf("没", "不", "失败", "错误", "请", "至少", "都要", "无法", "另开", "加上去", "可以写")
    return marks.any { note.contains(it) }
}
