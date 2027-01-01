package com.qingluan.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Trend(
    values: List<Long>,
    labels: List<String> = values.indices.map { (it + 1).toString() },
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val currency = LocalCurrency.current
    val appearance = LocalAppearance.current
    val foreground = MaterialTheme.colorScheme.onSurfaceVariant
    val hideAmounts = LocalExperience.current.hideAmounts
    val density = androidx.compose.ui.platform.LocalDensity.current
    val paint =
        remember(foreground, appearance.scale, density) {
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.color = foreground.toArgb()
                textSize = with(density) { 10.sp.toPx() } * appearance.scale
                typeface = android.graphics.Typeface.DEFAULT
                textAlign = android.graphics.Paint.Align.CENTER
            }
        }
    val bounds =
        remember(values) {
            maxOf(0.0, values.maxOrNull()?.toDouble() ?: 0.0) to
                minOf(0.0, values.minOrNull()?.toDouble() ?: 0.0)
        }
    val mean =
        remember(values) {
            if (values.isEmpty()) 0.0 else values.sumOf { it.toDouble() } / values.size
        }
    val selected =
        remember(values) {
            if (values.size <= 6) values.indices.toList()
            else
                values.indices.chunked((values.size + 4) / 5).mapNotNull { bucket ->
                    bucket
                        .maxByOrNull { kotlin.math.abs(values[it].toDouble()) }
                        ?.takeIf { values[it] != 0L }
                }
        }
    val ticks =
        remember(values.size) {
            if (values.size <= 10) values.indices.toList()
            else values.indices.filter { it % kotlin.math.ceil(values.size / 6.0).toInt() == 0 }
        }
    Canvas(Modifier.fillMaxWidth().height(220.dp).padding(horizontal = 12.dp, vertical = 16.dp)) {
        if (values.isNotEmpty()) {
            val (max, min) = bounds
            val extent = (max - min).coerceAtLeast(1.0)
            fun fraction(value: Double) = ((value - min) / extent).toFloat()
            val top = 20.dp.toPx()
            val bottom = size.height - 22.dp.toPx()
            val plot = (bottom - top).coerceAtLeast(1f)
            val inset = 12.dp.toPx()
            val width = (size.width - inset * 2).coerceAtLeast(1f)
            fun point(i: Int) =
                Offset(
                    if (values.size == 1) size.width / 2 else inset + width * i / (values.size - 1),
                    bottom - plot * fraction(values[i].toDouble()),
                )
            drawLine(
                foreground.copy(alpha = .2f),
                Offset(inset, bottom - plot * fraction(0.0)),
                Offset(size.width - inset, bottom - plot * fraction(0.0)),
                1.dp.toPx(),
            )
            val avgY = bottom - plot * fraction(mean)
            drawLine(
                color.copy(alpha = .25f),
                Offset(inset, avgY),
                Offset(size.width - inset, avgY),
                1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
            )
            if (values.size > 1) {
                val path =
                    Path().apply {
                        moveTo(point(0).x, point(0).y)
                        for (i in 1 until values.size) {
                            val left = point(i - 1)
                            val right = point(i)
                            val x = (left.x + right.x) / 2
                            cubicTo(x, left.y, x, right.y, right.x, right.y)
                        }
                    }
                drawPath(
                    path,
                    color,
                    style =
                        androidx.compose.ui.graphics.drawscope.Stroke(
                            2.dp.toPx(),
                            cap = StrokeCap.Round,
                        ),
                )
                val baseline = bottom - plot * fraction(0.0)
                path.lineTo(point(values.lastIndex).x, baseline)
                path.lineTo(point(0).x, baseline)
                path.close()
                drawPath(
                    path,
                    Brush.verticalGradient(
                        listOf(color.copy(.20f), color.copy(.025f)),
                        top,
                        bottom,
                    ),
                )
            }
            var lastEnd = Float.NEGATIVE_INFINITY
            selected.forEach { i ->
                val p = point(i)
                drawCircle(color, 3.25.dp.toPx(), p)
                val label = visibleMoney(values[i], currency, hideAmounts)
                val half = (paint.measureText(label) / 2 + 2.dp.toPx()).coerceAtMost(size.width / 2)
                val centerX = p.x.coerceIn(half, size.width - half)
                if (centerX - half < lastEnd) return@forEach
                lastEnd = centerX + half
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    centerX,
                    p.y - 8.dp.toPx(),
                    paint,
                )
            }
            ticks.forEach { index ->
                // Tick slots are evenly spaced; sample indices match the nearest plotted date.
                val x = point(index).x
                drawContext.canvas.nativeCanvas.drawText(
                    labels.getOrElse(index) { "" },
                    x,
                    bottom + 17.dp.toPx(),
                    paint,
                )
            }
        }
    }
}
