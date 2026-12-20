package io.github.wisdomkm.loafledger.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.R
import androidx.compose.ui.platform.LocalDensity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import android.content.Context
import io.github.wisdomkm.loafledger.LoafApp
import io.github.wisdomkm.loafledger.adapters.AlarmRingService
import io.github.wisdomkm.loafledger.composition.AppGraph
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val incomingBackup = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        takeIncoming(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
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
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val model: LedgerModel = viewModel(factory = LedgerModel.factory(graph))
                    val screen by model.screen.collectAsState()
                    val pullLines by model.pullLines.collectAsState()
                    val soonDays by model.soonDays.collectAsState()
                    val showBack by model.desk.showBack.collectAsState()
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
                        PullDueDialog(
                            pullLines,
                            soonDays,
                            model::dismissPull,
                            model::openPulled,
                            model::pullAs,
                            model::minusOne,
                        )
                    }
                    BackHandler {
                        if (!model.goBack()) finish()
                    }
                    val inset = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).fillMaxSize()
                    when (val current = screen) {
                        is Screen.Confirm -> ConfirmPage(model, current, inset)
                        is Screen.Dates -> DatesPage(model, current.productName, inset)
                        is Screen.Revise -> RevisePage(model, current, inset)
                        is Screen.Zoom -> Box(
                            Modifier
                                .fillMaxSize()
                                .background(LoafInk.ZoomDark)
                                .windowInsetsPadding(WindowInsets.safeDrawing),
                        ) {
                            ZoomScreen(
                                current.title,
                                current.paths,
                                current.labels,
                                current.start,
                                showBack = showBack,
                                onBack = { model.goBack() },
                            )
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
                    IncomingBackupHost(incomingBackup, model)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takeIncoming(intent)
    }

    private fun takeIncoming(source: Intent) {
        val uri = extractBackupUri(source) ?: return
        incomingBackup.value = uri
        source.action = null
        source.data = null
        source.removeExtra(Intent.EXTRA_STREAM)
        setIntent(source)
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
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showTabs) {
                Column(Modifier.fillMaxWidth().background(Dock)) {
                    HorizontalDivider(thickness = 0.8.dp, color = DockLine)
                    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
                        DockTab(Place.Shelf, "在架", R.drawable.ic_tab_shelf, R.drawable.ic_tab_shelf_active, place, onSelect)
                        DockTab(Place.Calendar, "日历", R.drawable.ic_tab_calendar, R.drawable.ic_tab_calendar_active, place, onSelect)
                        DockTab(Place.Mine, "小期", R.drawable.ic_tab_ai, R.drawable.ic_tab_ai_active, place, onSelect)
                    }
                    Spacer(Modifier.fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            content()
        }
    }
}

private val Dock = LoafInk.Dock
private val DockLine = LoafInk.Hairline

@Composable
private fun RowScope.DockTab(
    place: Place,
    label: String,
    icon: Int,
    active: Int,
    current: Place,
    onSelect: (Place) -> Unit,
) {
    val selected = current == place
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.weight(1f).heightIn(min = 54.dp).clickable { onSelect(place) }.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painterResource(if (selected) active else icon),
            contentDescription = label,
            modifier = Modifier.size(24.dp),
            tint = tint,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}
