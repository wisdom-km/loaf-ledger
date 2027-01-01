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

    @Test
    fun numberedLinesKeepTheIndexAndTheBoldName() {
        val blocks = ReplyFormat.parse("1. 先处理 **桃李酵母面包**\n2、再盘点库存")
        val first = blocks[0] as ReplyBlock.Numbered
        val second = blocks[1] as ReplyBlock.Numbered
        assertEquals("1", first.number)
        assertEquals(ReplySpan("先处理 ", false), first.spans[0])
        assertEquals(ReplySpan("桃李酵母面包", true), first.spans[1])
        assertEquals("2", second.number)
        assertEquals(listOf(ReplySpan("再盘点库存", false)), second.spans)
    }

    @Test
    fun aDecimalAtTheStartStaysAParagraph() {
        val block = ReplyFormat.parse("12.21 有 2 个到期").single()
        assertTrue(block is ReplyBlock.Paragraph)
    }

    @Test
    fun aChineseMarkAndASpacedDotStayNumbered() {
        val chinese = ReplyFormat.parse("1、先下架").single() as ReplyBlock.Numbered
        val dotted = ReplyFormat.parse("1. 先下架").single() as ReplyBlock.Numbered
        assertEquals("1", chinese.number)
        assertEquals(listOf(ReplySpan("先下架", false)), chinese.spans)
        assertEquals("1", dotted.number)
        assertEquals(listOf(ReplySpan("先下架", false)), dotted.spans)
    }

    @Test
    fun aQuoteARuleAndAHashHeadingStayStructured() {
        val quote = ReplyFormat.parse("> 今晚 21:00 有 **2 种** 要下架").single() as ReplyBlock.Quote
        assertEquals(ReplySpan("今晚 21:00 有 ", false), quote.spans[0])
        assertEquals(ReplySpan("2 种", true), quote.spans[1])
        assertEquals(ReplyBlock.Divider, ReplyFormat.parse("---").single())
        val heading = ReplyFormat.parse("### 烘焙面包（13种 · 32个）").single() as ReplyBlock.Heading
        assertEquals(listOf(ReplySpan("烘焙面包（13种 · 32个）", false)), heading.spans)
        assertFalse(heading.spans.any { it.text.contains("#") })
    }

    @Test
    fun twoBoldPhrasesInOneLineStayAParagraph() {
        val paragraph = ReplyFormat.parse("**桃李酵母面包** 1个，**明天到期**").single() as ReplyBlock.Paragraph
        val bold = paragraph.spans.filter { it.bold }
        assertEquals(listOf("桃李酵母面包", "明天到期"), bold.map { it.text })
    }

    @Test
    fun repeatedBlankLinesCollapseToOneSpacer() {
        val blocks = ReplyFormat.parse("上\n\n\n\n下")
        assertEquals(3, blocks.size)
        assertEquals(ReplyBlock.Spacer, blocks[1])
    }

    @Test
    fun plainTextDropsMarkdownSymbolsAndKeepsListsOnSingleLines() {
        val raw = "**在架 2 种**\n\n### 烘焙面包\n- **桃李酵母面包** · 6个\n1. 先处理 **明天到期**\n\n---\n> 记得今晚 21:00 检查。"
        val expected = "在架 2 种\n\n烘焙面包\n• 桃李酵母面包 · 6个\n1. 先处理 明天到期\n\n———\n记得今晚 21:00 检查。"
        assertEquals(expected, ReplyFormat.plainText(raw))
    }
}
