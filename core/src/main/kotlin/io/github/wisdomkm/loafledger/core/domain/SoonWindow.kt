package io.github.wisdomkm.loafledger.core.domain

object SoonWindow {
    const val DEFAULT = 3
    const val MAX = 30

    fun clean(days: Int): Int = days.coerceIn(1, MAX)

    /** The window the owner asked for, or null when the sentence is not about that setting. */
    fun asked(text: String): Int? {
        val raw = text.trim()
        if (raw.isEmpty()) return null
        val aboutWindow = raw.contains("快要过期") || raw.contains("临期") ||
            raw.contains("天内") || raw.contains("天以内") || raw.contains("天之内")
        val setting = raw.contains("算") || raw.contains("改") || raw.contains("设") || raw.contains("调")
        if (!aboutWindow || !setting) return null
        val token = dayCount.find(raw)?.groupValues?.get(1) ?: return null
        return number(token)
    }

    private fun number(token: String): Int? {
        token.toIntOrNull()?.let { return it }
        return chinese(token)
    }

    private fun chinese(token: String): Int? {
        if (token.isEmpty() || token.length > 3) return null
        if (token == "十") return 10
        if (token.length == 1) return digit[token[0]]
        val ten = token.indexOf('十')
        if (ten < 0) return null
        val tens = if (ten == 0) 1 else digit[token[0]] ?: return null
        val ones = if (ten == token.lastIndex) 0 else digit[token[ten + 1]] ?: return null
        return tens * 10 + ones
    }

    private val digit = mapOf(
        '零' to 0,
        '一' to 1,
        '二' to 2,
        '两' to 2,
        '三' to 3,
        '四' to 4,
        '五' to 5,
        '六' to 6,
        '七' to 7,
        '八' to 8,
        '九' to 9,
    )

    private val dayCount = Regex("""(\d{1,3}|[零一二两三四五六七八九十]{1,3})\s*天""")
}
