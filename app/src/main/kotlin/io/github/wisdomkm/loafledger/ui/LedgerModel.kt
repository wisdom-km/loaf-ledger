package io.github.wisdomkm.loafledger.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.wisdomkm.loafledger.adapters.ChatColors
import io.github.wisdomkm.loafledger.assistant.ShelfTalk
import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.domain.PullVisit
import io.github.wisdomkm.loafledger.core.domain.ReminderPlan
import io.github.wisdomkm.loafledger.core.domain.SoonWindow
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LedgerModel(private val graph: AppGraph) : ViewModel() {
    private var place = Place.Shelf
    private val _screen = MutableStateFlow<Screen>(Screen.Main(Place.Shelf))
    val screen: StateFlow<Screen> = _screen
    private val _batches = MutableStateFlow<List<StoredBatch>>(emptyList())
    val batches: StateFlow<List<StoredBatch>> = _batches
    private val _soonDays = MutableStateFlow(SoonWindow.DEFAULT)
    val soonDays: StateFlow<Int> = _soonDays
    private val _message = MutableStateFlow("")
    val message: StateFlow<String> = _message
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy
    private val talk = ShelfTalk(graph)
    private var openedName: String? = null
    private var focusName: String? = null
    private var backedOnce = false
    private var zoomBack: Screen? = null
    private var remindBack: Screen? = null
    private val _chat = MutableStateFlow<List<ChatLine>>(emptyList())
    val chat: StateFlow<List<ChatLine>> = _chat
    private val _palette = MutableStateFlow(ChatColors())
    val palette: StateFlow<ChatColors> = _palette
    private val _capture = MutableStateFlow<CaptureStep?>(null)
    val capture: StateFlow<CaptureStep?> = _capture
    private val _pullLines = MutableStateFlow<List<StoredBatch>>(emptyList())
    val pullLines: StateFlow<List<StoredBatch>> = _pullLines
    private val _removed = MutableStateFlow<List<StoredBatch>>(emptyList())
    val removed: StateFlow<List<StoredBatch>> = _removed

    private val reminders = ReminderFlow(
        graph = graph,
        scope = viewModelScope,
        pullLines = _pullLines,
        message = _message,
        refresh = ::refresh,
        closeRemind = ::closeRemind,
    )
    internal val shots = CaptureFlow(
        graph = graph,
        scope = viewModelScope,
        screen = _screen,
        busy = _busy,
        message = _message,
        capture = _capture,
        onStocked = { id -> viewModelScope.launch { reminders.attach(id); refresh() } },
        goShelf = {
            place = Place.Shelf
            _screen.value = Screen.Main(Place.Shelf)
        },
        showZoom = { next ->
            backedOnce = false
            zoomBack = _screen.value
            _screen.value = next
        },
    )
    val desk = LedgerDesk(graph, viewModelScope, _message, ::shelfLoaded, reminders::armNext)
    private val writes = ShelfWrites(
        graph = graph,
        scope = viewModelScope,
        screen = _screen,
        batches = _batches,
        soonDays = _soonDays,
        message = _message,
        busy = _busy,
        reminders = reminders,
        refresh = ::refresh,
        openedName = { openedName },
        setOpened = { openedName = it },
        setFocus = { focusName = it },
    )

    init {
        viewModelScope.launch {
            graph.arrivedTick.drop(1).collect {
                if (reminders.visible && ReminderPlan.opens(PullVisit.CLOCK)) reminders.publish(fromClock = true)
            }
        }
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                var rows = graph.store.onShelf()
                val wrote = reminders.backfill(rows)
                if (wrote) rows = graph.store.onShelf()
                Triple(rows, graph.settings.readSoonDays(), graph.store.recentRemoved())
            }
            shelfLoaded(loaded.first, loaded.second, loaded.third)
            _palette.value = withContext(Dispatchers.IO) { graph.settings.readChatColors() }
            if (ReminderPlan.opens(PullVisit.START)) reminders.show(loaded.first, fromClock = false)
        }
    }

    suspend fun readPalette(): ChatColors = withContext(Dispatchers.IO) { graph.settings.readChatColors() }

    fun savePalette(colors: ChatColors) {
        val clean = colors.cleaned()
        _palette.value = clean
        viewModelScope.launch {
            withContext(Dispatchers.IO) { graph.settings.writeChatColors(clean) }
        }
    }

    fun onHostStart() = reminders.onHostStart()
    fun onHostStop() = reminders.onHostStop()
    fun dismissPull() = reminders.dismiss()

    fun goBack(): Boolean {
        if (shots.active) {
            shots.drop()
            return true
        }
        val current = _screen.value
        if (current is Screen.Main && current.place == Place.Shelf) return false
        if (current is Screen.Main) {
            clearToShelf()
            return true
        }
        if (backedOnce) {
            clearToShelf()
            return true
        }
        backedOnce = true
        when (current) {
            is Screen.Zoom -> closeZoom()
            is Screen.Remind -> closeRemind()
            is Screen.Photos -> {
                val name = openedName
                if (name != null) _screen.value = Screen.Dates(name) else closeOverlay()
            }
            is Screen.Confirm -> {
                shots.drop()
                closeOverlay()
            }
            is Screen.Revise -> {
                val name = openedName
                if (name != null) _screen.value = Screen.Dates(name) else closeOverlay()
            }
            else -> closeOverlay()
        }
        return true
    }

    fun refresh() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                Triple(graph.store.onShelf(), graph.settings.readSoonDays(), graph.store.recentRemoved())
            }
            shelfLoaded(loaded.first, loaded.second, loaded.third)
        }
    }

    fun openPulled(batch: StoredBatch) {
        dismissPull()
        openDates(batch.productName)
    }

    fun restoreRemoved(batchId: String) = writes.restore(batchId)

    fun select(next: Place) {
        if (shots.active) shots.drop()
        backedOnce = false
        place = next
        openedName = null
        if (next == Place.Mine) focusName = null
        _screen.value = Screen.Main(next)
    }

    fun toggleThought(index: Int) {
        _chat.update { lines ->
            val line = lines.getOrNull(index) ?: return@update lines
            if (line.mine) return@update lines
            lines.toMutableList().also { copy -> copy[index] = line.copy(thoughtOpen = !line.thoughtOpen) }
        }
    }

    fun ask(text: String) {
        val line = text.trim()
        if (line.isEmpty() || _busy.value) return
        val asked = _chat.value + ChatLine(mine = true, text = line)
        _chat.value = asked + ChatLine(mine = false, text = "", live = true, thoughtOpen = true)
        viewModelScope.launch {
            _busy.value = true
            try {
                val reply = withContext(Dispatchers.IO) {
                    talk.turn(asked.map { it.mine to it.text }, focusName) { thought, say ->
                        paintChat(_chat, thought, say, live = true)
                    }
                }
                paintChat(_chat, reply.thought, reply.text, live = false, cards = reply.cards)
                reminders.armNext()
                refresh()
            } finally {
                _busy.value = false
            }
        }
    }

    fun openDates(productName: String) {
        backedOnce = false
        _message.value = ""
        openedName = productName
        focusName = productName
        _screen.value = Screen.Dates(productName)
    }

    fun renameOpened(draft: String) = writes.renameOpened(draft)

    fun openAddDate(name: String) {
        val source = writes.sourceFor(name) ?: return
        backedOnce = false
        openedName = name
        _screen.value = Screen.Revise(source.id, adding = true, dateText = "", quantity = "1")
    }

    fun openEdit(batch: StoredBatch) {
        backedOnce = false
        openedName = batch.productName
        _screen.value = Screen.Revise(
            batchId = batch.id,
            adding = false,
            dateText = batch.expiry.toString(),
            quantity = batch.quantity.toString(),
        )
    }

    fun editRevise(date: String? = null, quantity: String? = null) {
        val current = _screen.value as? Screen.Revise ?: return
        _screen.value = current.copy(
            dateText = date ?: current.dateText,
            quantity = quantity ?: current.quantity,
            note = "",
        )
    }

    fun saveRevise() = writes.saveRevise()

    fun openRemind(batch: StoredBatch) {
        backedOnce = false
        remindBack = _screen.value
        _screen.value = Screen.Remind(batch.id)
    }

    fun openEngine() {
        backedOnce = false
        _screen.value = Screen.Engine
    }

    fun closeRemind() {
        _message.value = ""
        _screen.value = remindBack ?: Screen.Main(place)
        remindBack = null
    }

    fun openPhotos(batchId: String) {
        backedOnce = false
        _screen.value = Screen.Photos(batchId)
    }

    fun openZoom(batch: StoredBatch, label: String = "") {
        val shotsOf = batchShots(batch)
        if (shotsOf.isEmpty()) {
            _message.value = "这批没有照片"
            return
        }
        val start = shotsOf.indexOfFirst { it.second == label }.let { if (it < 0) 0 else it }
        backedOnce = false
        zoomBack = _screen.value
        _screen.value = Screen.Zoom(
            title = batch.productName,
            paths = shotsOf.map { it.first },
            labels = shotsOf.map { it.second },
            start = start,
        )
    }

    fun closeZoom() {
        _screen.value = zoomBack ?: Screen.Main(place)
        zoomBack = null
    }

    fun closeOverlay() {
        val name = openedName
        if (_screen.value is Screen.Photos && name != null) {
            _screen.value = Screen.Dates(name)
            return
        }
        openedName = null
        _screen.value = Screen.Main(place)
        refresh()
    }

    fun replacePhoto(batchId: String, slot: String, path: String) = writes.replacePhoto(batchId, slot, path)

    fun replaceConfirmPhoto(slot: String, path: String) = shots.replaceConfirm(slot, path)

    fun show(text: String) { _message.value = text }

    fun clearMessage() { _message.value = "" }

    fun beginCapture() = shots.begin()

    fun onShot(kind: CaptureKind, cachePath: String) = shots.onShot(kind, cachePath)

    fun edit(
        name: String? = null,
        expiryText: String? = null,
        quantity: String? = null,
        barcode: String? = null,
    ) = shots.edit(name, expiryText, quantity, barcode)

    fun askOrSave() = shots.askOrSave()

    fun commitMerge(addToExisting: Boolean) = shots.commitMerge(addToExisting)

    fun addOne(batchId: String, quantity: Int) = writes.add(batchId, quantity)

    fun minusOne(batchId: String, quantity: Int) = writes.minus(batchId, quantity)

    fun pull(batchId: String) = writes.pull(batchId)

    fun clearRemoved() = writes.clearRemoved()

    fun saveReminder(
        batchId: String,
        dateText: String,
        hour: Int,
        minute: Int,
        sound: String,
        vibrate: Boolean,
    ) = reminders.save(batchId, dateText, hour, minute, sound, vibrate)

    fun clearReminder(batchId: String) = reminders.clear(batchId)

    private fun shelfLoaded(rows: List<StoredBatch>, soon: Int, gone: List<StoredBatch>) {
        _batches.value = rows
        _soonDays.value = soon
        _removed.value = writes.prioritize(gone)
    }

    private fun clearToShelf() {
        if (shots.active || _screen.value is Screen.Confirm) shots.drop()
        openedName = null
        zoomBack = null
        remindBack = null
        backedOnce = false
        place = Place.Shelf
        _screen.value = Screen.Main(Place.Shelf)
        refresh()
    }

    companion object {
        fun factory(graph: AppGraph): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LedgerModel(graph) as T
                }
            }
        }
    }
}
