package io.github.wisdomkm.loafledger.core.domain

data class ReplySpan(val text: String, val bold: Boolean)

sealed interface ReplyBlock {
    data class Heading(val spans: List<ReplySpan>) : ReplyBlock
    data class Bullet(val spans: List<ReplySpan>) : ReplyBlock
    data class Paragraph(val spans: List<ReplySpan>) : ReplyBlock
    data object Spacer : ReplyBlock
}

/** Bold, lists, and short headings in a shop reply. No Android types. */
object ReplyFormat {
    private val wrapped = Regex("^\\*\\*.+\\*\\*$")
    private val bullets = listOf("- ", "· ", "• ", "* ")

    fun parse(raw: String): List<ReplyBlock> {
        if (raw.isEmpty()) return emptyList()
        val blocks = ArrayList<ReplyBlock>()
        for (rawLine in raw.split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                blocks += ReplyBlock.Spacer
                continue
            }
            val body = bulletBody(line)
            val kind = when {
                body != null -> "bullet"
                isHeading(line) -> "heading"
                else -> "paragraph"
            }
            val spans = inline(body ?: line)
            if (spans.none { it.text.isNotEmpty() }) continue
            blocks += when (kind) {
                "bullet" -> ReplyBlock.Bullet(spans)
                "heading" -> ReplyBlock.Heading(spans)
                else -> ReplyBlock.Paragraph(spans)
            }
        }
        return blocks
    }

    private fun bulletBody(line: String): String? {
        val prefix = bullets.firstOrNull { line.startsWith(it) } ?: return null
        return line.substring(prefix.length)
    }

    private fun isHeading(line: String): Boolean {
        if (wrapped.matches(line)) return true
        val words = line.codePointCount(0, line.length)
        return words <= 16 && (line.endsWith("：") || line.endsWith(":"))
    }

    private fun inline(raw: String): List<ReplySpan> {
        val text = stripDangling(raw)
        val spans = ArrayList<ReplySpan>()
        val plain = StringBuilder()
        fun flush() {
            if (plain.isNotEmpty()) {
                spans += ReplySpan(plain.toString(), false)
                plain.clear()
            }
        }
        var index = 0
        while (index < text.length) {
            if (text.startsWith("**", index)) {
                val close = text.indexOf("**", index + 2)
                if (close < 0) {
                    plain.append(text.substring(index + 2).replace("*", ""))
                    break
                }
                flush()
                val inner = text.substring(index + 2, close)
                if (inner.isNotEmpty()) spans += ReplySpan(inner, true)
                index = close + 2
            } else {
                plain.append(text[index])
                index++
            }
        }
        flush()
        return spans
    }

    /** Drops an opening marker the stream has not closed yet, so a bare star does not flash. */
    private fun stripDangling(raw: String): String {
        var text = raw
        while (text.endsWith("*") && !closedTail(text)) {
            text = text.dropLast(if (text.endsWith("**")) 2 else 1)
        }
        return text
    }

    private fun closedTail(text: String): Boolean {
        if (!text.endsWith("**")) return false
        var open = false
        var index = 0
        while (index < text.length) {
            if (index + 1 < text.length && text[index] == '*' && text[index + 1] == '*') {
                open = !open
                index += 2
            } else {
                index++
            }
        }
        return !open
    }
}
