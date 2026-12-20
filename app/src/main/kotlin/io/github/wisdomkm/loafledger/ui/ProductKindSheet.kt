package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.ShelfKinds

@Composable
fun ProductKindSheet(
    title: String = "选择商品分类",
    current: String,
    autoKind: String,
    manual: Boolean,
    onPick: (String) -> Unit,
    onResetAuto: () -> Unit,
    onDismiss: () -> Unit,
) {
    LedgerSheet(onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    color = LoafInk.Ink,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (manual) {
                    Text(
                        "恢复自动",
                        color = LoafInk.CrustPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable(onClick = onResetAuto).padding(8.dp),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShelfKinds.ALL_CATEGORIES.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { category ->
                            KindCell(
                                category = category,
                                selected = category == current,
                                automatic = category == autoKind,
                                modifier = Modifier.weight(1f),
                                onClick = { onPick(category) },
                            )
                        }
                        repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Text(
                "保存后，这个品名的所有批次和小期统计都会按此分类。",
                color = LoafInk.InkMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
fun ProductKindRow(value: String, onClick: () -> Unit, minHeight: Dp) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = minHeight).clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("分类", color = LoafInk.Ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(value, color = LoafInk.CrustPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun KindCell(
    category: String,
    selected: Boolean,
    automatic: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(if (selected) LoafInk.Apricot else LoafInk.Card)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) LoafInk.CrustPrimary else LoafInk.Hairline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                category,
                color = if (selected) LoafInk.CrustPrimary else LoafInk.Ink,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (automatic) Text("自动", color = LoafInk.InkMuted, fontSize = 12.sp)
        }
        if (selected) Text("✓", color = LoafInk.CrustPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}
