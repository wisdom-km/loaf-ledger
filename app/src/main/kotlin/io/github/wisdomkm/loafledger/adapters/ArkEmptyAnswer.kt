package io.github.wisdomkm.loafledger.adapters

import io.github.wisdomkm.loafledger.core.kernel.LogLevel

internal class TalkResult(
    val code: Int,
    val content: String,
    val reasoning: String,
    val error: Exception?,
    val finishReason: String,
)

/** One thinking-off retry when the thought used up the reply. Does not disable thinking for later calls. */
internal suspend fun retryWithoutThinking(
    first: TalkResult,
    startedNano: Long,
    log: (LogLevel, String, Map<String, String>) -> Unit,
    talkOff: suspend ((String, String) -> Unit) -> TalkResult,
    onPiece: (String, String) -> Unit,
): ModelReply {
    fun elapsedMs(): String = ((System.nanoTime() - startedNano) / 1_000_000L).toString()
    log(
        LogLevel.WARN,
        "agent_retry",
        mapOf(
            "drop" to "thinking_empty",
            "finish_reason" to first.finishReason,
            "reasoning_chars" to first.reasoning.length.toString(),
            "duration_ms" to elapsedMs(),
        ),
    )
    val kept = first.reasoning
    val fallback = talkOff { _, piece -> onPiece(kept, piece) }
    val alive = fallback.error == null && fallback.code in 200..299
    if (alive && fallback.content.isNotBlank()) {
        return ModelReply(
            content = fallback.content,
            reasoning = fallback.reasoning.ifBlank { kept },
            reached = true,
            finishReason = fallback.finishReason,
        )
    }
    if (!alive) {
        log(
            LogLevel.ERROR,
            "agent_failed",
            mapOf(
                "http" to fallback.code.toString(),
                "cause" to fallback.error?.javaClass?.simpleName.orEmpty(),
                "duration_ms" to elapsedMs(),
            ),
        )
        return ModelReply()
    }
    return ModelReply(
        content = "",
        reasoning = fallback.reasoning.ifBlank { kept },
        reached = true,
        finishReason = fallback.finishReason.ifBlank { first.finishReason },
    )
}
