package io.github.wisdomkm.loafledger.core

import io.github.wisdomkm.loafledger.core.domain.AlarmGuide
import io.github.wisdomkm.loafledger.core.domain.PhoneBrand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmGuideTest {
    @Test
    fun xiaomiRedmiAndPocoShareOneList() {
        assertEquals(PhoneBrand.XIAOMI, AlarmGuide.detectBrand("Xiaomi", "Xiaomi"))
        assertEquals(PhoneBrand.XIAOMI, AlarmGuide.detectBrand("Xiaomi", "Redmi"))
        assertEquals(PhoneBrand.XIAOMI, AlarmGuide.detectBrand("POCO", "POCO"))
        val steps = AlarmGuide.steps(PhoneBrand.XIAOMI)
        assertTrue(steps.isNotEmpty())
        assertTrue(steps.any { it.contains("自启动") })
        assertTrue(steps.any { it.contains("锁屏显示") })
        assertTrue(steps.any { it.contains("允许响铃与振动") })
    }

    @Test
    fun oppoOnePlusAndRealmeShareOneList() {
        assertEquals(PhoneBrand.OPPO, AlarmGuide.detectBrand("OPPO", "OPPO"))
        assertEquals(PhoneBrand.OPPO, AlarmGuide.detectBrand("OnePlus", "OnePlus"))
        assertEquals(PhoneBrand.OPPO, AlarmGuide.detectBrand("realme", "realme"))
        val steps = AlarmGuide.steps(PhoneBrand.OPPO)
        assertTrue(steps.isNotEmpty())
        assertTrue(steps.any { it.contains("允许应用自启动") })
        assertTrue(steps.any { it.contains("横幅通知") })
        assertTrue(steps.any { it.contains("锁屏显示") })
    }

    @Test
    fun otherPhonesGetTheGenericList() {
        assertEquals(PhoneBrand.OTHER, AlarmGuide.detectBrand("Google", "Pixel"))
        assertEquals(PhoneBrand.OTHER, AlarmGuide.detectBrand("samsung", "samsung"))
        assertEquals(PhoneBrand.OTHER, AlarmGuide.detectBrand("", ""))
        val steps = AlarmGuide.steps(PhoneBrand.OTHER)
        assertTrue(steps.isNotEmpty())
        assertTrue(steps.any { it.contains("自启动") })
        assertTrue(steps.any { it.contains("电池优化") })
        assertTrue(steps.any { it.contains("悬浮通知") })
    }
}
