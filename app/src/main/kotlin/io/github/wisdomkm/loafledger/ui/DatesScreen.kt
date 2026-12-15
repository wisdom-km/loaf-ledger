package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wisdomkm.loafledger.core.domain.NameText
import io.github.wisdomkm.loafledger.core.domain.ProductBoard
import io.github.wisdomkm.loafledger.core.domain.StoredBatch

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
) {
    val rows = ProductBoard.of(name, batches)
    var editing by remember(name) { mutableStateOf(false) }
    var draft by remember(name) { mutableStateOf(name) }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (editing) {
                OutlinedTextField(
                    draft,
                    { draft = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("品名") },
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(
                        onClick = {
                            if (NameText.normalize(draft) == NameText.normalize(name)) {
                                editing = false
                            } else {
                                onRename(draft)
                            }
                        },
                        modifier = Modifier.height(40.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    ) { Text("保存") }
                    TextButton(onClick = {
                        draft = name
                        editing = false
                    }) { Text("不改了") }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        name,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FilledTonalButton(
                        onClick = { editing = true },
                        modifier = Modifier.height(36.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    ) { Text("改名") }
                }
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("同一个品名，按到期日分开。")
            val coded = rows.count { it.barcode.isNotBlank() }
            if (rows.isNotEmpty() && coded == rows.size) {
                Text("条码已记下。下次再拍这个码，会沿用品名和正面。")
            } else if (rows.isNotEmpty() && coded == 0) {
                Text("这几批还没有条码。下次入库先拍条码，就会对上。")
            } else if (coded in 1 until rows.size) {
                Text("有的批次还没有条码。下次入库先拍条码。")
            }
            if (message.isNotBlank()) Text(message)
            if (rows.isEmpty()) Text("这个品名已经不在架上。")
            rows.forEach { batch ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PhotoThumb(
                        path = batch.namePhotoPath.ifBlank { batch.photoPath },
                        description = batch.expiry.toString(),
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onZoom(batch) },
                        maxPx = 256,
                    )
                    Column(Modifier.weight(1f)) {
                        Column(Modifier.clickable { onOpen(batch) }) {
                            Text(batch.expiry.toString(), style = MaterialTheme.typography.titleLarge)
                            Text("${batch.quantity} 个")
                        }
                        Text(
                            batch.reminderAt?.let { reminderCaption(it) } ?: "提醒",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onRemind(batch) },
                        )
                    }
                    FilledTonalButton(
                        onClick = { onEdit(batch) },
                        modifier = Modifier.height(36.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    ) { Text("修改") }
                }
            }
        }
        if (rows.isNotEmpty()) {
            Button(
                onClick = onAddDate,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).height(52.dp),
            ) { Text("再记一批") }
        }
    }
}
