package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.NameText
import io.github.wisdomkm.loafledger.core.domain.ProductBoard
import io.github.wisdomkm.loafledger.core.domain.ShelfKinds
import io.github.wisdomkm.loafledger.core.domain.ShelfBands
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.LocalDate

@Composable
fun DatesScreen(
    name: String,
    batches: List<StoredBatch>,
    message: String,
    onOpen: (StoredBatch) -> Unit,
    onZoom: (StoredBatch) -> Unit,
    onRemind: (StoredBatch) -> Unit,
    onEdit: (StoredBatch) -> Unit,
    onAddDate: () -> Unit,
    onRename: (String) -> Unit,
    onPullAll: (String, String) -> Unit,
    onPullOne: (String, Int) -> Unit,
    onAdd: (StoredBatch) -> Unit,
    onMinus: (StoredBatch) -> Unit,
    soonDays: Int,
    kindOverrides: Map<String, String> = emptyMap(),
    onPickKind: (String) -> Unit = {},
    onResetKind: () -> Unit = {},
    showBack: Boolean = true,
    onBack: () -> Unit = {},
) {
    val rows = ProductBoard.of(name, batches)
    var editing by remember(name) { mutableStateOf(false) }
    var draft by remember(name) { mutableStateOf(name) }
    var pending by remember { mutableStateOf<StoredBatch?>(null) }
    var kindOpen by remember(name) { mutableStateOf(false) }
    val currentKind = ShelfKinds.kind(name, kindOverrides)
    val manualKind = kindOverrides[NameText.normalize(name)] in ShelfKinds.ALL_CATEGORIES
    val kindLabel = if (!manualKind && currentKind == "其他") "其他 · 点此归类 ›" else "$currentKind ›"
    val asking = pending
    if (kindOpen) {
        ProductKindSheet(
            current = currentKind,
            autoKind = ShelfKinds.autoKind(name),
            manual = manualKind,
            onPick = {
                kindOpen = false
                onPickKind(it)
            },
            onResetAuto = {
                kindOpen = false
                onResetKind()
            },
            onDismiss = { kindOpen = false },
        )
    }
    if (asking != null) {
        PullAskSheet(
            batch = asking,
            soonDays = soonDays,
            onDismiss = { pending = null },
            onPullAll = { token ->
                pending = null
                onPullAll(asking.id, token)
            },
            onPullOne = {
                pending = null
                onPullOne(asking.id, asking.quantity)
            },
        )
    }
    val coded = rows.count { it.barcode.isNotBlank() }
    val aside = when {
        rows.isNotEmpty() && coded == rows.size -> "条码已记下，下次再拍会沿用品名。"
        rows.isNotEmpty() && coded == 0 -> "这几批还没有条码。"
        coded in 1 until rows.size -> "有的批次还没有条码。"
        else -> ""
    }
    Column(Modifier.fillMaxSize().background(LoafInk.Paper).imePadding()) {
        LedgerTopBar(
            title = "商品详情",
            onBack = if (showBack) onBack else null,
            trailing = {
                if (!editing) {
                    Text(
                        "改名",
                        color = LoafInk.CrustPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clickable { editing = true }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                }
            },
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (message.isNotBlank()) Text(message, color = LoafInk.Ink, fontSize = 13.sp)
            ProductSummary(
                name = name,
                draft = draft,
                editing = editing,
                rows = rows,
                aside = aside,
                onDraft = { draft = it },
                onEditing = { editing = it },
                onRename = onRename,
                onZoom = onZoom,
                kindLabel = kindLabel,
                onOpenKind = { kindOpen = true },
            )
            Text(
                "在架日期批次",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 4.dp),
            )
            if (rows.isEmpty()) Text("这个品名已经不在架上。", color = LoafInk.InkMuted, fontSize = 15.sp)
            rows.forEach { batch ->
                DateBatchCard(
                    batch = batch,
                    soonDays = soonDays,
                    onOpen = { onOpen(batch) },
                    onZoom = { onZoom(batch) },
                    onRemind = { onRemind(batch) },
                    onEdit = { onEdit(batch) },
                    onPull = { pending = batch },
                    onAdd = { onAdd(batch) },
                    onMinus = { if (batch.quantity > 1) onMinus(batch) else pending = batch },
                )
            }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            PrimaryButton("再记一批", onClick = onAddDate)
        }
    }
}

