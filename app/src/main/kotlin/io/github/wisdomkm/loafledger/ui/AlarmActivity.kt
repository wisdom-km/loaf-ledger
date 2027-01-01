package io.github.wisdomkm.loafledger.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.adapters.AlarmRingBus
import io.github.wisdomkm.loafledger.adapters.AlarmRingService
import io.github.wisdomkm.loafledger.adapters.RingingState
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Lock-screen alarm. It only talks to the ringer and the ledger through intents. */
class AlarmActivity : ComponentActivity() {
    private val latestIntent = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        latestIntent.value = intent
        setContent {
            val source by latestIntent
            LoafTheme {
                Surface(Modifier.fillMaxSize(), color = LoafInk.Paper) {
                    AlarmPage(this, source)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        latestIntent.value = intent
    }
}

@Composable
private fun AlarmPage(activity: AlarmActivity, source: Intent?) {
    val ring by AlarmRingService.activeRing.collectAsState()
    val fallback = AlarmRingBus.peek(source)
    val shown = ring ?: fallback
    var sawLive by remember { mutableStateOf(ring != null) }
    var clock by remember { mutableStateOf(clockNow()) }
    LaunchedEffect(ring, fallback) {
        if (ring != null) sawLive = true
        else if (sawLive || fallback == null) activity.finish()
    }
    LaunchedEffect(Unit) {
        while (true) {
            clock = clockNow()
            delay(1_000)
        }
    }
    BackHandler(enabled = shown != null) {
        val current = shown ?: return@BackHandler
        send(activity, AlarmRingService.ACTION_STOP, "back", current)
        activity.finish()
    }
    if (shown == null) return
    Column(
        Modifier
            .fillMaxSize()
            .background(LoafInk.Paper)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            if (shown.testOnly) "留期 · 测试闹钟" else "留期 · 到期提醒",
            color = LoafInk.InkMuted,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            clock,
            color = LoafInk.Ink,
            fontSize = 64.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            style = TextStyle(fontSize = 64.sp, fontWeight = FontWeight.SemiBold).tabular(),
            modifier = Modifier.fillMaxWidth(),
        )
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LoafInk.Card)
                .border(1.dp, LoafInk.Hairline, RoundedCornerShape(16.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            shown.lines.forEach { line ->
                Text(
                    line,
                    color = LoafInk.Ink,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(LoafInk.AlarmStop)
                .clickable {
                    send(activity, AlarmRingService.ACTION_STOP, "known", shown)
                    activity.finish()
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("知道了（停止响铃）", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        if (shown.canSnooze) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, LoafInk.Hairline, RoundedCornerShape(999.dp))
                    .clickable {
                        send(activity, AlarmRingService.ACTION_SNOOZE, "", shown)
                        activity.finish()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${shown.againMinutes} 分钟后再响",
                    color = LoafInk.Ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        if (!shown.testOnly) {
            TextButton(
                onClick = { openLedger(activity, shown) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text("打开留期去下架") }
        }
    }
}

private fun openLedger(activity: Activity, state: RingingState) {
    send(activity, AlarmRingService.ACTION_STOP, "known", state)
    if (Build.VERSION.SDK_INT >= 26) {
        val guard = activity.getSystemService(KeyguardManager::class.java)
        if (guard != null && guard.isKeyguardLocked) {
            guard.requestDismissKeyguard(activity, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = openMain(activity)
                override fun onDismissCancelled() {
                    activity.finish()
                }
                override fun onDismissError() {
                    activity.finish()
                }
            })
            return
        }
    }
    openMain(activity)
}

private fun openMain(activity: Activity) {
    activity.startActivity(
        Intent(activity, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )
    activity.finish()
}

private fun send(context: Context, action: String, reason: String, state: RingingState) {
    val intent = Intent(context, AlarmRingService::class.java)
        .setAction(action)
        .putExtra("reason", reason)
        .putExtra("testOnly", state.testOnly)
        .putExtra("wave", state.wave)
        .putExtra("againMinutes", state.againMinutes)
        .putExtra("requestId", state.requestId)
        .putStringArrayListExtra("lines", ArrayList(state.lines))
    val source = (context as? Activity)?.intent
    if (source != null) {
        intent.putExtra("sound", source.getStringExtra("sound").orEmpty())
        intent.putExtra("vibrate", source.getBooleanExtra("vibrate", true))
        intent.putExtra("againTimes", source.getIntExtra("againTimes", 3))
    }
    runCatching { context.startService(intent) }
}

private fun clockNow(): String = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
