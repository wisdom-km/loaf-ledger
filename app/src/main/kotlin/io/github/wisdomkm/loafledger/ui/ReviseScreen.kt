package io.github.wisdomkm.loafledger.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.wisdomkm.loafledger.core.domain.StoredBatch

@Composable
fun ReviseScreen(
    batch: StoredBatch,
    adding: Boolean,
    dateText: String,
    quantity: String,
    note: String,
    onDate: (String) -> Unit,
    onQuantity: (String) -> Unit,
    onSave: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (adding) "再记一批" else "改这一批", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (adding) "还是这一种货，沿用已经有的照片。填上新的到期日和个数。" else "改到期日或个数。照片还用原来的。",
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PhotoThumb(
                path = batch.namePhotoPath.ifBlank { batch.photoPath },
                description = batch.productName,
                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)),
                sample = 4,
            )
            Column {
                Text(batch.productName, style = MaterialTheme.typography.titleLarge)
                Text("原来的到期日 ${batch.expiry}")
            }
        }
        OutlinedTextField(
            dateText,
            onDate,
            Modifier.fillMaxWidth(),
            label = { Text("到期日") },
            supportingText = { Text("可以写 20261223") },
            singleLine = true,
        )
        OutlinedTextField(
            quantity,
            onQuantity,
            Modifier.fillMaxWidth(),
            label = { Text("个数") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        if (note.isNotBlank()) Text(note)
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(if (adding) "记下这一批" else "保存")
        }
    }
}
