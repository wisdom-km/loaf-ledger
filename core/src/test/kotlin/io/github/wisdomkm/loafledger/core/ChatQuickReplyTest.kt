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

    @Test
    fun aConfirmAnsweringAnAssistantQuestionStaysOnTheModelPath() {
        assertNull(ChatQuickReply.replyOf("好", "明天到期的桃李面包要现在下架吗？"))
        assertNull(ChatQuickReply.replyOf("可以", "要不要帮你改到今晚 21:00 提醒?"))
        assertNull(ChatQuickReply.replyOf("行", "桃李面包有两批：2026-12-21、2026-12-25。说一下是哪一天。"))
        assertEquals("好，有需要随时叫我。", ChatQuickReply.replyOf("好", "已下架 2026-12-21 到期的桃李面包。"))
        assertEquals("不客气，有需要随时叫我。", ChatQuickReply.replyOf("谢谢", "还有别的需要我查吗？"))
    }
}
