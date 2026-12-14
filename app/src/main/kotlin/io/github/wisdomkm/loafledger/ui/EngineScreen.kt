package io.github.wisdomkm.loafledger.ui

import android.content.Intent
import androidx.compose.material3.TextButton
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import io.github.wisdomkm.loafledger.adapters.ArkSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun EngineScreen(
    message: String,
    load: suspend () -> ArkSettings,
    logFile: File,
    onSave: (ArkSettings) -> Unit,
    onProbe: suspend (ArkSettings) -> String,
) {
    var base by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var thinkingOff by remember { mutableStateOf(true) }
    var testing by remember { mutableStateOf(false) }
    var testNote by remember { mutableStateOf("") }
    var logText by remember { mutableStateOf("正在读取日志…") }
    var exportNote by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var exactAllowed by remember { mutableStateOf(exactAlarmsAllowed(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) exactAllowed = exactAlarmsAllowed(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        val current = load()
        base = current.baseUrl
        model = current.model
        key = current.apiKey
        thinkingOff = current.thinkingDisabled
        logText = withContext(Dispatchers.IO) { recentLog(logFile) }
    }
    Column(Modifier.fillMaxSize()) {
        Text(
            "设置",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (message.isNotBlank()) Text(message)
            if (!exactAllowed) {
                Text("系统还不允许准时提醒。允许之后，闹铃才会卡在这个钟点。")
                TextButton(onClick = { openExactAlarmSettings(context) }, modifier = Modifier.fillMaxWidth()) {
                    Text("允许准时提醒")
                }
            }
            Text("火山引擎", style = MaterialTheme.typography.titleLarge)
            Text("地址和密钥要成对。按量付费和套餐的地址不能混用。密钥只留在这台手机上。")
            OutlinedTextField(
                base,
                { base = it },
                Modifier.fillMaxWidth(),
                label = { Text("接入地址") },
                singleLine = true,
            )
            OutlinedTextField(
                model,
                { model = it },
                Modifier.fillMaxWidth(),
                label = { Text("模型 ID") },
                supportingText = { Text("从控制台复制。套餐地址带 /api/plan/v3 。") },
                singleLine = true,
            )
            OutlinedTextField(
                key,
                { key = it },
                Modifier.fillMaxWidth(),
                label = { Text("密钥") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("关闭深度思考")
                    Text("打开后直接回答。模型不认这个选项时，会自动改回原来的请求。")
                }
                Switch(checked = thinkingOff, onCheckedChange = { thinkingOff = it })
            }
            Button(
                onClick = { onSave(ArkSettings(base, model, key, thinkingOff)) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("保存") }
            Button(
                onClick = {
                    testing = true
                    scope.launch {
                        testNote = onProbe(ArkSettings(base, model, key, thinkingOff))
                        logText = withContext(Dispatchers.IO) { recentLog(logFile) }
                        testing = false
                    }
                },
                enabled = !testing,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(if (testing) "正在测试连通…" else "测试连通") }
            if (testNote.isNotBlank()) Text(testNote)
            Text("日志", style = MaterialTheme.typography.titleLarge)
            Text("最近 3 条。左右滑动能看完这一条。完整的用下面导出。密钥不会出现在这里。")
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, tonalElevation = 1.dp) {
                SelectionContainer {
                    Column(
                        Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        logText.lines().filter { it.isNotBlank() }.forEach { line ->
                            LogRow(line)
                        }
                    }
                }
            }
            Button(
                onClick = {
                    exportNote = if (shareLog(context, logFile)) "" else "还没有日志，没法导出。"
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("导出日志") }
            if (exportNote.isNotBlank()) Text(exportNote)
        }
    }
}

private fun recentLog(file: File): String {
    if (!file.isFile || file.length() == 0L) return "还没有日志。"
    val raw = if (file.length() > 48_000L) {
        file.inputStream().use { input ->
            input.skip(file.length() - 48_000L)
            input.bufferedReader().readText().substringAfter('\n')
        }
    } else {
        file.readText()
    }
    val lines = raw.lineSequence().map { scrub(it) }.filter { it.isNotBlank() }.toList().takeLast(3)
    return if (lines.isEmpty()) "还没有日志。" else lines.joinToString("\n")
}

@Composable
private fun LogRow(line: String) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Text(
            line,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            softWrap = false,
            maxLines = 1,
        )
    }
}

private fun scrub(line: String): String {
    return line
        .replace(Regex("(?i)bearer\\s+\\S+"), "Bearer ***")
        .replace(Regex("sk-[A-Za-z0-9_-]{8,}"), "sk-***")
        .replace(Regex("(?i)(api[_-]?key\\s*[=:]\\s*)\\S+"), "$1***")
}

private fun shareLog(context: android.content.Context, file: File): Boolean {
    if (!file.isFile) return false
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "导出日志"))
    return true
}
