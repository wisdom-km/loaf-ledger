package io.github.wisdomkm.loafledger.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.wisdomkm.loafledger.core.domain.HomeSection
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.io.File

@Composable
fun HomeScreen(
    sections: List<HomeSection>,
    message: String,
    busy: Boolean,
    onPhoto: (String) -> Unit,
    onDenied: () -> Unit,
    onSettings: () -> Unit,
    onAdd: (StoredBatch) -> Unit,
    onMinus: (StoredBatch) -> Unit,
    onPull: (StoredBatch) -> Unit,
) {
    val context = LocalContext.current
    val pending = remember { mutableStateOf<File?>(null) }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pending.value
        if (ok && file != null) onPhoto(file.absolutePath)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            launchCamera(context, pending, take)
        } else {
            onDenied()
        }
    }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("面包下架", style = MaterialTheme.typography.headlineMedium)
            TextButton(onClick = onSettings) { Text("设置") }
        }
        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodyLarge)
        if (sections.isEmpty()) {
            Text("还没有在架的面包。拍一个包装，核对品名和日期后再入库。")
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sections.forEach { section ->
                item { Text(dueTitle(section.due), style = MaterialTheme.typography.titleLarge) }
                items(section.batches, key = { it.id }) { batch ->
                    BatchCard(batch, onAdd, onMinus, onPull)
                }
            }
        }
        Button(
            onClick = { camera.launch(android.Manifest.permission.CAMERA) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) {
            Text(if (busy) "正在识别" else "拍照入库")
        }
    }
}

@Composable
private fun BatchCard(
    batch: StoredBatch,
    onAdd: (StoredBatch) -> Unit,
    onMinus: (StoredBatch) -> Unit,
    onPull: (StoredBatch) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(batch.productName, style = MaterialTheme.typography.titleLarge)
            Text("${batch.expiry}  ·  ${batch.quantity} 个")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onMinus(batch) }) { Text("减一个") }
                TextButton(onClick = { onAdd(batch) }) { Text("加一个") }
                TextButton(onClick = { onPull(batch) }) { Text("下架") }
            }
        }
    }
}

private fun launchCamera(
    context: Context,
    pending: androidx.compose.runtime.MutableState<File?>,
    take: androidx.activity.result.ActivityResultLauncher<Uri>,
) {
    val file = File(context.cacheDir, "capture-${System.currentTimeMillis()}.jpg")
    pending.value = file
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    take.launch(uri)
}
