package io.github.wisdomkm.loafledger.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.LedgerPreview
import io.github.wisdomkm.loafledger.core.kernel.BackupKeep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun LedgerBackupCard(
    previewBackup: (File) -> LedgerPreview,
    exportBackup: (File) -> Unit,
    restoreBackup: suspend (File) -> String,
    snapshots: () -> List<File>,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<File, LedgerPreview>?>(null) }
    var snaps by remember { mutableStateOf<List<SnapRow>>(emptyList()) }
    var picking by remember { mutableStateOf(false) }
    val exportZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val temp = File(context.cacheDir, "ledger-export.zip")
            val wrote = withContext(Dispatchers.IO) {
                runCatching {
                    exportBackup(temp)
                    val out = context.contentResolver.openOutputStream(uri) ?: error("closed")
                    out.use { stream -> temp.inputStream().use { it.copyTo(stream) } }
                }.isSuccess
            }
            temp.delete()
            note = if (wrote) "账本备份已导出。密钥不在里面。" else "没有导出成。"
            busy = false
        }
    }
    val openZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val file = withContext(Dispatchers.IO) { runCatching { copyIn(context, uri) }.getOrNull() }
            if (file == null) {
                note = "这份备份读不出来。"
                busy = false
                return@launch
            }
            val seen = withContext(Dispatchers.IO) { previewBackup(file) }
            if (!seen.readable) {
                clearRestoreTemps(context)
                note = "这份备份读不出来。"
            } else {
                pending = file to seen
            }
            busy = false
        }
    }
    Column(Modifier.fillMaxWidth()) {
        GroupedSectionCard(title = "数据备份与恢复") {
        SettingsActionRow(
            title = "导出账本备份",
            subtitle = "账本与照片打包成 zip，文件名带当天日期",
            accentTitle = true,
            enabled = !busy,
            onClick = {
                if (!busy) {
                    val day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                    exportZip.launch("loaf-ledger-$day.zip")
                }
            },
        )
        SettingsDivider()
        SettingsActionRow(
            title = "从外部备份恢复",
            subtitle = "换上前先预览在架批次数，并备份当前账本",
            enabled = !busy,
            onClick = {
                if (!busy) openZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
            },
        )
        SettingsDivider()
        SettingsActionRow(
            title = "从本机快照回退",
            subtitle = "自动保留最近 5 天，可任选一份恢复",
            enabled = !busy,
            onClick = {
                if (busy) return@SettingsActionRow
                scope.launch {
                    busy = true
                    val loaded = withContext(Dispatchers.IO) {
                        snapshots().mapNotNull { file ->
                            val caption = BackupKeep.caption(file.name) ?: return@mapNotNull null
                            val seen = runCatching { previewBackup(file) }.getOrElse { LedgerPreview(false) }
                            SnapRow(file, caption, seen.onShelf, seen.total, seen.readable)
                        }.sortedByDescending { BackupKeep.stampOf(it.file.name).orEmpty() }
                    }
                    snaps = loaded
                    if (loaded.isEmpty()) note = "还没有本机快照。" else picking = true
                    busy = false
                }
            },
        )
        if (note.isNotBlank()) {
            Text(
                note,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
        }
        Text(
            "导出含账本与照片；火山引擎密钥只留在本机，不会打进备份。",
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp),
            color = LoafInk.InkMuted,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
    }
    if (picking && snaps.isNotEmpty()) {
        SnapshotRestoreSheet(
            rows = snaps,
            onDismiss = { picking = false },
            onRestore = { file ->
                picking = false
                scope.launch {
                    busy = true
                    note = restoreBackup(file)
                    busy = false
                }
            },
        )
    }
    val choice = pending
    if (choice != null) {
        val (file, seen) = choice
        ZipRestoreSheet(
            onShelf = seen.onShelf,
            total = seen.total,
            onDismiss = {
                pending = null
                clearRestoreTemps(context)
            },
            onRestore = {
                pending = null
                scope.launch {
                    busy = true
                    note = restoreBackup(file)
                    clearRestoreTemps(context)
                    busy = false
                }
            },
        )
    }
}

private fun copyIn(context: Context, uri: Uri): File {
    val dest = File(context.cacheDir, "restore-${System.currentTimeMillis()}.bin")
    context.contentResolver.openInputStream(uri).use { input ->
        if (input == null) error("empty")
        dest.outputStream().use { input.copyTo(it) }
    }
    return dest
}

private fun clearRestoreTemps(context: Context) {
    context.cacheDir.listFiles()?.forEach { file ->
        if (file.isFile && file.name.startsWith("restore-")) file.delete()
    }
}
