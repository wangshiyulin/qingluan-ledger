package com.qingluan.ledger

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import java.time.*
import kotlin.math.abs

@Composable
internal fun InsightCalendarCard(
    date: LocalDate,
    currency: String,
    rows: List<Entry>,
    type: String,
    annual: Boolean,
    move: (Long) -> Unit,
    selectedDay: LocalDate? = null,
    select: (LocalDate) -> Unit,
) {
    val motion = motionAllowed(LocalEffects.current)
    val feedback = rememberAppFeedback()
    val colors = MaterialTheme.colorScheme
    val currentMove by rememberUpdatedState(move)
    var drag by remember { mutableFloatStateOf(0f) }
    val shift =
        animateFloatAsState(
            drag,
            if (motion) spring(.88f, 870f) else snap(),
            label = "calendar swipe",
        )
    Surface(
        Modifier.fillMaxWidth().testTag("insight-calendar-$currency").pointerInput(motion) {
            detectHorizontalDragGestures(
                onDragStart = { drag = 0f },
                onDragCancel = { drag = 0f },
                onDragEnd = {
                    if (abs(drag) > size.width * .15f) {
                        feedback()
                        currentMove(if (drag < 0) 1L else -1L)
                    }
                    drag = 0f
                },
            ) { _, dx ->
                drag += dx
            }
        },
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainerLow,
    ) {
        Box(
            Modifier.graphicsLayer { translationX = if (motion) shift.value * .15f else 0f }
                .padding(10.dp)
        ) {
            CalendarGrid(date, rows, type, annual, currency, select, selectedDay)
        }
    }
}

@Composable
fun CalendarMonth(
    date: LocalDate,
    rows: List<Entry>,
    type: String = "EXPENSE",
    cats: List<Category> = emptyList(),
    select: (LocalDate) -> Unit,
) {
    val current =
        remember(date, rows, type, cats) {
            statisticsEntries(rows, cats).filter {
                YearMonth.from(it.date()) == YearMonth.from(date) &&
                    (type == "BALANCE" || it.type == type)
            }
        }
    CalendarGrid(date, current, type, false, LocalCurrency.current, select)
}

