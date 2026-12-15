package io.github.wisdomkm.loafledger.core.domain

/** Short shelf numbers for the model. A real id that was not shortened is left as-is. */
class ShelfCodes {
    private val realByShort = linkedMapOf<String, String>()

    fun label(realId: String): String {
        val known = realByShort.entries.firstOrNull { it.value == realId }?.key
        if (known != null) return known
        val next = (realByShort.size + 1).toString()
        realByShort[next] = realId
        return next
    }

    fun resolve(token: String): String {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return trimmed
        val bare = trimmed.removePrefix("#").replace(Regex("(?i)^id\\s*[=:：]\\s*"), "").trim()
        if (bare.isEmpty()) return trimmed
        return realByShort[bare] ?: trimmed
    }
}
