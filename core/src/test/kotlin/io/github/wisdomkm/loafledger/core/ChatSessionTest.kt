package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.ChatHistory
import io.github.wisdomkm.loafledger.core.domain.ChatSession
import io.github.wisdomkm.loafledger.core.domain.SavedMessage
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatSessionTest {
    @Test
    fun titleUsesTheFirstQuestion() {
        val messages = listOf(
            message(false, "先别用这句"),
            message(true, "  今天哪些要下架？  "),
            message(true, "下一句不该当标题"),
        )
        assertEquals("今天哪些要下架？", ChatHistory.titleOf(messages))
        assertEquals("新对话", ChatHistory.titleOf(listOf(message(false, "只有回答"))))
        assertEquals("新对话", ChatHistory.titleOf(emptyList()))
    }

    @Test
    fun titleAddsAnEllipsisAfterEighteenCharacters() {
        val exact = "123456789012345678"
        assertEquals(18, exact.length)
        assertEquals(exact, ChatHistory.titleOf(listOf(message(true, exact))))
        val wide = "一二三四五六七八九十一二三四五六七八九"
        assertEquals(19, wide.codePointCount(0, wide.length))
        assertEquals("一二三四五六七八九十一二三四五六七八…", ChatHistory.titleOf(listOf(message(true, wide))))
    }

    @Test
    fun trimKeepsTheNewestSessionsAndTheLatestMessages() {
        val sessions = (1..31).map { index ->
            session(
                id = "s$index",
                at = index.toLong(),
                messages = List(61) { message(true, "m$index-$it", it.toLong()) },
            )
        }
        val kept = ChatHistory.trim(sessions)
        assertEquals(30, kept.size)
        assertEquals("s31", kept.first().id)
        assertEquals("s2", kept.last().id)
        assertEquals((31L downTo 2L).toList(), kept.map { it.updatedAtMillis })
        val messages = kept.first().messages
        assertEquals(60, messages.size)
        assertEquals("m31-1", messages.first().text)
        assertEquals("m31-60", messages.last().text)
        assertEquals("m31-1", kept.first().title)
    }

    private fun message(mine: Boolean, text: String, at: Long = 0): SavedMessage {
        return SavedMessage(
            id = "$mine-$text",
            mine = mine,
            text = text,
            thought = "",
            cards = emptyList(),
            createdAtMillis = at,
        )
    }

    private fun session(id: String, at: Long, messages: List<SavedMessage>): ChatSession {
        return ChatSession(id = id, title = "待定", updatedAtMillis = at, messages = messages)
    }
}
