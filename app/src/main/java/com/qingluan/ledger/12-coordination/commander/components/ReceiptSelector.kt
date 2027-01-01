package com.qingluan.ledger

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReceiptSelector(receipt: String, change: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var preview by remember(receipt) { mutableStateOf<Int?>(null) }
    var managing by remember { mutableStateOf(false) }
    val feedback = rememberAppFeedback()
    val currentChange by rememberUpdatedState(change)
    val currentReceipt by rememberUpdatedState(receipt)
    val images by
        produceState<List<String>?>(null, receipt) {
            value = null
            try {
                value = withContext(Dispatchers.IO) { ReceiptImages.decode(receipt) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "无法读取票据"
                value = emptyList()
            }
        }
    val picker =
        rememberImagePicker(
            onImage = { uri ->
                scope.launch {
                    loading = true
                    error = ""
                    try {
                        val image = encodeReceipt(context, uri)
                        val updated =
                            withContext(Dispatchers.IO) {
                                ReceiptImages.encode(ReceiptImages.decode(currentReceipt) + image)
                            }
                        currentChange(updated)
                        managing = true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.message ?: "无法读取票据"
                        managing = true
                    } finally {
                        loading = false
                    }
                }
            },
            onError = { error = "无法打开系统图片选择器" },
        )
    fun remove(index: Int) {
        scope.launch {
            loading = true
            try {
                val updated =
                    withContext(Dispatchers.IO) {
                        ReceiptImages.encode(
                            ReceiptImages.decode(currentReceipt).filterIndexed { i, _ ->
                                i != index
                            }
                        )
                    }
                currentChange(updated)
                preview = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "无法移除票据"
            } finally {
                loading = false
            }
        }
    }
    fun addImage() {
        feedback()
        try {
            picker()
        } catch (_: Exception) {
            error = "无法打开图片选择器"
            managing = true
        }
    }
    IconButton(
        modifier = Modifier.size(44.dp),
        enabled = !loading && images != null,
        onClick = {
            if (images.orEmpty().isEmpty() && error.isEmpty()) addImage() else managing = true
        },
    ) {
        BadgedBox(
            badge = {
                if (images.orEmpty().isNotEmpty()) Badge { Text(images.orEmpty().size.toString()) }
            }
        ) {
            Icon(
                Icons.Outlined.Image,
                if (images.orEmpty().isEmpty()) "选择票据" else "管理票据，${images.orEmpty().size}张",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
    if (managing) {
        val photos = images.orEmpty()
        val pager = rememberPagerState { photos.size }
        val current = pager.currentPage.coerceIn(0, photos.lastIndex.coerceAtLeast(0))
        val colors = MaterialTheme.colorScheme
        GlassAlertDialog(
            onDismissRequest = { if (!loading) managing = false },
            title = {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("票据", Modifier.weight(1f))
                    Text(
                        if (photos.isEmpty()) "0 / 8" else "${current+1} / ${photos.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                    )
                    if (photos.isNotEmpty())
                        IconButton(enabled = !loading, onClick = { remove(current) }) {
                            Icon(Icons.Outlined.DeleteOutline, "移除", tint = colors.error)
                        }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (photos.isNotEmpty()) {
                        HorizontalPager(
                            state = pager,
                            pageSpacing = 10.dp,
                            modifier =
                                Modifier.fillMaxWidth()
                                    .height(208.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.surfaceContainerHigh),
                        ) { i ->
                            ReceiptImage(
                                photos[i],
                                "票据${i+1}",
                                Modifier.fillMaxSize().clickable(enabled = !loading) { preview = i },
                            )
                        }
                    }
                    if (error.isNotEmpty()) Text(error, color = colors.error)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (photos.size > 1)
                            LazyRow(
                                Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                itemsIndexed(photos) { i, photo ->
                                    val shape = RoundedCornerShape(10.dp)
                                    ReceiptImage(
                                        photo,
                                        "切换到第${i+1}张",
                                        Modifier.size(46.dp)
                                            .clip(shape)
                                            .background(colors.surfaceContainerHigh)
                                            .then(
                                                if (i == current)
                                                    Modifier.border(2.dp, colors.primary, shape)
                                                else Modifier
                                            )
                                            .clickable {
                                                scope.launch { pager.animateScrollToPage(i) }
                                            },
                                        true,
                                    )
                                }
                            }
                        if (photos.size < ReceiptImages.MAX_IMAGES)
                            OutlinedButton(
                                enabled = !loading,
                                onClick = ::addImage,
                                modifier =
                                    if (photos.size <= 1) Modifier.fillMaxWidth() else Modifier,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                            ) {
                                Icon(Icons.Outlined.Image, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("添加票据")
                            }
                    }
                }
            },
            confirmButton = {
                Button(enabled = !loading, onClick = { managing = false }) { Text("完成") }
            },
        )
    }
    val index = preview
    val image = index?.let { images.orEmpty().getOrNull(it) }
    if (index != null && image != null) {
        GlassAlertDialog(
            onDismissRequest = { preview = null },
            title = { Text("票据 ${index + 1}/${images.orEmpty().size}") },
            text = { ReceiptImage(image, "票据图片", Modifier.fillMaxWidth().heightIn(max = 320.dp)) },
            confirmButton = { TextButton(onClick = { preview = null }) { Text("关闭") } },
            dismissButton = {
                TextButton(enabled = !loading, onClick = { remove(index) }) { Text("移除票据") }
            },
        )
    }
}

@Composable
private fun ReceiptImage(
    raw: String,
    description: String,
    modifier: Modifier,
    thumbnail: Boolean = false,
) {
    val result by
        produceState<Result<Bitmap>?>(null, raw, thumbnail) {
            value = null
            value =
                withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = Base64.decode(raw, Base64.NO_WRAP)
                        val opts = BitmapFactory.Options().apply { inSampleSize = 1 }
                        if (thumbnail) {
                            opts.inJustDecodeBounds = true
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                            val side = maxOf(opts.outWidth, opts.outHeight)
                            while (side / opts.inSampleSize > 384) opts.inSampleSize *= 2
                            opts.inJustDecodeBounds = false
                        }
                        requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts))
                    }
                }
        }
    val ready = result?.getOrNull()
    Box(modifier, contentAlignment = androidx.compose.ui.Alignment.Center) {
        when {
            ready != null ->
                Image(
                    ready.asImageBitmap(),
                    description,
                    Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            result == null -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else -> Text("图片无法显示", style = MaterialTheme.typography.labelSmall)
        }
    }
}
