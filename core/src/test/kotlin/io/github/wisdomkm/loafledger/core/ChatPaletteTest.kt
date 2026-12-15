package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.ChatPalette
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatPaletteTest {
    @Test
    fun cleanUserKeepsAKnownPreset() {
        assertEquals("blue", ChatPalette.cleanUser("blue"))
        assertEquals("晴蓝", ChatPalette.userName("blue"))
    }

    @Test
    fun cleanUserFallsBackWhenTheValueIsMissingOrUnknown() {
        assertEquals("apricot", ChatPalette.cleanUser(null))
        assertEquals("apricot", ChatPalette.cleanUser(""))
        assertEquals("apricot", ChatPalette.cleanUser("purple"))
        assertEquals("暖杏", ChatPalette.userName("purple"))
    }

    @Test
    fun cleanReplyKeepsAKnownPreset() {
        assertEquals("gray", ChatPalette.cleanReply("gray"))
        assertEquals("浅灰", ChatPalette.replyName("gray"))
    }

    @Test
    fun cleanReplyFallsBackWhenTheValueIsMissingOrUnknown() {
        assertEquals("card", ChatPalette.cleanReply(null))
        assertEquals("card", ChatPalette.cleanReply(" "))
        assertEquals("card", ChatPalette.cleanReply("neon"))
        assertEquals("暖白", ChatPalette.replyName(null))
    }
}
