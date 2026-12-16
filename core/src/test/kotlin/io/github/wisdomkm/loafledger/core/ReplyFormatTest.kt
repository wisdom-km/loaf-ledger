package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.ReplyBlock
import io.github.wisdomkm.loafledger.core.domain.ReplyFormat
import io.github.wisdomkm.loafledger.core.domain.ReplySpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyFormatTest {
    @Test
    fun boldMarkersBecomeABoldSpan() {
        val blocks = ReplyFormat.parse("前面 **数字** 后面")
        val paragraph = blocks.single() as ReplyBlock.Paragraph
        assertEquals(
            listOf(
                ReplySpan("前面 ", false),
                ReplySpan("数字", true),
                ReplySpan(" 后面", false),
            ),
            paragraph.spans,
        )
    }

    @Test
    fun anUnclosedMarkerAtTheEndIsSwallowed() {
        val open = (ReplyFormat.parse("**加粗").single() as ReplyBlock.Paragraph).spans
        assertEquals(listOf(ReplySpan("加粗", false)), open)
        val tail = (ReplyFormat.parse("结论*").single() as ReplyBlock.Paragraph).spans
        assertEquals(listOf(ReplySpan("结论", false)), tail)
        val pair = (ReplyFormat.parse("结论**").single() as ReplyBlock.Paragraph).spans
        assertEquals(listOf(ReplySpan("结论", false)), pair)
        val stream = ReplyFormat.parse("**在架共 15").single() as ReplyBlock.Paragraph
        assertEquals("在架共 15", stream.spans.joinToString("") { it.text })
        assertFalse(stream.spans.any { it.text.contains("*") })
        assertTrue(stream.spans.none { it.bold })
    }

    @Test
    fun aWrappedLineIsAHeading() {
        val heading = ReplyFormat.parse("**今天要下架**").single() as ReplyBlock.Heading
        assertEquals(listOf(ReplySpan("今天要下架", true)), heading.spans)
    }

    @Test
    fun aShortColonLineIsAHeadingAndALongOneStaysAParagraph() {
        val short = ReplyFormat.parse("今天要下架：").single()
        assertTrue(short is ReplyBlock.Heading)
        val longLine = "这一行虽然以冒号结尾，但是已经超过十六个字："
        assertTrue(longLine.codePointCount(0, longLine.length) > 16)
        assertTrue(ReplyFormat.parse(longLine).single() is ReplyBlock.Paragraph)
        assertTrue(ReplyFormat.parse("Watch today:").single() is ReplyBlock.Heading)
    }

    @Test
    fun listPrefixesBecomeBullets() {
        val blocks = ReplyFormat.parse("- **桃李酵母面包** · 6 个\n· 第二\n• 第三\n* 第四")
        assertEquals(4, blocks.size)
        assertTrue(blocks.all { it is ReplyBlock.Bullet })
        val first = (blocks[0] as ReplyBlock.Bullet).spans
        assertEquals(ReplySpan("桃李酵母面包", true), first[0])
        assertEquals(" · 6 个", first[1].text)
        assertFalse(first[1].bold)
    }

    @Test
    fun aBlankLineBecomesASpacer() {
        val blocks = ReplyFormat.parse("上\n\n下")
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is ReplyBlock.Paragraph)
        assertEquals(ReplyBlock.Spacer, blocks[1])
        assertTrue(blocks[2] is ReplyBlock.Paragraph)
    }
}