@Composable
private fun ProductSummary(
    name: String,
    draft: String,
    editing: Boolean,
    rows: List<StoredBatch>,
    aside: String,
    onDraft: (String) -> Unit,
    onEditing: (Boolean) -> Unit,
    onRename: (String) -> Unit,
    onZoom: (StoredBatch) -> Unit,
    kindLabel: String,
    onOpenKind: () -> Unit,
) {
    val code = rows.firstOrNull { it.barcode.isNotBlank() }?.barcode.orEmpty()
    GroupedSectionCard {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (rows.isNotEmpty()) {
                PhotoThumb(
                    path = rows.first().namePhotoPath.ifBlank { rows.first().photoPath },
                    description = name,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).clickable { onZoom(rows.first()) },
                    maxPx = 256,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (editing) {
                    RenameField(draft, onDraft, onRename, name, onEditing)
                } else {
                    Text(
                        name,
                        color = LoafInk.Ink,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    "在架 ${rows.size} 批 · 共 ${rows.sumOf { it.quantity }} 个",
                    color = LoafInk.Ink,
                    fontSize = 13.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                if (code.isNotBlank()) {
                    Text(code, color = LoafInk.InkMuted, fontSize = 13.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                }
                Text(
                    "按到期日分开。$aside".trim(),
                    color = LoafInk.InkMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = LoafInk.Hairline)
        ProductKindRow(kindLabel, onOpenKind, minHeight = 46.dp)
    }
}

@Composable
private fun RenameField(
    draft: String,
    onDraft: (String) -> Unit,
    onRename: (String) -> Unit,
    name: String,
    onEditing: (Boolean) -> Unit,
) {
    BasicTextField(
        value = draft,
        onValueChange = onDraft,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LoafInk.Paper)
            .border(1.dp, LoafInk.Hairline, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        singleLine = true,
        textStyle = TextStyle(color = LoafInk.Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium),
        cursorBrush = SolidColor(LoafInk.CrustPrimary),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "保存",
            color = LoafInk.ApricotInk,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .heightIn(min = 36.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(LoafInk.Apricot)
                .clickable {
                    if (NameText.normalize(draft) == NameText.normalize(name)) onEditing(false) else onRename(draft)
                }
                .padding(horizontal = 14.dp, vertical = 6.dp),
        )
        Text(
            "不改了",
            color = LoafInk.InkMuted,
            modifier = Modifier
                .heightIn(min = 36.dp)
                .clickable {
                    onDraft(name)
                    onEditing(false)
                }
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun DateBatchCard(
    batch: StoredBatch,
    soonDays: Int,
    onOpen: () -> Unit,
    onZoom: () -> Unit,
    onRemind: () -> Unit,
    onEdit: () -> Unit,
    onPull: () -> Unit,
    onAdd: () -> Unit,
    onMinus: () -> Unit,
) {
    GroupedSectionCard {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PhotoThumb(
                path = batch.namePhotoPath.ifBlank { batch.photoPath },
                description = batch.expiry.toString(),
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onZoom),
                maxPx = 256,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        batch.expiry.toString(),
                        modifier = Modifier.weight(1f),
                        color = LoafInk.Ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                    ExpiryBadge(ShelfBands.group(batch.expiry, LocalDate.now(), soonDays), batch.expiry, LocalDate.now(), soonDays)
                }
                Text(
                    batch.reminderAt?.let { reminderCaption(it) } ?: "提醒",
                    color = LoafInk.CrustPrimary,
                    fontSize = 13.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.clickable(onClick = onRemind),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuantityStepper(quantity = batch.quantity, onMinus = onMinus, onAdd = onAdd)
            Spacer(Modifier.weight(1f))
            OutlineCapsule("下架", onClick = onPull)
        }
        HorizontalDivider(thickness = 0.5.dp, color = LoafInk.Hairline)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "改日期",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                modifier = Modifier.clickable(onClick = onEdit).padding(8.dp),
            )
            Text("/", color = LoafInk.InkMuted, fontSize = 13.sp)
            Text(
                "提醒",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                modifier = Modifier.clickable(onClick = onRemind).padding(8.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                "查看照片",
                color = LoafInk.CrustPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(onClick = onOpen).padding(8.dp),
            )
        }
    }
}
