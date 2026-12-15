package io.github.wisdomkm.loafledger.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import io.github.wisdomkm.loafledger.adapters.AlarmRingService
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
                    val pullLines by model.pullLines.collectAsState()
                    val ring by AlarmRingService.activeRing.collectAsState()
                    var inFront by remember { mutableStateOf(false) }
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_START) model.onHostStart()
                            if (event == Lifecycle.Event.ON_STOP) model.onHostStop()
                            if (event == Lifecycle.Event.ON_RESUME) inFront = true
                            if (event == Lifecycle.Event.ON_PAUSE) inFront = false
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                    LaunchedEffect(ring, inFront) {
                        if (inFront && ring != null) openAlarm(context)
                    }
                    if (pullLines.isNotEmpty()) {
                        PullDueDialog(pullLines, model::dismissPull, model::openPulled, model::pull)
                    }
                    BackHandler {
                        if (!model.goBack()) finish()
                    }
                    val inset = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).fillMaxSize()
                    when (val current = screen) {
                        is Screen.Confirm -> ConfirmPage(model, current, inset)
                        is Screen.Dates -> DatesPage(model, current.productName, inset)
                        is Screen.Revise -> RevisePage(model, current, inset)
                        is Screen.Zoom -> Box(inset) {
                            ZoomScreen(current.title, current.paths, current.labels, current.start)
                        }
                        is Screen.Engine -> EnginePage(model, inset)
                        is Screen.Photos -> PhotosPage(model, current.batchId, inset)
                        is Screen.Remind -> RemindPage(model, current.batchId, inset)
                        is Screen.Main -> ShopShell(
                            place = current.place,
                            onSelect = model::select,
                        ) {
                            MainPlace(model, current.place)
                        }
                    }
                    if (ring != null) RingingBanner { openAlarm(context) }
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

private fun openAlarm(context: Context) {
    context.startActivity(
        Intent(context, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )
}

@Composable
private fun RingingBanner(onOpen: () -> Unit) {
    Surface(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clickable(onClick = onOpen),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Text(
            "闹钟正在响 · 点此查看或停止",
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.titleMedium,
        )
    }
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
