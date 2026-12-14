package io.github.wisdomkm.loafledger.assistant

import io.github.wisdomkm.loafledger.adapters.ShopClock
import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.domain.AgentAction
import io.github.wisdomkm.loafledger.core.domain.AgentReply
import io.github.wisdomkm.loafledger.core.domain.HomeBoard
import io.github.wisdomkm.loafledger.core.domain.ShelfBrief
import io.github.wisdomkm.loafledger.core.domain.ShelfQuestion
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.SoonWindow
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.domain.shelfTitle
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

class ShelfTalk(private val graph: AppGraph) {
    suspend fun turn(history: List<Pair<Boolean, String>>, focus: String?): String {
        val last = history.lastOrNull { it.first }?.second?.trim().orEmpty()
        val today = LocalDate.now()
        val requested = SoonWindow.asked(last)
        if (requested != null) {
            if (requested !in 1..SoonWindow.MAX) return "天数用 1 到 ${SoonWindow.MAX}。"
            graph.settings.writeSoonDays(requested)
            return "好。以后 $requested 天内算快要过期，再往后算未过期。\n\n" + brief(today, requested)
        }
        val soon = graph.settings.readSoonDays()
        if (ShelfQuestion.lists(last) && !ShelfQuestion.changes(last)) {
            return brief(today, soon)
        }
        val settings = graph.settings.read()
        if (!settings.ready) return "先到右上角的设置里填写火山引擎。"
        val rows = graph.store.all().filter { it.status == ShelfStatus.ON_SHELF }
        val requestId = UUID.randomUUID().toString()
        val raw = graph.reader.complete(prompt(history, focus, rows, today, soon), requestId)
        if (raw.isBlank()) return "这次没有连上。可以过一会儿再问。编号 $requestId"
        val turn = AgentReply.parse(raw)
        val clock = graph.settings.readClock()
        val notes = apply(turn.actions, rows, requestId, clock)
        graph.logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "agent_done",
                requestId = requestId,
                module = "agent",
                fields = mapOf("actions" to turn.actions.size.toString()),
            ),
        )
        if (ShelfQuestion.lists(last)) {
            val days = graph.settings.readSoonDays()
            val tail = brief(today, days)
            return if (notes.isNotEmpty()) notes.joinToString("\n") + "\n\n" + tail else tail
        }
        val spoken = AgentReply.plain(turn.say)
        return when {
            spoken.isNotBlank() -> spoken
            notes.isNotEmpty() -> notes.joinToString("\n")
            else -> "好。"
        }
    }

    private suspend fun brief(today: LocalDate, soonDays: Int): String {
        return ShelfBrief.text(HomeBoard.sections(graph.store.all(), today, soonDays), today, soonDays)
    }

    private suspend fun apply(
        actions: List<AgentAction>,
        rows: List<StoredBatch>,
        requestId: String,
        clock: ShopClock,
    ): List<String> {
        val notes = mutableListOf<String>()
        actions.forEach { action ->
            if (action.op == "set_soon_days") {
                if (action.quantity !in 1..SoonWindow.MAX) {
                    notes += "天数用 1 到 ${SoonWindow.MAX}。"
                } else {
                    graph.settings.writeSoonDays(action.quantity)
                    notes += "以后 ${action.quantity} 天内算快要过期。"
                }
                return@forEach
            }
            val batch = find(rows, action) ?: run {
                notes += "没有找到要改的那一批。"
                return@forEach
            }
            when (action.op) {
                "set_reminder" -> {
                    val at = parseAt(action.at)
                    if (at == null) {
                        notes += "时间没看懂，没有改 ${batch.productName}。"
                    } else {
                        val sound = if (batch.reminderAt != null) batch.reminderSound else clock.sound
                        val vibrate = if (batch.reminderAt != null) batch.reminderVibrate else clock.vibrate
                        graph.shelf.setReminder(batch.id, at, requestId, sound, vibrate)
                        notes += "已记下${batch.productName}的提醒。"
                    }
                }
                "clear_reminder" -> {
                    graph.shelf.setReminder(batch.id, null, requestId, batch.reminderSound, batch.reminderVibrate)
                    notes += "已去掉 ${batch.productName} 的提醒。"
                }
                "set_quantity" -> {
                    if (action.quantity <= 0) {
                        graph.shelf.markRemoved(batch.id, requestId)
                        notes += "${batch.productName} 已从架上拿掉。"
                    } else {
                        val reason = graph.shelf.setQuantity(batch.id, action.quantity, requestId)
                        notes += if (reason == null) "${batch.productName} 现在是 ${action.quantity} 个。" else "个数没有改成。"
                    }
                }
                "remove" -> {
                    graph.shelf.markRemoved(batch.id, requestId)
                    notes += "${batch.productName} 已从架上拿掉。"
                }
            }
        }
        return notes
    }

    private fun find(rows: List<StoredBatch>, action: AgentAction): StoredBatch? {
        rows.firstOrNull { it.id == action.batchId }?.let { return it }
        val named = rows.filter { it.productName == action.name }
        return named.singleOrNull()
    }

    private fun parseAt(text: String): Instant? {
        val cleaned = text.trim().replace(" ", "T")
        val local = runCatching { LocalDateTime.parse(cleaned) }.getOrNull() ?: return null
        return local.atZone(ZoneId.systemDefault()).toInstant()
    }

    private fun prompt(
        history: List<Pair<Boolean, String>>,
        focus: String?,
        rows: List<StoredBatch>,
        today: LocalDate,
        soonDays: Int,
    ): String {
        val shelf = if (rows.isEmpty()) {
            "现在架上没有货。"
        } else {
            rows.joinToString("\n") { row ->
                val reminder = row.reminderAt?.atZone(ZoneId.systemDefault())?.toLocalDateTime()?.toString() ?: "无"
                val status = HomeBoard.dueOf(row.expiry, today, soonDays).shelfTitle()
                "id=${row.id} 名称=${row.productName} 到期=${row.expiry} 状态=$status 个数=${row.quantity} 提醒=$reminder"
            }
        }
        val looking = if (focus.isNullOrBlank()) "没有特别盯着某一件。" else "用户正在看：$focus"
        val talk = history.takeLast(8).joinToString("\n") { (mine, text) ->
            if (mine) "店主：$text" else "助手：$text"
        }
        return """
            你是留期里的店员助手。只根据下面的在架货说话，不要编造货。
            今天是 $today。$soonDays 天内算快要过期，再往后算未过期。状态是程序按今天算好的，不要自己比较日期，不要写更晚。
            $looking
            在架：
            $shelf
            只返回 JSON，不要写别的字：
            {"say":"给店主看的一句","actions":[{"op":"set_reminder","batch_id":"","name":"","at":"2026-12-16T20:00","quantity":1}]}
            say 只写一句短确认。不要自己列货，也不要分组。问哪些货到期时，say 留空，程序会按今天列出。
            不要用井号、星号、编号、id、batch_id，也不要写 set_reminder 这类英文。
            op 只能是 set_reminder、clear_reminder、set_quantity、remove、set_soon_days。
            店主把提醒时间说死了，就 set_reminder，at 用本地时间。
            店主说卖掉、下架，或把个数改成一个确定的数，才 set_quantity 或 remove。
            店主要改「多少天内算快要过期」，就 set_soon_days，quantity 填天数，不要填 batch_id。
            只是建议补货或删改时，actions 用空数组，建议写在 say 里。
            不能新建货。入库要店主自己拍照。
            对话：
            $talk
        """.trimIndent()
    }
}
