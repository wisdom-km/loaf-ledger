package io.github.wisdomkm.loafledger.ui

import android.content.Intent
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
import androidx.compose.material3.FilterChip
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
import io.github.wisdomkm.loafledger.core.domain.LedgerPreview
import io.github.wisdomkm.loafledger.core.domain.ThinkGear
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun EngineScreen(
    message: String,
    load: suspend () -> ArkSettings,
    recentLogs: suspend () -> String,
    exportLog: () -> File?,
    onSave: (ArkSettings) -> Unit,
    onProbe: suspend (ArkSettings) -> String,
    previewBackup: (File) -> LedgerPreview,
    exportBackup: (File) -> Unit,
    restoreBackup: suspend (File) -> String,
    snapshots: () -> List<File>,
) {
    var base by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    var thinkingOff by remember { mutableStateOf(true) }
    var thinkGear by remember { mutableStateOf(ThinkGear.LOW) }
    var testing by remember { mutableStateOf(false) }
    var testNote by remember { mutableStateOf("") }
    var logText by remember { mutableStateOf("正在读取日志…") }
    var exportNote by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val current = load()
        base = current.baseUrl
        model = current.model
        key = current.apiKey
        thinkingOff = current.thinkingDisabled
        thinkGear = ThinkGear.stored(current.thinkGear)
        logText = recentLogs()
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
            AlarmCheckCard()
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
            Text("助手思考", style = MaterialTheme.typography.titleMedium)
            Text("默认最低，问一句很快。中档和高档想得更久。")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThinkGear.LOW to "最低", ThinkGear.MID to "中档", ThinkGear.HIGH to "高档").forEach { (value, label) ->
                    FilterChip(
                        selected = thinkGear == value,
                        onClick = { thinkGear = value },
                        label = { Text(label) },
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("拍照时关闭深度思考")
                    Text("只影响认照片。打开后拍照不再思考。模型不认这个选项时，会自动改回原来的请求。")
                }
                Switch(checked = thinkingOff, onCheckedChange = { thinkingOff = it })
            }
            Button(
                onClick = { onSave(ArkSettings(base, model, key, thinkingOff, thinkGear)) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("保存") }
            Button(
                onClick = {
                    testing = true
                    scope.launch {
                        testNote = onProbe(ArkSettings(base, model, key, thinkingOff, thinkGear))
                        logText = recentLogs()
                        testing = false
                    }
                },
                enabled = !testing,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(if (testing) "正在测试连通…" else "测试连通") }
            if (testNote.isNotBlank()) Text(testNote)
            LedgerBackupCard(previewBackup, exportBackup, restoreBackup, snapshots)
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
                    scope.launch {
                        val file = withContext(Dispatchers.IO) { exportLog() }
                        exportNote = if (file != null && shareLog(context, file)) "" else "还没有日志，没法导出。"
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("导出日志") }
            if (exportNote.isNotBlank()) Text(exportNote)
        }
    }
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
