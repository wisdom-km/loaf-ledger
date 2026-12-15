package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.wisdomkm.loafledger.core.domain.StoredBatch

fun batchShots(batch: StoredBatch): List<Pair<String, String>> {
    val shots = mutableListOf<Pair<String, String>>()
    if (batch.namePhotoPath.isNotBlank()) shots += batch.namePhotoPath to "商品名"
    if (batch.photoPath.isNotBlank() && batch.photoPath != batch.namePhotoPath) {
        shots += batch.photoPath to if (batch.namePhotoPath.isBlank()) "照片" else "日期"
    }
    if (batch.barcodePhotoPath.isNotBlank()) shots += batch.barcodePhotoPath to "条码"
    return shots
}

@Composable
fun ZoomScreen(
    title: String,
    paths: List<String>,
    labels: List<String>,
    start: Int = 0,
) {
    val pager = rememberPagerState(initialPage = start.coerceIn(0, (paths.size - 1).coerceAtLeast(0))) {
        paths.size
    }
    val page = pager.currentPage
    var scale by remember(page) { mutableFloatStateOf(1f) }
    var offset by remember(page) { mutableStateOf(Offset.Zero) }
    val transform = rememberTransformableState { zoom, pan, _ ->
        val next = (scale * zoom).coerceIn(1f, 5f)
        scale = next
        offset = if (next <= 1f) Offset.Zero else offset + pan
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        if (paths.isEmpty()) {
            Text("这批没有照片")
            return@Column
        }
        Text(labels.getOrElse(page) { "照片" })
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            userScrollEnabled = scale <= 1.05f,
        ) { item ->
            val shown = item == page
            val pageNow = rememberUpdatedState(page)
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface)
                    .then(
                        if (shown) {
                            Modifier.transformable(state = transform, canPan = { _ -> scale > 1.05f })
                        } else {
                            Modifier
                        },
                    )
                    .pointerInput(item, page) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (item != pageNow.value) return@detectTapGestures
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                PhotoThumb(
                    path = paths[item],
                    description = labels.getOrElse(item) { title },
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        if (shown) {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                    },
                    maxPx = 2048,
                    scale = ContentScale.Fit,
                )
            }
        }
        Text(if (paths.size > 1) "左右滑动换一张。双指拨开可以放大，点两下也能放大。" else "双指拨开可以放大，点两下也能放大。")
    }
}
