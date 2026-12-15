package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.ShelfChip

@Composable
fun ShelfSearchRow(
    query: String,
    onQuery: (String) -> Unit,
    showSearch: Boolean,
    showRemoved: Boolean,
    onRemoved: () -> Unit,
    removedCount: Int,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showSearch) {
            SearchField(query, onQuery, Modifier.weight(1f))
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (showRemoved) {
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier
                    .height(40.dp)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    .clickable(onClick = onRemoved)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "已下架 $removedCount",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    val color = MaterialTheme.colorScheme.onSurface
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 12.dp),
        singleLine = true,
        textStyle = TextStyle(color = color, fontSize = 14.sp),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { inner ->
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text("搜品名或条码", color = color.copy(alpha = 0.45f), fontSize = 14.sp)
                    }
                    inner()
                }
                if (query.isNotEmpty()) {
                    Text(
                        "×",
                        fontSize = 18.sp,
                        modifier = Modifier.clickable { onQuery("") }.padding(start = 8.dp),
                    )
                }
            }
        },
    )
}

@Composable
fun ShelfFilterBar(
    kind: String,
    brand: String,
    open: Boolean,
    chips: List<ShelfChip>,
    onClear: () -> Unit,
    onToggle: () -> Unit,
    onKind: (String) -> Unit,
    onClearBrand: () -> Unit,
) {
    val categoryLabel = when {
        kind.isNotEmpty() && open -> "$kind ▴"
        kind.isNotEmpty() -> "$kind ▾"
        open -> "分类 ▴"
        else -> "分类 ▾"
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MiniChip("全部", selected = kind.isEmpty() && brand.isEmpty(), onClick = onClear)
        MiniChip(categoryLabel, selected = kind.isNotEmpty() || open, onClick = onToggle)
        if (brand.isNotEmpty()) {
            MiniChip("$brand ×", selected = true, onClick = onClearBrand)
        }
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            chips.forEach { chip ->
                MiniChip(
                    "${chip.key} ${chip.sku}种",
                    selected = kind == chip.key,
                    onClick = { onKind(if (kind == chip.key) "" else chip.key) },
                )
            }
        }
    }
}

@Composable
fun ShelfCategoryPanel(
    categories: List<ShelfChip>,
    brands: List<ShelfChip>,
    kind: String,
    brand: String,
    onKind: (String) -> Unit,
    onBrand: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(onClick = onDismiss),
        )
        Surface(
            modifier = Modifier.fillMaxWidth().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
            shadowElevation = 6.dp,
        ) {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChipGrid(categories, kind, onKind)
                if (brands.isNotEmpty()) {
                    HorizontalDivider()
                    Text("按品牌", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChipGrid(brands, brand, onBrand)
                }
            }
        }
    }
}

@Composable
private fun ChipGrid(chips: List<ShelfChip>, selected: String, onPick: (String) -> Unit) {
    chips.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { chip ->
                CategoryCell(chip, selected == chip.key, Modifier.weight(1f)) {
                    onPick(if (selected == chip.key) "" else chip.key)
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun CategoryCell(chip: ShelfChip, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color = when {
        selected -> MaterialTheme.colorScheme.primary
        chip.sku == 0 -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
    ) {
        Text(
            chip.key,
            color = color,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(if (chip.sku == 0) "0种" else "${chip.sku}种", color = color, fontSize = 12.sp)
    }
}

@Composable
private fun MiniChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val background = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    Text(
        text,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
