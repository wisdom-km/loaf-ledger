package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.R
import io.github.wisdomkm.loafledger.assistant.TalkCard

@Composable
fun AssistantScreen(
    lines: List<ChatLine>,
    busy: Boolean,
    onAsk: (String) -> Unit,
    onToggleThought: (Int) -> Unit,
    onSettings: () -> Unit,
    onOpen: (String) -> Unit,
    userBubble: String = "apricot",
    replyBubble: String = "card",
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val tail = lines.lastOrNull()
    LaunchedEffect(lines.size, tail?.text?.length, tail?.thought?.length, busy, imeOpen) {
        if (lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex)
    }
    fun send() {
        val text = draft.trim()
        if (text.isEmpty() || busy) return
        draft = ""
        onAsk(text)
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("小期", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = onSettings) { Text("设置") }
        }
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 16.dp),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (lines.isEmpty()) {
                item {
                    Text("可以直接问小期：哪些货快过期了？也可以说：16号晚上8点提醒我，或把20号的拿掉。入库仍需拍照。")
                }
            }
            itemsIndexed(lines, key = { _, line -> line.id }) { index, line ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (line.mine) Arrangement.End else Arrangement.Start,
                ) {
                    val paint = if (line.mine) userBubblePaint(userBubble) else replyBubblePaint(replyBubble)
                    Surface(
                        modifier = if (line.mine) Modifier else Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = paint.fill,
                        contentColor = paint.ink,
                        border = if (line.mine) {
                            null
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                        },
                    ) {
                        if (line.mine) {
                            Text(
                                line.text,
                                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                color = paint.ink,
                            )
                        } else {
                            Column {
                                if (line.live && line.text.isBlank()) {
                                    ThinkingCaption(line.thought, line.thoughtOpen) { onToggleThought(index) }
                                } else if (line.thought.isNotBlank()) {
                                    ThoughtFold(line.thought, "已思考", line.thoughtOpen) { onToggleThought(index) }
                                }
                                if (line.text.isNotBlank()) ReplyBody(line.text)
                                if (!line.live && line.cards.isNotEmpty()) {
                                    line.cards.forEach { card ->
                                        GoodsCard(card) { onOpen(card.name) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Box(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                    if (draft.isEmpty()) {
                        Text("跟小期说", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            FilledIconButton(
                onClick = { send() },
                enabled = draft.isNotBlank() && !busy,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_send_up),
                    contentDescription = "发送",
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun ThinkingCaption(text: String, open: Boolean, onToggle: () -> Unit) {
    var elapsed by androidx.compose.runtime.remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            elapsed += 1
        }
    }
    val caption = if (elapsed == 0) "正在思考中" else "正在思考中 · ${elapsed}秒"
    ThoughtFold(text, caption, open, onToggle)
}

@Composable
private fun ThoughtFold(text: String, caption: String, open: Boolean, onToggle: () -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(text.length, open) {
        if (open) scroll.scrollTo(scroll.maxValue)
    }
    Column(Modifier.fillMaxWidth()) {
        TextButton(onClick = onToggle) {
            Text(
                (if (open) "▾ " else "▸ ") + caption,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.outline,
            )
        }
        if (open && text.isNotBlank()) {
            Column(
                Modifier
                    .heightIn(max = 160.dp)
                    .verticalScroll(scroll)
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 4.dp),
            ) {
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        PhotoThumb(
            card.photo,
            card.name,
            Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
            maxPx = 256,
        )
        Column(Modifier.weight(1f)) {
            Text(card.name, style = MaterialTheme.typography.titleMedium)
            Text("${card.expiry}  ·  ${card.quantity} 个", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ReplyBody(text: String) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        text.lines().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                return@forEach
            }
            val item = line.startsWith("·") || line.startsWith("•") || line.startsWith("-")
            val shown = if (item) {
                "· " + line.trimStart('·', '•', '-', ' ')
            } else {
                line
            }
            val heading = !item && line.length <= 8
            Text(
                shown,
                style = if (heading) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(bottom = if (item) 2.dp else 0.dp),
            )
        }
    }
}
