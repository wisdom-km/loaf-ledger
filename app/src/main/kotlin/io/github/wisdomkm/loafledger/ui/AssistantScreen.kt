package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.R
import io.github.wisdomkm.loafledger.core.domain.ChatSession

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
    draft: String,
    onDraft: (String) -> Unit,
    onAsk: (String) -> Unit,
    onStop: () -> Unit = {},
    onToggleThought: (Int) -> Unit,
    onNewSession: () -> Unit,
    onOpenSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onSettings: () -> Unit,
    onOpen: (String) -> Unit,
    userBubble: String = "apricot",
    replyBubble: String = "card",
) {
    var showHistory by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    DisposableEffect(Unit) {
        onDispose { keyboard?.hide() }
    }
    fun hideKeyboard() {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
    }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    val viewportHeight by remember { derivedStateOf { listState.layoutInfo.viewportSize.height } }
    val tail = lines.lastOrNull()
    val headId = lines.firstOrNull()?.id
    var seenSize by remember { mutableIntStateOf(0) }
    var seenHead by remember { mutableStateOf<Long?>(null) }
    val dragging by listState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(
        lines.size,
        headId,
        tail?.text?.length,
        tail?.thought?.length,
        tail?.cards?.size,
        tail?.live,
        imeBottom,
        viewportHeight,
    ) {
        if (lines.isEmpty()) {
            seenSize = 0
            seenHead = null
            return@LaunchedEffect
        }
        val grew = lines.size > seenSize
        val swapped = headId != seenHead
        val tailVisible = listState.layoutInfo.visibleItemsInfo.any { it.index >= lines.lastIndex }
        val nearBottom = !listState.canScrollForward || tailVisible
        seenSize = lines.size
        seenHead = headId
        if (!dragging && (grew || swapped || nearBottom)) {
            listState.scrollToItem(lines.size)
        }
    }
    LaunchedEffect(dragging) {
        if (dragging) hideKeyboard()
    }
    fun send() {
        val text = draft.trim()
        if (text.isEmpty() || busy) return
        onDraft("")
        hideKeyboard()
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
    Column(
        Modifier
            .fillMaxSize()
            .background(LoafInk.Paper)
            .imePadding(),
    ) {
        AssistantBar(
            onHistory = {
                hideKeyboard()
                showHistory = true
            },
            onNewSession = {
                hideKeyboard()
                onNewSession()
            },
            onSettings = {
                hideKeyboard()
                onSettings()
            },
        )
        LazyColumn(
            Modifier
                .weight(1f)
                .padding(horizontal = 16.dp)
                .pointerInput(Unit) { detectTapGestures(onTap = { hideKeyboard() }) },
            state = listState,
            contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (lines.isEmpty()) {
                item { WelcomeCard(enabled = !busy, onAsk = { hideKeyboard(); onAsk(it) }) }
            }
            itemsIndexed(lines, key = { _, line -> line.id }) { index, line ->
                ChatTurn(
                    line = line,
                    userBubble = userBubble,
                    replyBubble = replyBubble,
                    onToggleThought = { onToggleThought(index) },
                    onOpen = onOpen,
                )
            }
            if (lines.isNotEmpty()) {
                item(key = "chat-bottom-anchor") { Spacer(Modifier.height(1.dp)) }
            }
        }
        Composer(
            draft = draft,
            busy = busy,
            onDraft = onDraft,
            onSend = ::send,
            onStop = onStop,
        )
    }
}

@Composable
private fun AssistantBar(
    onHistory: () -> Unit,
    onNewSession: () -> Unit,
    onSettings: () -> Unit,
) {
    Box(Modifier.fillMaxWidth()) {
        LedgerTopBar(
            title = "小期",
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BarWord("+", onNewSession)
                    BarWord("设置", onSettings)
                }
            },
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = 8.dp)
                .heightIn(min = 44.dp)
                .clickable(onClick = onHistory)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("历史", color = LoafInk.CrustPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun BarWord(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = LoafInk.Ink,
            fontSize = if (text == "+") 22.sp else 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun WelcomeCard(enabled: Boolean, onAsk: (String) -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = LoafInk.Card,
        border = BorderStroke(1.dp, LoafInk.Hairline),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("有什么可以帮店里？", color = LoafInk.Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "查临期、改个数、设提醒、下架都可以直接说。入库仍需拍照。",
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                prompts.forEach { prompt ->
                    val shape = RoundedCornerShape(12.dp)
                    Text(
                        prompt,
                        color = LoafInk.Ink,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 36.dp)
                            .clip(shape)
                            .background(LoafInk.Paper)
                            .border(1.dp, LoafInk.Hairline, shape)
                            .clickable(enabled = enabled) { onAsk(prompt) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Composer(
    draft: String,
    busy: Boolean,
    onDraft: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
) {
    val canSend = draft.isNotBlank() && !busy
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 46.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(LoafInk.Card)
                .border(1.dp, LoafInk.Hairline, RoundedCornerShape(24.dp))
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).padding(vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
                if (draft.isEmpty()) {
                    Text("跟小期说", color = LoafInk.InkMuted, fontSize = 15.sp)
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onDraft,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    textStyle = TextStyle(color = LoafInk.Ink, fontSize = 15.sp, lineHeight = 21.sp),
                    cursorBrush = SolidColor(LoafInk.CrustPrimary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (busy) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(LoafInk.Ink)
                    .clickable(onClick = onStop)
                    .semantics { contentDescription = "停止生成" },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White),
                )
            }
        } else {
            Icon(
                painterResource(R.drawable.ic_send_up),
                contentDescription = "发送",
                tint = if (canSend) Color.White else LoafInk.InkMuted,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (canSend) LoafInk.CrustPrimary else LoafInk.StepperFill)
                    .clickable(enabled = canSend, onClick = onSend)
                    .padding(10.dp)
                    .size(20.dp),
            )
        }
    }
}
