package io.github.wisdomkm.loafledger.ui

import io.github.wisdomkm.loafledger.adapters.ArkSettings
import io.github.wisdomkm.loafledger.adapters.ShopClock
import io.github.wisdomkm.loafledger.composition.AppGraph
import io.github.wisdomkm.loafledger.core.domain.LedgerPreview
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Settings, logs, and ledger backup. Kept off LedgerModel so that file stays small. */
class LedgerDesk(
    private val graph: AppGraph,
    private val scope: CoroutineScope,
    private val message: MutableStateFlow<String>,
    private val applyShelf: (List<StoredBatch>, Int, List<StoredBatch>) -> Unit,
    private val armNext: suspend () -> Unit,
) {
    suspend fun loadSettings(): ArkSettings = graph.settings.read()

    suspend fun loadClock(): ShopClock = graph.settings.readClock()

    fun saveSettings(settings: ArkSettings) {
        scope.launch {
            graph.settings.write(settings)
            message.value = "设置已保存"
        }
    }

    fun saveClock(clock: ShopClock) {
        val saved = clock.cleaned()
        scope.launch {
            graph.settings.writeClock(saved)
            message.value = "新入库的货，在到期前一天的 %02d:%02d 提醒。已经记下的不动。".format(saved.hour, saved.minute)
        }
    }

    suspend fun probe(settings: ArkSettings): String {
        return withContext(Dispatchers.IO) {
            graph.reader.probe(settings, UUID.randomUUID().toString())
        }
    }

    suspend fun recentLogs(): String = withContext(Dispatchers.IO) { graph.logs.recent() }

    fun exportLog(): File? = graph.logs.exportFile()

    fun previewBackup(file: File): LedgerPreview = graph.ledger.preview(file)

    fun exportBackup(file: File) {
        graph.ledger.exportZip(file, UUID.randomUUID().toString())
    }

    suspend fun restoreBackup(file: File): String {
        return withContext(Dispatchers.IO) {
            val note = graph.ledger.restore(file, UUID.randomUUID().toString())
            armNext()
            applyShelf(graph.store.onShelf(), graph.settings.readSoonDays(), graph.store.recentRemoved())
            note
        }
    }

    fun snapshots(): List<File> = graph.ledger.snapshots()
}
