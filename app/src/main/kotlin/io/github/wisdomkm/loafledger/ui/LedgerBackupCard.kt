package io.github.wisdomkm.loafledger.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
    var picks by remember { mutableStateOf<List<Pair<String, File>>>(emptyList()) }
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("账本备份", style = MaterialTheme.typography.titleLarge)
        Text("导出的是账本和照片。密钥留在这台手机上，不会打进备份。")
        Button(
            onClick = {
                if (!busy) {
                    val day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                    exportZip.launch("loaf-ledger-$day.zip")
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("导出账本备份") }
        Button(
            onClick = {
                if (!busy) openZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("从备份恢复") }
        Button(
            onClick = {
                if (busy) return@Button
                scope.launch {
                    busy = true
                    val files = withContext(Dispatchers.IO) { snapshots() }
                    picks = files.mapNotNull { file ->
                        val caption = BackupKeep.caption(file.name) ?: return@mapNotNull null
                        caption to file
                    }
                    if (picks.isEmpty()) note = "还没有本机快照。" else picking = true
                    busy = false
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("从本机快照回退") }
        if (note.isNotBlank()) Text(note)
    }
    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("从本机快照回退") },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    picks.forEach { (caption, file) ->
                        TextButton(onClick = {
                            picking = false
                            scope.launch {
                                busy = true
                                val seen = withContext(Dispatchers.IO) { previewBackup(file) }
                                if (!seen.readable) note = "这份备份读不出来。" else pending = file to seen
                                busy = false
                            }
                        }) { Text(caption) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text("取消") } },
        )
    }
    val choice = pending
    if (choice != null) {
        val (file, seen) = choice
        AlertDialog(
            onDismissRequest = {
                pending = null
                clearRestoreTemps(context)
            },
            title = { Text("换上这份账本") },
            text = {
                Text("在架 ${seen.onShelf} 批，一共 ${seen.total} 批。换上之前，会先把现在这份另存一份。")
            },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    scope.launch {
                        busy = true
                        note = restoreBackup(file)
                        clearRestoreTemps(context)
                        busy = false
                    }
                }) { Text("换上") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pending = null
                    clearRestoreTemps(context)
                }) { Text("取消") }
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
