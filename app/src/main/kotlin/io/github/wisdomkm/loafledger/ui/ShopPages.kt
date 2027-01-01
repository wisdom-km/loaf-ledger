package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ConfirmPage(model: LedgerModel, current: Screen.Confirm, modifier: Modifier) {
    val showBack by model.desk.showBack.collectAsState()
    val kindOverrides by model.desk.productKinds.collectAsState()
    Box(modifier) {
        ConfirmScreen(
            namePhotoPath = current.namePhotoPath,
            datePhotoPath = current.datePhotoPath,
            name = current.name,
            expiryText = current.expiryText,
            quantity = current.quantity,
            note = current.note,
            barcode = current.barcode,
            barcodePhotoPath = current.barcodePhotoPath,
            merge = current.merge,
            category = current.category,
            kindOverrides = kindOverrides,
            onCategory = { model.edit(category = it) },
            onName = { model.edit(name = it) },
            onExpiry = { model.edit(expiryText = it) },
            onQuantity = { model.edit(quantity = it) },
            onBarcode = { model.edit(barcode = it) },
            busy = model.busy.collectAsState().value,
            onZoom = model.shots::openPhoto,
            onSave = model::askOrSave,
            onMerge = model::commitMerge,
            onReplace = model::replaceConfirmPhoto,
            onDenied = { model.show("没有相机权限，无法拍照") },
            onUnreadable = { model.show("这张照片读不出来") },
            showBack = showBack,
            onBack = { model.goBack() },
        )
    }
}

@Composable
fun DatesPage(model: LedgerModel, name: String, modifier: Modifier) {
    val batches by model.batches.collectAsState()
    val message by model.message.collectAsState()
    val soonDays by model.soonDays.collectAsState()
    val showBack by model.desk.showBack.collectAsState()
    val kindOverrides by model.desk.productKinds.collectAsState()
    Box(modifier) {
        DatesScreen(
            name = name,
            batches = batches,
            message = message,
            onOpen = { model.openPhotos(it.id) },
            onZoom = model::openZoom,
            onRemind = model::openRemind,
            onEdit = model::openEdit,
            onAddDate = { model.openAddDate(name) },
            onRename = model::renameOpened,
            onPullAll = model::pullAs,
            onPullOne = model::minusOne,
            onAdd = { model.addOne(it.id, it.quantity) },
            onMinus = { model.minusOne(it.id, it.quantity) },
            soonDays = soonDays,
            kindOverrides = kindOverrides,
            onPickKind = { model.desk.setProductKind(name, it) },
            onResetKind = { model.desk.clearProductKind(name) },
            showBack = showBack,
            onBack = { model.goBack() },
        )
    }
}

@Composable
fun RevisePage(model: LedgerModel, current: Screen.Revise, modifier: Modifier) {
    val batches by model.batches.collectAsState()
    val busy by model.busy.collectAsState()
    val showBack by model.desk.showBack.collectAsState()
    val batch = batches.firstOrNull { it.id == current.batchId }
    Box(modifier) {
        if (batch == null) {
            GoneBatch(showBack) { model.goBack() }
        } else {
            ReviseScreen(
                batch = batch,
                adding = current.adding,
                dateText = current.dateText,
                quantity = current.quantity,
                note = current.note,
                busy = busy,
                onDate = { model.editRevise(date = it) },
                onQuantity = { model.editRevise(quantity = it) },
                onSave = model::saveRevise,
                onReplace = { slot, path -> model.replacePhoto(batch.id, slot, path) },
                onDenied = { model.show("没有相机权限，无法拍照") },
                onUnreadable = { model.show("这张照片读不出来") },
                showBack = showBack,
                onBack = { model.goBack() },
            )
        }
    }
}

@Composable
fun PhotosPage(model: LedgerModel, batchId: String, modifier: Modifier) {
    val batches by model.batches.collectAsState()
    val showBack by model.desk.showBack.collectAsState()
    val batch = batches.firstOrNull { it.id == batchId }
    Box(modifier) {
        if (batch == null) {
            GoneBatch(showBack) { model.goBack() }
        } else {
            BatchPhotosScreen(
                batch,
                onZoom = { label -> model.openZoom(batch, label) },
                onRemind = { model.openRemind(batch) },
                onReplace = { slot, path -> model.replacePhoto(batch.id, slot, path) },
                onDenied = { model.show("没有相机权限，无法拍照") },
                onUnreadable = { model.show("这张照片读不出来") },
                showBack = showBack,
                onBack = { model.goBack() },
            )
        }
    }
}

