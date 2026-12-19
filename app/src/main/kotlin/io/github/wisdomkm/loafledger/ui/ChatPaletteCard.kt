package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.adapters.ChatColors
import io.github.wisdomkm.loafledger.core.domain.ChatPalette
import io.github.wisdomkm.loafledger.core.domain.PalettePreset

data class BubblePaint(val fill: Color, val ink: Color)

fun userBubblePaint(raw: String?): BubblePaint {
    return when (ChatPalette.cleanUser(raw)) {
        "blue" -> BubblePaint(Color(0xFF1677FF), Color.White)
        "crust" -> BubblePaint(Color(0xFF8C4A2F), Color.White)
        "green" -> BubblePaint(Color(0xFF95EC69), Color(0xFF1C1916))
        "mist" -> BubblePaint(Color(0xFFE5E0D8), Color(0xFF1C1916))
        "rose" -> BubblePaint(Color(0xFFF4DCE0), Color(0xFF5C2831))
        else -> BubblePaint(Color(0xFFEFE1D6), Color(0xFF5A2B18))
    }
}

fun replyBubblePaint(raw: String?): BubblePaint {
    val fill = when (ChatPalette.cleanReply(raw)) {
        "gray" -> Color(0xFFF2F3F5)
        "cream" -> Color(0xFFFBF4E4)
        "sky" -> Color(0xFFEEF5FB)
        "white" -> Color(0xFFFFFFFF)
        else -> Color(0xFFFFFCF8)
    }
    return BubblePaint(fill, Color(0xFF1C1916))
}

@Composable
fun ChatPaletteCard(
    load: suspend () -> ChatColors,
    onSave: (ChatColors) -> Unit,
) {
    var user by remember { mutableStateOf(ChatPalette.cleanUser(null)) }
    var reply by remember { mutableStateOf(ChatPalette.cleanReply(null)) }
    var open by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val current = load().cleaned()
        user = current.userBubble
        reply = current.replyBubble
        ready = true
    }
    val mark = if (open) "▴" else "▾"
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable { open = !open }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("对话气泡配色", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = LoafInk.Ink)
            Text(
                "${ChatPalette.userName(user)} · ${ChatPalette.replyName(reply)}",
                modifier = Modifier.padding(top = 2.dp),
                fontSize = 12.sp,
                color = LoafInk.InkMuted,
            )
        }
        PaletteDot(userBubblePaint(user).fill)
        PaletteDot(replyBubblePaint(reply).fill, Modifier.padding(start = 6.dp))
        Text(mark, modifier = Modifier.padding(start = 8.dp), fontSize = 13.sp, color = LoafInk.InkMuted)
    }
    if (!open) return
    Column(Modifier.padding(bottom = 8.dp)) {
        PalettePreview(user, reply)
        SwatchRow("我的气泡", ChatPalette.USER_PRESETS, user, ::userBubblePaint) { key ->
            if (!ready) return@SwatchRow
            user = key
            onSave(ChatColors(key, reply))
        }
        SwatchRow("小期回答", ChatPalette.REPLY_PRESETS, reply, ::replyBubblePaint) { key ->
            if (!ready) return@SwatchRow
            reply = key
            onSave(ChatColors(user, key))
        }
    }
}

@Composable
private fun PalettePreview(user: String, reply: String) {
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LoafInk.Paper)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SampleBubble("明天有哪些要下架？", userBubblePaint(user), edged = false)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            SampleBubble("桃李面包 2 个，明天到期。", replyBubblePaint(reply), edged = true)
        }
    }
}

@Composable
private fun PaletteDot(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(14.dp)
            .border(1.dp, LoafInk.Hairline, CircleShape)
            .padding(1.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun SampleBubble(text: String, paint: BubblePaint, edged: Boolean) {
    Surface(
        shape = if (edged) ReplyBubbleShape else UserBubbleShape,
        color = paint.fill,
        border = if (edged) BorderStroke(0.5.dp, LoafInk.Hairline.copy(alpha = 0.7f)) else null,
    ) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = paint.ink, fontSize = 13.sp)
    }
}

@Composable
private fun SwatchRow(
    title: String,
    presets: List<PalettePreset>,
    selected: String,
    paintOf: (String) -> BubblePaint,
    onPick: (String) -> Unit,
) {
    Text(
        title,
        modifier = Modifier.padding(start = 16.dp, top = 10.dp),
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        presets.forEach { preset ->
            val on = preset.key == selected
            val paint = paintOf(preset.key)
            Column(
                Modifier.clickable { onPick(preset.key) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .border(
                            width = if (on) 2.dp else 1.dp,
                            color = if (on) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = CircleShape,
                        )
                        .padding(if (on) 3.dp else 1.dp)
                        .clip(CircleShape)
                        .background(paint.fill),
                    contentAlignment = Alignment.Center,
                ) {
                    if (on) Text("✓", color = paint.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    preset.name,
                    modifier = Modifier.padding(top = 4.dp),
                    fontSize = 11.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
