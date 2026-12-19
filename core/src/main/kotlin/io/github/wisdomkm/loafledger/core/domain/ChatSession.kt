package io.github.wisdomkm.loafledger.core.domain

data class SavedCard(
    val name: String,
    val expiry: String,
    val quantity: Int,
    val photo: String,
)

data class SavedMessage(
    val id: String,
    val mine: Boolean,
    val text: String,
    val thought: String,
    val cards: List<SavedCard>,
    val createdAtMillis: Long,
    val thoughtSeconds: Int = 0,
)

data class ChatSession(
    val id: String,
    val title: String,
    val updatedAtMillis: Long,
    val messages: List<SavedMessage>,
)

/** Saved chats. Titles and caps live here so the phone UI does not invent them. */
object ChatHistory {
    fun titleOf(messages: List<SavedMessage>): String {
        val first = messages.firstOrNull { it.mine }?.text?.trim().orEmpty()
        if (first.isEmpty()) return "新对话"
        val count = first.codePointCount(0, first.length)
        if (count <= 18) return first
        return first.substring(0, first.offsetByCodePoints(0, 18)) + "…"
    }

    fun trim(
        sessions: List<ChatSession>,
        maxSessions: Int = 30,
        maxMessages: Int = 60,
    ): List<ChatSession> {
        return sessions
            .sortedByDescending { it.updatedAtMillis }
            .take(maxSessions)
            .map { session ->
                val messages = session.messages.takeLast(maxMessages)
                session.copy(messages = messages, title = titleOf(messages))
            }
    }
}
