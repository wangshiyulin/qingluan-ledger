package com.qingluan.ledger

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import kotlin.coroutines.resume
import kotlin.math.hypot
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

internal class ThemeRevealController(val change: (Offset, String) -> Unit)

internal val LocalThemeReveal = staticCompositionLocalOf<ThemeRevealController?> { null }

/** Farthest corner distance: covers the entire surface even when the trigger is near an edge. */
internal fun themeRevealRadius(origin: Offset, size: IntSize): Float =
    hypot(maxOf(origin.x, size.width - origin.x), maxOf(origin.y, size.height - origin.y))

/** One live application tree; an ephemeral in-memory old frame masks the area not yet revealed. */
@Composable
internal fun ThemeRevealHost(
    theme: String,
    motion: Boolean,
    change: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark by rememberUpdatedState(androidx.compose.foundation.isSystemInDarkTheme())
    val scope = rememberCoroutineScope()
    val activeTheme by rememberUpdatedState(theme)
    val applyTheme by rememberUpdatedState(change)
    val motionEnabled by rememberUpdatedState(motion)
    var bounds by remember { mutableStateOf(ComposeRect.Zero) }
    var screenshot by remember { mutableStateOf<Bitmap?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val progress = remember { Animatable(0f) }
    var transition by remember { mutableStateOf<Job?>(null) }
    val controller =
        remember(context) {
            ThemeRevealController { trigger, next ->
                transition?.cancel()
                transition = scope.launch {
                    screenshot = null
                    val activity = context as? Activity
                    if (
                        !motionEnabled ||
                            (activeTheme == "dark" || activeTheme == "system" && systemDark) ==
                                (next == "dark" || next == "system" && systemDark) ||
                            activity == null ||
                            bounds.width <= 0 ||
                            bounds.height <= 0
                    ) {
                        applyTheme(next)
                        return@launch
                    }
                    // The menu uses its own window and is excluded by PixelCopy.
                    val captureBounds = bounds
                    val old = withTimeoutOrNull(250) { captureThemeFrame(activity, captureBounds) }
                    if (old == null) {
                        applyTheme(next)
                        return@launch
                    }
                    origin =
                        Offset(
                            (trigger.x - captureBounds.left).coerceIn(0f, captureBounds.width),
                            (trigger.y - captureBounds.top).coerceIn(0f, captureBounds.height),
                        )
                    progress.snapTo(0f)
                    screenshot = old
                    try {
                        applyTheme(next)
                        // Preferences update asynchronously. Never leave the old frame stuck on
                        // failure.
                        val applied =
                            withTimeoutOrNull(1500) {
                                snapshotFlow { activeTheme }.first { it == next }
                            }
                        if (applied != null && motionEnabled) {
                            withFrameNanos {}
                            progress.animateTo(1f, tween(310, easing = FastOutSlowInEasing))
                        }
                    } finally {
                        // Bitmap is memory-only. Let Compose release its draw reference before GC.
                        screenshot = null
                    }
                }
            }
        }
    val mask = remember { Path() }
    val frame = remember(screenshot) { screenshot?.asImageBitmap() }
    CompositionLocalProvider(LocalThemeReveal provides controller) {
        Box(
            Modifier.fillMaxSize()
                .onGloballyPositioned { bounds = it.boundsInWindow() }
                .drawWithContent {
                    drawContent()
                    frame?.let { bitmap ->
                        val radius =
                            themeRevealRadius(
                                origin,
                                IntSize(size.width.toInt(), size.height.toInt()),
                            ) * progress.value
                        val revealed = mask.apply {
                            reset()
                            addOval(
                                ComposeRect(
                                    origin.x - radius,
                                    origin.y - radius,
                                    origin.x + radius,
                                    origin.y + radius,
                                )
                            )
                        }
                        clipPath(revealed, ClipOp.Difference) {
                            drawImage(
                                bitmap,
                                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                            )
                        }
                    }
                }
        ) {
            content()
        }
    }
}

private suspend fun captureThemeFrame(activity: Activity, bounds: ComposeRect): Bitmap? {
    val bitmap =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            Bitmap.createBitmap(
                bounds.width.toInt().coerceAtLeast(1),
                bounds.height.toInt().coerceAtLeast(1),
                Bitmap.Config.ARGB_8888,
            )
        }
    return suspendCancellableCoroutine { continuation ->
        try {
            PixelCopy.request(
                activity.window,
                Rect(
                    bounds.left.toInt(),
                    bounds.top.toInt(),
                    bounds.right.toInt(),
                    bounds.bottom.toInt(),
                ),
                bitmap,
                { result ->
                    if (!continuation.isActive) bitmap.recycle()
                    else if (result == PixelCopy.SUCCESS) continuation.resume(bitmap)
                    else {
                        bitmap.recycle()
                        continuation.resume(null)
                    }
                },
                Handler(Looper.getMainLooper()),
            )
        } catch (_: Exception) {
            bitmap.recycle()
            if (continuation.isActive) continuation.resume(null)
        }
    }
}
