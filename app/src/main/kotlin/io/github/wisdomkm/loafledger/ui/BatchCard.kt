package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.SoonWindow
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.LocalDate

@Composable
fun BatchCard(
    batch: StoredBatch,
    band: String,
    onOpen: (StoredBatch) -> Unit,
    onZoom: (StoredBatch) -> Unit,
    onAdd: (StoredBatch) -> Unit,
    onMinus: (StoredBatch) -> Unit,
    onPull: (StoredBatch) -> Unit,
    onRemind: (StoredBatch) -> Unit,
    today: LocalDate = LocalDate.now(),
    soonDays: Int = SoonWindow.DEFAULT,
) {
    val thumb = batch.namePhotoPath.ifBlank { batch.photoPath }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = LoafInk.Card,
        border = BorderStroke(1.dp, LoafInk.Hairline),
    ) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (thumb.isBlank()) {
                Box(
                    Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LoafInk.StepperFill)
                        .clickable { onZoom(batch) },
                    contentAlignment = Alignment.Center,
                ) {
                    FoodIcon(batch.productName, Modifier.size(40.dp))
                }
            } else {
                PhotoThumb(
                    path = thumb,
                    description = batch.productName,
                    modifier = Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)).clickable { onZoom(batch) },
                    maxPx = 256,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        batch.productName,
                        modifier = Modifier.weight(1f).clickable { onOpen(batch) },
                        color = LoafInk.Ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ExpiryBadge(band, batch.expiry, today, soonDays)
                }
                Text(
                    "到期 ${batch.expiry}",
                    color = LoafInk.InkMuted,
                    fontSize = 13.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Text(
                    batch.reminderAt?.let { reminderCaption(it) } ?: "设提醒",
                    color = LoafInk.CrustPrimary,
                    fontSize = 13.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.clickable { onRemind(batch) },
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuantityStepper(
                        quantity = batch.quantity,
                        onMinus = { onMinus(batch) },
                        onAdd = { onAdd(batch) },
                    )
                    OutlineCapsule("下架", onClick = { onPull(batch) })
                }
            }
        }
    }
}
