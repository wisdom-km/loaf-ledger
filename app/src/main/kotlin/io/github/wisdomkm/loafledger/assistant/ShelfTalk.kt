package io.github.wisdomkm.loafledger.assistant

import io.github.wisdomkm.loafledger.adapters.ModelReply
import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.domain.AgentReply
import io.github.wisdomkm.loafledger.core.domain.ChatQuickReply
import io.github.wisdomkm.loafledger.core.domain.ShelfCards
import io.github.wisdomkm.loafledger.core.domain.ShelfCodes
import io.github.wisdomkm.loafledger.core.domain.SoonWindow
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

data class TalkCard(
    val name: String,
    val expiry: String,
    val quantity: Int,
    val photo: String,
)

data class TalkReply(
    val text: String,
    val thought: String = "",
    val cards: List<TalkCard> = emptyList(),
    val actionsApplied: Int = 0,
)

class ShelfTalk(private val graph: AppGraph) {
    private val actions = ShelfActionApplier(graph)
    suspend fun turn(
        history: List<Pair<Boolean, String>>,
        focus: String?,
        onPiece: (thought: String, say: String) -> Unit = { _, _ -> },
    ): TalkReply {
        val last = history.lastOrNull { it.first }?.second?.trim().orEmpty()
        val today = LocalDate.now()
        val requested = SoonWindow.asked(last)
        if (requested != null) {
            if (requested !in 1..SoonWindow.MAX) return TalkReply("天数用 1 到 ${SoonWindow.MAX}。")
            graph.settings.writeSoonDays(requested)
            return TalkReply(
                "好。以后 $requested 天内算快要过期，再往后算未过期。",
                actionsApplied = 1,
            )
        }
        val previousAssistant = history.lastOrNull { !it.first }?.second
        val quick = ChatQuickReply.replyOf(last, previousAssistant)
        if (quick != null) return TalkReply(text = quick)
        val settings = graph.settings.read()
        if (!settings.ready) return TalkReply("先到右上角的设置里填写火山引擎。")
        val soon = graph.settings.readSoonDays()
        val rows = graph.store.onShelf()
        val codes = ShelfCodes()
        val kindOverrides = graph.kinds.load()
        val requestId = UUID.randomUUID().toString()
        val started = System.nanoTime()
        val reply = graph.reader.complete(
            ShelfPrompt.messages(history, focus, rows, today, soon, codes, LocalTime.now(), kindOverrides),
            requestId,
        ) { reasoning, content ->
            onPiece(reasoning, AgentReply.saySoFar(content))
        }
        if (!reply.reached) return TalkReply("这一问没有回来。可以再说一遍。编号 $requestId")
        if (reply.content.isBlank()) {
            graph.logger.log(
                LogEvent(
                    level = LogLevel.ERROR,
                    event = "agent_empty",
                    requestId = requestId,
                    module = "agent",
                    fields = mapOf(
                        "finish_reason" to reply.finishReason,
                        "reasoning_chars" to reply.reasoning.length.toString(),
                        "gear" to settings.thinkGear,
                        "duration_ms" to millisSince(started),
                    ),
                ),
            )
            return TalkReply("这次没有答上来。可以再说一遍。编号 $requestId", reply.reasoning)
        }
        val parsed = AgentReply.parse(reply.content)
        if (parsed.truncated) {
            val spoken = AgentReply.plain(parsed.say)
            val text = if (spoken.isBlank()) {
                "这次没有答上来。可以再说一遍。编号 $requestId"
            } else {
                "$spoken\n\n（回答较长，已显示前面部分）"
            }
            logDone(requestId, started, reply, actions = 0, truncated = true, gear = settings.thinkGear)
            return TalkReply(text, reply.reasoning)
        }
        val turn = parsed.copy(
            actions = parsed.actions.map { it.copy(batchId = codes.resolve(it.batchId)) },
            show = parsed.show.map { codes.resolve(it) },
        )
        val clock = graph.settings.readClock()
        val applied = actions.apply(turn.actions, requestId, clock)
        logDone(requestId, started, reply, turn.actions.size, parsed.truncated, settings.thinkGear)
        val spoken = AgentReply.plain(turn.say)
        val writeOps = setOf("set_quantity", "rename", "remove")
        val pureWrite = turn.actions.isNotEmpty() && applied.failures.isEmpty() &&
            turn.actions.all { it.op in writeOps }
        val notes = (applied.failures + applied.notes).distinct().joinToString("\n")
        val text = when {
            pureWrite -> applied.notes.distinct().joinToString("\n").ifBlank { "好。" }
            notes.isNotEmpty() && spoken.isNotBlank() -> "$notes\n\n$spoken"
            notes.isNotEmpty() -> notes
            spoken.isNotBlank() -> spoken
            else -> "好。"
        }
        val pool = if (turn.actions.isEmpty()) rows else graph.store.onShelf()
        val picked = when {
            pureWrite -> emptyList()
            turn.actions.isNotEmpty() && turn.actions.all { it.op == "remove" } -> emptyList()
            turn.actions.isNotEmpty() -> ShelfCards.pick(
                turn.show,
                spoken,
                pool,
                question = last,
                today = today,
                soonDays = soon,
                allowFallback = false,
            )
            else -> ShelfCards.pick(turn.show, spoken, pool, question = last, today = today, soonDays = soon)
        }
        val cards = picked.map { batch ->
            TalkCard(
                name = batch.productName,
                expiry = batch.expiry.toString(),
                quantity = batch.quantity,
                photo = batch.namePhotoPath.ifBlank { batch.photoPath },
            )
        }
        return TalkReply(text, reply.reasoning, cards, turn.actions.size)
    }

    private fun logDone(
        requestId: String,
        started: Long,
        reply: ModelReply,
        actions: Int,
        truncated: Boolean,
        gear: String,
    ) {
        graph.logger.log(
            LogEvent(
                level = LogLevel.INFO,
                event = "agent_done",
                requestId = requestId,
                module = "agent",
                fields = mapOf(
                    "actions" to actions.toString(),
                    "thought" to reply.reasoning.isNotBlank().toString(),
                    "duration_ms" to millisSince(started),
                    "finish_reason" to reply.finishReason,
                    "content_chars" to reply.content.length.toString(),
                    "reasoning_chars" to reply.reasoning.length.toString(),
                    "truncated" to truncated.toString(),
                    "gear" to gear,
                ),
            ),
        )
    }

    private fun millisSince(started: Long): String {
        return ((System.nanoTime() - started) / 1_000_000L).toString()
    }
}
