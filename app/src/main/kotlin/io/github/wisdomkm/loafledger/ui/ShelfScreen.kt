package io.github.wisdomkm.loafledger.ui

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import io.github.wisdomkm.loafledger.core.domain.HomeSection
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ShelfScreen(
    sections: List<HomeSection>,
    soonDays: Int,
    message: String,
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
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pending = remember { mutableStateOf<File?>(null) }
    val step = rememberUpdatedState(capture)
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pending.value
        val kind = step.value?.kind
        if (!ok || file == null || kind == null) return@rememberLauncherForActivityResult
        onShot(kind, file.absolutePath)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera(context, pending, take) else onDenied()
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val kind = step.value?.kind
        if (uri == null || kind == null) return@rememberLauncherForActivityResult
        scope.launch {
            val path = withContext(Dispatchers.IO) { runCatching { copyPicked(context, uri) }.getOrNull() }
            if (path == null) onUnreadable() else onShot(kind, path)
        }
    }
    val askAlbum = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (sections.isEmpty() && capture == null) {
            Text("还没有在架的货。点下面开始：先拍条码。没录过的再拍正面和日期。")
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sections.forEach { section ->
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(dueTitle(section.due), style = MaterialTheme.typography.titleLarge)
                        val hint = dueHint(section.due, soonDays)
                        if (hint.isNotEmpty()) {
                            Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                items(section.batches, key = { it.id }) { batch ->
                    BatchCard(batch, onOpen, onZoom, onAdd, onMinus, onPull, onRemind)
                }
            }
        }
        if (message.isNotBlank()) {
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                onCamera = { camera.launch(Manifest.permission.CAMERA) },
                onAlbum = { openAlbum(context, askAlbum, pick) },
            )
        }
    }
}

@Composable
private fun CaptureCard(
    capture: CaptureStep,
    busy: Boolean,
    onCamera: () -> Unit,
    onAlbum: () -> Unit,
) {
    val steps = listOf(
        CaptureKind.Barcode to "条码",
        CaptureKind.Front to "正面",
        CaptureKind.Date to "日期",
    )
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                steps.forEach { (kind, label) ->
                    val current = kind == capture.kind
                    Text(
                        label,
                        color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
            Text(
                capture.title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                if (busy) "正在识别这一张" else capture.detail,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = onCamera, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("拍照")
            }
            Button(onClick = onAlbum, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("从相册选")
            }
        }
    }
}

@Composable
private fun BatchCard(
    batch: StoredBatch,
    onOpen: (StoredBatch) -> Unit,
    onZoom: (StoredBatch) -> Unit,
    onAdd: (StoredBatch) -> Unit,
    onMinus: (StoredBatch) -> Unit,
    onPull: (StoredBatch) -> Unit,
    onRemind: (StoredBatch) -> Unit,
) {
    val thumb = batch.namePhotoPath.ifBlank { batch.photoPath }
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PhotoThumb(
                path = thumb,
                description = batch.productName,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onZoom(batch) },
                sample = 4,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painterResource(foodIcon(batch.productName)),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        batch.productName,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).clickable { onOpen(batch) },
                    )
                }
                Text("${batch.expiry}  ·  ${batch.quantity} 个")
                Text(
                    batch.reminderAt?.let { reminderCaption(it) } ?: "提醒",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clickable { onRemind(batch) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CardAction("减一个") { onMinus(batch) }
                    CardAction("加一个") { onAdd(batch) }
                    CardAction("下架") { onPull(batch) }
                }
            }
        }
    }
}

@Composable
private fun CardAction(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

private fun openAlbum(
    context: Context,
    ask: androidx.activity.result.ActivityResultLauncher<String>,
    pick: androidx.activity.result.ActivityResultLauncher<PickVisualMediaRequest>,
) {
    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val granted = ContextCompat.checkSelfPermission(context, permission) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
    if (granted) {
        pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    } else {
        ask.launch(permission)
    }
}

private fun copyPicked(context: Context, uri: Uri): String {
    val file = File(context.cacheDir, "pick-${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri).use { input ->
        if (input == null) throw java.io.IOException("empty")
        file.outputStream().use { output -> input.copyTo(output) }
    }
    return file.absolutePath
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
