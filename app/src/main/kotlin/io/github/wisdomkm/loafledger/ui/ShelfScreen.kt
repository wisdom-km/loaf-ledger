package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import io.github.wisdomkm.loafledger.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.wisdomkm.loafledger.core.domain.PullCauses
import io.github.wisdomkm.loafledger.core.domain.ShelfBands
import io.github.wisdomkm.loafledger.core.domain.ShelfKinds
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
fun ShelfScreen(
    batches: List<StoredBatch>,
    soonDays: Int,
    message: String,
    onClearMessage: () -> Unit,
    busy: Boolean,
    onDenied: () -> Unit,
    onUnreadable: () -> Unit,
    onOpen: (StoredBatch) -> Unit,
    onZoom: (StoredBatch) -> Unit,
    onAdd: (StoredBatch) -> Unit,
    onMinus: (StoredBatch) -> Unit,
    onPullAll: (String, String) -> Unit,
    onPullOne: (String, Int) -> Unit,
    onRemind: (StoredBatch) -> Unit,
    capture: CaptureStep?,
    onBegin: () -> Unit,
    onShot: (CaptureKind, String) -> Unit,
    onAlbum: (List<String>) -> Unit,
    onReview: () -> Unit,
    onCancelCapture: () -> Unit,
    removed: List<StoredBatch> = emptyList(),
    reasons: Map<String, String> = emptyMap(),
    kindOverrides: Map<String, String> = emptyMap(),
    onRestore: (String) -> Unit = {},
    onClearRemoved: () -> Unit = {},
) {
    val step = rememberUpdatedState(capture)
    val pick = rememberPhotoPick(
        onPath = { path ->
            val kind = step.value?.kind ?: return@rememberPhotoPick
            onShot(kind, path)
        },
        onDenied = onDenied,
        onUnreadable = onUnreadable,
        onPaths = onAlbum,
    )
    val onShelf = remember(batches) { batches.filter { it.status == ShelfStatus.ON_SHELF } }
    val names = remember(onShelf) { onShelf.map { it.productName } }
    var kind by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var panelOpen by remember { mutableStateOf(false) }
    var pulling by remember { mutableStateOf<StoredBatch?>(null) }
    var showRemoved by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var today by remember { mutableStateOf(LocalDate.now()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) today = LocalDate.now()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val kindChips = remember(onShelf, kindOverrides) { ShelfKinds.kindChips(onShelf, kindOverrides) }
    val categoryGrid = remember(onShelf, kindOverrides) { ShelfKinds.categoryGrid(onShelf, kindOverrides) }
    val brandChips = remember(onShelf) { ShelfKinds.brandChips(onShelf) }
    val brandByName = remember(names) { ShelfKinds.brandIndex(names) }
    val needle = query.trim()
    val filtered = remember(onShelf, kind, brand, brandByName, needle, kindOverrides) {
        onShelf.filter { row ->
            val kindOk = kind.isEmpty() || ShelfKinds.kind(row.productName, kindOverrides) == kind
            val brandOk = brand.isEmpty() || brandByName[row.productName].orEmpty() == brand
            val textOk = needle.isEmpty() || row.productName.contains(needle) || row.barcode.contains(needle)
            kindOk && brandOk && textOk
        }
    }
    val sections = remember(filtered, soonDays, today) { ShelfBands.sections(filtered, today, soonDays) }
    val listState = rememberLazyListState()
    ShelfDialogs(confirmClear, removed.size, { confirmClear = false }, {
        confirmClear = false
        showRemoved = false
        onClearRemoved()
    })
    pulling?.let { batch ->
        PullAskSheet(batch, soonDays, { pulling = null }, { token ->
            pulling = null
            onPullAll(batch.id, token)
        }, {
            pulling = null
            onPullOne(batch.id, batch.quantity)
        })
    }
    if (panelOpen && onShelf.isNotEmpty()) {
        ShelfCategorySheet(categoryGrid, brandChips, kind, brand, { kind = it; panelOpen = false }, { brand = it; panelOpen = false }, {
            kind = ""; brand = ""; panelOpen = false
        }, { panelOpen = false })
    }
    if (showRemoved) {
        RemovedSheet(removed, reasons, today, { showRemoved = false }, { showRemoved = false; onRestore(it) }, { confirmClear = true })
    }
    capture?.let {
        CaptureCard(it, busy, pick.camera, pick.album, pick.albumMany, onReview, onCancelCapture)
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                LedgerTopBar(
                    "留期",
                    trailing = {
                        if (removed.isNotEmpty()) OutlineCapsule("已下架", onClick = { showRemoved = true })
                    },
                    leading = {
                        if (onShelf.isNotEmpty()) {
                            val totalPieces = remember(onShelf) { onShelf.sumOf { it.quantity } }
                            Text(
                                "在架共 $totalPieces 件",
                                color = LoafInk.InkMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium).tabular(),
                                modifier = Modifier.widthIn(max = 112.dp),
                            )
                        }
                    },
                )
            }
            Column(
                Modifier.weight(1f).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
            if (onShelf.isEmpty() && capture == null) {
                Text("还没有在架的货。点右下角开始：先拍条码。没录过的再拍正面和日期。")
            }
            if (onShelf.isNotEmpty()) {
                ShelfSearchRow(query, { query = it }, showSearch = true, showRemoved = false, onRemoved = {})
                ShelfFilterBar(kind, brand, panelOpen, kindChips, { kind = ""; brand = ""; panelOpen = false }, { panelOpen = !panelOpen }, {
                    kind = it; panelOpen = false
                }, { brand = "" })
            }
            if (onShelf.isNotEmpty() && sections.isEmpty()) Text("这一类现在没有在架的。")
            LazyColumn(
                Modifier.weight(1f),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 88.dp),
            ) {
                sections.forEach { section ->
                    item(key = "band-${section.title}") {
                        Text(section.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
                    }
                    items(section.batches, key = { it.id }) { batch ->
                        BatchCard(
                            batch,
                            section.title,
                            onOpen,
                            onZoom,
                            onAdd,
                            onMinus = { if (batch.quantity > 1) onMinus(batch) else pulling = batch },
                            onPull = { pulling = it },
                            onRemind = onRemind,
                            today = today,
                            soonDays = soonDays,
                        )
                    }
                }
            }
            }
        }
        if (capture == null) {
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .heightIn(min = 44.dp)
                    .shadow(6.dp, RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .background(LoafInk.CrustPrimary)
                    .clickable(enabled = !busy, onClick = onBegin)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_camera),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Color.White,
                )
                Text("拍照入库", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
        ShelfToast(message, onClearMessage)
    }
}

