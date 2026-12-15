package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.StoredBatch

@Composable
fun ReviseScreen(
    batch: StoredBatch,
    adding: Boolean,
    dateText: String,
    quantity: String,
    note: String,
    busy: Boolean = false,
    onDate: (String) -> Unit,
    onQuantity: (String) -> Unit,
    onSave: () -> Unit,
    onReplace: (String, String) -> Unit,
    onDenied: () -> Unit,
    onUnreadable: () -> Unit,
) {
    val front = rememberPhotoPick({ onReplace("front", it) }, onDenied, onUnreadable)
    val date = rememberPhotoPick({ onReplace("date", it) }, onDenied, onUnreadable)
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (adding) "再记一批" else "改这一批", style = MaterialTheme.typography.headlineMedium)
        SettingsSection(title = "商品与照片") {
            Row(
                Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PhotoThumb(
                    path = batch.namePhotoPath.ifBlank { batch.photoPath },
                    description = batch.productName,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)),
                    maxPx = 720,
                )
                Column {
                    Text(batch.productName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "原来的到期日 ${batch.expiry}" + if (batch.barcode.isNotBlank()) " · 条码已记下" else "",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row {
                        TextButton(onClick = front.camera) { Text("重拍正面") }
                        TextButton(onClick = front.album) { Text("相册") }
                    }
                    Row {
                        TextButton(onClick = date.camera) { Text("重拍日期") }
                        TextButton(onClick = date.album) { Text("相册") }
                    }
                }
            }
        }
        SettingsSection(title = "批次信息") {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (adding) "还是这一种货。可以换正面，日期和个数在下面填。" else "可以换照片，也可以改到期日和个数。条码仍留着。",
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    dateText,
                    onDate,
                    Modifier.fillMaxWidth(),
                    label = { Text("到期日") },
                    supportingText = { Text("可以写 20261223") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    quantity,
                    onQuantity,
                    Modifier.fillMaxWidth(),
                    label = { Text("个数") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                if (note.isNotBlank()) Text(note, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
        Button(onClick = onSave, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(if (busy) "正在保存…" else if (adding) "记下这一批" else "保存")
        }
    }
}