@Composable
fun RemindPage(model: LedgerModel, batchId: String, modifier: Modifier) {
    val batches by model.batches.collectAsState()
    val message by model.message.collectAsState()
    val showBack by model.desk.showBack.collectAsState()
    val batch = batches.firstOrNull { it.id == batchId }
    Box(modifier) {
        if (batch == null) {
            GoneBatch(showBack) { model.goBack() }
        } else {
            RemindScreen(
                batch = batch,
                message = message,
                loadClock = model.desk::loadClock,
                onSave = { date, hour, minute, sound, vibrate ->
                    model.saveReminder(batch.id, date, hour, minute, sound, vibrate)
                },
                onClear = { model.clearReminder(batch.id) },
                showBack = showBack,
                onBack = { model.goBack() },
            )
        }
    }
}

@Composable
private fun GoneBatch(showBack: Boolean, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(LoafInk.Paper)) {
        LedgerTopBar("留期", onBack = if (showBack) onBack else null)
        Text("这批已经不在架上。", Modifier.padding(20.dp), color = LoafInk.Ink)
    }
}

@Composable
fun EnginePage(model: LedgerModel, modifier: Modifier) {
    val message by model.message.collectAsState()
    Box(modifier) {
        EngineScreen(
            message = message,
            load = model.desk::loadSettings,
            recentLogs = model.desk::recentLogs,
            exportLog = model.desk::exportLog,
            onSave = model.desk::saveSettings,
            onProbe = model.desk::probe,
            loadPalette = model::readPalette,
            onPalette = model::savePalette,
            previewBackup = model.desk::previewBackup,
            exportBackup = model.desk::exportBackup,
            restoreBackup = model.desk::restoreBackup,
            snapshots = model.desk::snapshots,
            loadClock = model.desk::loadClock,
            onSaveClock = model.desk::saveClock,
            showBack = model.desk.showBack.collectAsState().value,
            onShowBack = model.desk::saveShowBack,
            onBack = { model.goBack() },
        )
    }
}

@Composable
fun MainPlace(model: LedgerModel, place: Place) {
    when (place) {
        Place.Shelf -> {
            val batches by model.batches.collectAsState()
            val soonDays by model.soonDays.collectAsState()
            val message by model.message.collectAsState()
            val busy by model.busy.collectAsState()
            val capture by model.capture.collectAsState()
            val removed by model.removed.collectAsState()
            val reasons by model.desk.pullReasons.collectAsState()
            val kindOverrides by model.desk.productKinds.collectAsState()
            ShelfScreen(
                batches = batches,
                soonDays = soonDays,
                message = message,
                onClearMessage = model::clearMessage,
                busy = busy,
                onDenied = { model.show("没有相机权限，无法拍照") },
                onUnreadable = { model.show("这张照片读不出来") },
                onOpen = { model.openDates(it.productName) },
                onZoom = model::openZoom,
                onAdd = { model.addOne(it.id, it.quantity) },
                onMinus = { model.minusOne(it.id, it.quantity) },
                onPullAll = model::pullAs,
                onPullOne = model::minusOne,
                onRemind = model::openRemind,
                removed = removed,
                reasons = reasons,
                kindOverrides = kindOverrides,
                onClearRemoved = model::clearRemoved,
                onRestore = model::restoreRemoved,
                capture = capture,
                onBegin = model::beginCapture,
                onShot = model::onShot,
                onAlbum = model::onAlbum,
                onReview = model::openReview,
                onCancelCapture = { model.goBack() },
            )
        }
        Place.Calendar -> {
            val batches by model.batches.collectAsState()
            val soonDays by model.soonDays.collectAsState()
            CalendarScreen(
                batches,
                onOpen = { model.openDates(it.productName) },
                onZoom = model::openZoom,
                onRemind = model::openRemind,
                onPullAll = model::pullAs,
                onPullOne = model::minusOne,
                soonDays = soonDays,
            )
        }
        Place.Mine -> {
            val chat by model.chat.collectAsState()
            val sessions by model.sessions.collectAsState()
            val activeSessionId by model.activeSessionId.collectAsState()
            val busy by model.chatBusy.collectAsState()
            val palette by model.palette.collectAsState()
            val chatDraft by model.chatDraft.collectAsState()
            AssistantScreen(
                lines = chat,
                sessions = sessions,
                activeSessionId = activeSessionId,
                busy = busy,
                draft = chatDraft,
                onDraft = model::setChatDraft,
                onAsk = model::ask,
                onStop = model::stopChat,
                onToggleThought = model::toggleThought,
                onNewSession = model::newSession,
                onOpenSession = model::openSession,
                onDeleteSession = model::deleteSession,
                onSettings = model::openEngine,
                onOpen = model::openDates,
                userBubble = palette.userBubble,
                replyBubble = palette.replyBubble,
            )
        }
    }
}
