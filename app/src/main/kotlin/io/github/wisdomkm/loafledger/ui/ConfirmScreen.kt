package io.github.wisdomkm.loafledger.ui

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
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("核对后再入库", style = MaterialTheme.typography.headlineMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("商品名")
                PhotoThumb(namePhotoPath, "商品名", Modifier.fillMaxWidth().height(140.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("日期")
                PhotoThumb(datePhotoPath, "日期", Modifier.fillMaxWidth().height(140.dp))
            }
        }
        if (barcodePhotoPath.isNotBlank()) {
            Text("条码")
            PhotoThumb(barcodePhotoPath, "条码", Modifier.fillMaxWidth().height(120.dp))
        }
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
            Button(onClick = onSave, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("入库") }
        } else {
            Button(onClick = { onMerge(true) }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("加上去") }
            Button(onClick = { onMerge(false) }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("另开一批") }
        }
    }
}
