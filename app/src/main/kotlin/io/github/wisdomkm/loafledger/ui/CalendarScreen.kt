package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.MonthBoard
import io.github.wisdomkm.loafledger.core.domain.ReminderPlan
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun CalendarScreen(
    batches: List<StoredBatch>,
    onOpen: (StoredBatch) -> Unit,
    onZoom: (StoredBatch) -> Unit,
    onRemind: (StoredBatch) -> Unit,
) {
    val today = LocalDate.now()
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
    val pad = monthStart.dayOfWeek.value - 1
    val cells: List<LocalDate?> = List(pad) { null } + shot.marks.map { it.date }
    val expiringByDay = remember(shot) { shot.expiringByDay.mapValues { (_, rows) -> rows.map { it.productName } } }
    val remindingByDay = remember(shot) { shot.remindingByDay.mapValues { (_, rows) -> rows.map { it.productName } } }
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
    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MonthLink("上一月") { monthStart = monthStart.minusMonths(1) }
            Text(
                "${monthStart.year}年${monthStart.monthValue}月",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            MonthLink("下一月") { monthStart = monthStart.plusMonths(1) }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                Text(label, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp)
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    DayCell(
                        date = date,
                        expiring = date?.let { expiringByDay[it] }.orEmpty(),
                        reminding = date?.let { remindingByDay[it] }.orEmpty(),
                        selected = date == selected,
                        today = date == today,
                        onSelect = { selected = it },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(7 - week.size) { Box(Modifier.weight(1f)) }
            }
        }
        if (selected == today && todayQuiet) {
            Text("今天没有到期的货", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 8.dp))
            if (hint != null) {
                val names = hintRows
                val label = if (names.size == 1) {
                    "${hint.monthValue}月${hint.dayOfMonth}日有${names.first().productName}到期"
                } else {
                    "${hint.monthValue}月${hint.dayOfMonth}日有${names.size}个到期"
                }
                TextButton(
                    onClick = {
                        selected = hint
                        monthStart = hint.withDayOfMonth(1)
                    },
                ) { Text(label) }
            }
        } else if (!inMonth) {
            Text("点一天，看这一天到期的货。", modifier = Modifier.padding(horizontal = 8.dp))
        } else if (shown.isNotEmpty()) {
            Text(
                "${selected.monthValue}月${selected.dayOfMonth}日到期",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            shown.forEach { batch ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PhotoThumb(
                        path = batch.namePhotoPath.ifBlank { batch.photoPath },
                        description = batch.productName,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onZoom(batch) },
                        maxPx = 256,
                    )
                    Column(Modifier.weight(1f).clickable { onOpen(batch) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                painterResource(foodIcon(batch.productName)),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(batch.productName, style = MaterialTheme.typography.titleLarge)
                        }
                        Text("${batch.quantity} 个")
                    }
                }
            }
        }
        if (inMonth && watches.isNotEmpty() && !(selected == today && todayQuiet)) {
            Text(
                ReminderPlan.pullHeading(watches, selected == today),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            watches.forEach { batch ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PhotoThumb(
                        path = batch.namePhotoPath.ifBlank { batch.photoPath },
                        description = batch.productName,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onZoom(batch) },
                        maxPx = 256,
                    )
                    Column(Modifier.weight(1f).clickable { onRemind(batch) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                painterResource(foodIcon(batch.productName)),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(batch.productName, style = MaterialTheme.typography.titleLarge)
                        }
                        Text(ReminderPlan.action(batch, selected), style = MaterialTheme.typography.titleMedium)
                        Text(pullByCaption(batch.expiry))
                        Text(stockedCaption(batch.stockedAt))
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun MonthLink(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
    )
}

@Composable
private fun DayCell(
    date: LocalDate?,
    expiring: List<String>,
    reminding: List<String>,
    selected: Boolean,
    today: Boolean,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier,
) {
    val background = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    Box(
        modifier
            .height(78.dp)
            .padding(1.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .then(if (date != null) Modifier.clickable { onSelect(date) } else Modifier)
            .padding(2.dp),
    ) {
        if (date == null) return@Box
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(22.dp)
                    .then(
                        if (today) {
                            Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    date.dayOfMonth.toString(),
                    color = if (today) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                    fontSize = 12.sp,
                )
            }
            expiring.take(1).forEach { name ->
                Text(
                    name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                        .padding(horizontal = 2.dp),
                )
            }
            reminding.take(1).forEach { name ->
                Text(
                    "铃 $name",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp))
                        .padding(horizontal = 2.dp),
                )
            }
            val extra = (expiring.size - 1).coerceAtLeast(0) + (reminding.size - 1).coerceAtLeast(0)
            if (extra > 0) {
                Text("+$extra", fontSize = 9.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
