package io.github.wisdomkm.loafledger.core.domain

enum class PhoneBrand { XIAOMI, OPPO, OTHER }

/** Which phone family this is, and the settings a shop owner has to open. No Android types. */
object AlarmGuide {
    fun detectBrand(manufacturer: String, brand: String): PhoneBrand {
        val text = "${manufacturer.lowercase()} ${brand.lowercase()}"
        return when {
            listOf("xiaomi", "redmi", "poco").any { text.contains(it) } -> PhoneBrand.XIAOMI
            listOf("oppo", "oneplus", "realme").any { text.contains(it) } -> PhoneBrand.OPPO
            else -> PhoneBrand.OTHER
        }
    }

    fun steps(brand: PhoneBrand): List<String> = when (brand) {
        PhoneBrand.XIAOMI -> listOf(
            "「自启动」设为允许。",
            "「省电策略」选「无限制」。",
            "「其他权限」里打开「锁屏显示」和「后台弹出界面」。",
            "「通知管理」里打开「锁屏通知」「悬浮通知」「允许响铃与振动」。",
        )
        PhoneBrand.OPPO -> listOf(
            "「耗电管理」里打开「允许完全后台行为」和「允许应用自启动」。",
            "「通知管理」里打开「锁屏通知」「横幅通知」「铃声与振动」。",
            "若有「悬浮窗 / 锁屏显示」单独开关，一并打开。",
        )
        PhoneBrand.OTHER -> listOf(
            "允许自启动。",
            "电池优化选无限制。",
            "打开锁屏通知和悬浮通知。",
        )
    }
}
