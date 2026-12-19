package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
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
                    "已下架",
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
    val color = MaterialTheme.colorScheme.onSurface
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(LoafInk.Card)
            .border(1.dp, LoafInk.Hairline, RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp),
        singleLine = true,
        textStyle = TextStyle(color = color, fontSize = 14.sp),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { inner ->
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShelfCategorySheet(
    categories: List<ShelfChip>,
    brands: List<ShelfChip>,
    kind: String,
    brand: String,
    onKind: (String) -> Unit,
    onBrand: (String) -> Unit,
    onReset: () -> Unit,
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
                    "选择分类",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (kind.isNotEmpty() || brand.isNotEmpty()) {
                    TextButton(onClick = onReset) { Text("重置") }
                }
            }
            CategoryGrid(categories, kind, onKind, onReset)
            if (brands.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Text("按品牌", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ChoiceGrid(brands, brand, onBrand)
            }
        }
    }
}

@Composable
private fun CategoryGrid(
    chips: List<ShelfChip>,
    selected: String,
    onPick: (String) -> Unit,
    onReset: () -> Unit,
) {
    val cells = listOf(ShelfChip("全部", -1, 0)) + chips
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cells.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { chip ->
                    val picked = if (chip.key == "全部") selected.isEmpty() else selected == chip.key
                    ChoiceCell(chip, picked, Modifier.weight(1f)) {
                        if (chip.key == "全部") onReset() else onPick(if (selected == chip.key) "" else chip.key)
                    }
                }
                repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ChoiceGrid(chips: List<ShelfChip>, selected: String, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        chips.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { chip ->
                    ChoiceCell(chip, selected == chip.key, Modifier.weight(1f)) {
                        onPick(if (selected == chip.key) "" else chip.key)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ChoiceCell(chip: ShelfChip, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val dim = !selected && chip.sku == 0
    val mark = when {
        chip.key == "全部" -> ""
        selected -> "✓"
        else -> "${chip.sku}种"
    }
    Row(
        modifier
            .heightIn(min = 52.dp)
            .alpha(if (dim) 0.45f else 1f)
            .clip(shape)
            .background(if (selected) scheme.primaryContainer else scheme.background)
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) scheme.primary else scheme.outlineVariant.copy(alpha = 0.5f),
                shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            chip.key,
            modifier = Modifier.weight(1f),
            color = if (selected) scheme.primary else scheme.onSurface,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            mark,
            color = if (selected) scheme.primary else scheme.onSurfaceVariant,
            fontSize = if (selected) 15.sp else 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun MiniChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val background = if (selected) LoafInk.Apricot else LoafInk.Card
    Text(
        text,
        color = if (selected) LoafInk.ApricotInk else LoafInk.Ink,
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
