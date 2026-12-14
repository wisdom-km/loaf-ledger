package io.github.wisdomkm.loafledger.assistant

import io.github.wisdomkm.loafledger.adapters.ShopClock
import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.application.RenameOutcome
import io.github.wisdomkm.loafledger.core.application.ReviseOutcome
import io.github.wisdomkm.loafledger.core.domain.AgentAction
import io.github.wisdomkm.loafledger.core.domain.AgentReply
import io.github.wisdomkm.loafledger.core.domain.BatchPick
import io.github.wisdomkm.loafledger.core.domain.DateText
import io.github.wisdomkm.loafledger.core.domain.HomeBoard
import io.github.wisdomkm.loafledger.core.domain.NameText
import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.domain.ReminderWhen
import io.github.wisdomkm.loafledger.core.domain.ShelfAnswer
import io.github.wisdomkm.loafledger.core.domain.ShelfBrief
import io.github.wisdomkm.loafledger.core.domain.ShelfLookup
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
import java.time.ZonedDateTime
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
        val names = onShelf().map { it.productName }
        val lookup = answerFor(history, names)
        if (lookup != null && !ShelfQuestion.changes(last)) {
            return ShelfAnswer.text(onShelf(), today, soon, lookup)
        }
        val settings = graph.settings.read()
        if (!settings.ready) return "先到右上角的设置里填写火山引擎。"
        val rows = onShelf()
        val requestId = UUID.randomUUID().toString()
        val raw = graph.reader.complete(prompt(history, focus, rows, today, soon), requestId)
        if (raw.isBlank()) return "这次没有连上。可以过一会儿再问。编号 $requestId"
        val turn = AgentReply.parse(raw)
        val clock = graph.settings.readClock()
        val applied = apply(turn.actions, requestId, clock)
        graph.logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "agent_done",
                requestId = requestId,
                module = "agent",
                fields = mapOf("actions" to turn.actions.size.toString()),
            ),
        )
        if (lookup != null) {
            val head = (applied.failures + applied.notes).joinToString("\n")
            val tail = ShelfAnswer.text(onShelf(), today, graph.settings.readSoonDays(), lookup)
            return if (head.isNotEmpty()) "$head\n\n$tail" else tail
        }
        val spoken = AgentReply.plain(turn.say)
        val vague = spoken.isBlank() || spoken.trim('。', '！', '!', '.', ' ') == "好" ||
            spoken.trim('。', '！', '!', '.', ' ') == "好的"
        return when {
            applied.failures.isNotEmpty() -> (applied.failures + applied.notes).joinToString("\n")
            spoken.isNotBlank() && !vague -> spoken
            applied.notes.isNotEmpty() -> applied.notes.joinToString("\n")
            ShelfAnswer.asks(last) -> "这句没有对上。说一下品名，或问快要过期的有几个。"
            else -> "好。"
        }
    }

    private fun answerFor(history: List<Pair<Boolean, String>>, names: List<String>): ShelfLookup? {
        val users = history.filter { it.first }.map { it.second.trim() }.filter { it.isNotEmpty() }
        val last = users.lastOrNull().orEmpty()
        ShelfAnswer.lookup(last, names)?.let { return it }
        if (!ShelfAnswer.asksCount(last)) return null
        return users.dropLast(1).asReversed().firstNotNullOfOrNull { ShelfAnswer.lookup(it, names) }
    }

    private suspend fun brief(today: LocalDate, soonDays: Int): String {
        return ShelfBrief.text(HomeBoard.sections(graph.store.all(), today, soonDays), today, soonDays)
    }

    private fun onShelf(): List<StoredBatch> {
        return graph.store.all().filter { it.status == ShelfStatus.ON_SHELF }
    }

    private suspend fun apply(actions: List<AgentAction>, requestId: String, clock: ShopClock): Applied {
        val notes = mutableListOf<String>()
        val failures = mutableListOf<String>()
        actions.forEach { action ->
            if (action.op == "set_soon_days") {
                changeWindow(action, notes, failures)
                return@forEach
            }
            if (action.op == "rename") {
                rename(action, requestId, notes, failures)
                return@forEach
            }
            if (action.op == "add_date") {
                addDate(action, requestId, clock, notes, failures)
                return@forEach
            }
            when (val located = locate(onShelf(), action)) {
                is Located.None -> failures += "没有找到要改的那一批。"
                is Located.Many -> failures += whichDay(located.name, located.dates)
                is Located.SameDay -> failures += "${located.name}在 ${located.expiry} 有${located.count}批。这一天请到日期页里改。"
                is Located.One -> change(action, located.batch, requestId, clock, notes, failures)
            }
        }
        return Applied(notes, failures)
    }

    private suspend fun changeWindow(action: AgentAction, notes: MutableList<String>, failures: MutableList<String>) {
        if (action.quantity !in 1..SoonWindow.MAX) {
            failures += "天数用 1 到 ${SoonWindow.MAX}。"
        } else {
            graph.settings.writeSoonDays(action.quantity)
            notes += "以后 ${action.quantity} 天内算快要过期。"
        }
    }

    private fun rename(
        action: AgentAction,
        requestId: String,
        notes: MutableList<String>,
        failures: MutableList<String>,
    ) {
        val from = NameText.normalize(action.name)
        val to = NameText.normalize(action.to)
        if (from.isEmpty() || to.isEmpty()) {
            failures += "请填写品名"
            return
        }
        if (from == to) {
            notes += "品名没变。"
            return
        }
        when (val outcome = graph.goodsName.rename(action.name, action.to, requestId)) {
            RenameOutcome.Saved -> notes += "品名已改成 $to。"
            is RenameOutcome.Rejected -> {
                failures += if (outcome.reason == RejectReason.BLANK_NAME) "请填写品名" else "这个品名已经不在架上。"
            }
        }
    }

    private fun addDate(
        action: AgentAction,
        requestId: String,
        clock: ShopClock,
        notes: MutableList<String>,
        failures: MutableList<String>,
    ) {
        val named = onShelf().filter { NameText.normalize(it.productName) == NameText.normalize(action.name) }
        if (action.name.isBlank() || named.isEmpty()) {
            failures += "架上还没有这个品名。新的要先拍照入库。"
            return
        }
        val expiry = DateText.parse(action.expiry)
        if (expiry == null) {
            failures += "日期没看懂。可以写 20261223"
            return
        }
        val quantity = if (action.quantity < 0) 1 else action.quantity
        if (quantity < 1) {
            failures += "个数至少是 1"
            return
        }
        val source = named.maxBy { it.stockedAt }
        when (
            val outcome = graph.sameGoods.addDate(
                sourceId = source.id,
                expiry = expiry,
                quantity = quantity,
                newId = UUID.randomUUID().toString(),
                now = Instant.now(),
                requestId = requestId,
            )
        ) {
            is ReviseOutcome.Rejected -> failures += "没有记下这一批。"
            is ReviseOutcome.Saved -> {
                if (!outcome.merged) remember(outcome.batchId, clock, requestId)
                notes += if (outcome.merged) {
                    "个数加到${source.productName} $expiry 这一天。"
                } else {
                    "记下${source.productName}，$expiry，${quantity} 个。"
                }
            }
        }
    }

    private fun change(
        action: AgentAction,
        batch: StoredBatch,
        requestId: String,
        clock: ShopClock,
        notes: MutableList<String>,
        failures: MutableList<String>,
    ) {
        when (action.op) {
            "set_reminder" -> remind(action, batch, requestId, clock, notes, failures)
            "clear_reminder" -> {
                graph.shelf.setReminder(batch.id, null, requestId, batch.reminderSound, batch.reminderVibrate)
                notes += "已去掉 ${batch.productName} 的提醒。"
            }
            "set_quantity" -> setQuantity(action, batch, requestId, notes, failures)
            "remove" -> {
                graph.shelf.markRemoved(batch.id, requestId)
                notes += "${batch.productName} 已从架上拿掉。"
            }
            "set_expiry" -> changeExpiry(action, batch, requestId, clock, notes, failures)
        }
    }

    private fun remind(
        action: AgentAction,
        batch: StoredBatch,
        requestId: String,
        clock: ShopClock,
        notes: MutableList<String>,
        failures: MutableList<String>,
    ) {
        val explicit = action.at.isNotBlank()
        val at = if (explicit) {
            parseAt(action.at, clock)
        } else {
            ReminderWhen.plan(batch.expiry, ZonedDateTime.now(), clock.hour, clock.minute)
        }
        if (explicit && at == null) {
            failures += "时间没看懂，没有改 ${batch.productName}。"
            return
        }
        if (at != null) {
            val sound = if (batch.reminderAt != null) batch.reminderSound else clock.sound
            val vibrate = if (batch.reminderAt != null) batch.reminderVibrate else clock.vibrate
            graph.shelf.setReminder(batch.id, at, requestId, sound, vibrate)
        }
        val count = writeQuantity(action, batch, requestId, failures)
        val clockText = at?.let(::clockText)
        notes += when {
            clockText != null -> "${batch.productName}，$clockText 提醒$count。"
            else -> "${batch.productName} 已经过了提醒的钟点，没有排上$count。"
        }
    }

    private fun setQuantity(
        action: AgentAction,
        batch: StoredBatch,
        requestId: String,
        notes: MutableList<String>,
        failures: MutableList<String>,
    ) {
        if (action.quantity <= 0) {
            graph.shelf.markRemoved(batch.id, requestId)
            notes += "${batch.productName} 已从架上拿掉。"
        } else {
            val reason = graph.shelf.setQuantity(batch.id, action.quantity, requestId)
            if (reason == null) notes += "${batch.productName} 现在是 ${action.quantity} 个。" else failures += "个数没有改成。"
        }
    }

    private fun changeExpiry(
        action: AgentAction,
        batch: StoredBatch,
        requestId: String,
        clock: ShopClock,
        notes: MutableList<String>,
        failures: MutableList<String>,
    ) {
        val destination = DateText.parse(action.to) ?: DateText.parse(action.expiry)
        if (destination == null) {
            failures += "日期没看懂。可以写 20261223"
            return
        }
        val quantity = if (action.quantity > 0) action.quantity else batch.quantity
        when (val outcome = graph.sameGoods.edit(batch.id, destination, quantity, requestId)) {
            is ReviseOutcome.Rejected -> failures += "没有改成。"
            is ReviseOutcome.Saved -> {
                if (outcome.dateChanged) remember(outcome.batchId, clock, requestId)
                val counted = if (action.quantity > 0) "，现在是 $quantity 个" else ""
                notes += when {
                    outcome.merged -> "个数加到${batch.productName} $destination 这一天。"
                    outcome.dateChanged -> "${batch.productName} 的到期日改到 $destination$counted。"
                    action.quantity > 0 -> "${batch.productName} 现在是 $quantity 个。"
                    else -> "这一批没有要改的。"
                }
            }
        }
    }

    private fun remember(batchId: String, clock: ShopClock, requestId: String) {
        val batch = graph.store.all().firstOrNull { it.id == batchId } ?: return
        if (batch.reminderAt != null) {
            graph.shelf.setReminder(batch.id, null, requestId, batch.reminderSound, batch.reminderVibrate)
        }
        val at = ReminderWhen.plan(batch.expiry, ZonedDateTime.now(), clock.hour, clock.minute) ?: return
        graph.shelf.setReminder(batch.id, at, requestId, clock.sound, clock.vibrate)
    }

    private fun writeQuantity(
        action: AgentAction,
        batch: StoredBatch,
        requestId: String,
        failures: MutableList<String>,
    ): String {
        if (action.quantity <= 0) return ""
        val reason = graph.shelf.setQuantity(batch.id, action.quantity, requestId)
        if (reason != null) {
            failures += "个数没有改成。"
            return ""
        }
        return "，现在是 ${action.quantity} 个"
    }

    private fun locate(rows: List<StoredBatch>, action: AgentAction): Located {
        if (action.batchId.isNotBlank()) {
            rows.firstOrNull { it.id == action.batchId }?.let { return Located.One(it) }
        }
        val selector = when {
            action.op == "set_expiry" && DateText.parse(action.to) != null -> DateText.parse(action.expiry)
            action.op == "set_expiry" -> null
            else -> DateText.parse(action.expiry)
        }
        return when (val match = BatchPick.match(rows, action.name, selector)) {
            is BatchPick.Match.One -> Located.One(match.batch)
            is BatchPick.Match.Many -> Located.Many(label(action, rows), match.dates)
            is BatchPick.Match.SameDay -> Located.SameDay(label(action, rows), match.expiry, match.count)
            BatchPick.Match.None -> Located.None
        }
    }

    private fun label(action: AgentAction, rows: List<StoredBatch>): String {
        val named = NameText.normalize(action.name)
        return rows.firstOrNull { NameText.normalize(it.productName) == named }?.productName ?: action.name
    }

    private fun whichDay(name: String, dates: List<LocalDate>): String {
        val count = if (dates.size == 2) "两批" else "${dates.size}批"
        return "${name}有$count：${dates.joinToString("、")}。说一下是哪一天。"
    }

    private fun parseAt(text: String, clock: ShopClock): Instant? {
        val cleaned = text.trim().replace(" ", "T")
        val local = runCatching { LocalDateTime.parse(cleaned) }.getOrNull()
        if (local != null) return local.atZone(ZoneId.systemDefault()).toInstant()
        val date = DateText.parse(text) ?: return null
        return date.atTime(clock.hour, clock.minute).atZone(ZoneId.systemDefault()).toInstant()
    }

    private fun clockText(at: Instant): String {
        val zoned = at.atZone(ZoneId.systemDefault())
        return "${zoned.monthValue}月${zoned.dayOfMonth}日 %02d:%02d".format(zoned.hour, zoned.minute)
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
            {"say":"给店主看的一句","actions":[{"op":"set_reminder","batch_id":"","name":"蛋糕","expiry":"2026-12-17","at":"","quantity":3}]}
            say 只回答店主这一句。不要列没问到的货，不要分组，不要把整架抄上。
            问某个品有几个、问快要过期或没有过期有几个，程序会先答。这类话 say 留空，actions 为空。
            不要只写「好」。没改到货时，说清缺的是品名还是哪一天。
            不要用井号、星号、编号、id、batch_id，也不要写 set_reminder 这类英文。
            op 只能是 set_reminder、clear_reminder、set_quantity、remove、set_soon_days、set_expiry、add_date、rename。
            店主把提醒时间说死了，就 set_reminder，at 用本地时间，例如 2026-12-16T20:00。只说「提醒我」、没说钟点时，at 留空，程序用到期前一天的钟点。
            同一句里又要提醒又给了个数，就写在同一个 action 里，quantity 填个数。
            同一品名有几批时，expiry 写成要改的那一天，例如 2026-12-17。看不出是哪一天就不要填 actions，在 say 里请店主说是哪一天。
            店主说卖掉、下架，或把个数改成一个确定的数，才 set_quantity 或 remove。quantity 为 0 表示拿下架。
            改某一批的到期日用 set_expiry。只有一批时 expiry 写新日期。有几批时 expiry 写原来那天，to 写新日期。
            架上已经有的品名要再记一个到期日，用 add_date，expiry 写新日期，quantity 写个数。程序会沿用已有照片，并按默认钟点提醒。
            改品名用 rename，name 是现在的品名，to 是新的品名。同一品名的每一批都会改。
            店主要改「多少天内算快要过期」，就 set_soon_days，quantity 填天数，不要填 batch_id。
            只是建议补货或删改时，actions 用空数组，建议写在 say 里。
            不能凭空造一个没拍过的新品。新货要店主自己拍照入库。
            对话：
            $talk
        """.trimIndent()
    }

    private data class Applied(val notes: List<String>, val failures: List<String>)

    private sealed interface Located {
        data class One(val batch: StoredBatch) : Located

        data class Many(val name: String, val dates: List<LocalDate>) : Located

        data class SameDay(val name: String, val expiry: LocalDate, val count: Int) : Located

        data object None : Located
    }
}
