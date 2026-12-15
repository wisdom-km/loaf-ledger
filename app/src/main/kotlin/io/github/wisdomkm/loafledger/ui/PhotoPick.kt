package io.github.wisdomkm.loafledger.ui

import android.Manifest
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class PhotoPick(
    val camera: () -> Unit,
    val album: () -> Unit,
)

@Composable
fun rememberPhotoPick(
    onPath: (String) -> Unit,
    onDenied: () -> Unit,
    onUnreadable: () -> Unit,
): PhotoPick {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    val deliver = rememberUpdatedState(onPath)
    val denied = rememberUpdatedState(onDenied)
    val unreadable = rememberUpdatedState(onUnreadable)
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = pendingPath
        if (!ok || path.isNullOrBlank()) return@rememberLauncherForActivityResult
        deliver.value(path)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val file = File(context.cacheDir, "capture-${System.currentTimeMillis()}.jpg")
            pendingPath = file.absolutePath
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            take.launch(uri)
        } else {
            denied.value()
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val path = withContext(Dispatchers.IO) { runCatching { copyPickedPhoto(context, uri) }.getOrNull() }
            if (path == null) unreadable.value() else deliver.value(path)
        }
    }
    return PhotoPick(
        camera = { camera.launch(Manifest.permission.CAMERA) },
        album = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
    )
}

private fun copyPickedPhoto(context: Context, uri: Uri): String {
    val file = File(context.cacheDir, "pick-${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri).use { input ->
        if (input == null) throw java.io.IOException("empty")
        file.outputStream().use { output -> input.copyTo(output) }
    }
    return file.absolutePath
}
