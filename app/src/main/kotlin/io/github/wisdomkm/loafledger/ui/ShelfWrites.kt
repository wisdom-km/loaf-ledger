package io.github.wisdomkm.loafledger.ui

import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.application.RenameOutcome
import io.github.wisdomkm.loafledger.core.application.ReviseOutcome
import io.github.wisdomkm.loafledger.core.domain.DateText
import io.github.wisdomkm.loafledger.core.domain.NameText
import io.github.wisdomkm.loafledger.core.domain.PullCauses
import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID

/** Renames, quantity, delist, photo replace, and the revise screen. */
class ShelfWrites(
    private val graph: AppGraph,
    private val scope: CoroutineScope,
    private val screen: MutableStateFlow<Screen>,
    private val batches: MutableStateFlow<List<StoredBatch>>,
    private val soonDays: MutableStateFlow<Int>,
    private val message: MutableStateFlow<String>,
    private val busy: MutableStateFlow<Boolean>,
    private val reminders: ReminderFlow,
    private val refresh: () -> Unit,
    private val openedName: () -> String?,
    private val setOpened: (String?) -> Unit,
    private val setFocus: (String?) -> Unit,
    private val reloadReasons: () -> Unit,
    private val reloadKinds: () -> Unit,
) {
    fun renameOpened(draft: String) {
        val from = (screen.value as? Screen.Dates)?.productName ?: return
        val name = NameText.normalize(draft)
        if (name.isEmpty()) {
            message.value = "请填写品名"
            return
        }
        if (name == NameText.normalize(from)) {
            message.value = ""
            return
        }
        scope.launch {
            val requestId = UUID.randomUUID().toString()
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val outcome = graph.goodsName.rename(from, name, requestId)
                    if (outcome is RenameOutcome.Saved) graph.kinds.rename(from, name)
                    Triple(outcome, graph.store.onShelf(), graph.settings.readSoonDays())
                }.onFailure { error ->
                    graph.logger.log(
                        LogEvent(
                            level = LogLevel.ERROR,
                            event = "name_rename_failed",
                            requestId = requestId,
                            module = "shelf",
                            fields = mapOf("cause" to error.javaClass.simpleName),
                        ),
                    )
                }.getOrNull()
            }
            if (loaded == null) {
                message.value = "品名没有改成。可以再试一次。"
                return@launch
            }
            when (val outcome = loaded.first) {
                is RenameOutcome.Rejected -> {
                    message.value = if (outcome.reason == RejectReason.BLANK_NAME) {
                        "请填写品名"
                    } else {
                        "这个品名已经不在架上。"
                    }
                }
                RenameOutcome.Saved -> {
                    message.value = ""
                    reloadKinds()
                    batches.value = loaded.second
                    soonDays.value = loaded.third
                    setOpened(name)
                    setFocus(name)
                    if (screen.value is Screen.Dates) screen.value = Screen.Dates(name)
                }
            }
        }
    }

    fun saveRevise() {
        if (busy.value) return
        val current = screen.value as? Screen.Revise ?: return
        val expiry = DateText.parse(current.dateText)
        val quantity = current.quantity.trim().toIntOrNull()
        if (expiry == null) {
            screen.value = current.copy(note = "日期没看懂。可以写 20261223")
            return
        }
        if (quantity == null || quantity < 1) {
            screen.value = current.copy(note = "个数至少是 1")
            return
        }
        val requestId = UUID.randomUUID().toString()
        busy.value = true
        scope.launch {
            try {
                val outcome = withContext(Dispatchers.IO) {
                    if (current.adding) {
                        graph.sameGoods.addDate(
                            sourceId = current.batchId,
                            expiry = expiry,
                            quantity = quantity,
                            newId = UUID.randomUUID().toString(),
                            now = Instant.now(),
                            requestId = requestId,
                        )
                    } else {
                        graph.sameGoods.edit(current.batchId, expiry, quantity, requestId)
                    }
                }
                when (outcome) {
                    is ReviseOutcome.Rejected -> {
                        val shown = screen.value as? Screen.Revise ?: return@launch
                        screen.value = shown.copy(note = reasonText(outcome.reason))
                    }
                    is ReviseOutcome.Saved -> {
                        message.value = ""
                        val name = openedName()
                        if (name != null) screen.value = Screen.Dates(name)
                        withContext(Dispatchers.IO) {
                            if (outcome.dateChanged) {
                                val batch = graph.store.findById(outcome.batchId)
                                if (batch?.reminderAt != null) {
                                    graph.shelf.setReminder(
                                        batch.id,
                                        null,
                                        requestId,
                                        batch.reminderSound,
                                        batch.reminderVibrate,
                                    )
                                }
                                reminders.attach(outcome.batchId)
                            } else {
                                reminders.armNext()
                            }
                        }
                        refresh()
                    }
                }
            } finally {
                busy.value = false
            }
        }
    }

    fun replacePhoto(batchId: String, slot: String, path: String) {
        scope.launch {
            withContext(Dispatchers.IO) {
                val kept = runCatching { graph.photos.keep(path) }.getOrNull()
                val updated = if (kept == null) null else graph.store.setPhoto(batchId, slot, kept)
                graph.logger.log(
                    LogEvent(
                        level = if (updated == null) LogLevel.ERROR else LogLevel.INFO,
                        event = "photo_replaced",
                        requestId = UUID.randomUUID().toString(),
                        module = "shelf",
                        fields = mapOf("batch_id" to batchId, "slot" to slot),
                    ),
                )
            }
            refresh()
        }
    }

    fun add(batchId: String, quantity: Int) = change(batchId, quantity + 1)

    fun minus(batchId: String, quantity: Int) {
        scope.launch {
            val id = UUID.randomUUID().toString()
            val reason = withContext(Dispatchers.IO) { graph.shelf.sellOne(batchId, quantity, id) }
            if (reason != null) {
                message.value = reasonText(reason)
            } else if (quantity <= 1) {
                flash("已卖完并下架")
                rememberPull(batchId)
                noteCause(batchId, "sold")
            } else {
                message.value = ""
            }
            reminders.armNext()
            refresh()
        }
    }

    fun pull(batchId: String, cause: String?) {
        scope.launch {
            val id = UUID.randomUUID().toString()
            val reason = withContext(Dispatchers.IO) { graph.shelf.markRemoved(batchId, id) }
            if (reason == null) {
                flash("已下架")
                rememberPull(batchId)
                noteCause(batchId, cause)
            } else {
                message.value = reasonText(reason)
            }
            reminders.armNext()
            refresh()
            reminders.refreshShown()
        }
    }

    fun clearRemoved() {
        scope.launch {
            withContext(Dispatchers.IO) {
                graph.shelf.clearRemoved(UUID.randomUUID().toString())
                graph.pulls.clear()
            }
            justPulled.clear()
            reloadReasons()
            flash("已清空已下架记录")
            refresh()
        }
    }

    fun restore(batchId: String) {
        scope.launch {
            val reason = withContext(Dispatchers.IO) {
                graph.shelf.restoreBatch(batchId, UUID.randomUUID().toString())
            }
            if (reason == null) {
                flash("已放回架上")
                justPulled.remove(batchId)
                withContext(Dispatchers.IO) { graph.pulls.forget(batchId) }
                reloadReasons()
            } else {
                message.value = "没有放回去。"
            }
            reminders.armNext()
            refresh()
        }
    }

    /** Same words twice still restart the two-second toast. */
    private suspend fun flash(text: String) {
        if (message.value == text) {
            message.value = ""
            delay(32)
        }
        message.value = text
    }

    /** This session's manual pulls stay at the top, newest first. */
    fun prioritize(rows: List<StoredBatch>): List<StoredBatch> {
        if (justPulled.isEmpty()) return rows
        val rank = justPulled.withIndex().associate { it.value to it.index }
        return rows.sortedWith(
            compareBy<StoredBatch> { rank[it.id] ?: Int.MAX_VALUE }.thenByDescending { it.stockedAt },
        )
    }

    fun sourceFor(name: String): StoredBatch? {
        return batches.value
            .filter { it.status == ShelfStatus.ON_SHELF && it.productName == name }
            .maxByOrNull { it.stockedAt }
    }

    private val justPulled = mutableListOf<String>()

    private suspend fun noteCause(batchId: String, cause: String?) {
        val batch = batches.value.firstOrNull { it.id == batchId }
        val token = PullCauses.parse(cause)?.let(PullCauses::token) ?: PullCauses.token(
            PullCauses.choose(
                batch?.expiry ?: return,
                java.time.LocalDate.now(),
                soonDays.value,
            ),
        )
        withContext(Dispatchers.IO) { graph.pulls.put(batchId, token) }
        reloadReasons()
    }

    private fun rememberPull(batchId: String) {
        justPulled.remove(batchId)
        justPulled.add(0, batchId)
        while (justPulled.size > 50) justPulled.removeAt(justPulled.lastIndex)
    }

    private fun change(batchId: String, quantity: Int) {
        scope.launch {
            val id = UUID.randomUUID().toString()
            val reason = withContext(Dispatchers.IO) { graph.shelf.setQuantity(batchId, quantity, id) }
            if (reason != null) message.value = reasonText(reason)
            refresh()
        }
    }
}
