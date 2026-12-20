package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.LocalDate

private val CardShape = RoundedCornerShape(16.dp)
private val CellShape = RoundedCornerShape(10.dp)
private val Weekdays = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
internal fun CalendarGrid(
    monthStart: LocalDate,
    today: LocalDate,
    selected: LocalDate,
    expiring: Map<LocalDate, List<StoredBatch>>,
    reminding: Map<LocalDate, List<StoredBatch>>,
    onSelect: (LocalDate) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(LoafInk.Card)
            .border(1.dp, LoafInk.Hairline, CardShape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonthStep("上一月", onPrev)
            MonthStep("下一月", onNext)
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
            Weekdays.forEach { label ->
                Text(
                    label,
                    Modifier.weight(1f),
                    color = LoafInk.InkMuted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
        monthCells(monthStart).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    DayCell(
                        date = date,
                        today = today,
                        selected = date != null && date == selected,
                        expiring = date?.let { expiring[it] }.orEmpty(),
                        reminding = date?.let { reminding[it] }.orEmpty(),
                        onSelect = onSelect,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        LegendRow()
    }
}

private fun monthCells(monthStart: LocalDate): List<LocalDate?> {
    val lead = (monthStart.dayOfWeek.value + 6) % 7
    val days = monthStart.lengthOfMonth()
    val raw = ArrayList<LocalDate?>(42)
    repeat(lead) { raw += null }
    repeat(days) { offset -> raw += monthStart.withDayOfMonth(offset + 1) }
    val span = maxOf(35, ((raw.size + 6) / 7) * 7)
    while (raw.size < span) raw += null
    return raw
}

@Composable
private fun MonthStep(label: String, onClick: () -> Unit) {
    Text(
        label,
        color = LoafInk.CrustPrimary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    )
}

@Composable
private fun LegendRow() {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendChip(LoafInk.CalOverdue, LoafInk.CalOverdueWash, "已过期")
        LegendChip(LoafInk.CalExpiry, LoafInk.CalExpiryWash, "到期")
        LegendChip(LoafInk.CalRemind, LoafInk.CalRemindWash, "提醒")
    }
}

@Composable
private fun LegendChip(ink: Color, wash: Color, label: String) {
    Row(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(wash)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(ink))
        Text(label, color = ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DayCell(
    date: LocalDate?,
    today: LocalDate,
    selected: Boolean,
    expiring: List<StoredBatch>,
    reminding: List<StoredBatch>,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier,
) {
    val isToday = date == today
    val hasExpiry = expiring.isNotEmpty()
    val hasOverdue = hasExpiry && date != null && date.isBefore(today)
    val hasReminder = reminding.isNotEmpty()
    val cellBg = when {
        hasOverdue -> LoafInk.CalOverdueWash
        hasExpiry -> LoafInk.CalExpiryWash
        hasReminder -> LoafInk.CalRemindWash
        selected -> LoafInk.Apricot
        else -> Color.Transparent
    }
    val borderColor = when {
        hasOverdue -> LoafInk.CalOverdue
        hasExpiry -> LoafInk.CalExpiry
        hasReminder -> LoafInk.CalRemind
        else -> LoafInk.CrustPrimary
    }
    val numberColor = when {
        isToday -> Color.White
        hasOverdue -> LoafInk.CalOverdue
        hasExpiry -> LoafInk.CalExpiry
        hasReminder -> LoafInk.CalRemind
        selected -> LoafInk.ApricotInk
        else -> LoafInk.Ink
    }
    val marked = isToday || hasExpiry || hasReminder || selected
    Box(
        modifier
            .heightIn(min = 44.dp)
            .padding(2.dp)
            .clip(CellShape)
            .background(cellBg)
            .then(if (selected) Modifier.border(1.5.dp, borderColor, CellShape) else Modifier)
            .then(if (date != null) Modifier.clickable { onSelect(date) } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (date == null) return@Box
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(24.dp)
                    .background(if (isToday) LoafInk.CrustPrimary else Color.Transparent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    date.dayOfMonth.toString(),
                    color = numberColor,
                    fontSize = 13.sp,
                    fontWeight = if (marked) FontWeight.SemiBold else FontWeight.Normal,
                    style = TextStyle.Default.tabular(),
                )
            }
            DayDots(dotColors(date, today, hasExpiry, hasReminder))
        }
    }
}

private fun dotColors(date: LocalDate, today: LocalDate, hasExpiry: Boolean, hasReminder: Boolean): List<Color> {
    val colors = ArrayList<Color>(2)
    if (hasExpiry) colors += if (date.isBefore(today)) LoafInk.CalOverdue else LoafInk.CalExpiry
    if (hasReminder) colors += LoafInk.CalRemind
    return colors
}

@Composable
private fun DayDots(colors: List<Color>) {
    Row(
        Modifier.height(10.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        colors.forEach { color ->
            Box(
                Modifier
                    .padding(horizontal = 2.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
