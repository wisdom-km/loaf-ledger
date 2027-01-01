package io.github.wisdomkm.loafledger.composition

import android.content.Context
import io.github.wisdomkm.loafledger.adapters.AndroidLog
import io.github.wisdomkm.loafledger.adapters.ArkLabelReader
import io.github.wisdomkm.loafledger.adapters.ChatStore
import io.github.wisdomkm.loafledger.adapters.LedgerFiles
import io.github.wisdomkm.loafledger.adapters.PhoneLogs
import io.github.wisdomkm.loafledger.adapters.PhotoFiles
import io.github.wisdomkm.loafledger.adapters.PhotoPlaces
import io.github.wisdomkm.loafledger.adapters.ProductKindFile
import io.github.wisdomkm.loafledger.adapters.PullReasonFile
import io.github.wisdomkm.loafledger.adapters.SettingsStore
import io.github.wisdomkm.loafledger.adapters.ShopAlarms
import io.github.wisdomkm.loafledger.adapters.SqliteBatchStore
import io.github.wisdomkm.loafledger.core.application.GoodsName
import io.github.wisdomkm.loafledger.core.application.SameGoods
import io.github.wisdomkm.loafledger.core.application.ShelfEdit
import io.github.wisdomkm.loafledger.core.application.StockIn
import io.github.wisdomkm.loafledger.core.kernel.LogEvent
import io.github.wisdomkm.loafledger.core.kernel.LogLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.time.Instant
import java.util.UUID

class AppGraph(context: Context) {
    private val logDir = File(context.filesDir, "logs")
    val logger = AndroidLog(logDir)
    val logs = PhoneLogs(logDir)
    val store = SqliteBatchStore(context)
    val ledger = LedgerFiles(context.filesDir, context.cacheDir, context.getDatabasePath("loaf-ledger.db"), store, logger)
    val photos = PhotoFiles(context.filesDir)
    val settings = SettingsStore(context, logger)
    val chats = ChatStore(context.filesDir, logger)
    val pulls = PullReasonFile(context.filesDir, logger)
    val kinds = ProductKindFile(context.filesDir, logger)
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
    private val arrivedTicks = MutableStateFlow(0)
    val arrivedTick: StateFlow<Int> = arrivedTicks

    init {
        PhotoPlaces.photosDir = File(context.filesDir, "photos")
        val cache = context.cacheDir
        Thread {
            runCatching {
                photos.sweep(cache)
                ledger.ensureAuto(UUID.randomUUID().toString())
            }.onFailure { error ->
                logger.log(
                    LogEvent(
                        level = LogLevel.ERROR,
                        event = "ledger_backup_failed",
                        requestId = UUID.randomUUID().toString(),
                        module = "ledger",
                        fields = mapOf("cause" to error.javaClass.simpleName),
                    ),
                )
            }
        }.apply {
            isDaemon = true
            name = "loaf-backup"
            start()
        }
    }

    /** The open screen should look again. The count is not logged. */
    fun noteArrived() {
        arrivedTicks.value = arrivedTicks.value + 1
    }
}
