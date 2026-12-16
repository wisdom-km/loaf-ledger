package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.R
import io.github.wisdomkm.loafledger.core.domain.ChatSession
import kotlinx.coroutines.delay

private val prompts = listOf(
    "今天哪些要下架？",
    "帮我查查有几个商品要到期了",
    "统计一下商品总库存",
)

@Composable
fun AssistantScreen(
    lines: List<ChatLine>,
    sessions: List<ChatSession>,
    activeSessionId: String?,
    busy: Boolean,
    onAsk: (String) -> Unit,
    onToggleThought: (Int) -> Unit,
    onNewSession: () -> Unit,
    onOpenSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onSettings: () -> Unit,
    onOpen: (String) -> Unit,
    userBubble: String = "apricot",
    replyBubble: String = "card",
) {
    var draft by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val tail = lines.lastOrNull()
    val headId = lines.firstOrNull()?.id
    var seenSize by remember { mutableIntStateOf(0) }
    var seenHead by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(lines.size, headId, tail?.text?.length, tail?.thought?.length, imeOpen) {
        if (lines.isEmpty()) {
            seenSize = 0
            seenHead = null
            return@LaunchedEffect
        }
        val grew = lines.size > seenSize
        val swapped = headId != seenHead
        val nearBottom = !listState.canScrollForward
        seenSize = lines.size
        seenHead = headId
        if (grew || swapped || nearBottom) listState.scrollToItem(lines.lastIndex)
    }
    fun send() {
        val text = draft.trim()
        if (text.isEmpty() || busy) return
        draft = ""
        onAsk(text)
    }
    if (showHistory) {
        ChatHistorySheet(
            sessions = sessions,
            activeId = activeSessionId,
            onNew = {
                showHistory = false
                onNewSession()
            },
            onSelect = {
                showHistory = false
                onOpenSession(it)
            },
            onDelete = onDeleteSession,
            onDismiss = { showHistory = false },
        )
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("小期", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarChip(
                    "历史",
                    MaterialTheme.colorScheme.surface,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                ) { showHistory = true }
                BarChip("新对话", MaterialTheme.colorScheme.primaryContainer, null, onNewSession)
                TextButton(onClick = onSettings) { Text("设置") }
            }
        }
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 16.dp),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (lines.isEmpty()) {
                item { WelcomeCard(enabled = !busy, onAsk = onAsk) }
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
                                if (line.text.isNotBlank()) FormattedReplyBody(line.text, paint.ink)
                                if (!line.live) CollapsibleGoodsCards(line.cards, onOpen)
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
private fun BarChip(text: String, fill: Color, border: Color?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Text(
        text,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 13.sp,
        modifier = Modifier
            .clip(shape)
            .background(fill)
            .then(
                if (border == null) {
                    Modifier
                } else {
                    Modifier.border(1.dp, border, shape)
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun WelcomeCard(enabled: Boolean, onAsk: (String) -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("有什么可以帮店里？", style = MaterialTheme.typography.titleMedium)
            Text(
                "查临期、改个数、设提醒、下架都可以直接说。入库仍需拍照。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                prompts.forEach { prompt ->
                    val shape = RoundedCornerShape(12.dp)
                    Text(
                        prompt,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.background)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
                            .clickable(enabled = enabled) { onAsk(prompt) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ThinkingCaption(text: String, open: Boolean, onToggle: () -> Unit) {
    var elapsed by remember { mutableIntStateOf(0) }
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
