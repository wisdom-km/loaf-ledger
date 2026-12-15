package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import io.github.wisdomkm.loafledger.core.domain.ShelfBands
import io.github.wisdomkm.loafledger.core.domain.ShelfKinds
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.LocalDate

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
    onPull: (StoredBatch) -> Unit,
    onRemind: (StoredBatch) -> Unit,
    capture: CaptureStep?,
    onBegin: () -> Unit,
    onShot: (CaptureKind, String) -> Unit,
    removed: List<StoredBatch> = emptyList(),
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
    )
    val onShelf = remember(batches) { batches.filter { it.status == ShelfStatus.ON_SHELF } }
    val names = remember(onShelf) { onShelf.map { it.productName } }
    var kind by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var panelOpen by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf<ShelfAsk?>(null) }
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
    val kindChips = remember(onShelf) { ShelfKinds.kindChips(onShelf) }
    val categoryGrid = remember(onShelf) { ShelfKinds.categoryGrid(onShelf) }
    val brandChips = remember(onShelf) { ShelfKinds.brandChips(onShelf) }
    val brandByName = remember(names) { ShelfKinds.brandIndex(names) }
    val needle = query.trim()
    val filtered = remember(onShelf, kind, brand, brandByName, needle) {
        onShelf.filter { row ->
            val kindOk = kind.isEmpty() || ShelfKinds.kind(row.productName) == kind
            val brandOk = brand.isEmpty() || brandByName[row.productName].orEmpty() == brand
            val textOk = needle.isEmpty() || row.productName.contains(needle) || row.barcode.contains(needle)
            kindOk && brandOk && textOk
        }
    }
    val sections = remember(filtered, soonDays, today) { ShelfBands.sections(filtered, today, soonDays) }
    val choice = ask
    if (choice != null) {
        val batch = choice.batch
        val last = choice is ShelfAsk.Minus && batch.quantity <= 1
        AlertDialog(
            onDismissRequest = { ask = null },
            title = {
                Text(
                    when {
                        choice is ShelfAsk.Pull -> "下架这一批"
                        last -> "这是最后 1 个"
                        else -> "减掉 1 个"
                    },
                )
            },
            text = {
                Text(
                    when {
                        choice is ShelfAsk.Pull ->
                            "「${batch.productName}」还有 ${batch.quantity} 个。下架后不再出现，也不再提醒。条码仍留着，下次再拍能对上。"
                        last ->
                            "减掉之后「${batch.productName}」这一批会下架，不再提醒。条码仍留着。"
                        else ->
                            "「${batch.productName}」现在 ${batch.quantity} 个。减掉之后还剩 ${batch.quantity - 1} 个。"
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    ask = null
                    when (choice) {
                        is ShelfAsk.Minus -> onMinus(batch)
                        is ShelfAsk.Pull -> onPull(batch)
                    }
                }) {
                    Text(if (choice is ShelfAsk.Pull) "下架" else if (last) "减掉并下架" else "减掉")
                }
            },
            dismissButton = { TextButton(onClick = { ask = null }) { Text("取消") } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空全部") },
            text = {
                Text("清空这 ${removed.size} 条已下架记录？清空后无法再放回架上，在架商品和已有照片不受影响。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        showRemoved = false
                        onClearRemoved()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    } else if (showRemoved) {
        AlertDialog(
            onDismissRequest = { showRemoved = false },
            title = { Text("最近已下架（共 ${removed.size} 条）") },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    removed.forEach { batch ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${batch.productName}  ${batch.expiry}  ${batch.quantity} 个",
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                showRemoved = false
                                onRestore(batch.id)
                            }) { Text("放回架上") }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmClear = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("清空全部") }
            },
            confirmButton = {
                TextButton(onClick = { showRemoved = false }) { Text("关闭") }
            },
        )
    }
    if (panelOpen && onShelf.isNotEmpty()) {
        ShelfCategorySheet(
            categories = categoryGrid,
            brands = brandChips,
            kind = kind,
            brand = brand,
            onKind = {
                kind = it
                panelOpen = false
            },
            onBrand = {
                brand = it
                panelOpen = false
            },
            onReset = {
                kind = ""
                brand = ""
                panelOpen = false
            },
            onDismiss = { panelOpen = false },
        )
    }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (onShelf.isEmpty() && capture == null) {
                Text("还没有在架的货。点下面开始：先拍条码。没录过的再拍正面和日期。")
            }
            if (onShelf.isNotEmpty() || removed.isNotEmpty()) {
                ShelfSearchRow(
                    query = query,
                    onQuery = { query = it },
                    showSearch = onShelf.isNotEmpty(),
                    showRemoved = removed.isNotEmpty(),
                    onRemoved = { showRemoved = true },
                )
            }
            if (onShelf.isNotEmpty()) {
                ShelfFilterBar(
                    kind = kind,
                    brand = brand,
                    open = panelOpen,
                    chips = kindChips,
                    onClear = {
                        kind = ""
                        brand = ""
                        panelOpen = false
                    },
                    onToggle = { panelOpen = !panelOpen },
                    onKind = {
                        kind = it
                        panelOpen = false
                    },
                    onClearBrand = { brand = "" },
                )
            }
            if (onShelf.isNotEmpty() && sections.isEmpty()) {
                Text("这一类现在没有在架的。")
            }
            Box(Modifier.weight(1f)) {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sections.forEach { section ->
                        item {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(section.title, style = MaterialTheme.typography.titleLarge)
                                if (section.hint.isNotEmpty()) {
                                    Text(section.hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        items(section.batches, key = { it.id }) { batch ->
                            BatchCard(
                                batch,
                                onOpen,
                                onZoom,
                                onAdd,
                                onMinus = { ask = ShelfAsk.Minus(it) },
                                onPull = { ask = ShelfAsk.Pull(it) },
                                onRemind,
                            )
                        }
                    }
                }
            }
            if (capture == null) {
                Button(
                    onClick = onBegin,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text("拍照入库") }
            } else {
                CaptureCard(
                    capture = capture,
                    busy = busy,
                    onCamera = pick.camera,
                    onAlbum = pick.album,
                )
            }
        }
        if (message.isNotBlank()) {
            LaunchedEffect(message) {
                delay(2000)
                onClearMessage()
            }
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xE622201E),
                shadowElevation = 4.dp,
            ) {
                Text(
                    message,
                    color = Color.White,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private sealed interface ShelfAsk {
    val batch: StoredBatch

    data class Minus(override val batch: StoredBatch) : ShelfAsk
    data class Pull(override val batch: StoredBatch) : ShelfAsk
}

