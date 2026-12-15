package io.github.wisdomkm.loafledger.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import android.content.Context
import io.github.wisdomkm.loafledger.LoafApp
import io.github.wisdomkm.loafledger.composition.AppGraph
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val graph = (application as LoafApp).graph
        setContent {
            LoafTheme {
                val context = LocalContext.current
                val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                    openExactAlarmOnce(context, graph)
                }
                LaunchedEffect(Unit) {
                    val needsNotify = Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (needsNotify) {
                        askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openExactAlarmOnce(context, graph)
                    }
                }
                Surface(Modifier.fillMaxSize()) {
                    val model: LedgerModel = viewModel(factory = LedgerModel.factory(graph))
                    val screen by model.screen.collectAsState()
                    val home by model.home.collectAsState()
                    val soonDays by model.soonDays.collectAsState()
                    val batches by model.batches.collectAsState()
                    val message by model.message.collectAsState()
                    val busy by model.busy.collectAsState()
                    val chat by model.chat.collectAsState()
                    val capture by model.capture.collectAsState()
                    val pullLines by model.pullLines.collectAsState()
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_START) model.onHostStart()
                            if (event == Lifecycle.Event.ON_STOP) model.onHostStop()
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                    if (pullLines.isNotEmpty()) {
                        PullDueDialog(pullLines, model::dismissPull)
                    }
                    BackHandler {
                        if (!model.goBack()) finish()
                    }
                    val inset = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).fillMaxSize()
                    when (val current = screen) {
                        is Screen.Confirm -> Box(inset) {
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
                                onName = { model.edit(name = it) },
                                onExpiry = { model.edit(expiryText = it) },
                                onQuantity = { model.edit(quantity = it) },
                                onBarcode = { model.edit(barcode = it) },
                                onSave = model::askOrSave,
                                onMerge = model::commitMerge,
                            )
                        }
                        is Screen.Dates -> Box(inset) {
                            DatesScreen(
                                name = current.productName,
                                batches = batches,
                                message = message,
                                onOpen = { model.openPhotos(it.id) },
                                onZoom = model::openZoom,
                                onRemind = model::openRemind,
                                onEdit = model::openEdit,
                                onAddDate = { model.openAddDate(current.productName) },
                                onRename = model::renameOpened,
                            )
                        }
                        is Screen.Revise -> Box(inset) {
                            val batch = batches.firstOrNull { it.id == current.batchId }
                            if (batch == null) {
                                Text("这批已经不在架上。", Modifier.padding(20.dp))
                            } else {
                                ReviseScreen(
                                    batch = batch,
                                    adding = current.adding,
                                    dateText = current.dateText,
                                    quantity = current.quantity,
                                    note = current.note,
                                    onDate = { model.editRevise(date = it) },
                                    onQuantity = { model.editRevise(quantity = it) },
                                    onSave = model::saveRevise,
                                )
                            }
                        }
                        is Screen.Zoom -> Box(inset) {
                            ZoomScreen(current.title, current.paths, current.labels, current.start)
                        }
                        is Screen.Engine -> Box(inset) {
                            EngineScreen(
                                message = message,
                                load = model::loadSettings,
                                logFile = graph.logFile,
                                onSave = model::saveSettings,
                                onProbe = model::probe,
                            )
                        }
                        is Screen.Photos -> Box(inset) {
                            val batch = batches.firstOrNull { it.id == current.batchId }
                            if (batch == null) {
                                Text("这批已经不在架上。", Modifier.padding(20.dp))
                            } else {
                                BatchPhotosScreen(
                                    batch,
                                    onZoom = { label -> model.openZoom(batch, label) },
                                    onRemind = { model.openRemind(batch) },
                                )
                            }
                        }
                        is Screen.Remind -> Box(inset) {
                            val batch = batches.firstOrNull { it.id == current.batchId }
                            if (batch == null) {
                                Text("这批已经不在架上。", Modifier.padding(20.dp))
                            } else {
                                RemindScreen(
                                    batch = batch,
                                    message = message,
                                    loadClock = model::loadClock,
                                    onSave = { date, hour, minute, sound, vibrate ->
                                        model.saveReminder(batch.id, date, hour, minute, sound, vibrate)
                                    },
                                    onClear = { model.clearReminder(batch.id) },
                                )
                            }
                        }
                        is Screen.Main -> ShopShell(
                            place = current.place,
                            onSelect = model::select,
                        ) {
                            when (current.place) {
                                Place.Shelf -> ShelfScreen(
                                    sections = home,
                                    soonDays = soonDays,
                                    message = message,
                                    busy = busy,
                                    onDenied = { model.show("没有相机权限，无法拍照") },
                                    onUnreadable = { model.show("这张照片读不出来") },
                                    onOpen = { model.openDates(it.productName) },
                                    onZoom = model::openZoom,
                                    onAdd = { model.addOne(it.id, it.quantity) },
                                    onMinus = { model.minusOne(it.id, it.quantity) },
                                    onPull = { model.pull(it.id) },
                                    onRemind = model::openRemind,
                                    capture = capture,
                                    onBegin = model::beginCapture,
                                    onShot = model::onShot,
                                )
                                Place.Calendar -> CalendarScreen(
                                    batches,
                                    onOpen = { model.openDates(it.productName) },
                                    onZoom = model::openZoom,
                                    onRemind = model::openRemind,
                                )
                                Place.Mine -> AssistantScreen(
                                    lines = chat,
                                    busy = busy,
                                    onAsk = model::ask,
                                    onSettings = model::openEngine,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    /** Opens the system exact-alarm page at most once. Later visits use 设置. */
    private fun openExactAlarmOnce(context: Context, graph: AppGraph) {
        if (exactAlarmsAllowed(context) || exactAlarmOpening) return
        exactAlarmOpening = true
        lifecycleScope.launch {
            if (graph.settings.exactAlarmAsked()) return@launch
            graph.settings.markExactAlarmAsked()
            openExactAlarmSettings(context)
        }
    }

    private var exactAlarmOpening = false
}

@Composable
private fun ShopShell(
    place: Place,
    onSelect: (Place) -> Unit,
    content: @Composable () -> Unit,
) {
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val showTabs = !(imeOpen && place == Place.Mine)
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showTabs) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    PlaceTab(Place.Shelf, "在架", place, onSelect)
                    PlaceTab(Place.Calendar, "日历", place, onSelect)
                    PlaceTab(Place.Mine, "助手", place, onSelect)
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            content()
        }
    }
}

@Composable
private fun PullDueDialog(lines: List<String>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("今天要下架的商品") },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                Text(lines.joinToString("\n"))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("知道了") }
        },
    )
}

@Composable
private fun PlaceTab(
    place: Place,
    label: String,
    current: Place,
    onSelect: (Place) -> Unit,
) {
    TextButton(onClick = { onSelect(place) }) {
        Text(
            label,
            color = if (current == place) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}
