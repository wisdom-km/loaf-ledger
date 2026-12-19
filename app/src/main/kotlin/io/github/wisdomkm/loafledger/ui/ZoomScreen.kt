package io.github.wisdomkm.loafledger.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import kotlinx.coroutines.launch

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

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
    showBack: Boolean = true,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val activity = context.findActivity() as? ComponentActivity
        activity?.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        onDispose {
            activity?.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                ),
                navigationBarStyle = SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                ),
            )
        }
    }
    val pager = rememberPagerState(initialPage = start.coerceIn(0, (paths.size - 1).coerceAtLeast(0))) {
        paths.size
    }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    var scale by remember(page) { mutableFloatStateOf(1f) }
    var offset by remember(page) { mutableStateOf(Offset.Zero) }
    val transform = rememberTransformableState { zoom, pan, _ ->
        val next = (scale * zoom).coerceIn(1f, 5f)
        scale = next
        offset = if (next <= 1f) Offset.Zero else offset + pan
    }
    Column(
        Modifier.fillMaxSize().background(LoafInk.ZoomDark).padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showBack) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clickable(onClick = onBack)
                        .semantics { contentDescription = "返回" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("‹", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Medium)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("双指缩放", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp)
            }
        }
        if (paths.isEmpty()) {
            Text("这批没有照片", color = Color.White)
            return@Column
        }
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
                    .background(LoafInk.ZoomDark)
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
        FilmStrip(paths, labels, page) { index ->
            if (index != page) scope.launch { pager.animateScrollToPage(index) }
        }
    }
}

@Composable
private fun FilmStrip(
    paths: List<String>,
    labels: List<String>,
    page: Int,
    onPick: (Int) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        paths.forEachIndexed { index, path ->
            val raw = labels.getOrElse(index) { "照片" }
            val label = if (raw == "商品名") "正面" else raw
            val on = index == page
            Column(
                Modifier
                    .width(76.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                        width = if (on) 2.dp else 1.dp,
                        color = if (on) Color.White else Color.White.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .clickable { onPick(index) }
                    .padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PhotoThumb(
                    path = path,
                    description = label,
                    modifier = Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(6.dp)),
                    maxPx = 256,
                    scale = ContentScale.Crop,
                )
                Text(
                    label,
                    modifier = Modifier.padding(top = 4.dp),
                    color = if (on) Color.White else Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}
