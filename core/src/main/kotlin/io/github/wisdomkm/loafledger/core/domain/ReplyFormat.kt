package io.github.wisdomkm.loafledger.core.domain

data class ReplySpan(val text: String, val bold: Boolean)

sealed interface ReplyBlock {
    data class Heading(val spans: List<ReplySpan>) : ReplyBlock
    data class Bullet(val spans: List<ReplySpan>) : ReplyBlock
    data class Numbered(val number: String, val spans: List<ReplySpan>) : ReplyBlock
    data class Quote(val spans: List<ReplySpan>) : ReplyBlock
    data class Paragraph(val spans: List<ReplySpan>) : ReplyBlock
    data object Divider : ReplyBlock
    data object Spacer : ReplyBlock
}

/** Bold, lists, quotes, and short headings in a shop reply. No Android types. */
object ReplyFormat {
    private val numbered = Regex("""^(\d{1,2})(?:\.\s+|[、)]\s*)(.+)$""")
    private val hashes = Regex("""^#{1,3}\s+(.+)$""")
    private val bullets = listOf("- ", "· ", "• ", "* ")

    fun parse(raw: String): List<ReplyBlock> {
        if (raw.isEmpty()) return emptyList()
        val blocks = ArrayList<ReplyBlock>()
        for (rawLine in raw.split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                if (blocks.lastOrNull() != ReplyBlock.Spacer) blocks += ReplyBlock.Spacer
                continue
            }
            val block = blockOf(line) ?: continue
            blocks += block
        }
        return blocks
    }

    /** Clean plain text for one-tap clipboard copy: no ** / ### markers, bullets stay single-line. */
    fun plainText(raw: String): String {
        val blocks = parse(raw)
        if (blocks.isEmpty()) return raw.trim()
        val lines = ArrayList<String>(blocks.size)
        for (block in blocks) {
            when (block) {
                ReplyBlock.Spacer -> if (lines.isNotEmpty() && lines.last().isNotEmpty()) lines += ""
                ReplyBlock.Divider -> lines += "———"
                is ReplyBlock.Heading -> lines += joined(block.spans)
                is ReplyBlock.Bullet -> lines += "• ${joined(block.spans)}"
                is ReplyBlock.Numbered -> lines += "${block.number}. ${joined(block.spans)}"
                is ReplyBlock.Quote -> lines += joined(block.spans)
                is ReplyBlock.Paragraph -> lines += joined(block.spans)
            }
        }
        while (lines.isNotEmpty() && lines.last().isEmpty()) lines.removeAt(lines.lastIndex)
        return lines.joinToString("\n")
    }

    private fun joined(spans: List<ReplySpan>): String = spans.joinToString("") { it.text }

    private fun blockOf(line: String): ReplyBlock? {
        if (line == "---" || line == "***" || line == "———") return ReplyBlock.Divider
        quoteBody(line)?.let { return spanned(it) { ReplyBlock.Quote(it) } }
        numbered.matchEntire(line)?.let { match ->
            return spanned(match.groupValues[2]) { ReplyBlock.Numbered(match.groupValues[1], it) }
        }
        bulletBody(line)?.let { return spanned(it) { ReplyBlock.Bullet(it) } }
        hashes.matchEntire(line)?.let { return spanned(it.groupValues[1]) { ReplyBlock.Heading(it) } }
        return spanned(line) { spans ->
            if (isHeading(line)) ReplyBlock.Heading(spans) else ReplyBlock.Paragraph(spans)
        }
    }

    private fun spanned(body: String, wrap: (List<ReplySpan>) -> ReplyBlock): ReplyBlock? {
        val spans = inline(body)
        if (spans.none { it.text.isNotEmpty() }) return null
        return wrap(spans)
    }

    private fun quoteBody(line: String): String? {
        val mark = when {
            line.startsWith(">") -> ">"
            line.startsWith("＞") -> "＞"
            else -> return null
        }
        return line.removePrefix(mark).trimStart()
    }

    private fun bulletBody(line: String): String? {
        val prefix = bullets.firstOrNull { line.startsWith(it) } ?: return null
        return line.substring(prefix.length)
    }

    private fun isHeading(line: String): Boolean {
        if (isWrappedHeading(line)) return true
        val words = line.codePointCount(0, line.length)
        return words <= 16 && (line.endsWith("：") || line.endsWith(":"))
    }

    private fun isWrappedHeading(line: String): Boolean {
        return line.startsWith("**") &&
            line.endsWith("**") &&
            line.length > 4 &&
            line.indexOf("**", 2) == line.length - 2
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
