package io.github.wisdomkm.loafledger.core.domain

object ShelfQuestion {
    fun lists(text: String): Boolean {
        return listWords.any { text.contains(it) }
    }

    fun changes(text: String): Boolean {
        return changeWords.any { text.contains(it) }
    }

    private val listWords = listOf(
        "到期",
        "过期",
        "哪些货",
        "什么货",
        "在架",
        "还有什么",
        "看看货",
        "查查",
        "查一下",
        "快要",
    )

    private val changeWords = listOf(
        "提醒",
        "下架",
        "卖掉",
        "卖了",
        "个数",
        "数量",
        "减一个",
        "加一个",
    )
}
