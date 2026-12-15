package io.github.wisdomkm.loafledger.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import io.github.wisdomkm.loafledger.adapters.ArkSettings
import io.github.wisdomkm.loafledger.adapters.ChatColors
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
    loadPalette: suspend () -> ChatColors,
    onPalette: (ChatColors) -> Unit,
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
    var loaded by remember { mutableStateOf(false) }
    var formOpen by remember { mutableStateOf(false) }
    var savedMark by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf(false) }
    var logsOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val current = load()
        base = current.baseUrl
        model = current.model
        key = current.apiKey
        thinkingOff = current.thinkingDisabled
        thinkGear = ThinkGear.stored(current.thinkGear)
        formOpen = current.baseUrl.isBlank() || current.model.isBlank() || current.apiKey.isBlank()
        logText = recentLogs()
        loaded = true
    }
    fun currentSettings(gear: String = thinkGear, photoOff: Boolean = thinkingOff) =
        ArkSettings(base, model, key, photoOff, gear)
    val configured = loaded && base.isNotBlank() && model.isNotBlank() && key.isNotBlank()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Text(
            "设置",
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
            AlarmCheckCard()
            LedgerBackupCard(previewBackup, exportBackup, restoreBackup, snapshots)
            SettingsSection(
                title = "AI 识别与小期",
                footer = "地址和密钥需成对，按量付费与套餐地址不可混用。密钥仅留在本机。",
            ) {
                ArkBlock(
                    base = base,
                    model = model,
                    key = key,
                    configured = configured,
                    loaded = loaded,
                    formOpen = formOpen,
                    savedMark = savedMark && !formOpen,
                    showKey = showKey,
                    testing = testing,
                    testNote = testNote,
                    justSaved = savedMark,
                    onToggle = { if (loaded) formOpen = !formOpen },
                    onBase = { base = it; savedMark = false },
                    onModel = { model = it; savedMark = false },
                    onKey = { key = it; savedMark = false },
                    onShowKey = { showKey = !showKey },
                    onProbe = {
                        if (!loaded || testing) return@ArkBlock
                        testing = true
                        scope.launch {
                            testNote = onProbe(currentSettings())
                            logText = recentLogs()
                            testing = false
                        }
                    },
                    onSaveFields = {
                        if (!loaded) return@ArkBlock
                        onSave(currentSettings())
                        savedMark = true
                        if (base.isNotBlank() && model.isNotBlank() && key.isNotBlank()) formOpen = false
                    },
                )
                SettingsDivider()
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("小期思考强度", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "默认最低，问答更快",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SettingsSegmentedRow(
                        options = listOf(ThinkGear.LOW to "最低", ThinkGear.MID to "中档", ThinkGear.HIGH to "高档"),
                        selected = thinkGear,
                        onSelect = { gear ->
                            if (!loaded) return@SettingsSegmentedRow
                            thinkGear = gear
                            onSave(currentSettings(gear = gear))
                        },
                    )
                }
                SettingsDivider()
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("拍照时关闭深度思考", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "只影响认照片，模型不认时自动回退",
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = thinkingOff,
                        onCheckedChange = { checked ->
                            if (!loaded) return@Switch
                            thinkingOff = checked
                            onSave(currentSettings(photoOff = checked))
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
                SettingsDivider()
                ChatPaletteCard(load = loadPalette, onSave = onPalette)
            }
            SettingsSection(
                title = "诊断日志",
                footer = "日志按天保存最近 2 天，不含密钥、品名和条码。",
            ) {
                SettingsActionRow(
                    title = "导出日志",
                    subtitle = "合并近两天日志以便排查问题",
                    onClick = {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) { exportLog() }
                            exportNote = if (file != null && shareLog(context, file)) "" else "还没有日志，没法导出。"
                        }
                    },
                )
                SettingsDivider()
                SettingsActionRow(
                    title = "最近 3 条日志",
                    trailing = if (logsOpen) "收起 ▴" else "展开 ▾",
                    showChevron = false,
                    onClick = { logsOpen = !logsOpen },
                )
                if (logsOpen) {
                    SelectionContainer {
                        Column(
                            Modifier
                                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            logText.lines().filter { it.isNotBlank() }.forEach { line -> LogRow(line) }
                        }
                    }
                }
                if (exportNote.isNotBlank()) {
                    Text(
                        exportNote,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                    )
                }
            }
            Text(
                "留期 0.2.44",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LogRow(line: String) {
    Text(
        line,
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        softWrap = false,
        maxLines = 1,
    )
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
