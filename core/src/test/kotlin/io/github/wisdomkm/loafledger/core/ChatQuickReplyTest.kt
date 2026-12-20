package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.ChatQuickReply
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatQuickReplyTest {
    @Test
    fun aBareAcknowledgementGetsTheShortReply() {
        assertEquals("好，有需要随时叫我。", ChatQuickReply.replyOf("好"))
        assertEquals("好，有需要随时叫我。", ChatQuickReply.replyOf("好的！"))
        assertEquals("好，有需要随时叫我。", ChatQuickReply.replyOf("收到。"))
        assertEquals("好，有需要随时叫我。", ChatQuickReply.replyOf("OK~"))
    }

    @Test
    fun aBareThanksGetsTheShortReply() {
        assertEquals("不客气，有需要随时叫我。", ChatQuickReply.replyOf("谢谢"))
    }

    @Test
    fun extraWordsStayOnTheModelPath() {
        assertNull(ChatQuickReply.replyOf("好，把桃李酵母面包下架"))
        assertNull(ChatQuickReply.replyOf("好的帮我查库存"))
        assertNull(ChatQuickReply.replyOf("今天有哪些商品要过期"))
    }
}