@Composable
private fun CalendarGrid(
    date: LocalDate,
    rows: List<Entry>,
    type: String,
    annual: Boolean,
    currency: String,
    select: (LocalDate) -> Unit,
    selectedDay: LocalDate? = null,
) {
    val colors = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val hidden = LocalExperience.current.hideAmounts
    val motion = motionAllowed(LocalEffects.current)
    val start = if (annual) date.withDayOfYear(1) else date.withDayOfMonth(1)
    val cells = if (annual) 12 else start.lengthOfMonth()
    val offset = if (annual) 0 else start.dayOfWeek.value - 1
    val columns = if (annual) 3 else 7
    val sums =
        remember(rows, annual, type) {
            rows
                .groupBy { if (annual) it.date().monthValue else it.date().dayOfMonth }
                .mapValues { (_, bills) ->
                    if (type == "BALANCE") totals(bills).balance else bills.sumOf { it.amount }
                }
        }
    val peak =
        remember(sums) { sums.values.maxOfOrNull { abs(it.toDouble()) }?.coerceAtLeast(1.0) ?: 1.0 }
    val arrival = remember(start, annual, type, motion) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(arrival) {
        if (motion)
            arrival.animateTo(1f, tween(UiMotion.PageMillis, easing = LinearOutSlowInEasing))
    }
    val gap = if (annual) 7.dp else 4.dp
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        if (!annual)
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach {
                    Text(
                        it,
                        Modifier.weight(1f).padding(vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        repeat((offset + cells + columns - 1) / columns) { r ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                repeat(columns) { c ->
                    val i = r * columns + c + 1 - offset
                    if (i !in 1..cells) Spacer(Modifier.weight(1f))
                    else {
                        val d = if (annual) start.withMonth(i) else start.withDayOfMonth(i)
                        val now =
                            if (annual) YearMonth.from(d) == YearMonth.from(today) else today == d
                        val amount = sums[i]
                        val accent =
                            when {
                                type == "EXPENSE" || (amount ?: 0) < 0 -> entryAccent(0)
                                type == "INCOME" -> entryAccent(1)
                                else -> colors.primary
                            }
                        val fill =
                            if (amount == null || hidden)
                                lerp(
                                    colors.surfaceContainerLow,
                                    colors.onSurface,
                                    if (annual) .065f else .038f,
                                )
                            else
                                lerp(
                                    colors.surfaceContainer,
                                    accent,
                                    .1f +
                                        .23f *
                                            kotlin.math
                                                .sqrt(abs(amount.toDouble()) / peak)
                                                .toFloat(),
                                )
                        val picked = d == selectedDay
                        val selection by
                            animateFloatAsState(
                                if (picked) 1f else 0f,
                                if (motion) spring(.72f, 420f) else snap(),
                                label = "日期形变",
                            )
                        val morph = selection.coerceIn(0f, 1f)
                        val shape =
                            RoundedCornerShape(if (annual) 18.dp else (11f + 12f * morph).dp)
                        val label = if (annual) "${i}月" else i.toString()
                        val value = amount?.let { displayMoney(it, currency) }.orEmpty()
                        Column(
                            Modifier.weight(1f)
                                .graphicsLayer {
                                    val progress =
                                        (arrival.value * 1.35f - .35f * i / cells).coerceIn(0f, 1f)
                                    alpha = .55f + .45f * progress
                                    val pulse = 4f * morph * (1f - morph)
                                    scaleX = (.9f + .1f * progress) * (1f + .065f * pulse)
                                    scaleY = (.9f + .1f * progress) * (1f - .08f * pulse)
                                }
                                .testTag(if (annual) "calendar-month-$i" else "calendar-day-$i")
                                .background(
                                    lerp(fill, colors.primary, morph),
                                    shape,
                                )
                                .then(
                                    if (now && !picked)
                                        Modifier.border(1.5.dp, colors.primary, shape)
                                    else Modifier
                                )
                                .clip(shape)
                                .semantics {
                                    selected = picked
                                    contentDescription =
                                        (if (annual) "${d.year}年${i}月" else d.toString()) +
                                            " " +
                                            value
                                }
                                .elasticClickable { select(d) }
                                .heightIn(min = if (annual) 66.dp else 48.dp)
                                .padding(horizontal = 1.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                label,
                                color = lerp(colors.onSurface, colors.onPrimary, morph),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (now) FontWeight.Bold else FontWeight.Medium,
                            )
                            if (amount != null)
                                Text(
                                    if (annual || hidden) value else shortDayValue(value),
                                    color = lerp(accent, colors.onPrimary, morph),
                                    style =
                                        if (annual) MaterialTheme.typography.labelMedium
                                        else MaterialTheme.typography.labelSmall,
                                    fontSize = if (annual) 12.sp else 10.sp,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            if (annual && !hidden) {
                                val fraction = (abs(amount?.toDouble() ?: 0.0) / peak).toFloat()
                                Spacer(Modifier.height(5.dp))
                                Canvas(Modifier.fillMaxWidth(.65f).height(4.dp)) {
                                    val radius =
                                        androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                                    drawRoundRect(
                                        colors.onSurface.copy(.09f),
                                        cornerRadius = radius,
                                    )
                                    if (fraction > 0f)
                                        drawRoundRect(
                                            accent,
                                            size =
                                                size.copy(
                                                    width =
                                                        (size.width * fraction * arrival.value)
                                                            .coerceAtLeast(1f)
                                                ),
                                            cornerRadius = radius,
                                        )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun shortDayValue(text: String): String {
    if (text.length <= 6) return text
    val amount = text.toBigDecimalOrNull() ?: return text
    val abs = amount.abs()
    val scale =
        when {
            abs >= java.math.BigDecimal("100000000") -> 8
            abs >= java.math.BigDecimal("10000") -> 4
            else -> 0
        }
    val value =
        amount
            .movePointLeft(scale)
            .round(java.math.MathContext(4))
            .stripTrailingZeros()
            .toPlainString()
    return value +
        when (scale) {
            8 -> "亿"
            4 -> "万"
            else -> ""
        }
}
