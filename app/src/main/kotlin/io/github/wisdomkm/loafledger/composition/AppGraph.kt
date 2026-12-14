package io.github.wisdomkm.loafledger.composition

import android.content.Context
import io.github.wisdomkm.loafledger.adapters.AndroidLog
import io.github.wisdomkm.loafledger.adapters.ArkLabelReader
import io.github.wisdomkm.loafledger.adapters.PhotoFiles
import io.github.wisdomkm.loafledger.adapters.SettingsStore
import io.github.wisdomkm.loafledger.adapters.ShopAlarms
import io.github.wisdomkm.loafledger.adapters.SqliteBatchStore
import io.github.wisdomkm.loafledger.core.application.GoodsName
import io.github.wisdomkm.loafledger.core.application.SameGoods
import io.github.wisdomkm.loafledger.core.application.ShelfEdit
import io.github.wisdomkm.loafledger.core.application.StockIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.time.Instant
import java.util.UUID

class AppGraph(context: Context) {
    val logger = AndroidLog(File(context.filesDir, "logs/loaf-ledger.log"))
    val store = SqliteBatchStore(context)
    val photos = PhotoFiles(context.filesDir)
    val settings = SettingsStore(context, logger)
    val stockIn = StockIn(
        store = store,
        newId = { UUID.randomUUID().toString() },
        clock = { Instant.now() },
        logger = logger,
    )
    val shelf = ShelfEdit(store, logger)
    val sameGoods = SameGoods(store, logger)
    val goodsName = GoodsName(store, logger)
    val reader = ArkLabelReader(photos, settings, logger)
    val alarms = ShopAlarms(context, logger)
    val logFile: File = File(context.filesDir, "logs/loaf-ledger.log")
    private val arrivedTicks = MutableStateFlow(0)
    val arrivedTick: StateFlow<Int> = arrivedTicks

    /** The open screen should look again. The count is not logged. */
    fun noteArrived() {
        arrivedTicks.value = arrivedTicks.value + 1
    }
}
