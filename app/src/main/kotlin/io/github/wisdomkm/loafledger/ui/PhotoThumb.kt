package io.github.wisdomkm.loafledger.ui

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import io.github.wisdomkm.loafledger.adapters.PhotoBitmap
import io.github.wisdomkm.loafledger.adapters.PhotoPlaces
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class ThumbFrame(val image: ImageBitmap?, val ready: Boolean)

private object PhotoMemory {
    private val cache = object : LruCache<String, ImageBitmap>(capKb()) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return (value.asAndroidBitmap().allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun clear() {
        cache.evictAll()
    }

    fun load(path: String, maxPx: Int, key: String): ImageBitmap? {
        cache.get(key)?.let { return it }
        val resolved = PhotoPlaces.resolve(path) ?: return null
        val thumb = if (maxPx <= 256) PhotoPlaces.thumbOf(resolved) else null
        val source = if (thumb != null && thumb.isFile) thumb else resolved
        val config = if (maxPx <= 256) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        val decoded = PhotoBitmap.decode(source.absolutePath, maxPx, config) ?: return null
        val upright = PhotoBitmap.turn(decoded, source.absolutePath)
        val image = upright.asImageBitmap()
        cache.put(key, image)
        return image
    }

    private fun capKb(): Int {
        val tenth = (Runtime.getRuntime().maxMemory() / 1024L / 10L).toInt()
        return tenth.coerceIn(1024, 24 * 1024)
    }
}

internal fun clearPhotoMemory() {
    PhotoMemory.clear()
}

@Composable
fun PhotoThumb(
    path: String,
    description: String,
    modifier: Modifier = Modifier,
    maxPx: Int = 256,
    scale: ContentScale = ContentScale.Crop,
) {
    val key = if (path.isBlank()) "" else "$path@$maxPx"
    val cached = if (key.isEmpty()) null else PhotoMemory.get(key)
    val frame = produceState(ThumbFrame(cached, cached != null || path.isBlank()), key) {
        if (path.isBlank()) {
            value = ThumbFrame(null, ready = true)
        } else if (value.image == null) {
            value = withContext(Dispatchers.IO) {
                ThumbFrame(PhotoMemory.load(path, maxPx, key), ready = true)
            }
        }
    }.value
    val bitmap = frame.image
    if (bitmap == null) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            if (frame.ready) Text("没有照片")
        }
    } else {
        Image(
            bitmap = bitmap,
            contentDescription = description,
            modifier = modifier,
            contentScale = scale,
        )
    }
}
