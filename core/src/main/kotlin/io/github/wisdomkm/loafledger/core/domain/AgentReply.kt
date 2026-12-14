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

data class AgentTurn(val say: String, val actions: List<AgentAction>)

object AgentReply {
    private val say = Regex(""""say"\s*:\s*"((?:\\.|[^"\\])*)"""")
    private val action = Regex("""\{[^{}]*"op"\s*:\s*"[^"]+"[^{}]*\}""")
    private val op = Regex(""""op"\s*:\s*"([^"]+)"""")
    private val id = Regex(""""batch_id"\s*:\s*"([^"]*)"""")
    private val name = Regex(""""name"\s*:\s*"((?:\\.|[^"\\])*)"""")
    private val at = Regex(""""at"\s*:\s*"([^"]*)"""")
    private val quantity = Regex(""""quantity"\s*:\s*(\d+)""")
    private val expiry = Regex(""""expiry"\s*:\s*"([^"]*)"""")
    private val to = Regex(""""to"\s*:\s*"((?:\\.|[^"\\])*)"""")

    fun parse(content: String): AgentTurn {
        val text = say.find(content)?.groupValues?.get(1)?.let(::unescape)
        val actions = action.findAll(content).map { block ->
            val raw = block.value
            AgentAction(
                op = op.find(raw)?.groupValues?.get(1).orEmpty(),
                batchId = id.find(raw)?.groupValues?.get(1).orEmpty(),
                name = name.find(raw)?.groupValues?.get(1)?.let(::unescape).orEmpty(),
                at = at.find(raw)?.groupValues?.get(1).orEmpty(),
                quantity = quantity.find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: -1,
                expiry = expiry.find(raw)?.groupValues?.get(1).orEmpty(),
                to = to.find(raw)?.groupValues?.get(1)?.let(::unescape).orEmpty(),
            )
        }.filter { it.op.isNotBlank() }.toList()
        if (text == null) return AgentTurn(content.trim(), emptyList())
        return AgentTurn(text, actions)
    }

    /** Shop speech. Batch ids and action names stay out of the bubble. */
    fun plain(say: String): String {
        val labeled = Regex("(?i)id\\s*[=:：]\\s*[0-9a-fA-F-]+")
        val uuid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        val keys = Regex(
            "(?i)\\b(batch_id|set_reminder|clear_reminder|set_quantity|set_soon_days|set_expiry|add_date|rename|remove)\\b",
        )
        return say
            .replace(labeled, "")
            .replace(uuid, "")
            .replace(keys, "")
            .replace(Regex("[（(]\\s*[）)]"), "")
            .replace(Regex("[ \\t]{2,}"), " ")
            .lines()
            .joinToString("\n") { it.trim() }
            .trim()
            .trim('，', ',', '、', ' ')
    }

    private fun unescape(value: String): String {
        return value.replace("\\\"", "\"").replace("\\n", "\n")
    }
}
