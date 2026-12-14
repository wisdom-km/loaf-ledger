package io.github.wisdomkm.loafledger.core.domain

object NameText {
    fun normalize(raw: String): String = raw.trim().replace(Regex("""\s+"""), " ")
}

object KnownNames {
    private val trailer = Regex("""(饮料|食品|罐装|瓶装|袋装|盒装|[罐瓶盒袋])+$""")

    fun prefer(read: String, known: List<String>): String {
        val name = NameText.normalize(read)
        if (name.isEmpty()) return name
        val stored = known.map { NameText.normalize(it) }.filter { it.isNotEmpty() }.distinct()
        match(squash(name), stored)?.let { return it }
        val peeled = trailer.replace(squash(name), "")
        if (peeled.length >= 2 && peeled != squash(name)) {
            match(peeled, stored)?.let { return it }
        }
        return name
    }

    private fun match(squashed: String, stored: List<String>): String? {
        return stored.lastOrNull { squash(it) == squashed }
    }

    private fun squash(value: String): String = value.replace(" ", "")
}
