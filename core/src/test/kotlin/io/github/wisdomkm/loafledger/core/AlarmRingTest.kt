package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.AlarmRing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmRingTest {
    @Test
    fun aTestAlarmCannotSnooze() {
        assertFalse(AlarmRing.canSnooze(wave = 0, againTimes = 3, testOnly = true))
    }

    @Test
    fun snoozeStopsOnceTheNextWaveWouldPassTheLimit() {
        assertTrue(AlarmRing.canSnooze(wave = 0, againTimes = 3, testOnly = false))
        assertTrue(AlarmRing.canSnooze(wave = 1, againTimes = 3, testOnly = false))
        assertFalse(AlarmRing.canSnooze(wave = 2, againTimes = 3, testOnly = false))
        assertFalse(AlarmRing.canSnooze(wave = 0, againTimes = 1, testOnly = false))
    }

    @Test
    fun titlesStayShort() {
        assertEquals("测试闹钟", AlarmRing.title(testOnly = true))
        assertEquals("到期提醒", AlarmRing.title(testOnly = false))
    }

    @Test
    fun summaryUsesTheFirstLineAndACount() {
        assertEquals("测试闹钟", AlarmRing.summary(emptyList(), testOnly = true))
        assertEquals("测试闹钟：亮屏", AlarmRing.summary(listOf("测试闹钟：亮屏"), testOnly = true))
        assertEquals("有商品到了下架时间", AlarmRing.summary(emptyList(), testOnly = false))
        assertEquals("南山蛋糕，3 个需要下架", AlarmRing.summary(listOf("南山蛋糕，3 个需要下架"), testOnly = false))
        assertEquals(
            "南山蛋糕，3 个需要下架 等 2 条",
            AlarmRing.summary(listOf("南山蛋糕，3 个需要下架", "荔枝面包，1 个需要下架"), testOnly = false),
        )
    }

    @Test
    fun missedTextNamesHowManyWereLeft() {
        assertEquals("刚才的提醒响过了，没有人关掉。", AlarmRing.missedText(emptyList()))
        assertEquals("错过了：南山蛋糕，3 个需要下架", AlarmRing.missedText(listOf("南山蛋糕，3 个需要下架")))
        assertEquals(
            "错过了 2 条，第一条是：南山蛋糕，3 个需要下架",
            AlarmRing.missedText(listOf("南山蛋糕，3 个需要下架", "荔枝面包，1 个需要下架")),
        )
    }
}
