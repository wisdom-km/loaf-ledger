package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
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
import io.github.wisdomkm.loafledger.core.domain.ReplyBlock
import io.github.wisdomkm.loafledger.core.domain.ReplyFormat
import io.github.wisdomkm.loafledger.core.domain.ReplySpan

@Composable
fun FormattedReplyBody(text: String, ink: Color, topPadding: Dp = 10.dp) {
    val blocks = remember(text) { ReplyFormat.parse(text) }
    Column(Modifier.padding(start = 14.dp, end = 14.dp, top = topPadding, bottom = 10.dp)) {
        blocks.forEachIndexed { index, block ->
            when (block) {
                ReplyBlock.Spacer -> Spacer(Modifier.height(8.dp))
                ReplyBlock.Divider -> HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    thickness = 0.5.dp,
                    color = LoafInk.Hairline.copy(alpha = 0.8f),
                )
                is ReplyBlock.Heading -> Text(
                    annotated(block.spans, ink),
                    color = ink,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(top = headingTop(blocks, index), bottom = 4.dp),
                )
                is ReplyBlock.Bullet -> Row(
                    Modifier.padding(bottom = 5.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    DisableSelection {
                        Text(
                            "•",
                            color = LoafInk.CrustPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 22.sp,
                        )
                    }
                    Spacer(Modifier.width(7.dp))
                    Text(
                        annotated(block.spans, ink),
                        modifier = Modifier.weight(1f, fill = false),
                        color = ink,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        style = TextStyle(fontSize = 15.sp, lineHeight = 22.sp).tabular(),
                    )
                }
                is ReplyBlock.Numbered -> Row(
                    Modifier.padding(bottom = 5.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    DisableSelection {
                        Text(
                            "${block.number}.",
                            color = LoafInk.CrustPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 22.sp,
                            style = TextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 22.sp,
                            ).tabular(),
                            modifier = Modifier.widthIn(min = 20.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        annotated(block.spans, ink),
                        modifier = Modifier.weight(1f, fill = false),
                        color = ink,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                    )
                }
                is ReplyBlock.Quote -> Row(
                    Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(8.dp))
                        .background(LoafInk.Apricot.copy(alpha = 0.45f)),
                ) {
                    Box(Modifier.fillMaxHeight().width(3.dp).background(LoafInk.CrustPrimary))
                    Text(
                        annotated(block.spans, ink),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        color = ink,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                }
                is ReplyBlock.Paragraph -> Text(
                    annotated(block.spans, ink),
                    color = ink,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(bottom = paragraphGap(blocks, index)),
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
    if (index == 0) return 0.dp
    val previous = blocks[index - 1]
    if (previous is ReplyBlock.Spacer || previous is ReplyBlock.Divider) return 0.dp
    return 10.dp
}

private fun paragraphGap(blocks: List<ReplyBlock>, index: Int): Dp {
    val next = blocks.getOrNull(index + 1)
    return if (next is ReplyBlock.Paragraph) 4.dp else 0.dp
}

private fun annotated(spans: List<ReplySpan>, ink: Color) = buildAnnotatedString {
    spans.forEach { span ->
        if (span.bold) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = ink)) { append(span.text) }
        } else {
            append(span.text)
        }
    }
}
