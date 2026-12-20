package io.github.wisdomkm.loafledger.ui

import io.github.wisdomkm.loafledger.assistant.ShelfTalk
import io.github.wisdomkm.loafledger.assistant.TalkCard
import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.domain.ChatHistory
import io.github.wisdomkm.loafledger.core.domain.ChatSession
import io.github.wisdomkm.loafledger.core.domain.SavedCard
import io.github.wisdomkm.loafledger.core.domain.SavedMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

/** One shop's chats: the open thread, the history list, and when a turn reloads the shelf. */
class ChatFlow(
    private val graph: AppGraph,
    private val scope: CoroutineScope,
    private val busy: MutableStateFlow<Boolean>,
    private val focusName: () -> String?,
    private val armNext: suspend () -> Unit,
    private val refresh: () -> Unit,
    private val reloadKinds: () -> Unit,
) {
    private val talk = ShelfTalk(graph)
    private val ready = CompletableDeferred<Unit>()
    private val gate = Mutex()
    private val _sessions = MutableStateFlow<List<ChatSession>>(emptyList())
    val sessions: StateFlow<List<ChatSession>> = _sessions
    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId
    private val _chat = MutableStateFlow<List<ChatLine>>(emptyList())
    val chat: StateFlow<List<ChatLine>> = _chat
    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft

    fun setDraft(text: String) {
        _draft.value = text
    }

    init {
        scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) { ChatHistory.trim(graph.chats.load()) }
                _sessions.value = loaded
                val latest = loaded.firstOrNull()
                if (latest != null) {
                    _activeSessionId.value = latest.id
                    _chat.value = latest.messages.map { it.toLine() }
                }
            } finally {
                if (!ready.isCompleted) ready.complete(Unit)
            }
        }
    }

    fun ask(text: String) {
        val line = text.trim()
        if (line.isEmpty() || busy.value) return
        scope.launch {
            ready.await()
            if (line.isEmpty() || busy.value) return@launch
            val now = System.currentTimeMillis()
            val sessionId = _activeSessionId.value ?: UUID.randomUUID().toString()
            val user = ChatLine(mine = true, text = line, createdAtMillis = now)
            val pending = ChatLine(mine = false, text = "", live = true, thoughtOpen = true, createdAtMillis = now)
            val asked = _chat.value.filter { !it.live } + user
            _activeSessionId.value = sessionId
            _chat.value = asked + pending
            busy.value = true
            val focus = focusName()
            try {
                writeSession(sessionId, asked, now)
                val reply = withContext(Dispatchers.IO) {
                    talk.turn(asked.map { it.mine to it.text }, focus) { thought, say ->
                        if (_activeSessionId.value == sessionId) paintChat(_chat, thought, say, live = true)
                    }
                }
                val seconds = ((System.currentTimeMillis() - pending.createdAtMillis) / 1000L).toInt().coerceAtLeast(0)
                val stored = if (_activeSessionId.value == sessionId) {
                    paintChat(_chat, reply.thought, reply.text, live = false, cards = reply.cards, seconds = seconds)
                    _chat.value
                } else {
                    asked + ChatLine(
                        mine = false,
                        text = reply.text,
                        thought = reply.thought,
                        cards = reply.cards,
                        createdAtMillis = pending.createdAtMillis,
                        thoughtSeconds = seconds,
                    )
                }
                writeSession(sessionId, stored, System.currentTimeMillis())
                if (reply.actionsApplied > 0) {
                    armNext()
                    refresh()
                    reloadKinds()
                }
            } finally {
                busy.value = false
            }
        }
    }

    fun newSession() {
        scope.launch {
            ready.await()
            if (_activeSessionId.value == null && _chat.value.isEmpty()) return@launch
            _activeSessionId.value = null
            _chat.value = emptyList()
        }
    }

    fun openSession(sessionId: String) {
        scope.launch {
            ready.await()
            val found = _sessions.value.find { it.id == sessionId } ?: return@launch
            _activeSessionId.value = found.id
            _chat.value = found.messages.map { it.toLine() }
        }
    }

    fun deleteSession(sessionId: String) {
        scope.launch {
            ready.await()
            gate.withLock {
                if (_sessions.value.none { it.id == sessionId }) return@withLock
                val rest = ChatHistory.trim(_sessions.value.filter { it.id != sessionId })
                _sessions.value = rest
                withContext(Dispatchers.IO) { graph.chats.save(rest) }
                if (_activeSessionId.value != sessionId) return@withLock
                val next = rest.firstOrNull()
                if (next == null) {
                    _activeSessionId.value = null
                    _chat.value = emptyList()
                } else {
                    _activeSessionId.value = next.id
                    _chat.value = next.messages.map { it.toLine() }
                }
            }
        }
    }

    fun toggleThought(index: Int) {
        _chat.value = _chat.value.toMutableList().also { lines ->
            val line = lines.getOrNull(index) ?: return
            if (line.mine) return
            lines[index] = line.copy(thoughtOpen = !line.thoughtOpen)
        }
    }

    private suspend fun writeSession(sessionId: String, lines: List<ChatLine>, now: Long) {
        gate.withLock {
            val known = _activeSessionId.value == sessionId || _sessions.value.any { it.id == sessionId }
            if (!known) return@withLock
            val messages = lines.filter { !it.live }.map { it.toSaved() }
            if (messages.isEmpty()) return@withLock
            val session = ChatSession(
                id = sessionId,
                title = ChatHistory.titleOf(messages),
                updatedAtMillis = now,
                messages = messages,
            )
            val next = ChatHistory.trim(listOf(session) + _sessions.value.filter { it.id != sessionId })
            _sessions.value = next
            withContext(Dispatchers.IO) { graph.chats.save(next) }
        }
    }
}

private fun ChatLine.toSaved(): SavedMessage {
    return SavedMessage(
        id = id.toString(),
        mine = mine,
        text = text,
        thought = thought,
        cards = cards.map { SavedCard(it.name, it.expiry, it.quantity, it.photo) },
        createdAtMillis = createdAtMillis,
        thoughtSeconds = thoughtSeconds,
    )
}

private fun SavedMessage.toLine(): ChatLine {
    return ChatLine(
        mine = mine,
        text = text,
        thought = thought,
        cards = cards.map { TalkCard(it.name, it.expiry, it.quantity, it.photo) },
        createdAtMillis = createdAtMillis,
        thoughtSeconds = thoughtSeconds,
    )
}
