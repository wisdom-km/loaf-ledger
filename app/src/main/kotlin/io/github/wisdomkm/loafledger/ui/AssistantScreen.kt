package io.github.wisdomkm.loafledger.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.wisdomkm.loafledger.R

@Composable
fun AssistantScreen(
    lines: List<ChatLine>,
    busy: Boolean,
    onAsk: (String) -> Unit,
    onSettings: () -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    var elapsed by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    LaunchedEffect(busy) {
        elapsed = 0
        if (!busy) return@LaunchedEffect
        while (true) {
            delay(1000)
            elapsed += 1
        }
    }
    LaunchedEffect(lines.size, busy, imeOpen) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }
    fun send() {
        val text = draft.trim()
        if (text.isEmpty() || busy) return
        draft = ""
        onAsk(text)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onSettings) { Text("设置") }
        }
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 16.dp),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (lines.isEmpty()) {
                item {
                    Text("可以说：16号晚上8点提醒我蛋糕要到期。也可以说卖掉，或改个数。入库还是要拍照。")
                }
            }
            items(lines) { line ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (line.mine) Arrangement.End else Arrangement.Start,
                ) {
                    Surface(
                        modifier = if (line.mine) Modifier else Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = if (line.mine) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                    ) {
                        if (line.mine) {
                            Text(line.text, Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
                        } else {
                            Column {
                                if (line.thought.isNotBlank()) ThoughtBlock(line.thought)
                                ReplyBody(line.text)
                            }
                        }
                    }
                }
            }
            if (busy) {
                item {
                    Text(if (elapsed == 0) "正在思考中" else "正在思考中 · ${elapsed}秒")
                }
            }
        }
        OutlinedTextField(
            draft,
            { draft = it },
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            placeholder = { Text("跟助手说") },
            singleLine = true,
            trailingIcon = if (draft.isNotBlank()) {
                {
                    FilledIconButton(
                        onClick = { send() },
                        enabled = !busy,
                        modifier = Modifier.padding(end = 4.dp).size(36.dp),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_send_up),
                            contentDescription = "发送",
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            } else {
                null
            },
        )
    }
}

@Composable
private fun ThoughtBlock(text: String) {
    Column(
        Modifier
            .heightIn(max = 160.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp)
            .padding(top = 10.dp),
    ) {
        Text("思考", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
