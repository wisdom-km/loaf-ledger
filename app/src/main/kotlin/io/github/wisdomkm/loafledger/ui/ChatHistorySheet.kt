package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.ChatSession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun ChatHistorySheet(
    sessions: List<ChatSession>,
    activeId: String?,
    onNew: () -> Unit,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pending by remember { mutableStateOf<String?>(null) }
    val groups = groupedSessions(sessions)
    LedgerSheet(onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "历史对话",
                    modifier = Modifier.weight(1f),
                    color = LoafInk.Ink,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "+ 新对话",
                    color = LoafInk.ApricotInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LoafInk.Apricot)
                        .clickable(onClick = onNew)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            if (sessions.isEmpty()) {
                Text("还没有历史对话", color = LoafInk.InkMuted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 12.dp))
            }
            groups.forEach { (label, rows) ->
                Text(label, color = LoafInk.InkMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                rows.forEach { session ->
                    HistoryRow(session, session.id == activeId, onSelect) { pending = session.id }
                }
            }
        }
    }
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("删除这条对话记录？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = pending
                        pending = null
                        if (id != null) onDelete(id)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = LoafInk.Overdue),
                ) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun HistoryRow(
    session: ChatSession,
    selected: Boolean,
    onSelect: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(if (selected) LoafInk.Apricot else LoafInk.Paper)
            .border(1.dp, if (selected) LoafInk.CrustPrimary else LoafInk.Hairline, shape)
            .clickable { onSelect(session.id) }
            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                session.title,
                color = LoafInk.Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${chatWhen(createdMillis(session))} · 共 ${session.messages.size} 条",
                color = LoafInk.InkMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontSize = 12.sp).tabular(),
            )
        }
        if (selected) {
            Text("✓", color = LoafInk.CrustPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            "删除",
            color = LoafInk.InkMuted,
            fontSize = 12.sp,
            modifier = Modifier
                .heightIn(min = 32.dp)
                .clickable(onClick = onDelete)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

private fun createdMillis(session: ChatSession): Long {
    return session.messages.minOfOrNull { it.createdAtMillis } ?: session.updatedAtMillis
}

private fun groupedSessions(sessions: List<ChatSession>): List<Pair<String, List<ChatSession>>> {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    fun bucket(session: ChatSession): String {
        val day = Instant.ofEpochMilli(createdMillis(session)).atZone(zone).toLocalDate()
        return when (day) {
            today -> "今天"
            today.minusDays(1) -> "昨天"
            else -> "更早"
        }
    }
    return listOf("今天", "昨天", "更早").map { label ->
        label to sessions.filter { bucket(it) == label }
    }.filter { it.second.isNotEmpty() }
}

private fun chatWhen(millis: Long): String {
    val zone = ZoneId.systemDefault()
    val time = Instant.ofEpochMilli(millis).atZone(zone)
    val today = Instant.now().atZone(zone).toLocalDate()
    val clock = "%02d:%02d".format(time.hour, time.minute)
    return when (time.toLocalDate()) {
        today -> "今天 $clock"
        today.minusDays(1) -> "昨天 $clock"
        else -> "${time.monthValue}月${time.dayOfMonth}日"
    }
}