@Composable
private fun ShelfDialogs(
    confirmClear: Boolean,
    removedCount: Int,
    onDismissClear: () -> Unit,
    onClear: () -> Unit,
) {
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = onDismissClear,
            title = { Text("清空全部") },
            text = { Text("清空这 $removedCount 条已下架记录？清空后无法再放回架上，在架商品和已有照片不受影响。") },
            confirmButton = {
                TextButton(onClick = onClear, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text("清空")
                }
            },
            dismissButton = { TextButton(onClick = onDismissClear) { Text("取消") } },
        )
    }
}

@Composable
private fun RemovedSheet(
    removed: List<StoredBatch>,
    reasons: Map<String, String>,
    today: LocalDate,
    onDismiss: () -> Unit,
    onRestore: (String) -> Unit,
    onClear: () -> Unit,
) {
    LedgerSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("已下架 共 ${removed.size} 批", modifier = Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text("清空记录", color = LoafInk.Overdue, modifier = Modifier.clickable(onClick = onClear).padding(8.dp))
                Text("×", fontSize = 22.sp, modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp))
            }
            removed.forEach { batch ->
                val raw = reasons[batch.id]
                val cause = PullCauses.parse(raw)?.let(PullCauses::label)
                val whenText = PullCauses.atMillis(raw)?.let { removedWhen(Instant.ofEpochMilli(it), today) }
                val subtitle = listOfNotNull("到期 ${batch.expiry}", whenText).joinToString(" · ")
                RemovedStyleRow(
                    batch.productName,
                    subtitle,
                    "放回架上",
                    {},
                    { onRestore(batch.id) },
                    photo = batch.namePhotoPath.ifBlank { batch.photoPath },
                    badge = cause?.let { label -> { CauseBadge(label) } },
                )
            }
        }
    }
}

@Composable
private fun BoxScope.ShelfToast(message: String, onClear: () -> Unit) {
    if (message.isBlank()) return
    LaunchedEffect(message) {
        delay(2000)
        onClear()
    }
    Surface(
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xE622201E),
    ) {
        Text(message, color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
    }
}

@Composable
private fun CauseBadge(label: String) {
    val sold = label == "卖完下架"
    Text(
        label,
        color = if (sold) LoafInk.InkMuted else LoafInk.ApricotInk,
        fontSize = 11.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (sold) LoafInk.StepperFill else LoafInk.Apricot)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
