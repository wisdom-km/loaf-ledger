package io.github.wisdomkm.loafledger.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.wisdomkm.loafledger.adapters.ArkSettings
import io.github.wisdomkm.loafledger.adapters.BarcodeImage
import io.github.wisdomkm.loafledger.assistant.ShelfTalk
import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.application.CommitResult
import io.github.wisdomkm.loafledger.core.application.PrepareResult
import io.github.wisdomkm.loafledger.core.application.StockInInput
import io.github.wisdomkm.loafledger.adapters.ShopClock
import io.github.wisdomkm.loafledger.core.application.RenameOutcome
import io.github.wisdomkm.loafledger.core.application.ReviseOutcome
import io.github.wisdomkm.loafledger.core.domain.ConfirmNote
import io.github.wisdomkm.loafledger.core.domain.DateText
import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.domain.KnownNames
import io.github.wisdomkm.loafledger.core.domain.NameText
import io.github.wisdomkm.loafledger.core.domain.ProductCodes
import io.github.wisdomkm.loafledger.core.domain.PullVisit
import io.github.wisdomkm.loafledger.core.domain.ReminderPlan
import io.github.wisdomkm.loafledger.core.domain.ReminderWhen
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.SoonWindow
import io.github.wisdomkm.loafledger.core.domain.HomeBoard
import io.github.wisdomkm.loafledger.core.domain.HomeSection
import io.github.wisdomkm.loafledger.core.domain.OpenBatch
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

enum class Place { Shelf, Calendar, Mine }

enum class CaptureKind { Barcode, Front, Date }

data class CaptureStep(val kind: CaptureKind, val title: String, val detail: String)

sealed interface Screen {
    data class Main(val place: Place) : Screen

    data class Confirm(
        val namePhotoPath: String,
        val datePhotoPath: String,
        val name: String,
        val expiryText: String,
        val quantity: String,
        val note: String,
        val requestId: String,
        val merge: OpenBatch?,
        val barcode: String = "",
        val barcodePhotoPath: String = "",
        val nameEdited: Boolean = false,
    ) : Screen

    data class Photos(val batchId: String) : Screen

    data class Dates(val productName: String) : Screen

    data class Revise(
        val batchId: String,
        val adding: Boolean,
        val dateText: String,
        val quantity: String,
        val note: String = "",
    ) : Screen

    data class Zoom(
        val title: String,
        val paths: List<String>,
        val labels: List<String>,
        val start: Int = 0,
    ) : Screen

    data object Engine : Screen

    data class Remind(val batchId: String) : Screen
}

data class ChatLine(val mine: Boolean, val text: String, val thought: String = "")

private data class Held(val path: String, val text: String, val note: String)

class LedgerModel(private val graph: AppGraph) : ViewModel() {
    private var place = Place.Shelf
    private val _screen = MutableStateFlow<Screen>(Screen.Main(Place.Shelf))
    val screen: StateFlow<Screen> = _screen
    private val _batches = MutableStateFlow<List<StoredBatch>>(emptyList())
    val batches: StateFlow<List<StoredBatch>> = _batches
    private val _home = MutableStateFlow<List<HomeSection>>(emptyList())
    val home: StateFlow<List<HomeSection>> = _home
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
    private val _capture = MutableStateFlow<CaptureStep?>(null)
    val capture: StateFlow<CaptureStep?> = _capture
    private val _pullLines = MutableStateFlow<List<String>>(emptyList())
    val pullLines: StateFlow<List<String>> = _pullLines
    private var hiddenPull = emptySet<String>()
    private var shownPull = emptyList<String>()
    private var hostVisible = false
    private var generation = 0
    private var requestId: String? = null
    private var heldBarcode: Held? = null
    private var heldFront: Held? = null
    private var heldDate: Held? = null
    private var matchedName: String? = null
    private var matchedFront: String? = null

