package io.github.wisdomkm.loafledger.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.wisdomkm.loafledger.core.domain.OpenBatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ConfirmScreen(
    photoPath: String,
    name: String,
    expiryText: String,
    quantity: String,
    note: String,
    merge: OpenBatch?,
    onName: (String) -> Unit,
    onExpiry: (String) -> Unit,
    onQuantity: (String) -> Unit,
    onSave: () -> Unit,
    onMerge: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val preview = produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, photoPath) {
        value = withContext(Dispatchers.IO) {
            val bitmap = BitmapFactory.decodeFile(
                photoPath,
                BitmapFactory.Options().apply { inSampleSize = 4 },
            )
            bitmap?.asImageBitmap()
        }
    }.value
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("核对后再入库", style = MaterialTheme.typography.headlineMedium)
        if (preview != null) {
            Image(
                bitmap = preview,
                contentDescription = "包装照片",
                modifier = Modifier.fillMaxWidth().height(180.dp),
                contentScale = ContentScale.Crop,
            )
        }
        if (note.isNotBlank()) Text(note)
        OutlinedTextField(name, onName, Modifier.fillMaxWidth(), label = { Text("品名") }, singleLine = true)
        OutlinedTextField(
            expiryText,
            onExpiry,
            Modifier.fillMaxWidth(),
            label = { Text("到期日") },
            placeholder = { Text("2026-12-16") },
            singleLine = true,
        )
        OutlinedTextField(quantity, onQuantity, Modifier.fillMaxWidth(), label = { Text("这一批有几个") }, singleLine = true)
        if (merge == null) {
            Button(onClick = onSave, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("入库") }
        } else {
            Button(onClick = { onMerge(true) }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("加上去")
            }
            Button(onClick = { onMerge(false) }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("另开一批")
            }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("返回") }
    }
}
