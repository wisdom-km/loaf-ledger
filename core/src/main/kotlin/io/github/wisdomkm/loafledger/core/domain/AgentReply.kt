package io.github.wisdomkm.loafledger.core.domain

data class AgentAction(
    val op: String,
    val batchId: String = "",
    val name: String = "",
    val at: String = "",
    val quantity: Int = -1,
    val expiry: String = "",
    val to: String = "",
)

data class AgentTurn(
    val say: String,
    val actions: List<AgentAction>,
    val show: List<String> = emptyList(),
    val truncated: Boolean = false,
)

object AgentReply {
    private val say = Regex(""""say"\s*:\s*"((?:\\.|[^"\\])*)"""")
    private val shown = Regex(""""show"\s*:\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL)
    private val action = Regex("""\{[^{}]*"op"\s*:\s*"[^"]+"[^{}]*\}""")
    private val op = Regex(""""op"\s*:\s*"([^"]+)"""")
    private val id = Regex(""""batch_id"\s*:\s*(?:"([^"]*)"|(\d+))""")
    private val showToken = Regex(""""([^"\\]*)"|(\d+)""")
    private val name = Regex(""""name"\s*:\s*"((?:\\.|[^"\\])*)"""")
    private val at = Regex(""""at"\s*:\s*"([^"]*)"""")
    private val quantity = Regex(""""quantity"\s*:\s*(\d+)""")
    private val expiry = Regex(""""expiry"\s*:\s*"([^"]*)"""")
    private val to = Regex(""""to"\s*:\s*"((?:\\.|[^"\\])*)"""")
    private val sayMarker = Regex(""""say"\s*:\s*"""")
    private val labeledId = Regex("(?i)id\\s*[=:：]\\s*[0-9a-fA-F-]+")
    private val uuid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    private val actionKeys = Regex(
        "(?i)\\b(batch_id|set_reminder|clear_reminder|set_quantity|set_soon_days|set_expiry|add_date|rename|remove)\\b",
    )
    private val emptyParens = Regex("[（(]\\s*[）)]")
    private val wideSpace = Regex("[ \\t]{2,}")

    fun parse(content: String): AgentTurn {
        val closed = say.find(content)?.groupValues?.get(1)?.let(::unescape)
        val ids = showIds(content)
        if (closed != null) return AgentTurn(closed, actionsIn(content), ids, truncated = false)
        val marker = sayMarker.find(content) ?: return AgentTurn(content.trim(), emptyList(), ids, truncated = false)
        return AgentTurn(openText(content.substring(marker.range.last + 1)), emptyList(), ids, truncated = true)
    }

    private fun actionsIn(content: String): List<AgentAction> {
        return action.findAll(content).map { block ->
            val raw = block.value
            AgentAction(
                op = op.find(raw)?.groupValues?.get(1).orEmpty(),
                batchId = id.find(raw)?.let { found ->
                    found.groupValues[1].ifBlank { found.groupValues[2] }
                }.orEmpty(),
                name = name.find(raw)?.groupValues?.get(1)?.let(::unescape).orEmpty(),
                at = at.find(raw)?.groupValues?.get(1).orEmpty(),
                quantity = quantity.find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: -1,
                expiry = expiry.find(raw)?.groupValues?.get(1).orEmpty(),
                to = to.find(raw)?.groupValues?.get(1)?.let(::unescape).orEmpty(),
            )
        }.filter { it.op.isNotBlank() }.toList()
    }

    private fun showIds(content: String): List<String> {
        val body = shown.find(content)?.groupValues?.get(1) ?: return emptyList()
        return showToken.findAll(body).map { found ->
            found.groupValues[1].ifEmpty { found.groupValues[2] }.trim()
        }.filter { it.isNotEmpty() }.toList()
    }

    /** The answer text so far, even when the JSON quote is still open. */
    fun saySoFar(content: String): String {
        val closed = say.find(content)?.groupValues?.get(1)?.let(::unescape)
        if (closed != null) return plain(closed)
        val found = sayMarker.find(content) ?: return ""
        return plain(openText(content.substring(found.range.last + 1)))
    }

    /** Text inside a `"say":"...` quote, including one the model never closed. */
    private fun openText(raw: String): String {
        val encoded = StringBuilder()
        var index = 0
        while (index < raw.length) {
            val char = raw[index]
            if (char == '\\') {
                if (index + 1 >= raw.length) break
                encoded.append('\\').append(raw[index + 1])
                index += 2
                continue
            }
            if (char == '"') break
            encoded.append(char)
            index++
        }
        return unescape(encoded.toString())
    }

    /** Shop speech. Batch ids and action names stay out of the bubble. */
    fun plain(say: String): String {
        return say
            .replace(labeledId, "")
            .replace(uuid, "")
            .replace(actionKeys, "")
            .replace(emptyParens, "")
            .replace(wideSpace, " ")
            .lines()
            .joinToString("\n") { it.trim() }
            .trim()
            .trim('，', ',', '、', ' ')
    }

    internal fun unescape(value: String): String {
        val out = StringBuilder()
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char == '\\' && index + 1 < value.length) {
                val next = value[index + 1]
                if (next == 'u' && index + 5 < value.length) {
                    val hex = value.substring(index + 2, index + 6)
                    val code = hex.toIntOrNull(16)
                    if (code != null) {
                        out.append(code.toChar())
                        index += 6
                        continue
                    }
                }
                out.append(escaped(next))
                index += 2
                continue
            }
            out.append(char)
            index++
        }
        return out.toString()
    }

    private fun escaped(next: Char): Char = when (next) {
        'n' -> '\n'
        't' -> '\t'
        'r' -> '\r'
        else -> next
    }
}
