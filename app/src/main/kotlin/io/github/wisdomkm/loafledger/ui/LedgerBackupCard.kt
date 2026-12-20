package io.github.wisdomkm.loafledger.ui

import android.app.Activity
import android.content.ActivityNotFoundException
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
import io.github.wisdomkm.loafledger.core.kernel.BackupFormat
import io.github.wisdomkm.loafledger.core.kernel.BackupKeep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val SHARE_READY = "已准备好发送。密钥和聊天记录不在里面。"
private const val SHARE_MISSING = "没有找到可分享的应用，可以改用保存到本机文件。"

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
    val saveLoaf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        note = "正在打包账本…"
        scope.launch {
            busy = true
            note = writeExport(context, uri, exportBackup)
            busy = false
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        note = "正在读取备份，请稍候…"
        scope.launch {
            busy = true
            val file = withContext(Dispatchers.IO) {
                runCatching { copyRestoreUri(context, uri, "restore") }.getOrNull()
            }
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
                note = ""
                pending = file to seen
            }
            busy = false
        }
    }
    Column(Modifier.fillMaxWidth()) {
        GroupedSectionCard(title = "数据备份与恢复") {
            SettingsActionRow(
                title = "分享账本到新手机",
                subtitle = "一键发微信或文件传输助手（含照片，不含密钥和聊天记录）",
                accentTitle = true,
                enabled = !busy,
                onClick = {
                    if (busy) return@SettingsActionRow
                    scope.launch {
                        busy = true
                        note = "正在打包账本…"
                        val packed = withContext(Dispatchers.IO) { packShare(context, exportBackup) }
                        note = if (packed == null) "没有导出成。" else offerShare(context, packed)
                        busy = false
                    }
                },
            )
            SettingsDivider()
            SettingsActionRow(
                title = "保存到本机文件",
                subtitle = "存成 .loaf 文件，方便传电脑或自留备份",
                enabled = !busy,
                onClick = {
                    if (!busy) {
                        val day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                        saveLoaf.launch(BackupFormat.exportName(day))
                    }
                },
            )
            SettingsDivider()
            SettingsActionRow(
                title = "从本机文件恢复",
                subtitle = "选 .loaf 或旧 .zip 账本，换上前先预览数量",
                enabled = !busy,
                onClick = {
                    if (!busy) {
                        openBackup.launch(arrayOf("application/octet-stream", "application/zip", "*/*"))
                    }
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
            "导出含账本、照片与下架原因；火山引擎密钥和小期聊天记录留在本机，不会打进备份。",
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
                note = "正在恢复账本与照片，请勿退出…"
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
                note = "正在恢复账本与照片，请勿退出…"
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

private suspend fun writeExport(context: Context, uri: Uri, exportBackup: (File) -> Unit): String {
    val temp = File(context.cacheDir, "ledger-export.loaf")
    val wrote = withContext(Dispatchers.IO) {
        runCatching {
            exportBackup(temp)
            val out = context.contentResolver.openOutputStream(uri) ?: error("closed")
            out.use { stream -> temp.inputStream().use { it.copyTo(stream, 65536) } }
        }.isSuccess
    }
    temp.delete()
    return if (wrote) "账本备份已导出。密钥和聊天记录不在里面。" else "没有导出成。"
}

private fun packShare(context: Context, exportBackup: (File) -> Unit): File? {
    return runCatching {
        val shareDir = File(context.cacheDir, "share")
        shareDir.mkdirs()
        shareDir.listFiles()?.forEach { old ->
            if (old.isFile && old.name.endsWith(BackupFormat.EXTENSION)) old.delete()
        }
        val day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        val outFile = File(shareDir, BackupFormat.exportName(day))
        exportBackup(outFile)
        outFile
    }.getOrNull()
}

private fun offerShare(context: Context, file: File): String {
    val host = context as? Activity ?: return SHARE_MISSING
    return try {
        sendLedger(host, file)
        SHARE_READY
    } catch (missing: ActivityNotFoundException) {
        SHARE_MISSING
    } catch (error: Exception) {
        if (error.message == null) SHARE_MISSING else SHARE_MISSING
    }
}
