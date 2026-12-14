package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate
import java.time.ZoneId

object ShelfBrief {
    fun text(
        sections: List<HomeSection>,
        today: LocalDate,
        soonDays: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val shown = sections.filter { it.batches.isNotEmpty() }
        if (shown.isEmpty()) return "架上没有货。"
        val days = SoonWindow.clean(soonDays)
        val overdue = count(shown, Due.OVERDUE)
        val dueToday = count(shown, Due.TODAY)
        val soon = count(shown, Due.SOON)
        val parts = mutableListOf<String>()
        if (overdue > 0) parts += "已经过期 $overdue 件"
        if (dueToday > 0) parts += "今天到期 $dueToday 件"
        if (soon > 0) parts += "$days 天内要到期 $soon 件"
        if (parts.isEmpty()) parts += "这些都还没到快要过期"
        val head = "今天是 $today。" + parts.joinToString("，") + "。"
        val body = shown.joinToString("\n\n") { section ->
            val lines = section.batches.joinToString("\n") { batch -> line(batch, zone) }
            section.due.shelfTitle() + "\n" + lines
        }
        val foot = "$days 天内算快要过期，再往后算未过期。"
        return head + "\n\n" + body + "\n\n" + foot
    }

    private fun count(sections: List<HomeSection>, due: Due): Int {
        return sections.firstOrNull { it.due == due }?.batches?.size ?: 0
    }

    private fun line(batch: StoredBatch, zone: ZoneId): String {
        val item = "· ${batch.productName} · ${batch.expiry} · ${batch.quantity}个"
        val at = batch.reminderAt ?: return item
        val local = at.atZone(zone)
        val clock = "%02d:%02d".format(local.hour, local.minute)
        return item + "\n· 提醒 ${local.monthValue}月${local.dayOfMonth}日 $clock"
    }
}
