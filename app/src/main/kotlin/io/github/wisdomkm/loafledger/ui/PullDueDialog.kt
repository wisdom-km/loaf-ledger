package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.PullCause
import io.github.wisdomkm.loafledger.core.domain.PullCauses
import io.github.wisdomkm.loafledger.core.domain.ShelfBands
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.LocalDate

@Composable
fun PullDueDialog(
    batches: List<StoredBatch>,
    soonDays: Int,
    onDismiss: () -> Unit,
    onOpen: (StoredBatch) -> Unit,
    onPullAll: (String, String) -> Unit,
    onPullOne: (String, Int) -> Unit,
) {
    var pending by remember { mutableStateOf<StoredBatch?>(null) }
    val ask = pending
    if (ask != null) {
        PullAskSheet(
            batch = ask,
            soonDays = soonDays,
            onDismiss = { pending = null },
            onPullAll = { token ->
                pending = null
                onPullAll(ask.id, token)
            },
            onPullOne = {
                pending = null
                onPullOne(ask.id, ask.quantity)
            },
        )
        return
    }
    LedgerSheet(onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
            val today = LocalDate.now()
            val pieces = batches.sumOf { it.quantity }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("今天要下架", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = LoafInk.Ink)
                    Text(
                        "共 ${batches.size} 批 · $pieces 个",
                        color = LoafInk.InkMuted,
                        fontSize = 13.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
                Text("×", fontSize = 22.sp, modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp))
            }
            Column(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                batches.forEach { batch ->
                    val band = ShelfBands.group(batch.expiry, today, soonDays)
                    RemovedStyleRow(
                        title = batch.productName,
                        subtitle = "到期 ${batch.expiry} · ${batch.quantity} 个",
                        action = "下架",
                        photo = batch.namePhotoPath.ifBlank { batch.photoPath },
                        badge = { ExpiryBadge(band, batch.expiry, today, soonDays) },
                        onOpen = { onOpen(batch) },
                        onAction = { pending = batch },
                    )
                }
            }
            Box(Modifier.padding(top = 4.dp).fillMaxWidth()) {
                PrimaryButton("知道了，稍后处理", onClick = onDismiss)
            }
            Text(
                "点击商品名可看详情与照片",
                color = LoafInk.InkMuted.copy(alpha = 0.85f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

@Composable
fun PullAskSheet(
    batch: StoredBatch,
    soonDays: Int,
    onDismiss: () -> Unit,
    onPullAll: (String) -> Unit,
    onPullOne: () -> Unit,
) {
    val initial = remember(batch.id, soonDays) {
        PullCauses.choose(batch.expiry, LocalDate.now(), soonDays)
    }
    var cause by remember(batch.id) { mutableStateOf(initial) }
    LedgerSheet(onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val today = LocalDate.now()
            val band = ShelfBands.group(batch.expiry, today, soonDays)
            val photo = batch.namePhotoPath.ifBlank { batch.photoPath }
            Text("下架这一批", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.CenterHorizontally))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(LoafInk.Paper)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShotThumb(photo, batch.productName, 48.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(batch.productName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    ExpiryBadge(band, batch.expiry, today, soonDays)
                    Text(
                        "到期 ${batch.expiry} · ${batch.quantity} 个",
                        color = LoafInk.InkMuted,
                        fontSize = 13.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
            Text(
                "下架后不再提醒，条码与照片仍保留，可在已下架中放回",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
            )
            Text("下架原因", color = LoafInk.InkMuted, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReasonChip("到期下架", cause == PullCause.EXPIRED) { cause = PullCause.EXPIRED }
                ReasonChip("卖完下架", cause == PullCause.SOLD) { cause = PullCause.SOLD }
            }
            PrimaryButton(
                "确认下架（全部 ${batch.quantity} 个）",
                onClick = { onPullAll(PullCauses.token(cause)) },
            )
            if (batch.quantity > 1) {
                OutlineCapsule(
                    "只下架 1 个（剩 ${batch.quantity - 1} 个）",
                    onClick = onPullOne,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("暂不下架", color = LoafInk.InkMuted)
            }
        }
    }
}

@Composable
fun RemovedStyleRow(
    title: String,
    subtitle: String,
    action: String,
    onOpen: () -> Unit,
    onAction: () -> Unit,
    photo: String = "",
    badge: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(LoafInk.Paper).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShotThumb(photo, title, 48.dp)
        Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    title,
                    modifier = Modifier.weight(1f, fill = false),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) badge()
            }
            Text(
                subtitle,
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        OutlineCapsule(action, onClick = onAction)
    }
}

@Composable
private fun ShotThumb(path: String, name: String, edge: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(edge).clip(RoundedCornerShape(10.dp)).background(LoafInk.StepperFill),
        contentAlignment = Alignment.Center,
    ) {
        if (path.isBlank()) {
            FoodIcon(name, Modifier.size(edge * 0.55f))
        } else {
            PhotoThumb(path, name, Modifier.size(edge), maxPx = 256)
        }
    }
}

@Composable
private fun ReasonChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (selected) LoafInk.ApricotInk else LoafInk.Ink,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) LoafInk.Apricot else LoafInk.StepperFill)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Text(
        text,
        color = if (enabled) androidx.compose.ui.graphics.Color.White else LoafInk.InkMuted,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (enabled) LoafInk.CrustPrimary else LoafInk.StepperFill)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}
