package io.github.wisdomkm.loafledger.ui

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import io.github.wisdomkm.loafledger.R

private val drinks = listOf(
    "饮", "汁", "茶", "奶", "咖啡", "可乐", "汽水", "珍珍", "啤酒", "豆浆",
    "炖梨", "梨", "雪碧", "苏打", "矿泉", "纯净水", "气泡水", "拿铁", "椰", "乳",
)

@Composable
fun FoodIcon(name: String, modifier: Modifier = Modifier) {
    Icon(
        painterResource(foodIcon(name)),
        contentDescription = null,
        modifier = modifier,
        tint = LoafInk.InkMuted,
    )
}

fun foodIcon(name: String): Int {
    return when {
        name.contains("蛋糕") || name.contains("糕") -> R.drawable.ic_food_cake
        name.contains("面包") || name.contains("吐司") || name.contains("餐包") -> R.drawable.ic_food_bread
        drinks.any { name.contains(it) } -> R.drawable.ic_food_bottle
        else -> R.drawable.ic_food_other
    }
}
