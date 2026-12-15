package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.wisdomkm.loafledger.core.domain.StoredBatch

@Composable
fun BatchPhotosScreen(
    batch: StoredBatch,
    onZoom: (String) -> Unit,
    onRemind: () -> Unit,
    onReplace: (String, String) -> Unit,
    onDenied: () -> Unit,
    onUnreadable: () -> Unit,
) {
    val front = rememberPhotoPick({ onReplace("front", it) }, onDenied, onUnreadable)
    val date = rememberPhotoPick({ onReplace("date", it) }, onDenied, onUnreadable)
    val code = rememberPhotoPick({ onReplace("barcode", it) }, onDenied, onUnreadable)
    val single = batch.namePhotoPath.isBlank()
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(batch.productName, style = MaterialTheme.typography.headlineMedium)
        Text("${batch.expiry}  ·  ${batch.quantity} 个")
        Text(
            batch.reminderAt?.let { reminderCaption(it) } ?: "提醒",
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onRemind),
        )
        if (batch.barcode.isNotBlank()) Text("条码已记下。下次再拍这个码，会沿用品名和正面。")
        if (single) {
            Text("入库时拍的那张")
            PhotoThumb(
                batch.photoPath,
                batch.productName,
                Modifier.fillMaxWidth().height(240.dp).clickable { onZoom("照片") },
                maxPx = 720,
            )
            ReplaceRow(date)
        } else {
            Text("商品名")
            PhotoThumb(
                batch.namePhotoPath,
                "商品名",
                Modifier.fillMaxWidth().height(220.dp).clickable { onZoom("商品名") },
                maxPx = 720,
            )
            ReplaceRow(front)
            Text("日期")
            PhotoThumb(
                batch.photoPath,
                "日期",
                Modifier.fillMaxWidth().height(220.dp).clickable { onZoom("日期") },
                maxPx = 720,
            )
            ReplaceRow(date)
        }
        if (batch.barcodePhotoPath.isNotBlank()) {
            Text(if (batch.barcode.isBlank()) "条码" else "条码 ${batch.barcode}")
            PhotoThumb(
                batch.barcodePhotoPath,
                "条码",
                Modifier.fillMaxWidth().height(160.dp).clickable { onZoom("条码") },
                maxPx = 720,
            )
            ReplaceRow(code)
        } else {
            ReplaceRow(code, camera = "补拍条码", album = "从相册补条码")
        }
    }
}

@Composable
private fun ReplaceRow(pick: PhotoPick, camera: String = "重拍", album: String = "相册换") {
    Row {
        TextButton(onClick = pick.camera) { Text(camera) }
        TextButton(onClick = pick.album) { Text(album) }
    }
}
