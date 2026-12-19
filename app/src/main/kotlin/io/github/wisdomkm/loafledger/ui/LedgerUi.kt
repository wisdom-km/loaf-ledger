package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.ExpiryMarks
import io.github.wisdomkm.loafledger.core.domain.SoonWindow
import java.time.LocalDate

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

@Composable
fun LedgerTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
    leading: @Composable () -> Unit = {},
) {
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp)) {
        if (onBack != null) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .heightIn(min = 44.dp)
                    .widthIn(min = 44.dp)
                    .clickable(onClick = onBack)
                    .semantics { contentDescription = "返回" },
                contentAlignment = Alignment.Center,
            ) {
                Text("‹", color = LoafInk.Ink, fontSize = 28.sp, fontWeight = FontWeight.Medium)
            }
        } else {
            Box(Modifier.align(Alignment.CenterStart), contentAlignment = Alignment.CenterStart) {
                leading()
            }
        }
        Text(
            title,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 72.dp),
            color = LoafInk.Ink,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Box(Modifier.align(Alignment.CenterEnd), contentAlignment = Alignment.CenterEnd) {
            trailing()
        }
    }
}

@Composable
fun ExpiryBadge(
    band: String,
    expiry: LocalDate? = null,
    today: LocalDate = LocalDate.now(),
    soonDays: Int = SoonWindow.DEFAULT,
) {
    val (ink, wash) = when (band) {
        "已过期" -> LoafInk.Overdue to LoafInk.OverdueWash
        "今天要下架", "明天要注意" -> LoafInk.PullToday to LoafInk.PullTodayWash
        "更晚" -> LoafInk.InkMuted to LoafInk.StepperFill
        else -> LoafInk.Soon to LoafInk.SoonWash
    }
    val label = if (expiry != null) {
        ExpiryMarks.label(expiry, today, soonDays)
    } else {
        when (band) {
            "已过期" -> "已过期"
            "今天要下架" -> "今天下架"
            "明天要注意" -> "明天到期"
            "更晚" -> "更晚"
            else -> band
        }
    }
    Text(
        label,
        color = ink,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(wash)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
fun GroupedSectionCard(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        if (!title.isNullOrBlank()) {
            Text(
                title,
                color = LoafInk.InkMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LoafInk.Card)
                .border(1.dp, LoafInk.Hairline, RoundedCornerShape(16.dp)),
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LoafInk.Card,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = LoafInk.Hairline) },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding(), content = content)
    }
}

@Composable
fun OutlineCapsule(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        color = LoafInk.Ink,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(LoafInk.Card)
            .border(1.dp, LoafInk.Hairline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    )
}
