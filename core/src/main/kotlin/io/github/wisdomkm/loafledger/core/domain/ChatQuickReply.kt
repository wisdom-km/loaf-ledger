package io.github.wisdomkm.loafledger.core.domain

/** Whole-sentence acknowledgements. Anything with extra words stays null. */
object ChatQuickReply {
    private val confirm = setOf(
        "好", "好的", "好嘞", "好哒", "行", "行吧", "嗯", "嗯嗯",
        "收到", "知道了", "明白了", "了解", "可以", "没问题", "ok", "okay",
    )
    private val thanks = setOf("谢谢", "多谢", "感谢", "谢谢你", "辛苦了", "thanks", "thank you")
    private val tail = charArrayOf('。', '！', '？', '!', '?', '.', '，', ',', '～', '~', '、', ' ')

    fun replyOf(input: String): String? {
        val key = normalize(input)
        return when {
            key in confirm -> "好，有需要随时叫我。"
            key in thanks -> "不客气，有需要随时叫我。"
            else -> null
        }
    }

    private fun normalize(input: String): String {
        var text = input.trim().lowercase()
        while (text.isNotEmpty() && text.last() in tail) {
            text = text.dropLast(1).trimEnd()
        }
        return text
    }
}
