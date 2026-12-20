package io.github.wisdomkm.loafledger.ui

import io.github.wisdomkm.loafledger.adapters.BarcodeImage
import io.github.wisdomkm.loafledger.adapters.LabelRead
import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.application.CommitResult
import io.github.wisdomkm.loafledger.core.application.PrepareResult
import io.github.wisdomkm.loafledger.core.application.StockInInput
import io.github.wisdomkm.loafledger.core.domain.ConfirmNote
import io.github.wisdomkm.loafledger.core.domain.DateText
import io.github.wisdomkm.loafledger.core.domain.KnownNames
import io.github.wisdomkm.loafledger.core.domain.ProductCodes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/** Barcode, front, and date photos, then the confirm page. */
class CaptureFlow(
    private val graph: AppGraph,
    private val scope: CoroutineScope,
    private val screen: MutableStateFlow<Screen>,
    private val busy: MutableStateFlow<Boolean>,
    private val message: MutableStateFlow<String>,
    private val capture: MutableStateFlow<CaptureStep?>,
    private val onStocked: (String) -> Unit,
    private val goShelf: () -> Unit,
    private val showZoom: (Screen) -> Unit,
    private val reloadKinds: () -> Unit,
) {
    private var generation = 0
    private var nameJob: Deferred<LabelRead>? = null
    private var requestId: String? = null
    private var heldBarcode: Held? = null
    private var heldFront: Held? = null
    private var matchedName: String? = null
    private var matchedFront: String? = null
    private var heldConfirm: Screen.Confirm? = null

    val active: Boolean get() = capture.value != null

    fun drop() {
        generation += 1
        nameJob?.cancel()
        nameJob = null
        requestId = null
        heldBarcode = null
        heldFront = null
        matchedName = null
        matchedFront = null
        heldConfirm = null
        capture.value = null
        busy.value = false
    }

    fun openReview() {
        val ready = heldConfirm ?: return
        if (busy.value) return
        screen.value = ready
        heldConfirm = null
        capture.value = null
        requestId = null
    }

    fun begin() {
        if (busy.value) return
        drop()
        requestId = UUID.randomUUID().toString()
        message.value = ""
        capture.value = CaptureStep(
            CaptureKind.Barcode,
            "拍条码",
            "先对上是不是同一种货。对上了，接下来只拍日期。",
        )
    }

    fun onShot(kind: CaptureKind, cachePath: String) = accept(kind, listOf(cachePath))

    fun onAlbum(paths: List<String>) {
        val kind = capture.value?.kind ?: return
        accept(kind, paths)
    }

    private fun accept(kind: CaptureKind, paths: List<String>) {
        val current = capture.value ?: return
        if (paths.isEmpty() || current.ready || current.kind != kind || busy.value) return
        val gen = generation
        val id = requestId ?: UUID.randomUUID().toString().also { requestId = it }
        busy.value = true
        scope.launch {
            try {
                var left = paths
                while (left.isNotEmpty() && gen == generation) {
                    val step = capture.value ?: break
                    if (step.ready) break
                    val kept = try {
                        withContext(Dispatchers.IO) { graph.photos.keep(left.first()) }
                    } catch (_: Exception) {
                        null
                    }
                    if (gen != generation) return@launch
                    if (kept == null) {
                        message.value = "照片没有保存，请重拍"
                        return@launch
                    }
                    when (step.kind) {
                        CaptureKind.Barcode -> afterBarcode(kept, id, gen)
                        CaptureKind.Front -> afterFront(kept, id, gen)
                        CaptureKind.Date -> afterDate(kept, id, gen)
                    }
                    left = left.drop(1)
                }
            } finally {
                if (gen == generation) busy.value = false
            }
        }
    }

    fun edit(
        name: String? = null,
        expiryText: String? = null,
        quantity: String? = null,
        barcode: String? = null,
        category: String? = null,
    ) {
        val current = screen.value as? Screen.Confirm ?: return
        val onlyCategory = category != null && name == null && expiryText == null && quantity == null && barcode == null
        screen.value = current.copy(
            name = name ?: current.name,
            expiryText = expiryText ?: current.expiryText,
            quantity = quantity ?: current.quantity,
            barcode = barcode ?: current.barcode,
            category = category ?: current.category,
            nameEdited = if (name != null) true else current.nameEdited,
            merge = if (onlyCategory) current.merge else null,
        )
    }

    fun askOrSave() {
        if (busy.value) return
        val current = screen.value as? Screen.Confirm ?: return
        val input = inputOf(current) ?: return
        busy.value = true
        scope.launch {
            try {
                val prepared = withContext(Dispatchers.IO) { graph.stockIn.prepare(input) }
                if (prepared is PrepareResult.Rejected) {
                    val shown = screen.value as? Screen.Confirm ?: return@launch
                    screen.value = shown.copy(note = reasonText(prepared.reason))
                    return@launch
                }
                val ready = prepared as PrepareResult.Ready
                val existing = ready.existing
                if (existing != null) {
                    val shown = screen.value as? Screen.Confirm ?: return@launch
                    screen.value = shown.copy(
                        merge = existing,
                        note = "这批已经有 ${existing.quantity} 个。加上去，还是另开一批？",
                    )
                    return@launch
                }
                finish(ready, addToExisting = false)
            } finally {
                busy.value = false
            }
        }
    }

    fun commitMerge(addToExisting: Boolean) {
        if (busy.value) return
        val current = screen.value as? Screen.Confirm ?: return
        val input = inputOf(current) ?: return
        busy.value = true
        scope.launch {
            try {
                val prepared = withContext(Dispatchers.IO) { graph.stockIn.prepare(input) }
                if (prepared is PrepareResult.Rejected) {
                    val shown = screen.value as? Screen.Confirm ?: return@launch
                    screen.value = shown.copy(note = reasonText(prepared.reason))
                    return@launch
                }
                finish(prepared as PrepareResult.Ready, addToExisting)
            } finally {
                busy.value = false
            }
        }
    }

    fun replaceConfirm(slot: String, path: String) {
        if (screen.value !is Screen.Confirm) return
        scope.launch {
            val kept = withContext(Dispatchers.IO) { runCatching { graph.photos.keep(path) }.getOrNull() }
            if (kept == null) {
                message.value = "照片没有保存，请重拍"
                return@launch
            }
            val shown = screen.value as? Screen.Confirm ?: return@launch
            when (slot) {
                "front" -> screen.value = shown.copy(namePhotoPath = kept)
                "date" -> screen.value = shown.copy(datePhotoPath = kept)
                "barcode" -> {
                    screen.value = shown.copy(barcodePhotoPath = kept)
                    val code = withContext(Dispatchers.IO) { ProductCodes.normalize(BarcodeImage.read(kept)) }
                    val again = screen.value as? Screen.Confirm ?: return@launch
                    if (again.barcodePhotoPath == kept && code.isNotEmpty()) {
                        screen.value = again.copy(barcode = code)
                    }
                }
            }
        }
    }

    private fun inputOf(current: Screen.Confirm): StockInInput? {
        val expiry = DateText.parse(current.expiryText)
        if (expiry == null) {
            screen.value = current.copy(note = "日期可以写成 20261217，或 2026-12-17")
            return null
        }
        val quantity = current.quantity.toIntOrNull()
        if (quantity == null) {
            screen.value = current.copy(note = "个数请填数字")
            return null
        }
        return StockInInput(
            requestId = current.requestId,
            productName = current.name,
            expiry = expiry,
            quantity = quantity,
            photoPath = current.datePhotoPath,
            namePhotoPath = current.namePhotoPath,
            barcode = current.barcode,
            barcodePhotoPath = current.barcodePhotoPath,
            acceptReadName = current.nameEdited,
        )
    }

    private suspend fun finish(ready: PrepareResult.Ready, addToExisting: Boolean) {
        when (val result = withContext(Dispatchers.IO) { graph.stockIn.commit(ready, addToExisting) }) {
            is CommitResult.Rejected -> {
                val current = screen.value as? Screen.Confirm ?: return
                screen.value = current.copy(note = reasonText(result.reason))
            }
            is CommitResult.Saved -> {
                val category = (screen.value as? Screen.Confirm)?.category.orEmpty()
                if (category.isNotBlank()) {
                    withContext(Dispatchers.IO) { graph.kinds.put(ready.name, category) }
                    reloadKinds()
                }
                message.value = ""
                goShelf()
                onStocked(result.batchId)
            }
        }
    }

    private suspend fun afterBarcode(path: String, id: String, gen: Int) {
        val local = withContext(Dispatchers.IO) { ProductCodes.normalize(BarcodeImage.read(path)) }
        val read = if (local.isNotEmpty()) null else withContext(Dispatchers.IO) { graph.reader.readBarcode(path, id) }
        if (gen != generation) return
        val code = local.ifEmpty { ProductCodes.normalize(read?.barcode.orEmpty()) }
        heldBarcode = Held(path, code, read?.note.orEmpty())
        val prior = if (code.isEmpty()) null else withContext(Dispatchers.IO) { graph.store.latestByBarcode(code) }
        if (gen != generation) return
        if (prior != null) {
            matchedName = prior.productName
            matchedFront = prior.namePhotoPath.ifBlank { prior.photoPath }
            capture.value = CaptureStep(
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
            capture.value = CaptureStep(CaptureKind.Front, "拍正面", detail)
        }
    }

    fun openPhoto(label: String) {
        val current = screen.value as? Screen.Confirm ?: return
        val shotsOf = listOf(
            current.namePhotoPath to "商品名",
            current.datePhotoPath to "日期",
            current.barcodePhotoPath to "条码",
        ).filter { it.first.isNotBlank() }
        if (shotsOf.isEmpty()) return
        val start = shotsOf.indexOfFirst { it.second == label }.coerceAtLeast(0)
        showZoom(
            Screen.Zoom(
                title = current.name.ifBlank { "核对" },
                paths = shotsOf.map { it.first },
                labels = shotsOf.map { it.second },
                start = start,
            ),
        )
    }

    private suspend fun afterFront(path: String, id: String, gen: Int) {
        if (gen != generation) return
        heldFront = Held(path, "", "")
        nameJob?.cancel()
        nameJob = scope.async(Dispatchers.IO) { graph.reader.readName(path, id) }
        capture.value = CaptureStep(CaptureKind.Date, "拍日期", "再拍带日期的那一面。")
    }

    private suspend fun afterDate(path: String, id: String, gen: Int) {
        val pendingName = nameJob
        val dateJob = scope.async(Dispatchers.IO) { graph.reader.readDate(path, id) }
        val named = try {
            pendingName?.await()
        } catch (_: CancellationException) {
            null
        } catch (_: Exception) {
            null
        }
        val read = try {
            dateJob.await()
        } catch (_: CancellationException) {
            if (gen != generation) return
            LabelRead(name = "", expiryText = "", note = "")
        } catch (_: Exception) {
            LabelRead(name = "", expiryText = "", note = "")
        }
        if (gen != generation) {
            dateJob.cancel()
            return
        }
        val frontHeld = heldFront
        val front = if (named == null || frontHeld == null) {
            frontHeld
        } else {
            frontHeld.copy(text = named.name, note = named.note)
        }
        val barcode = heldBarcode
        val known = withContext(Dispatchers.IO) { graph.store.productNames() }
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
        heldConfirm = Screen.Confirm(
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
        nameJob = null
        heldBarcode = null
        heldFront = null
        matchedName = null
        matchedFront = null
        capture.value = CaptureStep(CaptureKind.Date, "可以核对了", "三张都齐了。", ready = true)
    }

    private fun ownerFault(raw: String): String {
        val cleaned = raw.replace(Regex("""\s*编号\s*\S+"""), "").trim()
        if (cleaned.isBlank()) return ""
        if (cleaned.contains("没有认全") || cleaned.contains("没认出") || cleaned.contains("没认出来")) return ""
        return cleaned
    }

    private data class Held(val path: String, val text: String, val note: String)
}
