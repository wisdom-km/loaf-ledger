package io.github.wisdomkm.loafledger.core.domain

object NameText {
    fun normalize(raw: String): String = raw.trim().replace(Regex("""\s+"""), " ")
}
