package com.qingluan.ledger

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import java.time.LocalDate
import kotlin.math.abs

@Composable
internal fun MonthStrip(
    month: LocalDate,
    day: Int,
    counts: Map<Int, Int>,
    pick: (Int) -> Unit,
    change: (LocalDate) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val accent = tabAccent(0, LocalDarkAppearance.current)
    val motion = motionAllowed(LocalEffects.current)
    var target by remember { mutableStateOf<LocalDate?>(null) }
    var direction by remember { mutableIntStateOf(0) }
    key(month) {
        val arrival = remember { if (target == month) direction else 0 }
        val progress = remember { Animatable(if (motion && arrival != 0) 0f else 1f) }
        LaunchedEffect(motion) {
            target = null
            if (motion) progress.animateTo(1f, spring(dampingRatio = .78f, stiffness = 360f))
            else progress.snapTo(1f)
        }
        val today = LocalDate.now()
        val current = if (today.withDayOfMonth(1) == month) today.dayOfMonth else 0

        val initial =
            when (arrival) {
                1 -> 0
                -1 -> month.lengthOfMonth() - 1
                else ->
                    ((if (day > 0) day
                        else if (current > 0) current else counts.keys.maxOrNull() ?: 1) - 4)
                        .coerceAtLeast(0)
            }
        val state = rememberLazyListState(initial)
        LazyRow(
            Modifier.fillMaxWidth()
                .padding(top = 8.dp)
                .testTag("month-strip")
                .graphicsLayer {
                    val remaining = 1f - progress.value
                    translationX = arrival * remaining * 40.dp.toPx()
                    alpha = (1f - .65f * remaining).coerceIn(0f, 1f)
                    scaleY = 1f - .06f * remaining
                }
                .monthEdgeGesture(month, state) { next ->
                    target = next
                    direction = if (next > month) 1 else -1
                    change(next)
                },
            state = state,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            items(month.lengthOfMonth()) { index ->
                val n = index + 1
                val active = n == day
                val color =
                    if (active) colors.primary else if (n == current) accent else colors.onSurface
                val ink = if (active) colors.onPrimary else color
                Column(
                    Modifier.width(44.dp)
                        .clip(RoundedCornerShape(19.dp))
                        .background(
                            if (active) color
                            else if (current == n) color.copy(.12f) else colors.surfaceContainerLow
                        )
                        .testTag("ledger-day-" + n)
                        .semantics {
                            this.selected = active
                            contentDescription = "${month.monthValue}月${n}日，${counts[n]?:0}笔"
                        }
                        .elasticClickable { pick(if (active) 0 else n) }
                        .padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        if (current == n) "今"
                        else "一二三四五六日"[month.withDayOfMonth(n).dayOfWeek.value - 1].toString(),
                        color = ink.copy(.76f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        n.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = ink,
                    )
                    Row(
                        Modifier.height(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        repeat(minOf(counts[n] ?: 0, 3)) {
                            Box(
                                Modifier.size(4.dp)
                                    .background(if (active) ink else accent, CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.monthEdgeGesture(
    month: LocalDate,
    state: LazyListState,
    change: (LocalDate) -> Unit,
) =
    pointerInput(month, state) {
        awaitEachGesture {
            val first =
                awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
            // A flick that merely reaches an edge still belongs to the current month.
            val atStart = !state.canScrollBackward
            val atEnd = !state.canScrollForward
            val tracker = VelocityTracker()
            tracker.addPosition(first.uptimeMillis, first.position)
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.size != 1) break
                val pointer = event.changes.first()
                if (pointer.id != first.id) break
                tracker.addPosition(pointer.uptimeMillis, pointer.position)
                if (!pointer.pressed) {
                    val d = pointer.position - first.position
                    val vx = tracker.calculateVelocity().x
                    val elapsed = (pointer.uptimeMillis - first.uptimeMillis).coerceAtLeast(1)
                    if (
                        abs(d.x) > 74.dp.toPx() &&
                            abs(d.x) > abs(d.y) * 1.6f &&
                            (vx * d.x > 0 && abs(vx) > 950.dp.toPx() ||
                                abs(d.x) * 1000 / elapsed > 1050.dp.toPx())
                    ) {
                        val next = month.plusMonths(if (d.x < 0) 1 else -1)
                        if (next.year in 1900..2200 && (if (d.x < 0) atEnd else atStart))
                            change(next)
                    }
                    break
                }
            }
        }
    }
