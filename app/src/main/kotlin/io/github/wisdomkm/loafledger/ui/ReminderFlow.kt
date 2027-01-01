package io.github.wisdomkm.loafledger.ui

import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.domain.DateText
import io.github.wisdomkm.loafledger.core.domain.PullVisit
import io.github.wisdomkm.loafledger.core.domain.ReminderPlan
import io.github.wisdomkm.loafledger.core.domain.ReminderWhen
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

/** Pull dialog, per-batch reminders, and the next alarm. */
class ReminderFlow(
    private val graph: AppGraph,
    private val scope: CoroutineScope,
    private val pullLines: MutableStateFlow<List<StoredBatch>>,
    private val message: MutableStateFlow<String>,
    private val refresh: () -> Unit,
    private val closeRemind: () -> Unit,
) {
    var visible: Boolean = false
    private var hidden = emptySet<String>()
    private var shown = emptyList<StoredBatch>()

    fun onHostStart() {
        visible = true
    }

    fun onHostStop() {
        visible = false
        if (!ReminderPlan.opens(PullVisit.RETURN)) {
            shown = emptyList()
            pullLines.value = emptyList()
        }
    }

    fun dismiss() {
        hidden = hidden + shown.map { it.id }
        shown = emptyList()
        pullLines.value = emptyList()
    }

    /** Writes missing reminders once, then arms the next alarm. True when rows should be reloaded. */
    suspend fun backfill(rows: List<StoredBatch>): Boolean {
        var wrote = false
        if (!graph.settings.remindersPrepared()) {
            val clock = graph.settings.readClock()
            val now = ZonedDateTime.now()
            rows.filter { it.reminderAt == null }.forEach { batch ->
                val at = ReminderWhen.plan(batch.expiry, now, clock.hour, clock.minute) ?: return@forEach
                graph.shelf.setReminder(batch.id, at, UUID.randomUUID().toString(), clock.sound, clock.vibrate)
                wrote = true
            }
            graph.settings.markRemindersPrepared()
        }
        if (!graph.settings.soundsPrepared()) {
            val clock = graph.settings.readClock()
            rows.filter { it.reminderAt != null }.forEach { batch ->
                graph.shelf.copyTone(batch.id, clock.sound, clock.vibrate)
            }
            graph.settings.markSoundsPrepared()
        }
        armNext()
        return wrote
    }

    suspend fun attach(batchId: String) {
        withContext(Dispatchers.IO) {
            val batch = graph.store.findById(batchId) ?: return@withContext
            if (batch.reminderAt != null) {
                armNext()
                return@withContext
            }
            val clock = graph.settings.readClock()
            val at = ReminderWhen.plan(batch.expiry, ZonedDateTime.now(), clock.hour, clock.minute)
            if (at != null) {
                graph.shelf.setReminder(batch.id, at, UUID.randomUUID().toString(), clock.sound, clock.vibrate)
            }
            armNext()
        }
    }

    suspend fun armNext() {
        withContext(Dispatchers.IO) {
            val now = Instant.now()
            val window = graph.store.nextReminderWindow(now)
            val nextAt = window.nextAt
            val at = when {
                window.due.isNotEmpty() -> now.plusSeconds(2).toEpochMilli()
                nextAt != null -> nextAt.toEpochMilli()
                else -> null
            }
            graph.alarms.armNext(at)
        }
    }

    fun show(rows: List<StoredBatch>, fromClock: Boolean) {
        val due = ReminderPlan.arrived(rows, Instant.now()).filter { fromClock || it.id !in hidden }
        shown = due
        pullLines.value = due
        if (due.isNotEmpty()) {
            graph.logger.log(
                LogEvent(
                    level = LogLevel.INFO,
                    event = "pull_notice",
                    requestId = UUID.randomUUID().toString(),
                    module = "reminder",
                    fields = mapOf("count" to due.size.toString()),
                ),
            )
        }
    }

    /** Reloads the open dialog without logging another pull_notice. */
    fun refreshShown() {
        if (pullLines.value.isEmpty()) return
        scope.launch {
            val rows = withContext(Dispatchers.IO) { graph.store.onShelf() }
            val due = ReminderPlan.arrived(rows, Instant.now()).filter { it.id !in hidden }
            shown = due
            pullLines.value = due
        }
    }

    fun publish(fromClock: Boolean) {
        scope.launch {
            val rows = withContext(Dispatchers.IO) { graph.store.onShelf() }
            show(rows, fromClock)
        }
    }

    fun save(
        batchId: String,
        dateText: String,
        hour: Int,
        minute: Int,
        sound: String,
        vibrate: Boolean,
    ) {
        val date = DateText.parse(dateText) ?: run {
            message.value = "日期可以写成 20261217，或 2026-12-17"
            return
        }
        val at = date.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant()
        scope.launch {
            withContext(Dispatchers.IO) {
                graph.shelf.setReminder(batchId, at, UUID.randomUUID().toString(), sound, vibrate)
                armNext()
            }
            message.value = ""
            refresh()
            closeRemind()
        }
    }

    fun clear(batchId: String) {
        scope.launch {
            withContext(Dispatchers.IO) {
                val current = graph.store.findById(batchId)
                graph.shelf.setReminder(
                    batchId,
                    null,
                    UUID.randomUUID().toString(),
                    current?.reminderSound.orEmpty(),
                    current?.reminderVibrate ?: true,
                )
                armNext()
            }
            message.value = ""
            refresh()
            closeRemind()
        }
    }
}
