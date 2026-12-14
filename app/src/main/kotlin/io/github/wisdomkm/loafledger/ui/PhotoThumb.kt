package io.github.wisdomkm.loafledger.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PhotoThumb(
    path: String,
    description: String,
    modifier: Modifier = Modifier,
    sample: Int = 4,
    scale: ContentScale = ContentScale.Crop,
) {
    val bitmap = produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, path, sample) {
        value = withContext(Dispatchers.IO) {
            if (path.isBlank() || !File(path).isFile) {
                null
            } else {
                BitmapFactory.decodeFile(
                    path,
                    BitmapFactory.Options().apply { inSampleSize = sample },
                )?.asImageBitmap()
            }
        }
    }.value
    if (bitmap == null) {
        Box(modifier.background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
            Text("没有照片")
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
