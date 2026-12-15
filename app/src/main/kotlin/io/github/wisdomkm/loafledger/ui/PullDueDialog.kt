package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.wisdomkm.loafledger.core.domain.StoredBatch

@Composable
fun PullDueDialog(
    batches: List<StoredBatch>,
    onDismiss: () -> Unit,
    onOpen: (StoredBatch) -> Unit,
    onPull: (String) -> Unit,
) {
    var pending by remember { mutableStateOf<StoredBatch?>(null) }
    val ask = pending
    if (ask != null) {
        PullAskDialog(
            batch = ask,
            onDismiss = { pending = null },
            onConfirm = {
                pending = null
                onPull(ask.id)
            },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("今天要下架的商品") },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                batches.forEach { batch ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            batch.productName,
                            modifier = Modifier.weight(1f).clickable { onOpen(batch) },
                        )
                        Text("${batch.expiry}  ${batch.quantity} 个")
                        TextButton(onClick = { pending = batch }) { Text("下架") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("知道了") } },
    )
}

@Composable
fun PullAskDialog(batch: StoredBatch, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("下架这一批") },
        text = {
            Text("「${batch.productName}」还有 ${batch.quantity} 个。下架后不再出现，也不再提醒。条码仍留着，下次再拍能对上。")
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("下架") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
