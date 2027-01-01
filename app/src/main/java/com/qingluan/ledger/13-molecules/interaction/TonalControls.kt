package com.qingluan.ledger

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

@Composable
internal fun Modifier.tonalIcon(): Modifier =
    background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)

@Composable
internal fun Modifier.tonalSegments(
    count: Int,
    index: Int,
    accent: Color,
    select: (Int) -> Unit,
): Modifier {
    val track = clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
    if (count <= 0 || index !in 0 until count) return track
    val motion = motionAllowed(LocalEffects.current)
    // Settle from the last finger position, including a cancelled drag.
    val position = remember(count) { Animatable(index.toFloat()) }
    var drag by remember(count) { mutableStateOf<Float?>(null) }
    var settling by remember(count) { mutableStateOf(false) }
    LaunchedEffect(index, settling, motion) {
        if (settling) {
            drag?.let { position.snapTo(it) }
            drag = null
            settling = false
        }
        if (motion) position.animateTo(index.toFloat(), tween(175, easing = FastOutSlowInEasing))
        else position.snapTo(index.toFloat())
    }
    val fill =
        androidx.compose.animation.animateColorAsState(
            accent,
            if (motion) tween(150) else snap(),
            label = "segment color",
        )
    val choose by rememberUpdatedState(select)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    return track
        .pointerInput(count, index, rtl) {
            fun cell(x: Float): Float {
                val logical =
                    (x / size.width.coerceAtLeast(1) * count - .5f).coerceIn(0f, count - 1f)
                return if (rtl) count - 1 - logical else logical
            }
            detectHorizontalDragGestures(
                onDragStart = { drag = cell(it.x) },
                onDragCancel = { settling = true },
                onDragEnd = {
                    val target = drag?.roundToInt()
                    settling = true
                    if (target != null && target != index) choose(target)
                },
            ) { change, _ ->
                change.consume()
                drag = cell(change.position.x)
            }
        }
        .drawWithContent {
            val inset = 4.dp.toPx()
            val cell = size.width / count
            val x = drag ?: position.value.coerceIn(0f, count - 1f)
            val h = (size.height - 2 * inset).coerceAtLeast(0f)
            val w = (cell - 2 * inset).coerceAtLeast(0f)
            val radius = h * .5f
            val left = if (layoutDirection == LayoutDirection.Ltr) x else count - 1 - x
            drawRoundRect(
                fill.value.copy(alpha = if (drag == null) 1f else .6f),
                Offset(left * cell + inset, inset),
                Size(w, h),
                CornerRadius(radius),
            )
            drawContent()
        }
}

// Matches the navigation order. Income and expense keep their own semantic colors.
internal fun tabAccent(index: Int, dark: Boolean): Color =
    when (index) {
        0 -> if (dark) Color(0xffffbc94) else Color(0xff883d18)
        1 -> if (dark) Color(0xffb0baff) else Color(0xff394896)
        2 -> if (dark) Color(0xff7ce1c5) else Color(0xff00634f)
        3 -> if (dark) Color(0xfff5acca) else Color(0xff89365d)
        else -> if (dark) Color(0xffbcb9eb) else Color(0xff554e86)
    }
