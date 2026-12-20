package io.github.wisdomkm.loafledger.assistant

import io.github.wisdomkm.loafledger.adapters.ShopClock
import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.application.RenameOutcome
import io.github.wisdomkm.loafledger.core.application.ReviseOutcome
import io.github.wisdomkm.loafledger.core.domain.AgentAction
import io.github.wisdomkm.loafledger.core.domain.BatchPick
import io.github.wisdomkm.loafledger.core.domain.DateText
import io.github.wisdomkm.loafledger.core.domain.NameText
import io.github.wisdomkm.loafledger.core.domain.PullCauses
import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.domain.ReminderWhen
import io.github.wisdomkm.loafledger.core.domain.SoonWindow
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

class ShelfActionApplier(private val graph: AppGraph) {
    private fun onShelf(): List<StoredBatch> {
        return graph.store.onShelf()
    }

    internal suspend fun apply(actions: List<AgentAction>, requestId: String, clock: ShopClock): Applied {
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
        val outcome = runCatching {
            graph.goodsName.rename(action.name, action.to, requestId)
        }.getOrElse { error ->
            graph.logger.log(
                LogEvent(
                    level = LogLevel.ERROR,
                    event = "name_rename_failed",
                    requestId = requestId,
                    module = "shelf",
                    fields = mapOf("cause" to error.javaClass.simpleName),
                ),
            )
            failures += "品名没有改成。可以再试一次。"
            return
        }
        when (outcome) {
            RenameOutcome.Saved -> {
                graph.kinds.rename(from, to)
                notes += "已把${from}改名为${to}。"
            }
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

    private suspend fun change(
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
                if (graph.shelf.markRemoved(batch.id, requestId) == null) {
                    rememberRemoved(batch)
                    notes += "已下架 ${batch.expiry} 到期的${batch.productName}。"
                } else {
                    failures += "没有下架。"
                }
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

    private suspend fun setQuantity(
        action: AgentAction,
        batch: StoredBatch,
        requestId: String,
        notes: MutableList<String>,
        failures: MutableList<String>,
    ) {
        if (action.quantity <= 0) {
            if (graph.shelf.markRemoved(batch.id, requestId) == null) {
                rememberRemoved(batch)
                notes += "已下架 ${batch.expiry} 到期的${batch.productName}。"
            } else {
                failures += "没有下架。"
            }
        } else {
            val reason = graph.shelf.setQuantity(batch.id, action.quantity, requestId)
            if (reason == null) {
                notes += "已将 ${batch.expiry} 的${batch.productName}改为 ${action.quantity} 个。"
            } else {
                failures += "个数没有改成。"
            }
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
        val batch = graph.store.findById(batchId) ?: return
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
    private suspend fun rememberRemoved(batch: StoredBatch) {
        val soon = graph.settings.readSoonDays()
        val token = PullCauses.token(PullCauses.choose(batch.expiry, LocalDate.now(), soon))
        graph.pulls.put(batch.id, token)
    }

    internal data class Applied(val notes: List<String>, val failures: List<String>)

    private sealed interface Located {
        data class One(val batch: StoredBatch) : Located

        data class Many(val name: String, val dates: List<LocalDate>) : Located

        data class SameDay(val name: String, val expiry: LocalDate, val count: Int) : Located

        data object None : Located
}
}
