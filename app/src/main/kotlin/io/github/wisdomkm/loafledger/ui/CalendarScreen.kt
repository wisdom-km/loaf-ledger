package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.MonthBoard
import io.github.wisdomkm.loafledger.core.domain.ShelfBands
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.LocalDate
import java.time.ZoneId

private val RowShape = RoundedCornerShape(16.dp)

@Composable
fun CalendarScreen(
    batches: List<StoredBatch>,
    onOpen: (StoredBatch) -> Unit,
    onZoom: (StoredBatch) -> Unit,
    onRemind: (StoredBatch) -> Unit,
    onPullAll: (String, String) -> Unit,
    onPullOne: (String, Int) -> Unit,
    soonDays: Int,
) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) today = LocalDate.now()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var pending by remember { mutableStateOf<StoredBatch?>(null) }
    val zone = ZoneId.systemDefault()
    var monthStart by remember { mutableStateOf(today.withDayOfMonth(1)) }
    var selected by remember { mutableStateOf(today) }
    val shot = remember(batches, monthStart, zone, today) {
        MonthBoard.snapshot(monthStart.year, monthStart.monthValue, batches, zone, today)
    }
    val viewingThisMonth = monthStart.year == today.year && monthStart.monthValue == today.monthValue
    val todayShot = remember(shot, batches, today, zone, viewingThisMonth) {
        if (viewingThisMonth) shot else MonthBoard.snapshot(today.year, today.monthValue, batches, zone, today)
    }
    val inMonth = selected.year == monthStart.year && selected.monthValue == monthStart.monthValue
    val shown = if (inMonth) shot.expiringByDay[selected].orEmpty() else emptyList()
    val watches = if (inMonth) shot.remindingByDay[selected].orEmpty() else emptyList()
    val todayQuiet = todayShot.expiringByDay[today].orEmpty().isEmpty() &&
        todayShot.remindingByDay[today].orEmpty().isEmpty()
    val hint = if (selected == today && todayQuiet) todayShot.nearestStockedDay else null
    val hintRows = when {
        hint == null -> emptyList()
        shot.expiringByDay.containsKey(hint) -> shot.expiringByDay.getValue(hint)
        todayShot.expiringByDay.containsKey(hint) -> todayShot.expiringByDay.getValue(hint)
        else -> batches.filter { it.status == ShelfStatus.ON_SHELF && it.expiry == hint }.sortedBy { it.productName }
    }
    pending?.let { batch ->
        PullAskSheet(
            batch = batch,
            soonDays = soonDays,
            onDismiss = { pending = null },
            onPullAll = { token ->
                pending = null
                onPullAll(batch.id, token)
            },
            onPullOne = {
                pending = null
                onPullOne(batch.id, batch.quantity)
            },
        )
    }
    Column(Modifier.fillMaxSize().background(LoafInk.Paper)) {
        LedgerTopBar(
            title = "${monthStart.year}年${monthStart.monthValue}月",
            trailing = {
                Text(
                    "回今天",
                    color = LoafInk.ApricotInk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(LoafInk.Apricot)
                        .clickable {
                            monthStart = today.withDayOfMonth(1)
                            selected = today
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            },
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CalendarGrid(
                monthStart = monthStart,
                today = today,
                selected = selected,
                expiring = shot.expiringByDay,
                reminding = shot.remindingByDay,
                onSelect = { selected = it },
                onPrev = { monthStart = monthStart.minusMonths(1) },
                onNext = { monthStart = monthStart.plusMonths(1) },
            )
            DayDetail(
                today = today,
                selected = selected,
                inMonth = inMonth,
                todayQuiet = todayQuiet,
                shown = shown,
                watches = watches,
                hint = hint,
                hintRows = hintRows,
                soonDays = soonDays,
                onOpen = onOpen,
                onZoom = onZoom,
                onRemind = onRemind,
                onPull = { pending = it },
                onJump = {
                    selected = it
                    monthStart = it.withDayOfMonth(1)
                },
            )
        }
    }
}

@Composable
private fun DayDetail(
    today: LocalDate,
    selected: LocalDate,
    inMonth: Boolean,
    todayQuiet: Boolean,
    shown: List<StoredBatch>,
    watches: List<StoredBatch>,
    hint: LocalDate?,
    hintRows: List<StoredBatch>,
    soonDays: Int,
    onOpen: (StoredBatch) -> Unit,
    onZoom: (StoredBatch) -> Unit,
    onRemind: (StoredBatch) -> Unit,
    onPull: (StoredBatch) -> Unit,
    onJump: (LocalDate) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (selected == today && todayQuiet) {
            Text(
                "今天没有到期的货",
                color = LoafInk.Ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            if (hint != null) {
                val label = if (hintRows.size == 1) {
                    "${hint.monthValue}月${hint.dayOfMonth}日有${hintRows.first().productName}到期"
                } else {
                    "${hint.monthValue}月${hint.dayOfMonth}日有${hintRows.size}个到期"
                }
                Text(
                    "$label  ›",
                    color = LoafInk.CalExpiry,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(LoafInk.CalExpiryWash)
                        .clickable { onJump(hint) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        } else if (!inMonth) {
            Text(
                "点一天，看这一天到期的货。",
                color = LoafInk.InkMuted,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else if (shown.isNotEmpty()) {
            SectionLabel(
                "${selected.monthValue}月${selected.dayOfMonth}日到期  共 ${shown.size} 批 · ${shown.sumOf { it.quantity }} 个",
            )
            shown.forEach { batch ->
                DayBatchRow(batch, today, soonDays, onOpen, onZoom, { onPull(batch) }, reminder = null, onRemindLine = null)
            }
        }
        if (inMonth && watches.isNotEmpty() && !(selected == today && todayQuiet)) {
            SectionLabel(if (selected == today) "今天要提醒" else "这一天要提醒")
            watches.forEach { batch ->
                DayBatchRow(
                    batch,
                    today,
                    soonDays,
                    onOpen,
                    onZoom,
                    { onPull(batch) },
                    reminder = batch.reminderAt?.let { reminderCaption(it) },
                    onRemindLine = { onRemind(batch) },
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = LoafInk.Ink,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun DayBatchRow(
    batch: StoredBatch,
    today: LocalDate,
    soonDays: Int,
    onOpen: (StoredBatch) -> Unit,
    onZoom: (StoredBatch) -> Unit,
    onPull: () -> Unit,
    reminder: String?,
    onRemindLine: (() -> Unit)?,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(LoafInk.Card)
            .border(1.dp, LoafInk.Hairline, RowShape)
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhotoThumb(
            path = batch.namePhotoPath.ifBlank { batch.photoPath },
            description = batch.productName,
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onZoom(batch) },
            maxPx = 256,
        )
        Column(
            Modifier.weight(1f).clickable { onOpen(batch) },
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    batch.productName,
                    modifier = Modifier.weight(1f),
                    color = LoafInk.Ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ExpiryBadge(ShelfBands.group(batch.expiry, today, soonDays), batch.expiry, today, soonDays)
            }
            Text(
                "${batch.expiry}  ·  ${batch.quantity} 个",
                color = if (batch.expiry.isBefore(today)) LoafInk.Overdue else LoafInk.InkMuted,
                fontSize = 13.sp,
                maxLines = 1,
                style = MaterialTheme.typography.bodyMedium.tabular(),
            )
            if (!reminder.isNullOrBlank()) {
                Text(
                    reminder,
                    color = LoafInk.CalRemind,
                    fontSize = 13.sp,
                    maxLines = 1,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    modifier = if (onRemindLine != null) Modifier.clickable(onClick = onRemindLine) else Modifier,
                )
            }
        }
        OutlineCapsule("下架", onClick = onPull)
    }
}
