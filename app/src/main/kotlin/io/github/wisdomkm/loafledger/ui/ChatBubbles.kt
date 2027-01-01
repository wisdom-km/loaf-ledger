package io.github.wisdomkm.loafledger.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.ChatPalette
import io.github.wisdomkm.loafledger.core.domain.ReplyFormat
import kotlinx.coroutines.delay

val UserBubbleShape = RoundedCornerShape(16.dp)

val ReplyBubbleShape = RoundedCornerShape(16.dp)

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
    Column(
        Modifier.fillMaxWidth().padding(start = 52.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Surface(shape = UserBubbleShape, color = paint.fill, contentColor = paint.ink) {
            SelectionContainer {
                Text(
                    text,
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    color = paint.ink,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                )
            }
        }
        CopyActionButton(textToCopy = text)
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
    val hasThought = line.thought.isNotBlank()
    val waiting = line.live && !hasThought && !showBody
    val expandWidth = showCards || (line.thoughtOpen && hasThought)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ReplyHead()
        if (waiting || hasThought || showBody || showCards) {
            Box(
                Modifier.fillMaxWidth().padding(end = if (expandWidth) 24.dp else 40.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Surface(
                    modifier = if (expandWidth) Modifier.fillMaxWidth() else Modifier.wrapContentWidth(),
                    shape = ReplyBubbleShape,
                    color = fill,
                    contentColor = paint.ink,
                    border = BorderStroke(0.5.dp, LoafInk.Hairline.copy(alpha = 0.7f)),
                ) {
                    Column {
                        if (waiting) WaitingLine()
                        if (hasThought) {
                            ThoughtBlock(line, fill, showBody, showCards, onToggleThought)
                        }
                        if (showBody) {
                            val top = if (hasThought && !line.thoughtOpen) 6.dp else 10.dp
                            if (line.live) {
                                FormattedReplyBody(line.text, paint.ink, topPadding = top)
                            } else {
                                SelectionContainer {
                                    FormattedReplyBody(line.text, paint.ink, topPadding = top)
                                }
                            }
                        }
                        if (showCards) CollapsibleGoodsCards(line.cards, onOpen)
                    }
                }
            }
        }
        if (!line.live && showBody) {
            val copyText = remember(line.text) { ReplyFormat.plainText(line.text) }
            CopyActionButton(textToCopy = copyText)
        }
    }
}

@Composable
private fun ReplyHead() {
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
    }
}

@Composable
private fun WaitingLine() {
    Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
        Box(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(LoafInk.StepperFill.copy(alpha = 0.75f))
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                "思考中…",
                color = LoafInk.InkMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun ThoughtBlock(
    line: ChatLine,
    fill: Color,
    showBody: Boolean,
    showCards: Boolean,
    onToggle: () -> Unit,
) {
    val open = line.thoughtOpen
    Box(
        Modifier
            .heightIn(min = 32.dp)
            .clickable(onClick = onToggle)
            .padding(
                start = 14.dp,
                end = 14.dp,
                top = 10.dp,
                bottom = if (showBody || showCards || open) 4.dp else 10.dp,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(LoafInk.StepperFill.copy(alpha = 0.75f))
                .padding(horizontal = 9.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                thoughtCaption(line),
                color = LoafInk.InkMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium).tabular(),
            )
            Text(
                if (open) "▾" else "▸",
                color = LoafInk.InkMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
    AnimatedVisibility(
        visible = open,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Column {
            ThoughtPane(line.thought, fill, line.live)
            if (showBody || showCards) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    thickness = 0.5.dp,
                    color = LoafInk.Hairline.copy(alpha = 0.6f),
                )
            }
        }
    }
}

@Composable
private fun ThoughtPane(text: String, fill: Color, live: Boolean) {
    val scroll = rememberScrollState()
    LaunchedEffect(text.length, live) {
        if (live) scroll.scrollTo(scroll.maxValue)
    }
    Box(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 10.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 180.dp)
                .drawBehind {
                    val stroke = 2.dp.toPx()
                    val inset = stroke / 2f
                    drawLine(
                        color = LoafInk.Hairline,
                        start = Offset(inset, inset),
                        end = Offset(inset, size.height - inset),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
                .verticalScroll(scroll)
                .padding(start = 10.dp, top = 2.dp, bottom = 4.dp),
        ) {
            if (live) {
                Text(
                    text,
                    color = LoafInk.InkMuted.copy(alpha = 0.88f),
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                )
            } else {
                SelectionContainer {
                    Text(
                        text,
                        color = LoafInk.InkMuted.copy(alpha = 0.88f),
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
        }
        if (scroll.canScrollForward) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(22.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, fill))),
            )
        }
    }
}

private fun thoughtCaption(line: ChatLine): String = when {
    line.live -> "思考中…"
    line.thoughtSeconds > 0 -> "已思考 ${line.thoughtSeconds}秒"
    else -> "已思考"
}

@Composable
private fun CopyActionButton(textToCopy: String) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) {
        if (tick == 0) return@LaunchedEffect
        copied = true
        delay(1500)
        copied = false
    }
    Box(
        Modifier
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable {
                copyTextToClipboard(context, textToCopy)
                tick += 1
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (copied) "已复制 ✓" else "复制",
            color = if (copied) LoafInk.CrustPrimary else LoafInk.InkMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun copyTextToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(ClipboardManager::class.java) ?: return
    manager.setPrimaryClip(ClipData.newPlainText("loaf-chat", text))
}
