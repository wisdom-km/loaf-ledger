package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.ChatPalette

val UserBubbleShape = RoundedCornerShape(
    topStart = 18.dp,
    topEnd = 18.dp,
    bottomStart = 18.dp,
    bottomEnd = 5.dp,
)

val ReplyBubbleShape = RoundedCornerShape(
    topStart = 18.dp,
    topEnd = 18.dp,
    bottomStart = 5.dp,
    bottomEnd = 18.dp,
)

@Composable
fun ChatTurn(
    line: ChatLine,
    userBubble: String,
    replyBubble: String,
    onToggleThought: () -> Unit,
    onOpen: (String) -> Unit,
) {
    if (line.mine) {
        UserBubble(line.text, userBubble)
    } else {
        ReplyBubble(line, replyBubble, onToggleThought, onOpen)
    }
}

@Composable
private fun UserBubble(text: String, userBubble: String) {
    val paint = userBubblePaint(userBubble)
    Row(
        Modifier.fillMaxWidth().padding(start = 52.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        Surface(shape = UserBubbleShape, color = paint.fill, contentColor = paint.ink) {
            Text(
                text,
                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                color = paint.ink,
                fontSize = 15.sp,
                lineHeight = 22.sp,
            )
        }
    }
}

@Composable
private fun ReplyBubble(
    line: ChatLine,
    replyBubble: String,
    onToggleThought: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val paint = replyBubblePaint(replyBubble)
    val fill = if (ChatPalette.cleanReply(replyBubble) == "card") LoafInk.Card else paint.fill
    val showBody = line.text.isNotBlank()
    val showCards = !line.live && line.cards.isNotEmpty()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ReplyHead(line, onToggleThought)
        if (line.thoughtOpen && line.thought.isNotBlank()) ThoughtBody(line.thought)
        if (showBody || showCards) {
            Box(
                Modifier.fillMaxWidth().padding(end = if (showCards) 24.dp else 40.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Surface(
                    modifier = if (showCards) Modifier.fillMaxWidth() else Modifier.wrapContentWidth(),
                    shape = ReplyBubbleShape,
                    color = fill,
                    contentColor = paint.ink,
                    border = BorderStroke(0.5.dp, LoafInk.Hairline.copy(alpha = 0.7f)),
                ) {
                    Column {
                        if (showBody) FormattedReplyBody(line.text, paint.ink)
                        if (showCards) CollapsibleGoodsCards(line.cards, onOpen)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplyHead(line: ChatLine, onToggleThought: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(20.dp).clip(CircleShape).background(LoafInk.CrustPrimary),
            contentAlignment = Alignment.Center,
        ) {
            Text("期", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Text("小期", color = LoafInk.InkMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        if (line.thought.isNotBlank()) {
            Text(
                thoughtLabel(line.thoughtOpen, line.thoughtSeconds, line.live),
                color = LoafInk.InkMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .heightIn(min = 32.dp)
                    .clickable(onClick = onToggleThought)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            )
        } else if (line.live && line.text.isBlank()) {
            Text(
                "思考中…",
                color = LoafInk.InkMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.heightIn(min = 32.dp).padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ThoughtBody(text: String) {
    val scroll = rememberScrollState()
    LaunchedEffect(text.length) {
        scroll.scrollTo(scroll.maxValue)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 160.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(LoafInk.StepperFill)
            .verticalScroll(scroll)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(text, color = LoafInk.InkMuted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

private fun thoughtLabel(open: Boolean, seconds: Int, live: Boolean): String {
    val mark = if (open) "▾ " else "▸ "
    val word = when {
        live -> "思考中"
        seconds > 0 -> "已思考 ${seconds}秒"
        else -> "已思考"
    }
    return mark + word
}
