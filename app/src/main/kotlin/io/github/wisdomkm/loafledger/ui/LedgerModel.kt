package io.github.wisdomkm.loafledger.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.wisdomkm.loafledger.adapters.ArkSettings
import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.application.CommitResult
import io.github.wisdomkm.loafledger.core.application.PrepareResult
import io.github.wisdomkm.loafledger.core.application.StockInInput
import io.github.wisdomkm.loafledger.core.domain.DateText
import io.github.wisdomkm.loafledger.core.domain.HomeSection
import io.github.wisdomkm.loafledger.core.domain.HomeBoard
import io.github.wisdomkm.loafledger.core.domain.OpenBatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

sealed interface Screen {
    data object Home : Screen

    data object Settings : Screen

    data class Confirm(
        val photoPath: String,
        val name: String,
        val expiryText: String,
        val quantity: String,
        val note: String,
        val requestId: String,
        val merge: OpenBatch?,
    ) : Screen
}

class LedgerModel(private val graph: AppGraph) : ViewModel() {
    private val _screen = MutableStateFlow<Screen>(Screen.Home)
    val screen: StateFlow<Screen> = _screen
    private val _home = MutableStateFlow<List<HomeSection>>(emptyList())
    val home: StateFlow<List<HomeSection>> = _home
    private val _message = MutableStateFlow("")
    val message: StateFlow<String> = _message
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val today = LocalDate.now()
            _home.value = withContext(Dispatchers.IO) {
                HomeBoard.sections(graph.store.all(), today)
            }
        }
    }

    fun openSettings() {
        _screen.value = Screen.Settings
    }

    fun closeSettings() {
        _screen.value = Screen.Home
        refresh()
    }

    fun show(text: String) {
        _message.value = text
    }

    fun onCaptured(cachePath: String) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            val requestId = UUID.randomUUID().toString()
            val read = try {
                val kept = withContext(Dispatchers.IO) { graph.photos.keep(cachePath) }
                withContext(Dispatchers.IO) { graph.reader.read(kept, requestId) }
                    .let { kept to it }
            } catch (error: java.io.IOException) {
                _message.value = "照片没有保存，请重拍"
                _busy.value = false
                return@launch
            }
            val (path, label) = read
            _screen.value = Screen.Confirm(
                photoPath = path,
                name = label.name,
                expiryText = label.expiryText,
                quantity = "1",
                note = label.note,
                requestId = requestId,
                merge = null,
            )
            _busy.value = false
        }
    }

    fun edit(name: String? = null, expiryText: String? = null, quantity: String? = null) {
        val current = _screen.value as? Screen.Confirm ?: return
        _screen.value = current.copy(
            name = name ?: current.name,
            expiryText = expiryText ?: current.expiryText,
            quantity = quantity ?: current.quantity,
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

    fun addOne(batchId: String, quantity: Int) {
        change(batchId, quantity + 1)
    }

    fun minusOne(batchId: String, quantity: Int) {
        if (quantity <= 1) return
        change(batchId, quantity - 1)
    }

    fun pull(batchId: String) {
        viewModelScope.launch {
            val requestId = UUID.randomUUID().toString()
            val reason = withContext(Dispatchers.IO) {
                graph.shelf.markRemoved(batchId, requestId)
            }
            _message.value = if (reason == null) "已下架" else reasonText(reason)
            refresh()
        }
    }

    suspend fun loadSettings(): ArkSettings = graph.settings.read()

    fun saveSettings(settings: ArkSettings, onDone: () -> Unit) {
        viewModelScope.launch {
            graph.settings.write(settings)
            _message.value = "设置已保存"
            onDone()
        }
    }

    private fun change(batchId: String, quantity: Int) {
        viewModelScope.launch {
            val requestId = UUID.randomUUID().toString()
            val reason = withContext(Dispatchers.IO) {
                graph.shelf.setQuantity(batchId, quantity, requestId)
            }
            if (reason != null) _message.value = reasonText(reason)
            refresh()
        }
    }

    private fun prepare(current: Screen.Confirm): PrepareResult.Ready? {
        val expiry = DateText.parse(current.expiryText)
        if (expiry == null) {
            _screen.value = current.copy(note = "日期请写成 2026-12-16")
            return null
        }
        val quantity = current.quantity.toIntOrNull()
        if (quantity == null) {
            _screen.value = current.copy(note = "个数请填数字")
            return null
        }
        val prepared = graph.stockIn.prepare(
            StockInInput(current.requestId, current.name, expiry, quantity, current.photoPath),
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
                _message.value = if (result.merged) "已把个数加上去" else "已入库"
                _screen.value = Screen.Home
                refresh()
            }
        }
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
