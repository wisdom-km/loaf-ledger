package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.wisdomkm.loafledger.core.domain.OpenBatch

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
) {
    val front = rememberPhotoPick({ onReplace("front", it) }, onDenied, onUnreadable)
    val date = rememberPhotoPick({ onReplace("date", it) }, onDenied, onUnreadable)
    val code = rememberPhotoPick({ onReplace("barcode", it) }, onDenied, onUnreadable)
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("核对后再入库", style = MaterialTheme.typography.headlineMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("商品名")
                PhotoThumb(
                    namePhotoPath,
                    "商品名",
                    Modifier.fillMaxWidth().height(140.dp).clickable { onZoom("商品名") },
                    maxPx = 720,
                )
                TextButton(onClick = front.camera) { Text("重拍") }
                TextButton(onClick = front.album) { Text("相册换") }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("日期")
                PhotoThumb(
                    datePhotoPath,
                    "日期",
                    Modifier.fillMaxWidth().height(140.dp).clickable { onZoom("日期") },
                    maxPx = 720,
                )
                TextButton(onClick = date.camera) { Text("重拍") }
                TextButton(onClick = date.album) { Text("相册换") }
            }
        }
        if (barcodePhotoPath.isNotBlank()) {
            Text("条码")
            PhotoThumb(
                barcodePhotoPath,
                "条码",
                Modifier.fillMaxWidth().height(120.dp).clickable { onZoom("条码") },
                maxPx = 720,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = code.camera) { Text("重拍条码") }
            TextButton(onClick = code.album) { Text("相册换条码") }
        }
        Text("条码会记下。下次再拍这个码，沿用品名和正面。")
        if (note.isNotBlank()) Text(note)
        OutlinedTextField(name, onName, Modifier.fillMaxWidth(), label = { Text("品名") }, singleLine = true)
        OutlinedTextField(barcode, onBarcode, Modifier.fillMaxWidth(), label = { Text("条码") }, singleLine = true)
        OutlinedTextField(
            expiryText,
            onExpiry,
            Modifier.fillMaxWidth(),
            label = { Text("到期日") },
            placeholder = { Text("20261217") },
            supportingText = { Text("也可以写成 2026-12-17") },
            singleLine = true,
        )
        OutlinedTextField(quantity, onQuantity, Modifier.fillMaxWidth(), label = { Text("这一批有几个") }, singleLine = true)
        if (merge == null) {
            Button(onClick = onSave, enabled = !busy, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(if (busy) "正在保存…" else "入库")
            }
        } else {
            Button(onClick = { onMerge(true) }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(if (busy) "正在保存…" else "加上去")
            }
            Button(onClick = { onMerge(false) }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(if (busy) "正在保存…" else "另开一批")
            }
        }
    }
}
