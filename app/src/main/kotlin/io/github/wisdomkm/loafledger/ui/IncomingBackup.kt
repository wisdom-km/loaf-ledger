package io.github.wisdomkm.loafledger.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import io.github.wisdomkm.loafledger.core.domain.LedgerPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal fun extractBackupUri(intent: Intent): Uri? {
    return when (intent.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        else -> null
    }
}

internal fun copyRestoreUri(context: Context, uri: Uri, prefix: String): File {
    val dest = File(context.cacheDir, "$prefix-${System.currentTimeMillis()}.bin")
    context.contentResolver.openInputStream(uri).use { input ->
        if (input == null) error("empty")
        dest.outputStream().use { input.copyTo(it, 65536) }
    }
    return dest
}

internal fun clearRestoreTemps(context: Context) {
    context.cacheDir.listFiles()?.forEach { file ->
        if (file.isFile && file.name.startsWith("restore-")) file.delete()
    }
}

internal fun sendLedger(context: Context, file: File) {
    val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/octet-stream"
        putExtra(Intent.EXTRA_STREAM, contentUri)
        putExtra(Intent.EXTRA_SUBJECT, file.name)
        clipData = ClipData.newRawUri(file.name, contentUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "发送留期账本到新手机"))
}

@Composable
internal fun IncomingBackupHost(
    incoming: MutableStateFlow<Uri?>,
    model: LedgerModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Pair<File, LedgerPreview>?>(null) }
    var loadingText by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        while (isActive) {
            val uri = incoming.filterNotNull().first()
            incoming.value = null
            loadingText = "正在读取账本备份…"
            val file = withContext(Dispatchers.IO) {
                runCatching { copyRestoreUri(context, uri, "restore-incoming") }.getOrNull()
            }
            val seen = if (file == null) {
                LedgerPreview(readable = false)
            } else {
                withContext(Dispatchers.IO) {
                    runCatching { model.desk.previewBackup(file) }.getOrElse { LedgerPreview(false) }
                }
            }
            loadingText = null
            if (!seen.readable) {
                clearRestoreTemps(context)
                errorText = "这不是留期账本备份，没有改动现有数据。"
            } else if (file != null) {
                pending = file to seen
            }
        }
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
                loadingText = "正在恢复账本与照片，请勿退出…"
                scope.launch {
                    try {
                        val note = model.desk.restoreBackup(file)
                        clearRestoreTemps(context)
                        model.select(Place.Shelf)
                        model.show(note)
                    } finally {
                        loadingText = null
                    }
                }
            },
        )
    }
    val loading = loadingText
    if (loading != null) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            text = { Text(loading) },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        )
    }
    val problem = errorText
    if (problem != null) {
        AlertDialog(
            onDismissRequest = { errorText = null },
            title = { Text("无法导入") },
            text = { Text(problem) },
            confirmButton = { TextButton(onClick = { errorText = null }) { Text("知道了") } },
        )
    }
}
