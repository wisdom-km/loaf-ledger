package io.github.wisdomkm.loafledger.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.wisdomkm.loafledger.core.domain.StoredBatch

@Composable
fun BatchPhotosScreen(
    batch: StoredBatch,
    onZoom: (String) -> Unit,
    onRemind: () -> Unit,
) {
    val single = batch.namePhotoPath.isBlank()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(batch.productName, style = MaterialTheme.typography.headlineMedium)
        Text("${batch.expiry}  ·  ${batch.quantity} 个")
        Text(
            batch.reminderAt?.let { reminderCaption(it) } ?: "提醒",
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onRemind),
        )
        if (single) {
            Text("入库时拍的那张")
            PhotoThumb(
                batch.photoPath,
                batch.productName,
                Modifier.fillMaxWidth().height(240.dp).clickable { onZoom("照片") },
                sample = 2,
            )
        } else {
            Text("商品名")
            PhotoThumb(
                batch.namePhotoPath,
                "商品名",
                Modifier.fillMaxWidth().height(220.dp).clickable { onZoom("商品名") },
                sample = 2,
            )
            Text("日期")
            PhotoThumb(
                batch.photoPath,
                "日期",
                Modifier.fillMaxWidth().height(220.dp).clickable { onZoom("日期") },
                sample = 2,
            )
        }
        if (batch.barcodePhotoPath.isNotBlank()) {
            Text(if (batch.barcode.isBlank()) "条码" else "条码 ${batch.barcode}")
            PhotoThumb(
                batch.barcodePhotoPath,
                "条码",
                Modifier.fillMaxWidth().height(160.dp).clickable { onZoom("条码") },
                sample = 2,
            )
        } else if (batch.barcode.isNotBlank()) {
            Text("条码 ${batch.barcode}")
        }
    }
}
