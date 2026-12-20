package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.assistant.TalkCard
import io.github.wisdomkm.loafledger.core.domain.ChatSession
import io.github.wisdomkm.loafledger.core.domain.ReplyBlock
import io.github.wisdomkm.loafledger.core.domain.ReplyFormat
import io.github.wisdomkm.loafledger.core.domain.ReplySpan
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun FormattedReplyBody(text: String, ink: Color, topPadding: Dp = 10.dp) {
    val blocks = ReplyFormat.parse(text)
    Column(Modifier.padding(start = 14.dp, end = 14.dp, top = topPadding, bottom = 10.dp)) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                ReplyBlock.Spacer -> Spacer(Modifier.height(8.dp))
                is ReplyBlock.Heading -> Text(
                    annotated(block.spans, ink),
                    color = ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(top = headingTop(blocks, index), bottom = 4.dp),
                )
                is ReplyBlock.Bullet -> Row(
                    Modifier.padding(bottom = 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text("•", color = LoafInk.CrustPrimary, fontSize = 15.sp, lineHeight = 22.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        annotated(block.spans, ink),
                        modifier = Modifier.weight(1f, fill = false),
                        color = ink,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                    )
                }
                is ReplyBlock.Paragraph -> Text(
                    annotated(block.spans, ink),
                    color = ink,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                )
            }
        }
    }
}

@Composable
fun CollapsibleGoodsCards(cards: List<TalkCard>, onOpen: (String) -> Unit) {
    if (cards.isEmpty()) return
    var open by remember(cards) { mutableStateOf(false) }
    val shown = if (cards.size <= 4 || open) cards else cards.take(4)
    val hidden = cards.size - 4
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 14.dp),
            thickness = 0.5.dp,
            color = LoafInk.Hairline.copy(alpha = 0.7f),
        )
        shown.forEach { card -> GoodsCard(card) { onOpen(card.name) } }
        if (cards.size > 4) {
            val label = if (open) "收起 ▴" else "展开其余 $hidden 批 ▾"
            val shape = RoundedCornerShape(12.dp)
            Text(
                label,
                color = LoafInk.ApricotInk,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium).tabular(),
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .padding(top = 4.dp, bottom = 10.dp)
                    .fillMaxWidth()
                    .heightIn(min = 36.dp)
                    .clip(shape)
                    .background(LoafInk.Apricot)
                    .clickable { open = !open }
                    .padding(vertical = 8.dp),
            )
        }
    }
}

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

@Composable
private fun GoodsCard(card: TalkCard, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhotoThumb(card.photo, card.name, Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)), maxPx = 256)
        Column(Modifier.weight(1f)) {
            Text(
                card.name,
                color = LoafInk.Ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${card.expiry}  ·  ${card.quantity} 个",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                style = TextStyle(fontSize = 13.sp).tabular(),
            )
        }
    }
}

private fun headingTop(blocks: List<ReplyBlock>, index: Int): Dp {
    if (index == 0 || blocks[index - 1] is ReplyBlock.Spacer) return 0.dp
    return 8.dp
}

private fun annotated(spans: List<ReplySpan>, ink: Color) = buildAnnotatedString {
    spans.forEach { span ->
        if (span.bold) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = ink)) { append(span.text) }
        } else {
            append(span.text)
        }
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