    init {
        refresh()
        viewModelScope.launch {
            graph.arrivedTick.drop(1).collect {
                if (hostVisible && ReminderPlan.opens(PullVisit.CLOCK)) publishPull(fromClock = true)
            }
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                prepareReminders()
                prepareSounds()
            }
            refresh()
            if (ReminderPlan.opens(PullVisit.START)) publishPull()
        }
    }

    fun onHostStart() {
        hostVisible = true
    }

    /** Leaving the app hides the list. Coming back does not open it again. */
    fun onHostStop() {
        hostVisible = false
        if (!ReminderPlan.opens(PullVisit.RETURN)) {
            shownPull = emptyList()
            _pullLines.value = emptyList()
        }
    }

    fun dismissPull() {
        hiddenPull = hiddenPull + shownPull
        shownPull = emptyList()
        _pullLines.value = emptyList()
    }

    private fun publishPull(fromClock: Boolean = false) {
        viewModelScope.launch {
            val due = withContext(Dispatchers.IO) {
                ReminderPlan.arrived(graph.store.all(), Instant.now())
            }.filter { fromClock || it.id !in hiddenPull }
            shownPull = due.map { it.id }
            _pullLines.value = due.map { "${it.productName}，${it.quantity} 个" }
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
    }

    fun goBack(): Boolean {
        if (_capture.value != null) {
            dropCapture()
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
                dropCapture()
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
            val today = LocalDate.now()
            val loaded = withContext(Dispatchers.IO) {
                graph.store.all() to graph.settings.readSoonDays()
            }
            _batches.value = loaded.first
            _soonDays.value = loaded.second
            _home.value = HomeBoard.sections(loaded.first, today, loaded.second)
        }
    }

    fun select(next: Place) {
        if (_capture.value != null) dropCapture()
        backedOnce = false
        place = next
        openedName = null
        if (next == Place.Mine) focusName = null
        _screen.value = Screen.Main(next)
    }

    fun ask(text: String) {
        val line = text.trim()
        if (line.isEmpty() || _busy.value) return
        _chat.value = _chat.value + ChatLine(mine = true, text = line)
        viewModelScope.launch {
            _busy.value = true
            val reply = withContext(Dispatchers.IO) { talk.turn(_chat.value.map { it.mine to it.text }, focusName) }
            _chat.value = _chat.value + ChatLine(mine = false, text = reply.text, thought = reply.thought)
            armNext()
            refresh()
            _busy.value = false
        }
    }

    fun openDates(productName: String) {
        backedOnce = false
        _message.value = ""
        openedName = productName
        focusName = productName
        _screen.value = Screen.Dates(productName)
    }

    fun renameOpened(draft: String) {
        val from = (_screen.value as? Screen.Dates)?.productName ?: return
        val name = NameText.normalize(draft)
        if (name.isEmpty()) {
            _message.value = "请填写品名"
            return
        }
        if (name == NameText.normalize(from)) {
            _message.value = ""
            return
        }
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val outcome = graph.goodsName.rename(from, name, UUID.randomUUID().toString())
                Triple(outcome, graph.store.all(), graph.settings.readSoonDays())
            }
            when (val outcome = loaded.first) {
                is RenameOutcome.Rejected -> {
                    _message.value = if (outcome.reason == RejectReason.BLANK_NAME) {
                        "请填写品名"
                    } else {
                        "这个品名已经不在架上。"
                    }
                }
                RenameOutcome.Saved -> {
                    _message.value = ""
                    _batches.value = loaded.second
                    _soonDays.value = loaded.third
                    _home.value = HomeBoard.sections(loaded.second, LocalDate.now(), loaded.third)
                    openedName = name
                    focusName = name
                    if (_screen.value is Screen.Dates) _screen.value = Screen.Dates(name)
                }
            }
        }
    }

    fun openAddDate(name: String) {
        val source = _batches.value
            .filter { it.status == ShelfStatus.ON_SHELF && it.productName == name }
            .maxByOrNull { it.stockedAt }
            ?: return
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

    fun saveRevise() {
        if (_busy.value) return
        val current = _screen.value as? Screen.Revise ?: return
        val expiry = DateText.parse(current.dateText)
        val quantity = current.quantity.trim().toIntOrNull()
        if (expiry == null) {
            _screen.value = current.copy(note = "日期没看懂。可以写 20261223")
            return
        }
        if (quantity == null || quantity < 1) {
            _screen.value = current.copy(note = "个数至少是 1")
            return
        }
        val requestId = UUID.randomUUID().toString()
        _busy.value = true
        viewModelScope.launch {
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
                    val shown = _screen.value as? Screen.Revise ?: return@launch
                    _screen.value = shown.copy(note = reasonText(outcome.reason))
                }
                is ReviseOutcome.Saved -> {
                    _message.value = ""
                    val name = openedName
                    if (name != null) _screen.value = Screen.Dates(name)
                    withContext(Dispatchers.IO) {
                        if (outcome.dateChanged) {
                            val batch = graph.store.all().firstOrNull { it.id == outcome.batchId }
                            if (batch?.reminderAt != null) {
                                graph.shelf.setReminder(
                                    batch.id,
                                    null,
                                    requestId,
                                    batch.reminderSound,
                                    batch.reminderVibrate,
                                )
                            }
                            attachReminder(outcome.batchId)
                        } else {
                            armNext()
                        }
                    }
                    refresh()
                }
            }
            } finally {
                _busy.value = false
            }
        }
    }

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
        val shots = batchShots(batch)
        if (shots.isEmpty()) {
            _message.value = "这批没有照片"
            return
        }
        val start = shots.indexOfFirst { it.second == label }.let { if (it < 0) 0 else it }
        backedOnce = false
        zoomBack = _screen.value
        _screen.value = Screen.Zoom(
            title = batch.productName,
            paths = shots.map { it.first },
            labels = shots.map { it.second },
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

    fun show(text: String) {
        _message.value = text
    }

    fun beginCapture() {
        if (_busy.value) return
        dropCapture()
        requestId = UUID.randomUUID().toString()
        _message.value = ""
        _capture.value = CaptureStep(
            CaptureKind.Barcode,
            "拍条码",
            "先对上是不是同一种货。对上了，接下来只拍日期。",
        )
    }

    fun cancelCapture() = dropCapture()

    fun onShot(kind: CaptureKind, cachePath: String) {
        val current = _capture.value ?: return
        if (current.kind != kind || _busy.value) return
        val gen = generation
        val id = requestId ?: UUID.randomUUID().toString().also { requestId = it }
        _busy.value = true
        viewModelScope.launch {
            val kept = try {
                withContext(Dispatchers.IO) { graph.photos.keep(cachePath) }
            } catch (error: java.io.IOException) {
                null
            }
            if (gen != generation) return@launch
            if (kept == null) {
                _busy.value = false
                _message.value = "照片没有保存，请重拍"
                return@launch
            }
            when (kind) {
                CaptureKind.Barcode -> afterBarcode(kept, id, gen)
                CaptureKind.Front -> afterFront(kept, id, gen)
                CaptureKind.Date -> afterDate(kept, id, gen)
            }
        }
    }

    fun edit(
        name: String? = null,
        expiryText: String? = null,
        quantity: String? = null,
        barcode: String? = null,
    ) {
        val current = _screen.value as? Screen.Confirm ?: return
        _screen.value = current.copy(
            name = name ?: current.name,
            expiryText = expiryText ?: current.expiryText,
            quantity = quantity ?: current.quantity,
            barcode = barcode ?: current.barcode,
            nameEdited = if (name != null) true else current.nameEdited,
            merge = null,
        )
    }

    fun askOrSave() {
        val current = _screen.value as? Screen.Confirm ?: return
        val prepared = prepare(current) ?: return
        val existing = prepared.existing
        if (existing != null) {
            _screen.value = current.copy(
                merge = existing,
                note = "这批已经有 ${existing.quantity} 个。加上去，还是另开一批？",
            )
            return
        }
        finish(prepared, addToExisting = false)
    }

    fun commitMerge(addToExisting: Boolean) {
        val current = _screen.value as? Screen.Confirm ?: return
        val prepared = prepare(current) ?: return
        finish(prepared, addToExisting)
    }

    fun addOne(batchId: String, quantity: Int) = change(batchId, quantity + 1)

    fun minusOne(batchId: String, quantity: Int) {
        viewModelScope.launch {
            val id = UUID.randomUUID().toString()
            val reason = withContext(Dispatchers.IO) { graph.shelf.sellOne(batchId, quantity, id) }
            _message.value = if (reason != null) reasonText(reason) else ""
            armNext()
            refresh()
        }
    }

    fun pull(batchId: String) {
        viewModelScope.launch {
            val id = UUID.randomUUID().toString()
            val reason = withContext(Dispatchers.IO) { graph.shelf.markRemoved(batchId, id) }
            _message.value = if (reason == null) "" else reasonText(reason)
            armNext()
            refresh()
        }
    }

    fun saveReminder(
        batchId: String,
        dateText: String,
        hour: Int,
        minute: Int,
        sound: String,
        vibrate: Boolean,
    ) {
        val date = DateText.parse(dateText) ?: run {
            _message.value = "日期可以写成 20261217，或 2026-12-17"
            return
        }
        val at = date.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                graph.shelf.setReminder(batchId, at, UUID.randomUUID().toString(), sound, vibrate)
            }
            _message.value = ""
            armNext()
            refresh()
            closeRemind()
        }
    }

    fun clearReminder(batchId: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val current = graph.store.all().firstOrNull { it.id == batchId }
                graph.shelf.setReminder(
                    batchId,
                    null,
                    UUID.randomUUID().toString(),
                    current?.reminderSound.orEmpty(),
                    current?.reminderVibrate ?: true,
                )
            }
            _message.value = ""
            armNext()
            refresh()
            closeRemind()
        }
    }

    suspend fun loadSettings(): ArkSettings = graph.settings.read()

    suspend fun loadClock(): ShopClock = graph.settings.readClock()

    fun saveSettings(settings: ArkSettings) {
        viewModelScope.launch {
            graph.settings.write(settings)
            _message.value = "设置已保存"
        }
    }

    fun saveClock(clock: ShopClock) {
        val saved = clock.cleaned()
        viewModelScope.launch {
            graph.settings.writeClock(saved)
            _message.value = "新入库的货，在到期前一天的 %02d:%02d 提醒。已经记下的不动。".format(saved.hour, saved.minute)
        }
    }

    suspend fun probe(settings: ArkSettings): String {
        return withContext(Dispatchers.IO) {
            graph.reader.probe(settings, UUID.randomUUID().toString())
        }
    }

    private fun dropCapture() {
        generation += 1
        requestId = null
        heldBarcode = null
        heldFront = null
        heldDate = null
        matchedName = null
        matchedFront = null
        _capture.value = null
        _busy.value = false
    }

    private suspend fun afterBarcode(path: String, id: String, gen: Int) {
        val local = withContext(Dispatchers.IO) { ProductCodes.normalize(BarcodeImage.read(path)) }
        val read = if (local.isNotEmpty()) null else withContext(Dispatchers.IO) { graph.reader.readBarcode(path, id) }
        if (gen != generation) return
        val code = local.ifEmpty { ProductCodes.normalize(read?.barcode.orEmpty()) }
        heldBarcode = Held(path, code, read?.note.orEmpty())
        val prior = if (code.isEmpty()) {
            null
        } else {
            withContext(Dispatchers.IO) { ProductCodes.latest(graph.store.all(), code) }
        }
        if (gen != generation) return
        if (prior != null) {
            matchedName = prior.productName
            matchedFront = prior.namePhotoPath.ifBlank { prior.photoPath }
            _capture.value = CaptureStep(
                CaptureKind.Date,
                "拍日期",
                "对上了：${prior.productName}。再拍带日期的那一面。",
            )
        } else {
            val detail = if (code.isEmpty()) {
                "没认出条码。先拍正面，核对时可以手填条码。"
            } else {
                "这是新货。再拍包装正面。"
            }
            _capture.value = CaptureStep(CaptureKind.Front, "拍正面", detail)
        }
        _busy.value = false
    }

    private suspend fun afterFront(path: String, id: String, gen: Int) {
        val read = withContext(Dispatchers.IO) { graph.reader.readName(path, id) }
        if (gen != generation) return
        heldFront = Held(path, read.name, read.note)
        _capture.value = CaptureStep(CaptureKind.Date, "拍日期", "再拍带日期的那一面。")
        _busy.value = false
    }

    private suspend fun afterDate(path: String, id: String, gen: Int) {
        val read = withContext(Dispatchers.IO) { graph.reader.readDate(path, id) }
        if (gen != generation) return
        val front = heldFront
        val barcode = heldBarcode
        val known = withContext(Dispatchers.IO) { graph.store.all().map { it.productName } }
        if (gen != generation) return
        val chosen = matchedName ?: KnownNames.prefer(front?.text.orEmpty(), known)
        val summary = ConfirmNote.say(
            barcode = barcode?.text.orEmpty(),
            name = chosen,
            expiryText = read.expiryText,
            matchedName = matchedName,
        )
        val note = listOf(
            ownerFault(barcode?.note.orEmpty()),
            ownerFault(front?.note.orEmpty()),
            ownerFault(read.note),
            summary,
        ).filter { it.isNotBlank() }.distinct().joinToString("")
        _screen.value = Screen.Confirm(
            namePhotoPath = front?.path ?: matchedFront.orEmpty(),
            datePhotoPath = path,
            name = chosen,
            expiryText = read.expiryText,
            quantity = "1",
            note = note,
            requestId = id,
            merge = null,
            barcode = barcode?.text.orEmpty(),
            barcodePhotoPath = barcode?.path.orEmpty(),
        )
        _capture.value = null
        heldBarcode = null
        heldFront = null
        heldDate = null
        matchedName = null
        matchedFront = null
        requestId = null
        _busy.value = false
    }

    private fun ownerFault(raw: String): String {
        val cleaned = raw.replace(Regex("""\s*编号\s*\S+"""), "").trim()
        if (cleaned.isBlank()) return ""
        if (cleaned.contains("没有认全") || cleaned.contains("没认出") || cleaned.contains("没认出来")) return ""
        return cleaned
    }

    private fun change(batchId: String, quantity: Int) {
        viewModelScope.launch {
            val id = UUID.randomUUID().toString()
            val reason = withContext(Dispatchers.IO) { graph.shelf.setQuantity(batchId, quantity, id) }
            if (reason != null) _message.value = reasonText(reason)
            refresh()
        }
    }

    private fun prepare(current: Screen.Confirm): PrepareResult.Ready? {
        val expiry = DateText.parse(current.expiryText)
        if (expiry == null) {
            _screen.value = current.copy(note = "日期可以写成 20261217，或 2026-12-17")
            return null
        }
        val quantity = current.quantity.toIntOrNull()
        if (quantity == null) {
            _screen.value = current.copy(note = "个数请填数字")
            return null
        }
        val prepared = graph.stockIn.prepare(
            StockInInput(
                requestId = current.requestId,
                productName = current.name,
                expiry = expiry,
                quantity = quantity,
                photoPath = current.datePhotoPath,
                namePhotoPath = current.namePhotoPath,
                barcode = current.barcode,
                barcodePhotoPath = current.barcodePhotoPath,
                acceptReadName = current.nameEdited,
            ),
        )
        if (prepared is PrepareResult.Rejected) {
            _screen.value = current.copy(note = reasonText(prepared.reason))
            return null
        }
        return prepared as PrepareResult.Ready
    }

    private fun finish(ready: PrepareResult.Ready, addToExisting: Boolean) {
        when (val result = graph.stockIn.commit(ready, addToExisting)) {
            is CommitResult.Rejected -> {
                val current = _screen.value as? Screen.Confirm ?: return
                _screen.value = current.copy(note = reasonText(result.reason))
            }
            is CommitResult.Saved -> {
                _message.value = ""
                place = Place.Shelf
                _screen.value = Screen.Main(Place.Shelf)
                viewModelScope.launch {
                    withContext(Dispatchers.IO) { attachReminder(result.batchId) }
                    refresh()
                }
            }
        }
    }

    private suspend fun prepareReminders() {
        if (!graph.settings.remindersPrepared()) {
            val clock = graph.settings.readClock()
            val now = ZonedDateTime.now()
            graph.store.all()
                .filter { it.status == ShelfStatus.ON_SHELF && it.reminderAt == null }
                .forEach { batch ->
                    val at = ReminderWhen.plan(batch.expiry, now, clock.hour, clock.minute) ?: return@forEach
                    graph.shelf.setReminder(batch.id, at, UUID.randomUUID().toString(), clock.sound, clock.vibrate)
                }
            graph.settings.markRemindersPrepared()
        }
        armNext()
    }

    private suspend fun attachReminder(batchId: String) {
        val batch = graph.store.all().firstOrNull { it.id == batchId } ?: return
        if (batch.reminderAt != null) {
            armNext()
            return
        }
        val clock = graph.settings.readClock()
        val at = ReminderWhen.plan(batch.expiry, ZonedDateTime.now(), clock.hour, clock.minute)
        if (at != null) {
            graph.shelf.setReminder(batch.id, at, UUID.randomUUID().toString(), clock.sound, clock.vibrate)
        }
        armNext()
    }

    private suspend fun prepareSounds() {
        if (graph.settings.soundsPrepared()) return
        val clock = graph.settings.readClock()
        graph.store.all()
            .filter { it.reminderAt != null }
            .forEach { batch -> graph.shelf.copyTone(batch.id, clock.sound, clock.vibrate) }
        graph.settings.markSoundsPrepared()
    }

    private suspend fun armNext() {
        val now = Instant.now()
        val rows = graph.store.all()
        val due = ReminderPlan.pending(rows, now)
        val upcoming = ReminderPlan.upcoming(rows, now)
        val at = when {
            due.isNotEmpty() -> now.plusSeconds(2).toEpochMilli()
            upcoming != null -> upcoming.toEpochMilli()
            else -> null
        }
        graph.alarms.armNext(at)
    }

    private fun clearToShelf() {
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
